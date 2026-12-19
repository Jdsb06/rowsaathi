package org.rowsaathi.core

/**
 * Indian LED/LCD boards draw adjacent cells so close together that the recogniser often returns them
 * as one word: "22:45A2" (time, arrival/departure flag, platform), "D06", "ADPFNo", "EXPRES22:25".
 * This splits such words back into cells, using the recogniser's per-character boxes so each part
 * keeps its true position. Only exact, known patterns are split, and only when every character has a
 * box; anything else is returned unchanged, so an unknown format is refused downstream, not guessed.
 */
object TokenSplit {
    private val TIME = "([01][0-9]|2[0-3])[:.][0-5][0-9]"
    private val RULES: List<Regex> = listOf(
        Regex("^(A/?D)(PF\\.?(?:NO\\.?)?)$", RegexOption.IGNORE_CASE),          // header "ADPFNo"
        Regex("^($TIME)([AD])([0-9]{1,2})$"),                                     // 22:45A2
        Regex("^($TIME)([AD])$"),                                                 // 22:55D
        Regex("^([AD])(0?[1-9][0-9]?)$"),                                         // D06, A15
        Regex("^($TIME)($TIME)$"),                                                // 16:1016:30
        Regex("^([A-Z][A-Z.\\-]*)($TIME.*)$"),                                      // EXPRES22:25…
        Regex("^([0-9]{5})([^0-9].*)$"),                                          // 12218<name>
    )

    fun splitAll(tokens: List<Token>): List<Token> = tokens.flatMap { split(it) }

    fun split(t: Token): List<Token> {
        val chars = t.chars ?: return listOf(t)
        if (chars.size != t.text.length) return listOf(t)
        for (r in RULES) {
            val m = r.matchEntire(t.text) ?: continue
            // Top-level groups only: walk the groups that start where the previous one ended.
            val parts = ArrayList<IntRange>(); var pos = 0
            for (g in m.groups.drop(1)) {
                if (g == null || g.range.first != pos || g.range.isEmpty()) continue
                parts += g.range; pos = g.range.last + 1
            }
            if (pos != t.text.length || parts.size < 2) continue
            return parts.flatMap { rg ->
                val cs = chars.subList(rg.first, rg.last + 1)
                val box = Box(cs.minOf { it.left }, cs.minOf { it.top }, cs.maxOf { it.right }, cs.maxOf { it.bottom })
                split(Token(t.text.substring(rg), box, cs, t.slope))
            }
        }
        return listOf(t)
    }
}
