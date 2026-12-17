package com.anpaiss.karoopanels

import kotlin.math.max
import kotlin.math.min

/**
 * Where everything goes in a panel (the "Panels" style, Andrea 16/12/2026: every field in the look of RideSafe and
 * the HR & power page). Pure: px in, boxes out, so the number's area is known before drawing and the page's fields
 * keep the same digit height (CellGeometry.pageDigitHeight).
 *
 * What a cell gets depends on both its sides (Antigravity 03): the values beside the number only from [SIDE_MIN_W]
 * wide (a half cell, 240 px, keeps its whole width for the number), the bar from [BAR_MIN_H] tall, the graph only
 * in a wide and tall cell. A narrow but tall cell gets one value under the number instead of beside it.
 */
object PanelLayout {

    const val PAD = 10f
    const val SIDE_MIN_W = 320
    const val BAR_MIN_H = 140
    const val GRAPH_MIN_W = 320
    const val GRAPH_MIN_H = 210
    const val LOW_ROW_MIN_H = 170
    const val BAR_H = 16f
    /** The side column: at most this share of the width. */
    const val SIDE_SHARE = 0.40f
    /** A panel's left bar for a zone, as on RideSafe's small fields. */
    const val EDGE_W = 8f

    data class Box(val l: Float, val t: Float, val r: Float, val b: Float) {
        val w get() = r - l
        val h get() = b - t
    }

    /** What the metric has to show, before knowing the cell. */
    data class Wants(val side: Boolean, val bar: Boolean, val graph: Boolean, val edge: Boolean = false, val split: Boolean = false)

    data class Boxes(
        val title: Box,
        val number: Box,
        val side: Box?,
        val low: Box?,
        val bar: Box?,
        val graph: Box?,
        /** The bottom strip split in two (ice here and next), at the very bottom. */
        val split: Box?,
    )

    fun boxes(w: Int, h: Int, wants: Wants): Boxes {
        val W = w.toFloat(); val H = h.toFloat()
        val left = PAD + if (wants.edge) EDGE_W else 0f
        val splitH = if (wants.split) min(10f, H * 0.06f) else 0f
        val bottom = H - PAD / 2 - splitH
        val titleH = if (h >= BAR_MIN_H) 30f else max(16f, min(30f, H * 0.2f))
        val title = Box(left, 0f, W - PAD, titleH)
        val top = titleH + 2f
        val graph = wants.graph && w >= GRAPH_MIN_W && h >= GRAPH_MIN_H
        val bar = wants.bar && h >= BAR_MIN_H
        val side = wants.side && w >= SIDE_MIN_W
        val low = wants.side && !side && h >= LOW_ROW_MIN_H
        // the number's band: the rest, or with a graph 45 % of it, the graph keeping at least 70 px
        val barSpace = if (bar) BAR_H + 10f else 0f
        val lowSpace = if (low) 30f else 0f
        val rest = bottom - top - barSpace - lowSpace
        val band = if (graph) min(rest * 0.45f, rest - 80f).coerceAtLeast(rest * 0.3f) else rest
        val sideW = if (side) (W - left - PAD) * SIDE_SHARE else 0f
        val number = Box(left, top, W - PAD - (if (side) sideW + PAD else 0f), top + max(1f, band))
        val sideBox = if (side) Box(W - PAD - sideW, top, W - PAD, number.b) else null
        val lowBox = if (low) Box(left, number.b + 2f, W - PAD, number.b + lowSpace) else null
        val barTop = (lowBox?.b ?: number.b) + 6f
        val barBox = if (bar) Box(left, barTop, W - PAD, barTop + BAR_H) else null
        val graphBox = if (graph) Box(left, (barBox?.b ?: number.b) + 10f, W - PAD, bottom) else null
        val splitBox = if (wants.split) Box(0f, H - splitH, W, H) else null
        return Boxes(title, number, sideBox, lowBox, barBox, graphBox, splitBox)
    }

    /** The number's area in whole px, for the digit height (NumberRenderer.maxDigitHeight). */
    fun numberArea(w: Int, h: Int, wants: Wants): Pair<Int, Int> =
        boxes(w, h, wants).number.let { max(1, it.w.toInt()) to max(1, it.h.toInt()) }
}
