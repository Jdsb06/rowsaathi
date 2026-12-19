package org.rowsaathi.i18n

import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Reads the real the res strings files files, so the tests check what ships (pure JVM, no Android). */
object ResFiles {
    data class Entry(val name: String, val text: String, val translatable: Boolean)

    private fun file(dir: String): File =
        listOf(File("src/main/res/$dir/strings.xml"), File("app/src/main/res/$dir/strings.xml")).first { it.exists() }

    private fun unescape(s: String): String {
        val b = StringBuilder(); var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                b.append(when (val n = s[i + 1]) { 'n' -> '\n'; 't' -> '\t'; else -> n }); i += 2
            } else { b.append(c); i++ }
        }
        return b.toString()
    }

    fun entries(dir: String): List<Entry> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file(dir))
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).map {
            val e = nodes.item(it) as Element
            Entry(e.getAttribute("name"), unescape(e.textContent), e.getAttribute("translatable") != "false")
        }
    }

    fun map(dir: String): Map<String, String> = entries(dir).associate { it.name to it.text }

    fun source(lang: Lang): StringSource {
        val en = map("values")
        val m = if (lang == Lang.HI) en + map("values-hi") else en
        return StringSource { name, args ->
            val raw = m[name] ?: error("missing string $name")
            if (args.isEmpty()) raw else String.format(raw, *args)
        }
    }

    fun lines(lang: Lang) = Lines(lang, source(lang))
}
