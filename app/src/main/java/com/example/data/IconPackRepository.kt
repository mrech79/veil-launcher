package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.AppItem
import com.example.model.IconPackInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.util.concurrent.ConcurrentHashMap

class IconPackRepository(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val packageManager: PackageManager = appContext.packageManager
    private val parsedAppFilterCache = ConcurrentHashMap<String, ParsedIconPack>()
    private val drawableListCache = ConcurrentHashMap<String, List<String>>()
    private val bitmapCacheMaxKb: Int =
        ((Runtime.getRuntime().maxMemory() / 1024L).toInt() / 24).coerceIn(2 * 1024, 12 * 1024)
    private val bitmapCache = object : LruCache<String, ImageBitmap>(bitmapCacheMaxKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return ((value.width * value.height * 4) / 1024).coerceAtLeast(1)
        }
    }

    fun trimMemory() {
        bitmapCache.evictAll()
        drawableListCache.clear()
    }

    private data class ParsedIconPack(
        val componentMap: Map<String, String>,
        val packageMap: Map<String, String>,
        val normalizedDrawableMap: Map<String, String>,
    )

    suspend fun getInstalledIconPacks(): List<IconPackInfo> = withContext(Dispatchers.IO) {
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.gau.go.launcherex.theme",
        )
        val packs = linkedMapOf<String, IconPackInfo>()
        for (action in actions) {
            val resolved = runCatching {
                packageManager.queryIntentActivities(Intent(action), PackageManager.GET_META_DATA)
            }.getOrDefault(emptyList())
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == appContext.packageName || packs.containsKey(pkg)) continue
                val label = runCatching {
                    info.loadLabel(packageManager).toString()
                }.getOrDefault(pkg)
                packs[pkg] = IconPackInfo(packageName = pkg, label = label)
            }
        }
        packs.values.sortedBy { it.label.lowercase() }
    }

    suspend fun loadPackIconsForApps(
        packPackage: String,
        apps: List<AppItem>,
    ): Map<String, ImageBitmap> = withContext(Dispatchers.IO) {
        if (apps.isEmpty()) return@withContext emptyMap()
        val parsed = getOrParseAppFilter(packPackage) ?: return@withContext emptyMap()
        val resources = runCatching { packageManager.getResourcesForApplication(packPackage) }
            .getOrNull() ?: return@withContext emptyMap()

        val result = HashMap<String, ImageBitmap>(apps.size)
        for (app in apps) {
            val componentId = "ComponentInfo{${app.packageName}/${app.className}}"
            val drawableName = parsed.componentMap[componentId]
                ?: parsed.packageMap[app.packageName]
                ?: findFuzzyDrawableForApp(app, parsed, resources, packPackage)
                ?: continue
            val bitmap = loadBitmapFromResources(resources, packPackage, drawableName)
            if (bitmap != null) {
                result[app.componentKey] = bitmap
            }
        }
        result
    }

    private fun normalizeIconToken(raw: String): String =
        raw.lowercase().replace(NON_ALNUM_REGEX, "")

    private fun findFuzzyDrawableForApp(
        app: AppItem,
        parsed: ParsedIconPack,
        resources: Resources,
        packPackage: String,
    ): String? {
        val candidates = LinkedHashSet<String>()
        fun addNormalizedWithPrefixes(label: String) {
            val norm = normalizeIconToken(label)
            if (norm.length < 2) return
            candidates.add(norm)
            if (norm.startsWith("google") && norm.length > 8) {
                candidates.add(norm.removePrefix("google"))
            }
            if (norm.startsWith("pixel") && norm.length > 7) {
                candidates.add(norm.removePrefix("pixel"))
            }
        }

        addNormalizedWithPrefixes(app.originalLabel)
        addNormalizedWithPrefixes(app.label)

        val snapshot = candidates.toList()
        for (token in snapshot) {
            PIXEL_LABEL_ALIASES[token]?.forEach { candidates.add(it) }
        }

        val pkgTail = normalizeIconToken(app.packageName.substringAfterLast('.'))
        if (pkgTail.length >= 3 && pkgTail !in GENERIC_PACKAGE_TAILS) {
            candidates.add(pkgTail)
            PIXEL_LABEL_ALIASES[pkgTail]?.forEach { candidates.add(it) }
        }

        for (candidate in candidates) {
            val mapped = parsed.normalizedDrawableMap[candidate]
            if (mapped != null) return mapped
        }

        for (candidate in candidates) {
            val directResId = resources.getIdentifier(candidate, "drawable", packPackage)
            if (directResId != 0) return candidate
        }
        return null
    }

    suspend fun loadPackDrawableNames(packPackage: String): List<String> = withContext(Dispatchers.IO) {
        drawableListCache[packPackage]?.let { return@withContext it }
        val resources = runCatching { packageManager.getResourcesForApplication(packPackage) }
            .getOrNull() ?: return@withContext emptyList()

        val names = LinkedHashSet<String>()
        parsePackXml(resources, packPackage, "drawable") { parser ->
            if (parser.name.equals("item", ignoreCase = true)) {
                val drawable = parser.getAttributeValue(null, "drawable")?.trim()
                if (!drawable.isNullOrBlank()) {
                    names.add(drawable)
                }
            }
        }

        if (names.isEmpty()) {
            // Fallback: use distinct drawables referenced by appfilter.xml
            getOrParseAppFilter(packPackage)?.let { parsed ->
                names.addAll(parsed.componentMap.values)
                names.addAll(parsed.packageMap.values)
            }
        }

        val sorted = names.sorted()
        drawableListCache[packPackage] = sorted
        sorted
    }

    suspend fun loadBitmapForDrawable(
        packPackage: String,
        drawableName: String,
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        val cacheKey = "$packPackage/$drawableName"
        bitmapCache.get(cacheKey)?.let { return@withContext it }
        val resources = runCatching { packageManager.getResourcesForApplication(packPackage) }
            .getOrNull() ?: return@withContext null
        loadBitmapFromResources(resources, packPackage, drawableName)
    }

    private fun getOrParseAppFilter(packPackage: String): ParsedIconPack? {
        parsedAppFilterCache[packPackage]?.let { return it }
        val resources = runCatching { packageManager.getResourcesForApplication(packPackage) }
            .getOrNull() ?: return null

        val componentMap = HashMap<String, String>()
        val packageMap = HashMap<String, String>()
        val allDrawables = LinkedHashSet<String>()

        parsePackXml(resources, packPackage, "appfilter") { parser ->
            if (parser.name.equals("item", ignoreCase = true)) {
                val component = parser.getAttributeValue(null, "component")?.trim()
                val drawable = parser.getAttributeValue(null, "drawable")?.trim()
                if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                    componentMap[component] = drawable
                    allDrawables.add(drawable)
                    if (component.startsWith("ComponentInfo{") && component.contains("/")) {
                        val pkg = component.removePrefix("ComponentInfo{").substringBefore("/")
                        packageMap.putIfAbsent(pkg, drawable)
                    }
                }
            }
        }

        parsePackXml(resources, packPackage, "drawable") { parser ->
            if (parser.name.equals("item", ignoreCase = true)) {
                val drawable = parser.getAttributeValue(null, "drawable")?.trim()
                if (!drawable.isNullOrBlank()) {
                    allDrawables.add(drawable)
                }
            }
        }

        val normalizedDrawableMap = HashMap<String, String>(allDrawables.size * 2)
        val prioritized = allDrawables.sortedWith(compareBy<String> { it.length }.thenBy { it })
        for (drawable in prioritized) {
            val clean = drawable.substringBeforeLast('.')
            val norm = normalizeIconToken(clean)
            if (norm.length >= 2) {
                normalizedDrawableMap.putIfAbsent(norm, drawable)
            }
            val baseStem = normalizeIconToken(clean.replace(VARIANT_SUFFIX_REGEX, ""))
            if (baseStem.length >= 2) {
                normalizedDrawableMap.putIfAbsent(baseStem, drawable)
            }
        }

        val parsed = ParsedIconPack(
            componentMap = componentMap,
            packageMap = packageMap,
            normalizedDrawableMap = normalizedDrawableMap,
        )
        parsedAppFilterCache[packPackage] = parsed
        return parsed
    }

    companion object {
        private const val ICON_MAX_SIZE_PX = 96
        private val NON_ALNUM_REGEX = Regex("[^a-z0-9]")
        private val VARIANT_SUFFIX_REGEX = Regex("(_alt\\d*|_line\\d*|_icon\\d*|_v\\d+|_\\d+)$", RegexOption.IGNORE_CASE)
        private val GENERIC_PACKAGE_TAILS = setOf("android", "google", "app", "mobile", "lite", "pro", "client", "free")
        private val PIXEL_LABEL_ALIASES = mapOf(
            "messages" to listOf("messages", "googlemessages", "androidmessages", "sms", "messaging"),
            "phone" to listOf("phone", "googlephone", "dialer", "call"),
            "dialer" to listOf("phone", "googlephone", "dialer"),
            "camera" to listOf("camera", "googlecamera", "pixelcamera"),
            "settings" to listOf("settings", "systemsettings"),
            "clock" to listOf("clock", "googleclock", "deskclock", "alarm"),
            "contacts" to listOf("contacts", "googlecontacts"),
            "photos" to listOf("photos", "googlephotos", "gallery"),
            "gallery" to listOf("gallery", "photos", "googlephotos"),
            "files" to listOf("files", "filesbygoogle", "filemanager"),
            "filesbygoogle" to listOf("files", "filesbygoogle", "filemanager"),
            "playstore" to listOf("playstore", "googleplaystore", "market", "vending"),
            "googleplaystore" to listOf("playstore", "googleplaystore", "market"),
            "gmail" to listOf("gmail", "mail", "email"),
            "chrome" to listOf("chrome", "googlechrome", "browser"),
            "maps" to listOf("maps", "googlemaps"),
            "calendar" to listOf("calendar", "googlecalendar"),
            "calculator" to listOf("calculator", "googlecalculator"),
            "recorder" to listOf("recorder", "googlerecorder", "voicerecorder"),
            "wallet" to listOf("wallet", "googlewallet", "googlepay", "gpay"),
            "googlewallet" to listOf("wallet", "googlewallet", "googlepay"),
            "weather" to listOf("weather", "googleweather", "pixelweather"),
            "pixelweather" to listOf("weather", "googleweather", "pixelweather"),
            "youtubemusic" to listOf("youtubemusic", "ytmusic"),
            "ytmusic" to listOf("youtubemusic", "ytmusic"),
            "keepnotes" to listOf("keepnotes", "googlekeep", "keep"),
            "keep" to listOf("keep", "keepnotes", "googlekeep"),
            "drive" to listOf("drive", "googledrive"),
            "googledrive" to listOf("drive", "googledrive"),
            "meet" to listOf("meet", "googlemeet"),
            "gemini" to listOf("gemini", "googlegemini", "bard"),
            "pixelbuds" to listOf("pixelbuds", "buds"),
            "tips" to listOf("pixeltips", "tips"),
            "safety" to listOf("personalsafety", "safety"),
            "personalsafety" to listOf("personalsafety", "safety"),
            "digitalwellbeing" to listOf("digitalwellbeing", "wellbeing"),
            "soundamplifier" to listOf("soundamplifier"),
            "voicerecorder" to listOf("recorder", "voicerecorder"),
        )
    }

    private inline fun parsePackXml(
        resources: Resources,
        packPackage: String,
        xmlName: String,
        crossinline onStartTag: (XmlPullParser) -> Unit,
    ) {
        val xmlResId = resources.getIdentifier(xmlName, "xml", packPackage)
        if (xmlResId != 0) {
            runCatching {
                resources.getXml(xmlResId).use { parser ->
                    var eventType = parser.eventType
                    while (eventType != XmlPullParser.END_DOCUMENT) {
                        if (eventType == XmlPullParser.START_TAG) {
                            onStartTag(parser)
                        }
                        eventType = parser.next()
                    }
                }
            }
            return
        }

        runCatching {
            resources.assets.open("$xmlName.xml").use { stream ->
                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser()
                parser.setInput(stream, "UTF-8")
                var eventType = parser.eventType
                while (eventType != XmlPullParser.END_DOCUMENT) {
                    if (eventType == XmlPullParser.START_TAG) {
                        onStartTag(parser)
                    }
                    eventType = parser.next()
                }
            }
        }
    }

    private fun loadBitmapFromResources(
        resources: Resources,
        packPackage: String,
        drawableName: String,
    ): ImageBitmap? {
        val cacheKey = "$packPackage/$drawableName"
        bitmapCache.get(cacheKey)?.let { return it }

        val cleanName = drawableName.substringBeforeLast('.')
        val resId = resources.getIdentifier(cleanName, "drawable", packPackage)
            .takeIf { it != 0 }
            ?: resources.getIdentifier(cleanName, "mipmap", packPackage)
        if (resId == 0) return null

        val drawable = runCatching {
            resources.getDrawable(resId, null)
        }.getOrNull() ?: return null

        val imageBitmap = drawableToImageBitmap(drawable, maxSizePx = ICON_MAX_SIZE_PX)
        if (imageBitmap != null) {
            bitmapCache.put(cacheKey, imageBitmap)
        }
        return imageBitmap
    }

    private fun drawableToImageBitmap(drawable: Drawable, maxSizePx: Int): ImageBitmap? {
        return runCatching {
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                val bmp = drawable.bitmap
                val scaled = if (bmp.width > maxSizePx || bmp.height > maxSizePx) {
                    Bitmap.createScaledBitmap(bmp, maxSizePx, maxSizePx, true)
                } else {
                    bmp
                }
                return scaled.asImageBitmap()
            }
            val width = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(maxSizePx) ?: maxSizePx
            val height = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(maxSizePx) ?: maxSizePx
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap.asImageBitmap()
        }.getOrNull()
    }
}
