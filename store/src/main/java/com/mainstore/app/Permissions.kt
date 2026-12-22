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
fun Permissions(all: List<String>) {
    val names = all.map { it.substringAfterLast('.') }.filter { it != "DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" }
    val used = kinds.filter { k -> names.any { n -> k.keys.any { it in n } } }
    val rest = names.filter { n -> kinds.none { k -> k.keys.any { it in n } } }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
        HorizontalDivider(Modifier.padding(bottom = 2.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text("Permissions", style = MaterialTheme.typography.titleLarge)
        if (used.isEmpty() && rest.isEmpty()) PermissionRow(Glyph.shield, "No special permissions", "")
        used.forEach { PermissionRow(it.icon, it.title, it.about) }
        if (rest.isNotEmpty()) PermissionRow(Glyph.key, "Other access", rest.joinToString { it.replace('_', ' ').lowercase() })
    }
}

@Composable
private fun PermissionRow(icon: ImageVector, title: String, about: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape), Alignment.Center) {
        Icon(icon, null, Modifier.size(20.dp))
    }
    Column(Modifier.padding(start = 14.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold)
        if (about.isNotEmpty()) Text(about, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}
