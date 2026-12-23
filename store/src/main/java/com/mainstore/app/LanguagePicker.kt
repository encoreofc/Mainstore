package com.mainstore.app

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.util.Locale

/** The language picked inside the app. Empty means the phone's own. */
object AppLanguage {
    /** Each written in its own language, so that anyone can find theirs. */
    val names = linkedMapOf("en" to "English", "bn" to "বাংলা", "hi" to "हिन्दी", "es" to "Español",
        "pt" to "Português", "id" to "Bahasa Indonesia", "ar" to "العربية")

    private var localized: Context? = null
    private fun prefs(c: Context) = c.getSharedPreferences("ui", 0)

    // Android 13+ keeps the choice itself and shows it in Settings too.
    fun current(c: Context): String =
        if (Build.VERSION.SDK_INT >= 33) c.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags().substringBefore('-')
        else prefs(c).getString("language", "").orEmpty()

    /** Older Android: the same context with the chosen language. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val tag = prefs(base).getString("language", "").orEmpty()
        if (tag.isEmpty()) return base
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(config)
    }

    /** For text outside a screen, such as notifications. */
    fun context(): Context {
        if (Build.VERSION.SDK_INT >= 33 || prefs(App.context).getString("language", "").isNullOrEmpty()) return App.context
        return localized ?: wrap(App.context).also { localized = it }
    }

    fun choose(c: Context, tag: String) {
        if (Build.VERSION.SDK_INT >= 33) {
            c.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
        } else {
            prefs(c).edit().putString("language", tag).apply()
            localized = null
            (c as? Activity)?.recreate()
        }
    }
}

@Composable
fun LanguagePicker() {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    val current = AppLanguage.current(context)
    Text(tr("language"), style = MaterialTheme.typography.titleLarge)
    Row(Modifier.fillMaxWidth().panel().clickable { open = true }.padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(AppLanguage.names[current] ?: tr("phone_language"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Icon(Glyph.next, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) AlertDialog(onDismissRequest = { open = false }, title = { Text(tr("language")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                (listOf("" to tr("phone_language")) + AppLanguage.names.toList()).forEach { (tag, name) ->
                    Row(Modifier.fillMaxWidth().clickable { open = false; AppLanguage.choose(context, tag) }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(tag == current, null)
                        Text(name, Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton({ open = false }) { Text(tr("cancel")) } })
}
