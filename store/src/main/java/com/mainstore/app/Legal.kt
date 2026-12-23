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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage

/** Raise this when the texts change, so that everyone is asked again. */
private const val LEGAL_VERSION = 2
private const val CONTACT = "jahidhasanofficial397@gmail.com"

private class Doc(val title: String, val about: String, val sections: List<Pair<String, String>>)

private val documents = listOf(
    Doc("Terms of Service", "The rules for using Mainstore", listOf(
        "The service" to "Mainstore lets you discover, download and review Android apps published by independent developers. By using Mainstore you agree to these Terms.",
        "Apps and developers" to "Each app is provided by its developer, who is responsible for its content, performance and data practices. We review submissions, but no review can guarantee that an app is free of errors or harm. Check the permissions before you install.",
        "Your use" to "Mainstore and the apps obtained through it are for your personal use unless a developer allows otherwise. Do not copy, resell or redistribute apps without permission.",
        "Conduct" to "You may not distribute malware, interfere with or bypass security measures, collect other people’s data, or use automated means to abuse the service.",
        "Ratings and reviews" to "Reviews must be honest and based on your own experience. Paid or automated ratings, abuse, spam, impersonation and private information are not allowed.",
        "Your account" to "You are responsible for activity on your account. You may delete it at any time from the Account page.",
        "Enforcement" to "We may remove content or restrict accounts that break these Terms.",
        "Liability" to "The service is provided as available, without warranties, to the extent the law allows. Nothing here limits the rights you have by law.",
        "Changes" to "When these Terms change in a material way, we will ask you to agree again.",
        "Contact" to "$CONTACT",
    )),
    Doc("Privacy Policy", "What we collect and why", listOf(
        "Without an account" to "You can browse and download without signing in.",
        "Account data" to "When you sign in with Google we store your name, email address, picture, sign-in sessions, downloaded apps, reviews, votes and reports.",
        "Developer data" to "Developers also provide a name, a contact email and, optionally, a website and description, which may be shown in the store.",
        "Updates" to "To find updates, the app sends the names and versions of apps installed by Mainstore.",
        "Security" to "Your network address is used to limit abuse.",
        "Processors" to "Cloudflare and Turso process store data. Google processes sign-in. We do not sell your data or show advertising.",
        "Deletion" to "Deleting your account removes your profile, reviews and download history, and takes your published apps out of the store. Reports and moderation records may be kept.",
        "Contact" to "$CONTACT",
    )),
    Doc("Developer Policy", "Standards for publishing apps", listOf(
        "Ownership" to "Publish only apps you have the right to distribute.",
        "Safety" to "Malware, spyware, hidden data collection, impersonation and misleading descriptions are not allowed.",
        "Permissions and data" to "Request only the permissions your app needs and tell users what data you collect.",
        "Updates" to "Keep the same package name and signing key, and use a higher version code.",
        "Enforcement" to "We may reject or remove any app that breaks these rules. Report infringements to $CONTACT.",
    )),
)

@Composable
private fun Reader(doc: Doc, close: () -> Unit) = Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Column {
            Row(Modifier.height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(close) { Icon(Glyph.back, tr("back")) }
                Text(doc.title, style = MaterialTheme.typography.titleMedium)
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp), Arrangement.spacedBy(20.dp)) {
                Text("Effective 22 December 2026", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                doc.sections.forEach { (head, body) ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(head, style = MaterialTheme.typography.titleMedium)
                        Text(body, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun LegalLinks() {
    var open by remember { mutableStateOf<Doc?>(null) }
    Column(Modifier.fillMaxWidth().panel().padding(vertical = 4.dp)) {
        documents.forEach { d ->
            Row(Modifier.fillMaxWidth().tap(RoundedCornerShape(16.dp)) { open = d }.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(d.title, style = MaterialTheme.typography.titleMedium)
                    Text(d.about, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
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
    var checked by rememberSaveable { mutableStateOf(false) }
    val icon = remember { context.packageManager.getApplicationIcon(context.packageName) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(colors.background).systemBarsPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
            Arrangement.spacedBy(14.dp)) {
            Spacer(Modifier.height(24.dp))
            AsyncImage(icon, null, Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)))
            Text(tr("welcome_to_mainstore"), style = MaterialTheme.typography.displaySmall, color = colors.onBackground)
            Text(tr("please_review_the_terms_that_govern_the_store_and_how_your_information_is_handled"), color = colors.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            LegalLinks()
        }
        Column(Modifier.fillMaxWidth().padding(16.dp).panel().padding(16.dp), Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox) { checked = it },
                verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked, null)
                Text(tr("i_agree_to_the_terms_of_service_and_have_read_the_privacy_policy"),
                    Modifier.padding(start = 12.dp), color = colors.onSurface, style = MaterialTheme.typography.bodyMedium)
            }
            Box(Modifier.fillMaxWidth().tap(RoundedCornerShape(14.dp), checked) {
                prefs.edit().putInt("agreed", LEGAL_VERSION).apply()
                agreed = true
            }.background(if (checked) colors.primary else colors.secondaryContainer).height(50.dp), Alignment.Center) {
                Text(tr("btn_continue"), color = if (checked) colors.onPrimary else colors.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
