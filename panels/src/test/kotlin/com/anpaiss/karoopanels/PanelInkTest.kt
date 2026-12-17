package com.anpaiss.karoopanels

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/** Words at least 4.5:1 on the panel and on the done part of a background panel, by day and by night (WCAG AA). */
class PanelInkTest {

    private fun lum(c: Int): Double {
        fun ch(v: Int) = (v / 255.0).let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * ch(c shr 16 and 0xFF) + 0.7152 * ch(c shr 8 and 0xFF) + 0.0722 * ch(c and 0xFF)
    }
    private fun ratio(a: Int, b: Int) = (maxOf(lum(a), lum(b)) + 0.05) / (minOf(lum(a), lum(b)) + 0.05)

    @Test fun `words keep their contrast on both fills`() {
        for (night in listOf(false, true)) {
            val k = PanelInk(night)
            for (fill in listOf(k.bg, k.done)) for ((name, ink) in listOf("text" to k.text, "soft" to k.soft, "word4" to k.word(4), "word5" to k.word(5)))
                assertTrue("night=$night $name ${"%.1f".format(ratio(ink, fill))}:1", ratio(ink, fill) >= 4.5)
        }
    }
}
