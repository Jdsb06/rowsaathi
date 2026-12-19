package org.rowsaathi.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Finds the typed train's row on an LED board without needing the printed headings (ADR-020).
 *
 * ML Kit only locates things here. The tilt is measured from neighbouring words, where a one-row slip
 * is geometrically impossible, and may change linearly down the board (a board seen from below). If the
 * uncertainty of that tilt could reach a neighbouring row, the frame is refused.
 * The digits are then read again from the pixels by [LedNet]; a platform is returned only when both
 * readers agree on the train number and on the platform.
 */
class LedBoard(private val net: LedNet, private val minConf: Float = 0.80f) {

    /** Line of a row: y at x for the row whose train number is centred at (x0, y0). */
    private class Tilt(val a: Float, val b: Float, val yRef: Float, val seA: Float, val seB: Float) {
        fun slope(y0: Float) = a + b * (y0 - yRef)
        fun se(y0: Float) = sqrt(seA * seA + seB * seB * (y0 - yRef) * (y0 - yRef))
    }

    private class Char1(val ch: Char, val left: Float, val right: Float)

    /** Diagnostics for tests and the debug log. */
    var why: String = ""; private set
    /** True when the last frame reached the platform but showed it cannot be trusted; also overrules [PairMatcher]. */
    var unsafe = false; private set
    /** How evenly lit the digits of the last strip were, see [LedNet.Strip.darkestLine]. */
    private var evenness = 1f

    fun match(frame: OcrFrame, target: String, px: Gray): MatchResult {
        fun no(r: Reject, w: String): MatchResult { why = w; return MatchResult.NoMatch(r) }
        unsafe = false
        // 1. The column of train numbers: five-ish characters, mostly digits, sharing a left edge.
        val idLike = frame.tokens.filter { t -> t.text.length in 4..6 && t.text.count { it.isDigit() } >= 4 && t.text.all { it.isDigit() || it in ZERO_LOOK } && t.box.width > 1.3f * t.box.height }
        if (idLike.size < 3) return no(Reject.HEADERS_MISSING, "few ids")
        val med = idLike.map { it.box.height }.median()
        val col = idLike.map { c -> idLike.filter { abs(it.box.left - c.box.left) < 1.6f * med } }.maxBy { it.size }.sortedBy { it.box.centerY }
        if (col.size < 3) return no(Reject.TOO_FEW_ROWS, "few ids in column")
        val ids = ArrayList<Token>()
        for (t in col) if (ids.isEmpty() || t.box.centerY - ids.last().box.centerY > 0.5f * med) ids += t else return no(Reject.ROWS_TOO_CLOSE, "ids overlap")
        val gaps = ids.zipWithNext { a, b -> b.box.centerY - a.box.centerY }
        val gap = gaps.sorted()[(gaps.size - 1) / 3]            // rows may be missing, so use a low quantile
        val full = ids.filter { it.text.length == 5 }
        if (full.size < 2) return no(Reject.TOO_FEW_ROWS, "few full ids")

        // 2. Tilt from neighbouring words.
        val tilt = tilt(frame, gap, full.map { it.box.centerX }.median()) ?: return no(Reject.SKEWED, "tilt not measurable")
        val idLeft = line(full.map { it.box.centerY to it.box.left }); val idRight = line(full.map { it.box.centerY to it.box.right })

        // 3. Which row can be the typed number? ML Kit may only differ where LED zeros and ones are known to fool it.
        val hits = ids.filter { plausible(it.text, target) }
        if (hits.isEmpty()) return no(Reject.TARGET_NOT_FOUND, "no row like target")
        val textH = full.map { it.box.height - abs(tilt.slope(it.box.centerY)) * it.box.width }.median().coerceIn(0.35f * gap, 0.86f * gap)
        val bandH = min(1.3f * textH, 0.98f * gap)
        fun idStrip(t: Token): Reading {
            val y = t.box.centerY; val m = 0.3f * textH; val xl = idLeft(y) - m; val xr = idRight(y) + m; val s = tilt.slope(y); val c = t.box.centerX
            return read(px, xl, y + s * (xl - c), xr, y + s * (xr - c), bandH)
        }
        val sure = hits.map { it to idStrip(it) }.filter { (_, r) -> r.text == target && r.conf >= minConf }
        if (sure.isEmpty()) return no(Reject.TARGET_NOT_FOUND, "second reader: " + hits.joinToString { idStrip(it).let { r -> "${r.text}/${"%.2f".format(r.conf)}" } })
        if (sure.size > 1) return no(Reject.TARGET_DUPLICATED, "two rows read as target")
        val id = sure[0].first; val y0 = id.box.centerY; val x0 = id.box.centerX; val sl = tilt.slope(y0)
        val idx = ids.indexOf(id)
        val myGap = min(if (idx > 0) gaps[idx - 1] else gap, if (idx < gaps.size) gaps[idx] else gap)

        // 4. Everything ML Kit saw on that row, as one string with positions.
        fun rowY(x: Float) = y0 + sl * (x - x0)
        val row = frame.tokens.filter { it !== id && it.box.left > id.box.centerX && abs(it.box.centerY - rowY(it.box.centerX)) < 0.33f * myGap }.sortedBy { it.box.left }
        val chars = ArrayList<Char1>()
        for (t in row) { if (chars.isNotEmpty()) chars += Char1(' ', chars.last().right, t.box.left); chars += spread(t) }
        val text = String(CharArray(chars.size) { chars[it].ch })
        val m = TAIL.findAll(text).toList()
        if (m.isEmpty()) return no(Reject.PF_MISSING, "no time+platform in '$text'")
        if (m.size > 1) return no(Reject.PF_AMBIGUOUS, "two time+platform groups")
        val pfR = m[0].groups[3]!!.range; val tR = m[0].groups[1]!!.range
        val pfLeft = chars[pfR.first].left; val pfRight = chars[pfR.last].right; val tLeft = chars[tR.first].left
        val far = pfLeft - x0

        // 5. Could the tilt error, or the real position of the cells, belong to another row?
        if (2.5f * tilt.se(y0) * far > 0.30f * myGap) return no(Reject.SKEWED, "tilt uncertain by ${(2.5f * tilt.se(y0) * far).toInt()} px of $myGap")
        val aligned = aligned(frame, ids, tilt, gap, pfLeft, textH)
        if (aligned < 2) return no(Reject.PF_OTHER_ROW, "only $aligned other rows line up")

        // 6. Second reading of the same row from the pixels. The band follows the train number, not ML Kit's platform box.
        val xl = tLeft - 0.35f * textH; val xr = pfRight + 0.75f * textH
        if (xr >= frame.width - 1 || idLeft(y0) <= 2f || rowY(xr) + bandH / 2 >= frame.height || y0 - bandH / 2 <= 0) return no(Reject.CLIPPED, "row leaves the frame")
        val r = read(px, xl, rowY(xl), xr, rowY(xr), bandH)
        if (evenness < 0.6f) { unsafe = true; return no(Reject.PF_MISSING, "unlit line across the digits") }
        val rm = LED_TAIL.matchEntire(r.text)
        // Unreadable to us is like a platform cell ML Kit missed: the frame adds nothing (ADR-017). A disagreement below clears the streak.
        if (rm == null || r.conf < minConf) return no(Reject.PF_MISSING, "second reader tail '${r.text}' ${"%.2f".format(r.conf)} vs '${m[0].value}'")
        val pf = rm.groupValues[3]; val value = pf.toInt()
        if (value !in 1..PairMatcher.MAX_PLATFORM) return no(Reject.PF_INVALID, "platform out of range $pf")
        val ml = m[0].groupValues[3]
        // ML Kit lost one of two digits: not a contradiction, but not a second opinion either.
        if (ml.length == 1 && pf.length == 2 && (samePlatform(ml, pf.takeLast(1)) || samePlatform(ml, pf.take(1)))) return no(Reject.PF_MISSING, "ML Kit saw one digit '$ml' of '$pf'")
        if (!samePlatform(m[0].groupValues[3], pf)) { unsafe = true; return no(Reject.PF_INVALID, "readers disagree: ML Kit '${m[0].groupValues[3]}' LED '$pf'") }
        why = "ok"
        val pfY = rowY((pfLeft + pfRight) / 2)
        val pfBox = Box(pfLeft, pfY - textH / 2, pfRight, pfY + textH / 2)
        val l = Layout(id.box.left, med, tLeft, med, pfLeft, med, pfRight, sl, x0, y0 - 2 * gap, textH)
        return MatchResult.Match(Candidate(target, value.toString(), rm.groupValues[1] + ":" + rm.groupValues[2], id.box, pfBox, l, textH, myGap, ids.map { it.box },
            ledBand = StripCheck.Strip(y0 - bandH / 2, y0 + bandH / 2, frame.width, kotlin.math.atan(sl), x0, y0, (40f / textH).coerceIn(1f, 3f), 0f)))
    }

    /** Test hook: sees every strip together with what was read in it. */
    var onStrip: ((LedNet.Strip, Reading) -> Unit)? = null

    private fun read(px: Gray, x0: Float, y0: Float, x1: Float, y1: Float, h: Float): Reading {
        // Centre on the text actually there, moving by at most a fifth of the band: never near a neighbouring row.
        val (dy, hh) = px.strip(x0, y0, x1, y1, h).textBand().let { (top, bottom) ->
            val c = (top + bottom) / 2 / LedNet.H - 0.5f; (c.coerceIn(-0.2f, 0.2f) * h) to ((bottom - top) / LedNet.H * 1.25f * h).coerceIn(0.6f * h, h) }
        val s = px.strip(x0, y0 + dy, x1, y1 + dy, hh); val r = net.read(s); evenness = s.darkestLine(); onStrip?.invoke(s, r); return r
    }

    /**
     * Slope as a straight-line function of the row's height on the board. Evidence is each word's own
     * baseline (ML Kit corner points) or, without those, pairs of neighbouring words. Both are local, so
     * neither can be fooled by a one-row slip.
     */
    private fun tilt(f: OcrFrame, gap: Float, xId: Float): Tilt? {
        val t = f.tokens.filter { it.box.height > 0.45f * gap && it.box.height < 1.9f * gap }
        val ps = ArrayList<FloatArray>()
        fun add(x: Float, y: Float, s: Float, w: Float) { if (abs(s) < 0.30f) ps += floatArrayOf(y - s * (x - xId), s, w) }
        for (a in t) a.slope?.let { if (a.box.width > 0.9f * gap) add(a.box.centerX, a.box.centerY, it, a.box.width) }
        if (ps.size < 8) { ps.clear(); for (a in t) {
            // nearest word to the right only, so a pair never jumps over a cell
            val b = t.filter { it !== a && it.box.left > a.box.left + 0.5f * a.box.width && it.box.left - a.box.right < 2.2f * gap && abs(it.box.centerY - a.box.centerY) < 0.45f * gap }.minByOrNull { it.box.left } ?: continue
            val dx = b.box.centerX - a.box.centerX; if (dx < 1.2f * gap) continue
            add((a.box.centerX + b.box.centerX) / 2, (a.box.centerY + b.box.centerY) / 2, (b.box.centerY - a.box.centerY) / dx, dx)
        } }
        if (ps.size < 8) return null
        var keep: List<FloatArray> = ps; var r: Tilt? = null
        repeat(4) {
            val w = keep.map { it[2] }; val sw = w.sum(); val my = keep.indices.sumOf { (keep[it][0] * w[it]).toDouble() }.toFloat() / sw
            val ms = keep.indices.sumOf { (keep[it][1] * w[it]).toDouble() }.toFloat() / sw
            var syy = 0f; var sys = 0f
            for (i in keep.indices) { syy += w[i] * (keep[i][0] - my) * (keep[i][0] - my); sys += w[i] * (keep[i][0] - my) * (keep[i][1] - ms) }
            val b = if (syy > 0) sys / syy else 0f
            val res = keep.map { it[1] - ms - b * (it[0] - my) }
            var rss = 0f; for (i in keep.indices) rss += w[i] * res[i] * res[i]
            val v = rss / sw * keep.size / max(1, keep.size - 2)
            val n = keep.size / 2f // words on one line share an angle estimate
            r = Tilt(ms, b, my, sqrt(v / n), sqrt(v / (syy / sw * n + 1e-6f)))
            val lim = max(0.02f, 2.2f * ps.map { abs(it[1] - ms - b * (it[0] - my)) }.median())
            val next = ps.filter { abs(it[1] - ms - b * (it[0] - my)) <= lim }
            if (next.size < 8) return null
            keep = next
        }
        return r
    }

    /** How many other rows also have a cell in the platform area exactly on their own line. */
    private fun aligned(f: OcrFrame, ids: List<Token>, tilt: Tilt, gap: Float, pfLeft: Float, textH: Float): Int {
        var n = 0; var off = 0
        for (c in f.tokens.filter { it.box.right > pfLeft - 1.2f * textH && it.box.left < pfLeft + 2f * textH && it.box.height > 0.45f * gap }) {
            val d = ids.minOf { abs(c.box.centerY - (it.box.centerY + tilt.slope(it.box.centerY) * (c.box.centerX - it.box.centerX))) }
            if (d < 0.25f * gap) n++ else if (d < 0.6f * gap) off++
        }
        return if (off > n) 0 else n - 1
    }

    private fun line(p: List<Pair<Float, Float>>): (Float) -> Float {
        // Theil–Sen: robust to a number whose first digit ML Kit dropped.
        val s = ArrayList<Float>(); for (i in p.indices) for (j in 0 until i) if (abs(p[i].first - p[j].first) > 1f) s += (p[i].second - p[j].second) / (p[i].first - p[j].first)
        val b = if (s.isEmpty()) 0f else s.median(); val a = p.map { it.second - b * it.first }.median()
        return { y -> a + b * y }
    }

    private fun spread(t: Token): List<Char1> {
        val c = t.chars
        if (c != null && c.size == t.text.length) return t.text.indices.map { Char1(t.text[it], c[it].left, c[it].right) }
        val w = t.box.width / t.text.length
        return t.text.indices.map { Char1(t.text[it], t.box.left + it * w, t.box.left + (it + 1) * w) }
    }

    companion object {
        /** What ML Kit returns for a slashed LED zero. */
        const val ZERO_LOOK = "8SO\$DQ"
        /** Characters ML Kit returns for LED digits. Loose on purpose: this only locates the cells, [LedNet] must read real digits there. */
        private const val X = "[0-9SO\$EIlN|]"
        private val TAIL = Regex("($X{1,2}[:.\\-]$X{2}|$X{4})(\\s*[ADÀÁÂ][:]?\\s*|\\s+)($X{1,2})(?=\\s|$)")
        private val LED_TAIL = Regex("([0-2][0-9]):?([0-5][0-9])[AD]?([0-9]{1,2})")

        fun plausible(seen: String, target: String): Boolean {
            val s = if (seen.length == 4) "?$seen" else seen
            if (s.length != 5) return false
            var odd = 0
            for (i in 0 until 5) if (s[i] != target[i]) { if (s[i] == '?' || (target[i] == '0' && s[i] in "8SO\$DQ693") || (target[i] == '1' && s[i] in "47")) odd++ else return false }
            return odd <= 3
        }

        /** ML Kit's platform text supports [led] once slashed zeros are allowed for. */
        fun samePlatform(ml: String, led: String): Boolean {
            if (ml.length != led.length) return false
            return ml.indices.all { i -> ml[i] == led[i] || (led[i] == '0' && ml[i] in "8SO\$E69N") || (led[i] == '1' && ml[i] in "Il|") }
        }
    }
}

private typealias Reading = LedNet.Reading
internal fun List<Float>.median(): Float = sorted()[size / 2]
