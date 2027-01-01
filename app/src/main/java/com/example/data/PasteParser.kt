package com.example.data

/** A piece of pasted text. [startsSet] is false when it belongs to the same story as the piece above. */
data class PasteBlock(val text: String, val startsSet: Boolean)

/** Guesses where cards begin in whatever was pasted. The guess is shown and can be changed before saving. */
object PasteParser {
    private val FENCE = Regex("^```[^\\n]*\\n([\\s\\S]*?)\\n?```$")
    private val STORY = Regex("(?m)^[ \\t]*={3,}[ \\t]*$")
    private val PART = Regex("(?m)^[ \\t]*(?:-{3,}|\\*{3,}|_{3,}|—{1,3})[ \\t]*$")
    private val FIELD = Regex("(?im)^[ \\t]*(LINE|SCENE|SHOT)>[ \\t]*")
    private val HEADER = Regex("(?im)^[ \\t#*_]*part[ \\t]+(\\d+|one|two|three|four|five|six)\\b[ \\t*_]*[:.,–—-]*[ \\t]*(.*)$")
    private val ITEM = Regex("(?m)^[ \\t]*(?:\\d+[.)]|[-•*])[ \\t]+")
    private val WORDS = listOf("one", "two", "three", "four", "five", "six")

    fun parse(raw: String): List<PasteBlock> {
        var text = raw.replace("\r\n", "\n").replace('\r', '\n').trim()
        FENCE.find(text)?.let { text = it.groupValues[1].trim() }
        if (text.isBlank()) return emptyList()
        if (FIELD.containsMatchIn(text)) return blocks(text.split(PART, STORY).map(::withoutFields), together = false)
        val stories = text.split(STORY).filter { it.isNotBlank() }
        return stories.flatMap { story(it, alone = stories.size == 1) }
    }

    private fun String.split(a: Regex, b: Regex) = split(a).flatMap { it.split(b) }

    private fun story(text: String, alone: Boolean): List<PasteBlock> {
        if (HEADER.findAll(text).count() >= 2) return byHeaders(text)
        if (PART.containsMatchIn(text)) return blocks(text.split(PART), together = true)
        if (!alone) return blocks(listOf(text), together = true)
        if (ITEM.findAll(text).count() >= 2) return blocks(text.split(ITEM), together = false)
        return blocks(text.split(Regex("\\n[ \\t]*\\n")), together = false)
    }

    private fun byHeaders(text: String): List<PasteBlock> {
        val heads = HEADER.findAll(text).toList()
        val out = mutableListOf<PasteBlock>()
        val intro = clean(text.substring(0, heads.first().range.first).replace(PART, ""))
        if (intro.split(Regex("\\s+")).size > 12) out += PasteBlock(intro, true)
        var last = Int.MAX_VALUE
        heads.forEachIndexed { i, head ->
            val word = head.groupValues[1].lowercase()
            val number = word.toIntOrNull() ?: (WORDS.indexOf(word) + 1)
            val rest = head.groupValues[2].trim()
            // "Part 1, TEASE:" is a label. "Part 1: She looks up." is the story itself.
            val label = rest.trim('*', '_', ':', ' ', '(', ')', '.')
            val isLabel = label.split(Regex("\\s+")).size <= 3 && !rest.trimEnd('*', '_', ' ').let { it.endsWith('.') || it.endsWith('!') || it.endsWith('?') }
            val body = text.substring(head.range.last + 1, heads.getOrNull(i + 1)?.range?.first ?: text.length)
            val full = clean((if (isLabel) "" else rest) + body.replace(PART, ""))
            if (full.isNotBlank()) out += PasteBlock(full, startsSet = number <= last || out.isEmpty())
            last = number
        }
        return out
    }

    private fun blocks(pieces: List<String>, together: Boolean): List<PasteBlock> =
        pieces.map(::clean).filter { it.isNotBlank() }.mapIndexed { i, t -> PasteBlock(t, !together || i == 0) }

    private fun withoutFields(piece: String): String {
        val fields = FIELD.findAll(piece).toList()
        if (fields.isEmpty()) return piece
        return fields.mapIndexedNotNull { i, f ->
            if (f.groupValues[1].equals("SHOT", ignoreCase = true)) null
            else piece.substring(f.range.last + 1, fields.getOrNull(i + 1)?.range?.first ?: piece.length).trim()
        }.joinToString("\n\n")
    }

    private fun clean(text: String): String {
        val t = text.trim()
        val bold = t.length > 4 && t.startsWith("**") && t.endsWith("**") && t.indexOf("**", 2) == t.length - 2
        return if (bold) t.substring(2, t.length - 2).trim() else t
    }

    fun sets(blocks: List<PasteBlock>): List<List<String>> {
        val out = mutableListOf<MutableList<String>>()
        blocks.filter { it.text.isNotBlank() }.forEach {
            if (it.startsSet || out.isEmpty()) out += mutableListOf(it.text.trim()) else out.last() += it.text.trim()
        }
        return out
    }
}
