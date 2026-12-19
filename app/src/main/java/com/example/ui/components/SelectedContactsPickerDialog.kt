package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ContactsRepository
import com.example.model.DeviceContact
import com.example.ui.theme.LocalVeilAccent
import com.example.ui.theme.VeilCardGlass
import com.example.ui.theme.VeilDialog
import com.example.ui.theme.VeilHairline
import com.example.ui.theme.VeilHairlineStrong
import com.example.ui.theme.VeilMutedSilver
import com.example.ui.theme.VeilPillButton
import com.example.ui.theme.VeilSilver
import com.example.ui.theme.VeilSurfaceTier

@Composable
fun SelectedContactsPickerDialog(
    contacts: List<DeviceContact>,
    initialSelectedKeys: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    var search by remember { mutableStateOf("") }
    val selectedKeys = remember(initialSelectedKeys) {
        mutableStateListOf<String>().apply {
            addAll(initialSelectedKeys.distinct())
        }
    }

    val filtered = remember(contacts, search) {
        val q = search.trim().lowercase()
        val qDigits = q.filter { it.isDigit() }
        if (q.isEmpty()) {
            contacts
        } else {
            contacts.filter { contact ->
                contact.displayName.lowercase().contains(q) ||
                    contact.phoneNumbers.any { phone ->
                        phone.lowercase().contains(q) ||
                            (qDigits.isNotEmpty() && phone.filter { it.isDigit() }.contains(qDigits))
                    }
            }
        }
    }

    VeilDialog(
        onDismissRequest = onDismiss,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .heightIn(max = 640.dp)
            .testTag("selected_contacts_picker_dialog"),
    ) {
                Text(
                    text = stringResource(R.string.picker_contacts_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = VeilSilver,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.settings_allowed_contacts_selected_count,
                        selectedKeys.size,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = accentColor,
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.picker_contacts_search),
                            color = VeilMutedSilver,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = VeilMutedSilver,
                        )
                    },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_search_clear),
                                    tint = VeilMutedSilver,
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor.copy(alpha = 0.7f),
                        unfocusedBorderColor = VeilHairline,
                        focusedTextColor = VeilSilver,
                        unfocusedTextColor = VeilSilver,
                        focusedContainerColor = VeilCardGlass,
                        unfocusedContainerColor = VeilCardGlass,
                        cursorColor = accentColor,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contacts_picker_search"),
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (filtered.isEmpty()) {
                        item(key = "empty_contacts") {
                            Text(
                                text = stringResource(R.string.picker_contacts_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = VeilMutedSilver,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp, horizontal = 12.dp),
                            )
                        }
                    } else {
                        items(filtered, key = { "${it.contactId}_${it.lookupKey}" }) { contact ->
                            val isSelected = contact.lookupKey in selectedKeys ||
                                contact.contactId.toString() in selectedKeys
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (isSelected) {
                                            selectedKeys.remove(contact.lookupKey)
                                            selectedKeys.remove(contact.contactId.toString())
                                        } else {
                                            selectedKeys.add(contact.lookupKey)
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("contact_picker_row_${contact.contactId}"),
                            ) {
                                ContactAvatarCircle(
                                    name = contact.displayName,
                                    initials = ContactsRepository.computeInitials(contact.displayName),
                                    photoBitmap = contact.photoBitmap,
                                    size = 38.dp,
                                    ringColor = if (isSelected) accentColor else VeilHairlineStrong,
                                    fallbackContainerColor = accentColor.copy(alpha = 0.18f),
                                    fallbackTextColor = VeilSilver,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = contact.displayName,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            ),
                                            color = VeilSilver,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (contact.isStarred) {
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = null,
                                                tint = accentColor,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = contact.phoneNumbers.firstOrNull()
                                            ?: stringResource(R.string.picker_contacts_no_phone),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VeilMutedSilver,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            if (contact.lookupKey !in selectedKeys) {
                                                selectedKeys.add(contact.lookupKey)
                                            }
                                        } else {
                                            selectedKeys.remove(contact.lookupKey)
                                            selectedKeys.remove(contact.contactId.toString())
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = accentColor,
                                        checkmarkColor = Color(0xFF06131A),
                                        uncheckedColor = VeilMutedSilver,
                                    ),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.picker_cancel), color = VeilMutedSilver)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    VeilPillButton(
                        onClick = { onSave(selectedKeys.distinct()) },
                        selected = true,
                        tier = VeilSurfaceTier.ELEVATED,
                        modifier = Modifier.testTag("contacts_picker_save"),
                    ) {
                        Text(stringResource(R.string.picker_save))
                    }
                }
    }
}

@Composable
fun SingleContactPickerDialog(
    title: String,
    contacts: List<DeviceContact>,
    hasContactsPermission: Boolean = true,
    onRequestContactsPermission: () -> Unit = {},
    onDismiss: () -> Unit,
    onSelect: (DeviceContact) -> Unit,
) {
    val accentColor = LocalVeilAccent.current
    var search by remember { mutableStateOf("") }

    val filtered = remember(contacts, search) {
        val q = search.trim().lowercase()
        val qDigits = q.filter { it.isDigit() }
        if (q.isEmpty()) {
            contacts
        } else {
            contacts.filter { contact ->
                contact.displayName.lowercase().contains(q) ||
                    contact.phoneNumbers.any { phone ->
                        phone.lowercase().contains(q) ||
                            (qDigits.isNotEmpty() && phone.filter { it.isDigit() }.contains(qDigits))
                    }
            }
        }
    }

    VeilDialog(
        onDismissRequest = onDismiss,
        contentPadding = PaddingValues(20.dp),
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .heightIn(max = 600.dp)
            .testTag("single_contact_picker_dialog"),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = VeilSilver,
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (!hasContactsPermission && contacts.isEmpty()) {
            Text(
                text = stringResource(R.string.settings_quick_reply_permission_needed),
                style = MaterialTheme.typography.bodyMedium,
                color = VeilMutedSilver,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(12.dp))
            VeilPillButton(
                onClick = onRequestContactsPermission,
                selected = true,
                tier = VeilSurfaceTier.ELEVATED,
                modifier = Modifier.testTag("single_contact_picker_grant_permission"),
            ) {
                Text(stringResource(R.string.settings_quick_reply_grant_permission))
            }
            Spacer(modifier = Modifier.height(12.dp))
        } else {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.picker_contacts_search),
                        color = VeilMutedSilver,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = VeilMutedSilver,
                    )
                },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_search_clear),
                                tint = VeilMutedSilver,
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor.copy(alpha = 0.7f),
                    unfocusedBorderColor = VeilHairline,
                    focusedTextColor = VeilSilver,
                    unfocusedTextColor = VeilSilver,
                    focusedContainerColor = VeilCardGlass,
                    unfocusedContainerColor = VeilCardGlass,
                    cursorColor = accentColor,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("single_contact_picker_search"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(max = 340.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (filtered.isEmpty()) {
                    item(key = "empty_single_contacts") {
                        Text(
                            text = stringResource(R.string.picker_contacts_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = VeilMutedSilver,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp, horizontal = 12.dp),
                        )
                    }
                } else {
                    items(filtered, key = { "${it.contactId}_${it.lookupKey}" }) { contact ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelect(contact) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("single_contact_row_${contact.contactId}"),
                        ) {
                            ContactAvatarCircle(
                                name = contact.displayName,
                                initials = ContactsRepository.computeInitials(contact.displayName),
                                photoBitmap = contact.photoBitmap,
                                size = 38.dp,
                                ringColor = VeilHairlineStrong,
                                fallbackContainerColor = accentColor.copy(alpha = 0.18f),
                                fallbackTextColor = VeilSilver,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = contact.displayName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = VeilSilver,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (contact.isStarred) {
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = contact.phoneNumbers.firstOrNull()
                                        ?: stringResource(R.string.picker_contacts_no_phone),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VeilMutedSilver,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.fillMaxWidth(),
        ) {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.picker_cancel), color = VeilMutedSilver)
            }
        }
    }
}

@Composable
fun ContactAvatarCircle(
    name: String,
    initials: String,
    photoBitmap: ImageBitmap?,
    size: Dp,
    ringColor: Color,
    fallbackContainerColor: Color,
    fallbackTextColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(fallbackContainerColor)
            .border(width = 1.5.dp, color = ringColor, shape = CircleShape),
    ) {
        if (photoBitmap != null) {
            Image(
                bitmap = photoBitmap,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
            )
        } else {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = fallbackTextColor,
                maxLines = 1,
            )
        }
    }
}
