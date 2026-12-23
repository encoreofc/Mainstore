package com.mainstore.app

import android.app.Application
import android.content.Context

class App : Application() {
    // Set here so that it is ready before any worker or receiver runs.
    override fun attachBaseContext(base: Context) { super.attachBaseContext(base); context = this }
    companion object { lateinit var context: Context }
}

/** Text in the phone's language. Looked up by name, because the developer app shares this code. */
fun tr(key: String, vararg args: Any): String {
    val c = AppLanguage.context()
    val id = c.resources.getIdentifier(key, "string", c.packageName)
    return if (id == 0) key else if (args.isEmpty()) c.getString(id) else c.getString(id, *args)
}
