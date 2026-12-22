package com.mainstore.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private class Kind(val keys: List<String>, val icon: ImageVector, val title: String, val about: String)

private val kinds = listOf(
    Kind(listOf("CAMERA"), Glyph.camera, "Camera", "Take photos and record video"),
    Kind(listOf("RECORD_AUDIO"), Glyph.mic, "Microphone", "Record audio"),
    Kind(listOf("LOCATION"), Glyph.pin, "Location", "Use your location"),
    Kind(listOf("CONTACTS", "GET_ACCOUNTS"), Glyph.person, "Contacts and accounts", "Access contacts or accounts"),
    Kind(listOf("SMS", "MMS"), Glyph.message, "Messages", "Read or send messages"),
    Kind(listOf("CALL", "PHONE"), Glyph.phone, "Phone", "Calls and phone details"),
    Kind(listOf("STORAGE", "MEDIA"), Glyph.folder, "Photos and files", "Access files on your device"),
    Kind(listOf("CALENDAR"), Glyph.calendar, "Calendar", "Read or change events"),
    Kind(listOf("NOTIFICATION"), Glyph.bell, "Notifications", "Show or manage notifications"),
    Kind(listOf("BLUETOOTH", "NEARBY", "NFC"), Glyph.bluetooth, "Nearby devices", "Connect to devices around you"),
    Kind(listOf("SENSORS", "ACTIVITY_RECOGNITION"), Glyph.pulse, "Activity and sensors", "Body sensors and movement"),
    Kind(listOf("INSTALL_PACKAGES"), Glyph.download, "Install apps", "Ask to install other apps"),
    Kind(listOf("ALERT_WINDOW", "ACCESSIBILITY"), Glyph.layers, "Screen control", "Draw over or act on other apps"),
    Kind(listOf("INTERNET", "NETWORK", "WIFI"), Glyph.globe, "Network", "Use the internet"),
)

@Composable
fun SectionHead(text: String) = Text(text, Modifier.padding(top = 8.dp, bottom = 2.dp), color = MaterialTheme.colorScheme.onBackground,
    style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold))

private val exact = mapOf(
    "CAMERA" to "Take pictures and videos", "RECORD_AUDIO" to "Record audio",
    "ACCESS_FINE_LOCATION" to "Precise location", "ACCESS_COARSE_LOCATION" to "Approximate location",
    "ACCESS_BACKGROUND_LOCATION" to "Location while in the background",
    "READ_CONTACTS" to "Read your contacts", "WRITE_CONTACTS" to "Change your contacts",
    "READ_SMS" to "Read text messages", "SEND_SMS" to "Send text messages", "CALL_PHONE" to "Make phone calls",
    "READ_PHONE_STATE" to "Read phone status", "POST_NOTIFICATIONS" to "Send notifications",
    "READ_MEDIA_IMAGES" to "Read photos", "READ_MEDIA_VIDEO" to "Read videos", "READ_MEDIA_AUDIO" to "Read audio files",
    "INTERNET" to "Full network access", "ACCESS_NETWORK_STATE" to "View network connections",
    "ACCESS_WIFI_STATE" to "View Wi-Fi connections",
)

@Composable
fun Permissions(all: List<String>) {
    val names = all.map { it.substringAfterLast('.') }.filter { it != "DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" }
    val used = kinds.filter { k -> names.any { n -> k.keys.any { it in n } } }
    val rest = names.filter { n -> kinds.none { k -> k.keys.any { it in n } } }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
        HorizontalDivider(Modifier.padding(bottom = 2.dp), color = MaterialTheme.colorScheme.outlineVariant)
        SectionHead("Permissions")
        if (used.isEmpty() && rest.isEmpty()) PermissionRow(Glyph.shield, "No special permissions", "")
        used.forEach { k ->
            val lines = names.filter { n -> k.keys.any { it in n } }.mapNotNull { exact[it] }.distinct()
            PermissionRow(k.icon, k.title, if (lines.isEmpty()) k.about else lines.joinToString("\n"))
        }
        if (rest.isNotEmpty()) PermissionRow(Glyph.key, "Other access", rest.joinToString { it.replace('_', ' ').lowercase() })
    }
}

@Composable
private fun PermissionRow(icon: ImageVector, title: String, about: String) = Row {
    Icon(icon, null, Modifier.padding(top = 2.dp).size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    Column(Modifier.padding(start = 20.dp), Arrangement.spacedBy(2.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold)
        if (about.isNotEmpty()) Text(about, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}
