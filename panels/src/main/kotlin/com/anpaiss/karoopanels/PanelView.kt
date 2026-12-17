package com.anpaiss.karoopanels

import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.widget.RemoteViews
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The bar: [fraction] 0..1 (null: nothing to show, the track only), [zone] its colour, [mark] the average. */
data class PanelBar(val fraction: Float?, val zone: Int?, val mark: Float?, val label: String)

/**
 * A graph: [points] on [lo]..[hi]; [zones] each point's colour (0 = neutral); [avg] dashed; [zero] a thin line (0 °C);
 * [ahead]: the route ahead, labelled NOW … 5 km, otherwise the last minutes; [note] when there is nothing yet.
 */
class PanelGraph(
    val points: FloatArray,
    val lo: Float,
    val hi: Float,
    val zones: IntArray? = null,
    val avg: Float? = null,
    val zero: Float? = null,
    val ahead: Boolean = false,
    val spanLabels: List<String> = emptyList(),
    val note: String = "",
    /** How many points a full graph holds (the window of the last minutes); fewer points leave the left empty, the newest at the right. */
    val slots: Int = 0,
) {
    override fun equals(other: Any?) = other is PanelGraph && lo == other.lo && hi == other.hi && avg == other.avg &&
        zero == other.zero && ahead == other.ahead && note == other.note && slots == other.slots && spanLabels == other.spanLabels &&
        points.contentEquals(other.points) && zones.contentEquals(other.zones)
    override fun hashCode() = points.contentHashCode() * 31 + lo.hashCode()
}

/** Everything a panel shows; two equal models draw the same picture, so a panel redraws only when this changes. */
data class PanelModel(
    val w: Int,
    val h: Int,
    val wants: PanelLayout.Wants,
    val title: String,
    val text: String,
    /** The field's typical number width: the digit height comes from it, so the number keeps its size. */
    val template: String,
    val align: Align,
    val font: NumberFont,
    val digitH: Float,
    /** The number's colour by zone (ice risk: MED orange, HIGH red); null = the text's. */
    val textZone: Int?,
    val missing: Boolean,
    val side: List<Pair<String, String>>,
    val bar: PanelBar?,
    val graph: PanelGraph?,
    val edge: Int?,
    val split: Pair<Int?, Int?>?,
    val night: Boolean,
    /** The progress shown as the background (PanelSpec.fill): 0..1 of the width from the left. */
    val fill: Float? = null,
)

/** Day and night colours of the panels (as RideSafe's RiskPanel.Ink): words at least 4.5:1 on the fill. */
class PanelInk(val night: Boolean) {
    val bg = if (night) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
    /** The done part of a background progress: a step off the fill, the words keep their contrast. */
    val done = if (night) 0xFF262626.toInt() else 0xFFEBEBEB.toInt()   // words >= 4.5:1 on it too (PanelInkTest)
    val text = if (night) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
    val soft = if (night) 0xFF9E9E9E.toInt() else 0xFF616161.toInt()
    val track = if (night) 0xFF333333.toInt() else 0xFFDDDDDD.toInt()
    val grid = if (night) 0xFF2A2A2A.toInt() else 0xFFCCCCCC.toInt()
    val separator = if (night) 0xFF424242.toInt() else 0xFFBDBDBD.toInt()

    /** A zone's colour for a line, a bar, an edge (1 grey, 2 blue, 3 green, 4 orange, 5 red); null/0 the soft grey. */
    fun line(zone: Int?): Int = when (zone) {
        1 -> if (night) 0xFF9E9E9E.toInt() else 0xFF757575.toInt()
        2 -> if (night) 0xFF2196F3.toInt() else 0xFF1565C0.toInt()
        3 -> if (night) 0xFF43A047.toInt() else 0xFF2E7D32.toInt()
        4 -> if (night) 0xFFFF9800.toInt() else 0xFFB34700.toInt()   // 4.6:1 on the done grey, 5.5:1 on white
        5 -> if (night) 0xFFF26B67.toInt() else 0xFFC62828.toInt()   // 5.1:1 on the night done grey
        else -> soft
    }

    /** A word's colour: only orange and red speak; the rest in the text's colour. */
    fun word(zone: Int?): Int = if (zone == 4 || zone == 5) line(zone) else text
}

object PanelView {

    /** One update well under the 1 MB a RemoteViews may carry (as EffortView). */
    private const val MAX_BYTES = 360_000

    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val digits = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }

    fun draw(c: Canvas, p: PanelModel) = synchronized(text) {
        val k = PanelInk(p.night)
        val w = p.w.toFloat(); val h = p.h.toFloat()
        val b = PanelLayout.boxes(p.w, p.h, p.wants)
        fill.color = k.bg; fill.alpha = 255; c.drawRect(0f, 0f, w, h, fill)
        p.fill?.let { f -> fill.color = k.done; c.drawRect(0f, 0f, w * f.coerceIn(0f, 1f), h, fill) }
        // the title: grey, one line, smaller rather than cut
        text.textAlign = Paint.Align.LEFT; text.color = k.soft
        text.textSize = b.title.h * 0.72f
        val tw = text.measureText(p.title)
        if (tw > b.title.w && tw > 0) text.textSize *= b.title.w / tw
        c.drawText(p.title, b.title.l, b.title.b * 0.82f, text)
        // the number, as tall as the page's digit height
        val nw = maxOf(1, b.number.w.toInt()); val nh = maxOf(1, b.number.h.toInt())
        val number = NumberRenderer.render(p.text, p.align, nw, nh, p.digitH, p.font)
        digits.color = if (p.missing) k.soft else k.word(p.textZone)
        c.drawBitmap(number, b.number.l, b.number.t, digits)
        number.recycle()
        b.side?.let { drawSide(c, it, p.side, k) }
        b.low?.let { box -> p.side.firstOrNull()?.let { drawLow(c, box, it, k) } }
        b.bar?.let { drawBar(c, it, p.bar, k) }
        b.graph?.let { g -> p.graph?.let { drawGraph(c, RectF(g.l, g.t, g.r, g.b), it, k) } }
        p.edge?.let { fill.color = k.line(it); c.drawRect(0f, 0f, PanelLayout.EDGE_W, h, fill) }
        b.split?.let { s ->
            val (now, next) = p.split ?: (null to null)
            fill.color = k.line(now ?: next); c.drawRect(s.l, s.t, s.w / 2, s.b, fill)
            fill.color = k.line(next ?: now); c.drawRect(s.w / 2, s.t, s.r, s.b, fill)
        }
    }

    /** "LABEL value" rows right-aligned in [box]. */
    private fun drawSide(c: Canvas, box: PanelLayout.Box, rows: List<Pair<String, String>>, k: PanelInk) {
        if (rows.isEmpty()) return
        var size = minOf(box.h * 0.34f, 36f)
        fun width(s: Float) = rows.maxOf { (l, v) -> text.textSize = s; val vw = text.measureText(v); text.textSize = s * 0.62f; vw + text.measureText("$l ") }
        val w0 = width(size)
        if (w0 > box.w) size *= box.w / w0
        rows.forEachIndexed { i, (label, v) ->
            val base = box.t + box.h * (if (rows.size == 1) 0.62f else if (i == 0) 0.42f else 0.88f)
            text.textSize = size; text.textAlign = Paint.Align.RIGHT; text.color = k.text
            c.drawText(v, box.r, base, text)
            val vw = text.measureText(v)
            text.textSize = size * 0.62f; text.color = k.soft
            c.drawText("$label ", box.r - vw, base, text)
        }
    }

    /** One "LABEL value" row under the number, in a narrow tall cell. */
    private fun drawLow(c: Canvas, box: PanelLayout.Box, row: Pair<String, String>, k: PanelInk) {
        val (label, v) = row
        text.textAlign = Paint.Align.LEFT
        // smaller rather than past the edge (Antigravity 04: "LAP SPEED 23.8 km/h" in a half cell)
        var s = 1f
        text.textSize = box.h * 0.6f; val lw0 = text.measureText("$label ")
        text.textSize = box.h * 0.85f; val vw0 = text.measureText(v)
        if (lw0 + vw0 > box.w) s = box.w / (lw0 + vw0)
        text.textSize = box.h * 0.6f * s; text.color = k.soft
        c.drawText("$label ", box.l, box.b - 4f, text)
        val lw = text.measureText("$label ")
        text.textSize = box.h * 0.85f * s; text.color = k.text
        c.drawText(v, box.l + lw, box.b - 4f, text)
    }

    private fun drawBar(c: Canvas, box: PanelLayout.Box, bar: PanelBar?, k: PanelInk) {
        val labelW = if (bar?.label.isNullOrEmpty()) 0f else 70f
        val r = RectF(box.l, box.t, box.r - labelW, box.b)
        fill.color = k.track; c.drawRoundRect(r, 4f, 4f, fill)
        if (bar?.fraction != null && bar.fraction > 0f) {
            fill.color = if (bar.zone == null) k.text else k.line(bar.zone)
            c.drawRoundRect(RectF(r.left, r.top, r.left + r.width() * bar.fraction.coerceIn(0f, 1f), r.bottom), 4f, 4f, fill)
        }
        bar?.mark?.let { m ->
            val x = r.left + r.width() * m.coerceIn(0f, 1f)
            fill.color = k.text; c.drawRect(x - 2f, r.top - 3f, x + 2f, r.bottom + 3f, fill)
        }
        text.textSize = box.h * 1.3f; text.color = k.text; text.textAlign = Paint.Align.RIGHT
        c.drawText(bar?.label ?: "", box.r, box.b + 1f, text)
    }

    private fun drawGraph(c: Canvas, r: RectF, g: PanelGraph, k: PanelInk) {
        val labelH = if (g.spanLabels.isNotEmpty()) 20f else 0f
        val area = RectF(r.left, r.top, r.right, r.bottom - labelH)
        val lo = g.lo; val hi = if (g.hi > g.lo) g.hi else g.lo + 1f
        fun y(v: Float) = area.bottom - (v.coerceIn(lo, hi) - lo) / (hi - lo) * area.height()
        line.strokeWidth = 1f; line.color = k.grid; line.pathEffect = null
        c.drawLine(area.left, area.top, area.right, area.top, line)
        c.drawLine(area.left, area.bottom, area.right, area.bottom, line)
        text.textSize = 20f; text.color = k.soft; text.textAlign = Paint.Align.LEFT
        c.drawText(hi.roundToInt().toString(), area.left + 2f, area.top + 20f, text)
        c.drawText(lo.roundToInt().toString(), area.left + 2f, area.bottom - 4f, text)
        g.spanLabels.forEachIndexed { i, s ->
            val n = g.spanLabels.size - 1
            text.textAlign = when (i) { 0 -> Paint.Align.LEFT; n -> Paint.Align.RIGHT; else -> Paint.Align.CENTER }
            c.drawText(s, area.left + area.width() * i / maxOf(1, n), r.bottom - 2f, text)
        }
        g.zero?.takeIf { it > lo && it < hi }?.let { z ->
            line.color = k.line(2); line.strokeWidth = 1.5f
            c.drawLine(area.left, y(z), area.right, y(z), line)
        }
        val n = g.points.size
        if (n < 2) {
            text.textAlign = Paint.Align.CENTER; text.textSize = 22f; text.color = k.soft
            text.measureText(g.note).let { if (it > area.width() * 0.95f) text.textSize *= area.width() * 0.95f / it }
            c.drawText(g.note, area.centerX(), area.centerY() + 8f, text)
            return
        }
        // the last minutes fill from the right as they come; the route ahead always spans the whole width
        val slots = if (g.ahead) n else maxOf(n, g.slots)
        val step = area.width() / (slots - 1)
        val x0 = area.right - step * (n - 1)
        for (i in 0 until n - 1) {
            val a = g.points[i]; val bb = g.points[i + 1]
            if (a.isNaN() || bb.isNaN()) continue
            val xa = x0 + step * i; val xb = xa + step
            val z = g.zones?.getOrNull(i)?.takeIf { it > 0 }
            fill.isAntiAlias = false; fill.color = k.line(z); fill.alpha = 90
            c.drawPath(Path().apply { moveTo(xa, area.bottom); lineTo(xa, y(a)); lineTo(xb, y(bb)); lineTo(xb, area.bottom); close() }, fill)
            fill.alpha = 255; fill.isAntiAlias = true
            line.color = if (z == null) k.text else k.line(z); line.strokeWidth = 3f
            c.drawLine(xa, y(a), xb, y(bb), line)
        }
        if (g.ahead) g.points.firstOrNull { !it.isNaN() }?.let { fill.color = k.text; c.drawCircle(x0, y(it), 6f, fill) }
        g.avg?.takeIf { it in lo..hi }?.let { a ->
            line.color = k.text; line.strokeWidth = 2f; line.pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
            c.drawLine(area.left, y(a), area.right, y(a), line)
            line.pathEffect = null
        }
    }

    // ── RemoteViews ──────────────────────────────────────────────────────────

    private fun bitmap(p: PanelModel, scale: Float): Bitmap {
        val bw = maxOf(1, (p.w * scale).toInt()); val bh = maxOf(1, (p.h * scale).toInt())
        return Bitmap.createBitmap(bw, bh, Bitmap.Config.RGB_565).also { bmp ->
            Canvas(bmp).apply { scale(scale, scale); draw(this, p) }
        }
    }

    private fun scaleFor(pixels: Int) = minOf(1f, sqrt(MAX_BYTES / (maxOf(1, pixels) * 2f)))

    /** The tallest digits [p]'s template allows in its number area: give it to the model as digitH. */
    fun digitHeight(context: Context, p: PanelModel): Float {
        NumberRenderer.init(context)
        val (nw, nh) = PanelLayout.numberArea(p.w, p.h, p.wants)
        return NumberRenderer.maxDigitHeight(p.template, nw, nh, p.font).toInt().toFloat()
    }

    /**
     * One panel in a field; [band] true leaves the navigation banner's room under it; [tap] the whole field's
     * action, none in the profile editor's preview.
     */
    fun field(context: Context, p: PanelModel, band: Boolean, tap: PendingIntent? = null): RemoteViews {
        NumberRenderer.init(context)
        return RemoteViews(context.packageName, if (band) R.layout.kp_panel_field_band else R.layout.kp_panel_field).apply {
            setInt(R.id.kp_root, "setBackgroundColor", PanelInk(p.night).bg)
            setImageViewBitmap(R.id.kp_top, bitmap(p, scaleFor(p.w * p.h)))
            // Only with an action: a null one still makes the field clickable, and then it swallows the touch the
            // Karoo profile editor needs to replace or delete the field (17/12/2026)
            tap?.let { setOnClickPendingIntent(R.id.kp_root, it) }
        }
    }

    /** A page: one panel, or two one over the other with the separator line between them. */
    fun page(context: Context, panels: List<PanelModel>, band: Boolean, tap: PendingIntent? = null): RemoteViews {
        if (panels.size < 2) return field(context, panels.first(), band, tap)
        NumberRenderer.init(context)
        val (top, bottom) = panels
        val scale = scaleFor(top.w * top.h + bottom.w * bottom.h)
        val k = PanelInk(top.night)
        return RemoteViews(context.packageName, if (band) R.layout.kp_panel_page_band else R.layout.kp_panel_page).apply {
            // the banner band in the panels' colour, the line in the separator's (Antigravity, Stili 02)
            setInt(R.id.kp_root, "setBackgroundColor", k.bg)
            setInt(R.id.kp_gap, "setBackgroundColor", k.separator)
            setImageViewBitmap(R.id.kp_top, bitmap(top, scale))
            setImageViewBitmap(R.id.kp_bottom, bitmap(bottom, scale))
            // Only with an action: a null one still makes the field clickable, and then it swallows the touch the
            // Karoo profile editor needs to replace or delete the field (17/12/2026)
            tap?.let { setOnClickPendingIntent(R.id.kp_root, it) }
        }
    }
}
