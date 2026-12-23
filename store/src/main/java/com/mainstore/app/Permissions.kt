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

private val kinds get() = listOf(
    Kind(listOf("CAMERA"), Glyph.camera, tr("camera"), tr("take_photos_and_record_video")),
    Kind(listOf("RECORD_AUDIO"), Glyph.mic, tr("microphone"), tr("record_audio")),
    Kind(listOf("LOCATION"), Glyph.pin, tr("location"), tr("use_your_location")),
    Kind(listOf("CONTACTS", "GET_ACCOUNTS"), Glyph.person, tr("contacts_and_accounts"), tr("access_contacts_or_accounts")),
    Kind(listOf("SMS", "MMS"), Glyph.message, tr("messages"), tr("read_or_send_messages")),
    Kind(listOf("CALL", "PHONE"), Glyph.phone, tr("phone"), tr("calls_and_phone_details")),
    Kind(listOf("STORAGE", "MEDIA"), Glyph.folder, tr("photos_and_files"), tr("access_files_on_your_device")),
    Kind(listOf("CALENDAR"), Glyph.calendar, tr("calendar"), tr("read_or_change_events")),
    Kind(listOf("NOTIFICATION"), Glyph.bell, tr("notifications"), tr("show_or_manage_notifications")),
    Kind(listOf("BLUETOOTH", "NEARBY", "NFC"), Glyph.bluetooth, tr("nearby_devices"), tr("connect_to_devices_around_you")),
    Kind(listOf("SENSORS", "ACTIVITY_RECOGNITION"), Glyph.pulse, tr("activity_and_sensors"), tr("body_sensors_and_movement")),
    Kind(listOf("INSTALL_PACKAGES"), Glyph.download, tr("install_apps"), tr("ask_to_install_other_apps")),
    Kind(listOf("ALERT_WINDOW", "ACCESSIBILITY"), Glyph.layers, tr("screen_control"), tr("draw_over_or_act_on_other_apps")),
    Kind(listOf("INTERNET", "NETWORK", "WIFI"), Glyph.globe, tr("network"), tr("use_the_internet")),
)

@Composable
fun SectionHead(text: String) = Text(text, Modifier.padding(top = 8.dp, bottom = 2.dp), color = MaterialTheme.colorScheme.onBackground,
    style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold))

private val exact = mapOf(
    "CAMERA" to "Take pictures and videos", "RECORD_AUDIO" to tr("record_audio"),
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
        SectionHead(tr("permissions"))
        if (used.isEmpty() && rest.isEmpty()) PermissionRow(Glyph.shield, tr("no_special_permissions"), "")
        used.forEach { k ->
            val lines = names.filter { n -> k.keys.any { it in n } }.mapNotNull { exact[it] }.distinct()
            PermissionRow(k.icon, k.title, if (lines.isEmpty() || tr("lang") != "en") k.about else lines.joinToString("\n"))
        }
        if (rest.isNotEmpty()) PermissionRow(Glyph.key, tr("other_access"), rest.joinToString { it.replace('_', ' ').lowercase() })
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
