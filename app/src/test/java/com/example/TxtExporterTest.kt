package com.example

import com.example.data.ChecklistItem
import com.example.data.Note
import com.example.data.NoteCategory
import com.example.util.PersianUtils
import com.example.util.TxtExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TxtExporterTest {

    @Test
    fun persianDigitsConvertsLatinNumbers() {
        assertEquals("۰۱۲۳۴۵۶۷۸۹", PersianUtils.toPersianDigits("0123456789"))
        assertEquals("۳ از ۵", PersianUtils.toPersianDigits("3 از 5"))
    }

    @Test
    fun sanitizeFileNameRemovesInvalidCharacters() {
        val sanitized = TxtExporter.sanitizeFileName("گزارش: پروژه/۱۴۰۵ *مهم*")
        assertTrue(!sanitized.contains("/"))
        assertTrue(!sanitized.contains(":"))
        assertTrue(!sanitized.contains("*"))
    }

    @Test
    fun exportAndImportRoundTripPreservesTitleBodyAndChecklist() {
        val note = Note(
            id = "n1",
            title = "خرید آخر هفته",
            body = "فراموش نشود",
            category = NoteCategory.SHOPPING.wireName,
            tags = listOf("خانه"),
            checklist = listOf(
                ChecklistItem(itemId = "1", text = "شیر", done = false, order = 0),
                ChecklistItem(itemId = "2", text = "نان سنگک", done = true, order = 1)
            )
        )

        val exported = TxtExporter.formatSingleNote(note, includeBom = true)
        assertTrue(exported.startsWith("\uFEFF"))
        assertTrue(exported.contains("[ ] شیر"))
        assertTrue(exported.contains("[✓] نان سنگک"))

        val imported = TxtExporter.parseImportedText(exported, "fallback.txt")
        assertEquals("خرید آخر هفته", imported.title)
        assertEquals("فراموش نشود", imported.body)
        assertEquals(NoteCategory.SHOPPING, imported.category)
        assertEquals(listOf("خانه"), imported.tags)
        assertEquals(2, imported.checklist.size)
        assertEquals("شیر", imported.checklist[0].text)
        assertEquals(false, imported.checklist[0].done)
        assertEquals("نان سنگک", imported.checklist[1].text)
        assertEquals(true, imported.checklist[1].done)
    }
}
