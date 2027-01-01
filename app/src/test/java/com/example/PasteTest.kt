package com.example

import com.example.data.PasteParser
import org.junit.Assert.*
import org.junit.Test

class PasteTest {
    private fun read(raw: String) = PasteParser.sets(PasteParser.parse(raw))

    private val five = """
        LINE> You take the jacket off before the group photo.
        ---
        LINE> The tailor has to let out both sleeves.
        ---
        LINE> You forget to ask for help.
        SCENE> You're halfway up the stairs with the new bookshelf.
        ---
        LINE> The pickle jar was already open.
        SCENE> She looks at your forearms. “Toh?”
        SHOT> Table-level view in a Delhi kitchen.
        ---
        LINE> The lift doors almost close on you.
        SCENE> You stop to look.
        SHOT> View through closing lift doors.
    """.trimIndent()

    @Test fun fieldsBecomeFiveCards() {
        val cards = read(five)
        assertEquals(5, cards.size)
        assertEquals("The pickle jar was already open.\n\nShe looks at your forearms. “Toh?”", cards[3].single())
        assertEquals(cards, read(five.replace("\n", "\r\n")))
        assertEquals(cards, read("```text\n$five\n```"))
        assertEquals(cards, read(five.replace("LINE>", "  line>")))
    }

    @Test fun storiesWithParts() {
        assertEquals(listOf(listOf("a1", "a2", "a3"), listOf("b1", "b2")), read("a1\n---\na2\n---\na3\n===\nb1\n---\nb2\n"))
        assertEquals(listOf(listOf("one\n\nstill one"), listOf("two")), read("one\n\nstill one\n===\ntwo"))
    }

    @Test fun partHeadings() {
        val raw = "**Part 1: The Look**\nShe looks.\n\n**Part 2**\nShe stays.\n\nPart 3: She says it out loud.\nAnd then more."
        assertEquals(listOf(listOf("She looks.", "She stays.", "She says it out loud.\nAnd then more.")), read(raw))
        assertEquals(2, read("Part 1\na\nPart 2\nb\nPart 1\nc\nPart 2\nd").size)
    }

    @Test fun listsAndParagraphs() {
        assertEquals(listOf(listOf("red"), listOf("blue")), read("1. red\n2. blue"))
        assertEquals(listOf(listOf("red"), listOf("blue")), read("red\n\nblue"))
    }

    @Test fun junkIsHarmless() {
        listOf("", "   \n ", "---", "===\n---\n===", "```\n```").forEach { assertEquals(it, 0, read(it).size) }
        assertEquals(listOf(listOf("just this")), read("just this"))
        assertEquals(1, read("x".repeat(200_000)).size)
    }
}
