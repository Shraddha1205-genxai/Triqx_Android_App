package com.example.triqx.ui.contacts

import com.example.triqx.ui.theme.TriqxIcons
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.triqx.data.local.ContactEntity
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.PixelAvatarColors




@Composable
fun GoogleContactCard(
    contact: ContactEntity,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val avatarColors = remember(contact.displayName) {
        PixelAvatarColors.getColorsForName(contact.displayName)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.SpacingStandard, vertical = Dimens.SpacingSemiMedium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingMedium)
        ) {
            // Squircle Avatar
            Surface(
                modifier = Modifier.size(46.dp),
                shape = Dimens.SquircleShape,
                color = avatarColors.first
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = contact.displayName.trim().take(1).uppercase().ifEmpty { "?" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = avatarColors.second
                    )
                }
            }

            // Info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contact.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (!contact.officialName.isNullOrBlank() && contact.officialName != contact.displayName) {
                    Text(
                        text = contact.officialName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (contact.phoneNumbers.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Icon(
                            TriqxIcons.Phone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = contact.phoneNumbers.first(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Quick Actions
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(
                        TriqxIcons.Edit,
                        contentDescription = "Edit Contact",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        TriqxIcons.Delete,
                        contentDescription = "Delete Contact",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 74.dp, end = Dimens.SpacingStandard),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
            thickness = 0.5.dp
        )
    }
}

/**
 * Returns an action that lets the user pick someone from the phone's contacts and adds them.
 * Asks for the contacts permission first when needed; nothing happens if it is refused.
 */
@Composable
fun rememberContactPicker(viewModel: ContactViewModel): () -> Unit {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        uri?.let { fetchContactDetails(context, it) }?.let { (name, phoneList, emailList, key) ->
            viewModel.addContact(displayName = name, phoneNumbers = phoneList, emails = emailList, lookupKey = key)
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) picker.launch(null)
    }
    return {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            picker.launch(null)
        } else {
            permission.launch(Manifest.permission.READ_CONTACTS)
        }
    }
}

fun fetchContactDetails(context: Context, contactUri: Uri): ContactDetails? {
    var name = ""
    val phoneList = mutableListOf<String>()
    val emailList = mutableListOf<String>()
    var lookupKey: String? = null

    val contentResolver = context.contentResolver
    val cursor = contentResolver.query(contactUri, null, null, null, null)

    cursor?.use {
        if (it.moveToFirst()) {
            val idIndex = it.getColumnIndex(ContactsContract.Contacts._ID)
            val id = if (idIndex != -1) it.getString(idIndex) else null
            val nameIndex = it.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
            if (nameIndex != -1) name = it.getString(nameIndex) ?: ""
            val keyIndex = it.getColumnIndex(ContactsContract.Contacts.LOOKUP_KEY)
            if (keyIndex != -1) lookupKey = it.getString(keyIndex)

            if (id != null) {
                val phoneCursor = contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    null,
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID + " = ?",
                    arrayOf(id),
                    null
                )
                phoneCursor?.use { pc ->
                    val phoneIndex = pc.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    while (pc.moveToNext()) {
                        if (phoneIndex != -1) {
                            val phone = pc.getString(phoneIndex)?.trim()
                            if (!phone.isNullOrEmpty() && !phoneList.contains(phone)) {
                                phoneList.add(phone)
                            }
                        }
                    }
                }

                val emailCursor = contentResolver.query(
                    ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                    null,
                    ContactsContract.CommonDataKinds.Email.CONTACT_ID + " = ?",
                    arrayOf(id),
                    null
                )
                emailCursor?.use { ec ->
                    val emailIndex = ec.getColumnIndex(ContactsContract.CommonDataKinds.Email.ADDRESS)
                    while (ec.moveToNext()) {
                        if (emailIndex != -1) {
                            val email = ec.getString(emailIndex)?.trim()
                            if (!email.isNullOrEmpty() && !emailList.contains(email)) {
                                emailList.add(email)
                            }
                        }
                    }
                }
            }
        }
    }
    return if (name.isNotEmpty()) {
        ContactDetails(name, phoneList, emailList, lookupKey)
    } else null
}

data class ContactDetails(
    val name: String,
    val phoneNumbers: List<String>,
    val emails: List<String>,
    val lookupKey: String?
)
