package com.mainstore.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Raise this when the texts change, so that everyone is asked again. */
private const val LEGAL_VERSION = 1
private const val CONTACT = "jahidhasanofficial397@gmail.com"

private val documents = listOf(
    "Terms of Service" to """
Effective 22 December 2026.

Mainstore lets you browse, download and review Android apps published by developers.

Apps belong to their developers, who are responsible for them. We review submissions, but a review cannot guarantee that an app is free of harm or errors. Check permissions before you install.

Do not misuse the service: no malware, attacks, automated abuse, fake ratings or content that breaks the law or another person’s rights.

We may remove content or block accounts that break these terms. The service is provided as it is, without warranties, to the extent the law allows. Your legal rights as a consumer are not limited.

If the terms change, you will be asked to agree again.

Contact: $CONTACT
""",
    "Privacy Policy" to """
Effective 22 December 2026.

You can browse and download without an account.

If you sign in with Google, we store your name, email address and picture, your sign-in sessions, the apps you download, and your reviews, votes and reports. Developers also give a developer name, contact email and optional website and description, which may be shown in the store.

To show updates, the app sends the names and versions of apps installed by Mainstore.

Your network address is used to limit abuse. Data is processed by Cloudflare and Turso, and sign-in by Google. We do not sell your data or show ads.

You can delete your account in Account. This removes your profile, reviews and download history, and takes your published apps out of the store. Reports and moderation records may be kept.

Questions or requests: $CONTACT
""",
    "Developer Policy" to """
Publish only apps you have the right to distribute.

No malware, spyware, hidden data collection, impersonation or misleading descriptions. Ask only for permissions the app needs, and tell users what data you collect.

Updates must keep the same package name and signing key and use a higher version code.

We may reject or remove any app that breaks these rules. To report an infringement, write to $CONTACT.
""",
)

@Composable
private fun Reader(index: Int, close: () -> Unit) = AlertDialog(
    onDismissRequest = close,
    title = { Text(documents[index].first) },
    text = { Text(documents[index].second.trim(), Modifier.verticalScroll(rememberScrollState())) },
    confirmButton = { TextButton(close) { Text("Close") } })

@Composable
fun LegalLinks() {
    var open by remember { mutableStateOf<Int?>(null) }
    Column(Modifier.fillMaxWidth().panel().padding(vertical = 4.dp)) {
        documents.forEachIndexed { i, d ->
            Row(Modifier.fillMaxWidth().tap(RoundedCornerShape(16.dp)) { open = i }.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Text(d.first, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Icon(Glyph.next, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    open?.let { Reader(it) { open = null } }
}

/** Nothing else is shown, and nothing is requested, until the user agrees. */
@Composable
fun Consent(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("legal", 0) }
    var agreed by remember { mutableStateOf(prefs.getInt("agreed", 0) >= LEGAL_VERSION) }
    if (agreed) return content()
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(colors.background).systemBarsPadding()
        .verticalScroll(rememberScrollState()).padding(20.dp), Arrangement.spacedBy(18.dp)) {
        Spacer(Modifier.height(40.dp))
        Text("Welcome to Mainstore", style = MaterialTheme.typography.displaySmall)
        Text("Please read these before you continue.", color = colors.onSurfaceVariant)
        LegalLinks()
        Box(Modifier.fillMaxWidth().tap(CircleShape) {
            prefs.edit().putInt("agreed", LEGAL_VERSION).apply()
            agreed = true
        }.background(colors.onBackground).heightIn(min = 54.dp), Alignment.Center) {
            Text("Agree and continue", color = colors.background, fontWeight = FontWeight.SemiBold)
        }
        Text("By continuing you agree to the Terms of Service and confirm you have read the Privacy Policy.",
            color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}
