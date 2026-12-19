package org.rowsaathi.i18n

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

class ResSource(private val ctx: Context) : StringSource {
    override fun get(name: String, vararg args: Any): String {
        val id = ctx.resources.getIdentifier(name, "string", ctx.packageName)
        require(id != 0) { "missing string $name" }
        return if (args.isEmpty()) ctx.getString(id) else ctx.getString(id, *args)
    }
}

object AppLanguage {
    /** The language the resources are currently loaded in (follows the phone until the user picks one). */
    fun current(ctx: Context): Lang = Lang.fromTag(ctx.resources.configuration.locales[0].language)

    /** Saves the choice (AppCompat persists it) and recreates the activity in the new language. */
    fun set(lang: Lang) = AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang.tag))
}
