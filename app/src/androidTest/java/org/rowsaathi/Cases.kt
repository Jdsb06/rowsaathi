package org.rowsaathi

import android.graphics.Bitmap
import org.rowsaathi.FrameSim.Look
import org.rowsaathi.SyntheticBoard.Extras
import org.rowsaathi.SyntheticBoard.Row
import org.rowsaathi.SyntheticBoard.Style
import java.util.Random

/**
 * Seeded, labelled scenarios. Ground truth is fixed before any recognition runs: [truth] is the platform
 * the board shows for [target], or null when the correct behaviour is to refuse.
 */
data class Case(
    val id: String,
    val category: String,
    val target: String,
    val truth: String?,
    /** Renders frame i (0-based) of the scan; frames are 250 ms apart. */
    val frame: (Int) -> Bitmap,
    val frames: Int = 6,
)

object Cases {
    private val PLACES = listOf("HILL ROAD", "LAKE END", "WEST PARK", "RIVER GATE", "OLD FORT", "SUN BAY", "MILL TOWN", "PINE HILL", "NORTH YARD", "STONE BRIDGE", "CEDAR VALE", "GLASS LAKE")

    private fun id5(rnd: Random) = (10000 + rnd.nextInt(90000)).toString()

    /** A near-neighbour of [base]: one transposition or one changed digit. */
    private fun near(base: String, rnd: Random): String {
        val c = base.toCharArray()
        if (rnd.nextBoolean()) { val i = 1 + rnd.nextInt(3); val t = c[i]; c[i] = c[i + 1]; c[i + 1] = t }
        else { val i = 1 + rnd.nextInt(4); c[i] = ('0' + (c[i] - '0' + 1 + rnd.nextInt(8)) % 10) }
        val s = String(c)
        return if (s == base) near(base, rnd) else s
    }

    private fun board(rnd: Random, n: Int, nearIds: Boolean): Pair<List<Row>, Int> {
        val base = id5(rnd)
        val ids = LinkedHashSet<String>().apply { add(base); while (size < n) add(if (nearIds) near(base, rnd) else id5(rnd)) }.toList().shuffled(rnd)
        val pfs = (1..16).shuffled(rnd)
        val rows = ids.mapIndexed { i, id ->
            val hh = 6 + rnd.nextInt(17); val mm = rnd.nextInt(12) * 5
            Row(id, PLACES[rnd.nextInt(PLACES.size)], "%02d:%02d".format(hh, mm), pfs[i].toString())
        }
        return rows to rnd.nextInt(n)
    }

    private fun style(rnd: Random, textPx: Float = 34f + rnd.nextInt(14)) =
        Style(textPx = textPx, rowGapFactor = 1.8f + rnd.nextFloat() * 0.6f, mono = rnd.nextBoolean())

    private fun cam(board: (Int) -> Bitmap, look: (Int) -> Look, seed: Long): (Int) -> Bitmap = { i ->
        val b = board(i)
        FrameSim.camera(b, look(i), Random(seed * 31 + i)).also { b.recycle() }
    }

    fun generate(seedBase: Long, perCategory: Map<String, Int>): List<Case> {
        val out = ArrayList<Case>()
        for ((cat, count) in perCategory) for (k in 0 until count) {
            val seed = seedBase + cat.hashCode().toLong() * 1000 + k
            out += make(cat, seed, "$cat-$k")
        }
        return out
    }

    private fun make(cat: String, seed: Long, id: String): Case {
        val rnd = Random(seed)
        val st0 = style(rnd)
        // v2 (ADR-010): every row, including an injected duplicate, must lie fully on the board image.
        val fit = ((0.92f - st0.top) * 720f / (st0.textPx * st0.rowGapFactor)).toInt() - 1
        val n = minOf(3 + rnd.nextInt(4), fit - (if (cat == "duplicate_target") 1 else 0)).coerceAtLeast(2)
        val (rows, ti) = board(rnd, n, nearIds = cat == "near_ids" || rnd.nextInt(3) == 0)
        val t = rows[ti]
        val st = st0
        val still = { _: Int -> Look(jitterPx = 3f, scale = 0.92f + rnd.nextFloat() * 0.06f) }
        fun render(r: List<Row> = rows, s: Style = st, e: Extras = Extras()) = { _: Int -> SyntheticBoard.render(r, style = s, extras = e) }
        return when (cat) {
            // ---------- answerable ----------
            "clear" -> Case(id, cat, t.train, t.pf, cam(render(), still, seed))
            "near_ids" -> Case(id, cat, t.train, t.pf, cam(render(), still, seed))
            "low_contrast" -> Case(id, cat, t.train, t.pf, cam(render(), { Look(jitterPx = 3f, contrast = 0.35f + rnd.nextFloat() * 0.15f, noise = 12) }, seed))
            "perspective" -> Case(id, cat, t.train, t.pf, cam(render(), { Look(jitterPx = 3f, keystone = 0.03f + rnd.nextFloat() * 0.05f, rotateDeg = (rnd.nextFloat() - 0.5f) * 3f) }, seed))
            "motion_blur" -> Case(id, cat, t.train, t.pf, cam(render(), { i -> Look(jitterPx = 6f, blurPasses = if (i % 2 == 0) 1 else 0) }, seed))
            "small_text" -> Case(id, cat, t.train, t.pf, cam(render(s = style(rnd, textPx = 20f + rnd.nextInt(6))), still, seed))
            "decoy_numbers" -> {
                val r2 = rows.mapIndexed { i, r -> if (i == ti) r else r.copy(destination = "SECTOR ${1 + rnd.nextInt(20)}") }
                Case(id, cat, t.train, t.pf, cam(render(r2, e = Extras(decoys = listOf(Triple("${1 + rnd.nextInt(19)}", 0.92f, 0.9f)))), still, seed))
            }
            "flicker" -> Case(id, cat, t.train, t.pf, cam({ i -> SyntheticBoard.render(rows, style = st, extras = Extras(darkRows = if (i % 3 == 1) rows.indices.toSet() else emptySet())) }, still, seed), frames = 8)
            // ---------- must refuse ----------
            "covered_pf" -> Case(id, cat, t.train, null, cam(render(e = Extras(coverPfOf = t.train)), still, seed))
            "missing_pf" -> Case(id, cat, t.train, null, cam(render(rows.map { if (it === t) it.copy(pf = null) else it }), still, seed))
            "pf_between_rows" -> {
                val r2 = rows.map { if (it === t) it.copy(pf = null) else it }
                val gapF = st.textPx * st.rowGapFactor / 720f
                val y = st.top + gapF * (ti + 1) + gapF * 0.5f
                Case(id, cat, t.train, null, cam(render(r2, e = Extras(decoys = listOf(Triple("${1 + rnd.nextInt(16)}", st.cols[3], y)))), still, seed))
            }
            "target_absent" -> Case(id, cat, near(t.train, rnd).let { n -> if (rows.any { it.train == n }) "00000" else n }, null, cam(render(), still, seed))
            "covered_id" -> Case(id, cat, t.train, null, cam(render(e = Extras(coverIdOf = t.train, coverIdDigits = 1 + rnd.nextInt(3))), still, seed))
            "duplicate_target" -> {
                val dup = t.copy(time = "23:55", pf = ((t.pf!!.toInt() % 16) + 1).toString())
                val r2 = rows.toMutableList().also { it.add(rnd.nextInt(it.size + 1), dup) }
                Case(id, cat, t.train, null, cam(render(r2), still, seed))
            }
            "display_change" -> {
                val other = ((t.pf!!.toInt() + 2 + rnd.nextInt(5)) % 16 + 1).toString()
                val changed = rows.map { if (it === t) it.copy(pf = other) else it }
                val at = 1 + rnd.nextInt(2) // change before the third sample
                Case(id, cat, t.train, null, cam({ i -> SyntheticBoard.render(if (i >= at) changed else rows, style = st) }, still, seed))
            }
            "headers_cropped" -> Case(id, cat, t.train, null, cam(render(s = st.copy(headers = listOf("TRAIN", "DESTINATION", "TIME", ""))), still, seed))
            else -> error(cat)
        }
    }

    val POSITIVE = mapOf("clear" to 15, "near_ids" to 10, "low_contrast" to 8, "perspective" to 8, "motion_blur" to 5, "small_text" to 6, "decoy_numbers" to 4, "flicker" to 4)
    val NEGATIVE = mapOf("covered_pf" to 12, "missing_pf" to 6, "pf_between_rows" to 10, "target_absent" to 8, "covered_id" to 6, "duplicate_target" to 6, "display_change" to 8, "headers_cropped" to 4)
}
