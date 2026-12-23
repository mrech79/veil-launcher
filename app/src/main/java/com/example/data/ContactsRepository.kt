package com.example.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.PhoneNumberUtils
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import com.example.model.ContactBubbleFilterMode
import com.example.model.DeviceContact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream

class ContactsRepository(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val photoCacheMaxKb: Int =
        ((Runtime.getRuntime().maxMemory() / 1024L).toInt() / 48).coerceIn(1024, 4 * 1024)
    private val photoCache = object : LruCache<Long, ImageBitmap>(photoCacheMaxKb) {
        override fun sizeOf(key: Long, value: ImageBitmap): Int {
            return ((value.width * value.height * 2) / 1024).coerceAtLeast(1)
        }
    }

    fun trimMemory() {
        photoCache.evictAll()
    }

    fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun loadDeviceContacts(): List<DeviceContact> = withContext(Dispatchers.IO) {
        if (!hasContactsPermission()) return@withContext emptyList()

        val resolver = appContext.contentResolver
        data class MutableContactBuilder(
            val contactId: Long,
            var lookupKey: String,
            var displayName: String,
            var isStarred: Boolean,
            var photoUri: String?,
            val rawNumbers: LinkedHashSet<String> = linkedSetOf(),
            val normalizedNumbers: LinkedHashSet<String> = linkedSetOf(),
        )

        val buildersById = linkedMapOf<Long, MutableContactBuilder>()

        // 1) Load base contacts (id, lookupKey, displayName, starred, photoUri)
        val contactProjection = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.LOOKUP_KEY,
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
            ContactsContract.Contacts.STARRED,
            ContactsContract.Contacts.PHOTO_THUMBNAIL_URI,
            ContactsContract.Contacts.PHOTO_URI,
        )
        runCatching {
            resolver.query(
                ContactsContract.Contacts.CONTENT_URI,
                contactProjection,
                null,
                null,
                "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                val lookupIdx = cursor.getColumnIndex(ContactsContract.Contacts.LOOKUP_KEY)
                val nameIdx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
                val starredIdx = cursor.getColumnIndex(ContactsContract.Contacts.STARRED)
                val thumbIdx = cursor.getColumnIndex(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)
                val photoIdx = cursor.getColumnIndex(ContactsContract.Contacts.PHOTO_URI)

                while (cursor.moveToNext()) {
                    val contactId = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                    if (contactId <= 0L) continue
                    val lookupKey = if (lookupIdx >= 0) cursor.getString(lookupIdx).orEmpty() else ""
                    val displayName = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim().orEmpty() else ""
                    if (displayName.isBlank()) continue
                    val starred = starredIdx >= 0 && cursor.getInt(starredIdx) == 1
                    val thumb = if (thumbIdx >= 0) cursor.getString(thumbIdx) else null
                    val full = if (photoIdx >= 0) cursor.getString(photoIdx) else null
                    val resolvedLookup = lookupKey.ifBlank { contactId.toString() }

                    buildersById[contactId] = MutableContactBuilder(
                        contactId = contactId,
                        lookupKey = resolvedLookup,
                        displayName = displayName,
                        isStarred = starred,
                        photoUri = thumb ?: full,
                    )
                }
            }
        }

        if (buildersById.isEmpty()) return@withContext emptyList()

        // 2) Attach phone numbers to contacts
        val phoneProjection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER,
        )
        runCatching {
            resolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                phoneProjection,
                null,
                null,
                null,
            )?.use { cursor ->
                val contactIdIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val numberIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val normIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER)

                while (cursor.moveToNext()) {
                    val contactId = if (contactIdIdx >= 0) cursor.getLong(contactIdIdx) else continue
                    val builder = buildersById[contactId] ?: continue
                    val raw = if (numberIdx >= 0) cursor.getString(numberIdx)?.trim().orEmpty() else ""
                    val norm = if (normIdx >= 0) cursor.getString(normIdx)?.trim().orEmpty() else ""

                    if (raw.isNotBlank()) {
                        builder.rawNumbers.add(raw)
                        extractPhoneMatchTokens(raw).forEach { builder.normalizedNumbers.add(it) }
                    }
                    if (norm.isNotBlank()) {
                        extractPhoneMatchTokens(norm).forEach { builder.normalizedNumbers.add(it) }
                    }
                }
            }
        }

        var decodedCount = 0
        buildersById.values.map { builder ->
            val shouldDecodePhoto = builder.isStarred || decodedCount < MAX_EAGER_CONTACT_PHOTOS
            val photoBitmap = if (shouldDecodePhoto) {
                photoCache.get(builder.contactId) ?: loadContactPhotoBitmap(
                    contactId = builder.contactId,
                    photoUri = builder.photoUri,
                )?.also {
                    photoCache.put(builder.contactId, it)
                    decodedCount++
                }
            } else {
                null
            }
            DeviceContact(
                contactId = builder.contactId,
                lookupKey = builder.lookupKey,
                displayName = builder.displayName,
                phoneNumbers = builder.rawNumbers.toList(),
                normalizedNumbers = builder.normalizedNumbers.toSet(),
                isStarred = builder.isStarred,
                photoUri = builder.photoUri,
                photoBitmap = photoBitmap,
            )
        }
    }

    private fun loadContactPhotoBitmap(
        contactId: Long,
        photoUri: String?,
    ): ImageBitmap? {
        val resolver = appContext.contentResolver
        if (!photoUri.isNullOrBlank()) {
            val parsedUri = Uri.parse(photoUri)
            val fromUri = decodeDownsampledPhoto {
                resolver.openInputStream(parsedUri)
            }
            if (fromUri != null) return fromUri
        }
        val contactUri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
        return decodeDownsampledPhoto {
            ContactsContract.Contacts.openContactPhotoInputStream(resolver, contactUri, true)
        }
    }

    private fun decodeDownsampledPhoto(
        targetSizePx: Int = CONTACT_PHOTO_TARGET_PX,
        openStream: () -> InputStream?,
    ): ImageBitmap? {
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        val probed = runCatching {
            openStream()?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
                true
            } ?: false
        }.getOrDefault(false)
        if (!probed || boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
            return null
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(
                outWidth = boundsOptions.outWidth,
                outHeight = boundsOptions.outHeight,
                targetSizePx = targetSizePx,
            )
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return runCatching {
            openStream()?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }?.asImageBitmap()
        }.getOrNull()
    }

    private fun calculateInSampleSize(
        outWidth: Int,
        outHeight: Int,
        targetSizePx: Int,
    ): Int {
        var sampleSize = 1
        if (outHeight > targetSizePx || outWidth > targetSizePx) {
            val halfHeight = outHeight / 2
            val halfWidth = outWidth / 2
            while (halfHeight / sampleSize >= targetSizePx && halfWidth / sampleSize >= targetSizePx) {
                sampleSize *= 2
            }
        }
        return sampleSize
    }

    companion object {
        private const val CONTACT_PHOTO_TARGET_PX = 96
        private const val MAX_EAGER_CONTACT_PHOTOS = 48
        fun computeInitials(name: String): String {
            val parts = name.trim()
                .split(Regex("\\s+"))
                .mapNotNull { token ->
                    val cleaned = token.filter { it.isLetterOrDigit() }
                    cleaned.firstOrNull()?.uppercaseChar()
                }
            return when {
                parts.isEmpty() -> "?"
                parts.size == 1 -> parts.first().toString()
                else -> "${parts.first()}${parts.last()}"
            }
        }

        fun extractPhoneMatchTokens(rawInput: String): Set<String> {
            val trimmed = rawInput.trim()
            if (trimmed.isEmpty()) return emptySet()
            val cleanedInput = trimmed.removePrefix("tel:").removePrefix("sms:").removePrefix("smsto:").trim()
            val tokens = linkedSetOf<String>()
            val normalized = PhoneNumberUtils.normalizeNumber(cleanedInput)?.trim().orEmpty()
            if (normalized.isNotEmpty()) {
                val digitsOnly = normalized.filter { it.isDigit() }
                if (digitsOnly.isNotEmpty()) {
                    tokens.add(digitsOnly)
                    if (digitsOnly.length > 10) {
                        tokens.add(digitsOnly.takeLast(10))
                    }
                    if (digitsOnly.length >= 7) {
                        tokens.add(digitsOnly.takeLast(7))
                    }
                }
            }
            val rawDigits = cleanedInput.filter { it.isDigit() }
            if (rawDigits.isNotEmpty()) {
                tokens.add(rawDigits)
                if (rawDigits.length > 10) {
                    tokens.add(rawDigits.takeLast(10))
                }
                if (rawDigits.length >= 7) {
                    tokens.add(rawDigits.takeLast(7))
                }
            }
            return tokens
        }

        fun isContactAllowed(
            contact: DeviceContact,
            filterMode: String,
            selectedKeys: Set<String>,
        ): Boolean {
            return when (filterMode) {
                ContactBubbleFilterMode.FAVORITES -> contact.isStarred
                ContactBubbleFilterMode.ALL -> true
                ContactBubbleFilterMode.SELECTED -> {
                    contact.lookupKey in selectedKeys ||
                        contact.contactId.toString() in selectedKeys
                }
                else -> contact.isStarred
            }
        }

        fun matchAllowedContact(
            contacts: List<DeviceContact>,
            filterMode: String,
            selectedKeys: Set<String>,
            senderName: String,
            conversationTitle: String,
            senderPhoneHints: Set<String>,
            senderUriHints: Set<String>,
        ): DeviceContact? {
            if (contacts.isEmpty()) return null
            val allowedContacts = contacts.filter {
                isContactAllowed(
                    contact = it,
                    filterMode = filterMode,
                    selectedKeys = selectedKeys,
                )
            }
            if (allowedContacts.isEmpty()) return null

            // 1) Contact URI / lookup key / ID hints from Person or EXTRA_PEOPLE
            if (senderUriHints.isNotEmpty()) {
                val uriMatched = allowedContacts.firstOrNull { contact ->
                    senderUriHints.any { hint ->
                        hint.contains(contact.lookupKey, ignoreCase = false) ||
                            hint.endsWith("/${contact.contactId}")
                    }
                }
                if (uriMatched != null) return uriMatched
            }

            // 2) Phone number match (either explicit tel: hints, or senderName itself is a phone number)
            val candidateTokens = buildSet {
                senderPhoneHints.forEach { addAll(extractPhoneMatchTokens(it)) }
                if (senderName.count { it.isDigit() } >= 6) {
                    addAll(extractPhoneMatchTokens(senderName))
                }
                if (conversationTitle.count { it.isDigit() } >= 6) {
                    addAll(extractPhoneMatchTokens(conversationTitle))
                }
            }
            if (candidateTokens.isNotEmpty()) {
                val phoneMatched = allowedContacts.firstOrNull { contact ->
                    contact.normalizedNumbers.any { it in candidateTokens }
                }
                if (phoneMatched != null) return phoneMatched
            }

            // 3) Exact / normalized display name match
            val normalizedSender = normalizeName(senderName)
            val normalizedTitle = normalizeName(conversationTitle)
            if (normalizedSender.isNotEmpty()) {
                val exactName = allowedContacts.firstOrNull {
                    normalizeName(it.displayName) == normalizedSender
                }
                if (exactName != null) return exactName
            }
            if (normalizedTitle.isNotEmpty()) {
                val exactTitle = allowedContacts.firstOrNull {
                    normalizeName(it.displayName) == normalizedTitle
                }
                if (exactTitle != null) return exactTitle
            }

            return null
        }

        private fun normalizeName(raw: String): String {
            return raw.trim()
                .replace(Regex("\\s+"), " ")
                .lowercase()
        }
    }
}
