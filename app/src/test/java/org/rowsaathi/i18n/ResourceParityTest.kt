package org.rowsaathi.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResourceParityTest {
    private val en = ResFiles.entries("values")
    private val hi = ResFiles.entries("values-hi")
    private val placeholder = Regex("%\\d\\$[sd]")

    @Test fun hindiTranslatesEveryTranslatableString() {
        val need = en.filter { it.translatable }.map { it.name }.toSet()
        assertEquals("missing in values-hi", emptySet<String>(), need - hi.map { it.name }.toSet())
        assertEquals("extra in values-hi", emptySet<String>(), hi.map { it.name }.toSet() - need)
    }

    @Test fun placeholdersMatchTheEnglishOnes() {
        val e = en.associate { it.name to it.text }
        for (h in hi) assertEquals(h.name, placeholder.findAll(e.getValue(h.name)).map { it.value }.sorted().toList(),
            placeholder.findAll(h.text).map { it.value }.sorted().toList())
    }

    @Test fun hindiIsActuallyHindi() {
        val allowedLatin = setOf("TRAIN", "PF", "RowSaathi", "AM", "PM")
        val e = en.associate { it.name to it.text }
        for (h in hi) {
            if (h.name == "app_name") continue
            assertTrue("${h.name} is not translated", h.text != e[h.name])
            val latin = Regex("[A-Za-z]+").findAll(h.text.replace(placeholder, "")).map { it.value }.filter { it !in allowedLatin }.toList()
            assertTrue("${h.name} has English words $latin", latin.isEmpty())
            assertTrue("${h.name} has no Devanagari", h.text.any { it in '\u0900'..'\u097F' })
        }
    }

    @Test fun spokenDigitWordsCoverZeroToNineInBothLanguages() {
        for (l in Lang.values()) {
            val words = (0..9).map { ResFiles.source(l).get("digit_$it") }
            assertEquals(10, words.toSet().size)
            assertEquals(words.take(3).joinToString(" "), ResFiles.lines(l).spokenDigits("012"))
        }
    }
}
