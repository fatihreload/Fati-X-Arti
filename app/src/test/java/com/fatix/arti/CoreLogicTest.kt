package com.fatix.arti

import com.fatix.arti.data.Languages
import com.fatix.arti.offline.ModelManager
import com.fatix.arti.translation.splitForTranslation
import org.junit.Assert.*
import org.junit.Test

class CoreLogicTest {
    @Test fun languageCountWithinTarget() { assertTrue(Languages.all.size in 20..60) }
    @Test fun languageCodesUnique() { assertEquals(Languages.all.size, Languages.all.map { it.code }.toSet().size) }
    @Test fun indonesianAndEnglishPresent() { assertNotNull(Languages.find("id")); assertNotNull(Languages.find("en")) }
    @Test fun normalizeHandlesVariants() {
        assertEquals("zh", Languages.normalize("zh-Latn"))
        assertEquals("tl", Languages.normalize("fil"))
        assertEquals("no", Languages.normalize("nb"))
        assertNull(Languages.normalize("xx"))
    }
    @Test fun pivotRequiresEnglish() {
        assertEquals(setOf("id", "en"), ModelManager.required("id", "en"))
        assertEquals(setOf("id", "fr", "en"), ModelManager.required("id", "fr"))
        assertTrue(ModelManager.isPivot("id", "fr")); assertFalse(ModelManager.isPivot("id", "en"))
    }
    @Test fun chunkerKeepsShortLine() { assertEquals(listOf(listOf("Halo dunia")), splitForTranslation("Halo dunia")) }
    @Test fun chunkerKeepsBlankLines() {
        val r = splitForTranslation("a\n\nb")
        assertEquals(3, r.size); assertTrue(r[1].isEmpty())
    }
    @Test fun chunkerSplitsLongTextWithinLimit() {
        val text = (1..200).joinToString(" ") { "Kalimat nomor $it." }
        val chunks = splitForTranslation(text, 100).flatten()
        assertTrue(chunks.size > 1); assertTrue(chunks.all { it.length <= 100 })
    }
}
