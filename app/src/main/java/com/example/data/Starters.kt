package com.example.data

import android.content.Context

/**
 * First cards for a new install, read from assets/starters.txt. That file is private and not in the
 * repo. Without it the slots simply start with no cards. Format: "@gym", then pasted text as usual.
 */
object Starters {
    fun load(context: Context): Map<String, List<List<String>>> = runCatching {
        parse(context.assets.open("starters.txt").bufferedReader().use { it.readText() })
    }.getOrDefault(emptyMap())

    fun parse(text: String): Map<String, List<List<String>>> =
        text.split(Regex("(?m)^@")).drop(1).associate { section ->
            "slot-" + section.lineSequence().first().trim() to
                PasteParser.sets(PasteParser.parse(section.substringAfter('\n')))
        }
}
