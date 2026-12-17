package com.anpaiss.karoopanels

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What each cell gets (moved from BigFields' PanelTest, 17/12/2026). */
class PanelLayoutTest {

    private val all = PanelLayout.Wants(side = true, bar = true, graph = true)

    @Test fun `a half cell keeps its whole width for the number`() {
        val b = PanelLayout.boxes(240, 200, all)
        assertNull(b.side)
        assertNull(b.graph)
        assertNotNull(b.low)
        assertTrue(b.number.w >= 240 - 2 * PanelLayout.PAD - 1)
    }

    @Test fun `a low wide cell has the values beside but no bar and no graph`() {
        val b = PanelLayout.boxes(478, 126, all)
        assertNotNull(b.side); assertNull(b.bar); assertNull(b.graph)
    }

    @Test fun `half a page gets everything and the number keeps a good height`() {
        val b = PanelLayout.boxes(478, 330, all)
        assertNotNull(b.side); assertNotNull(b.bar); assertNotNull(b.graph)
        assertTrue("number ${b.number.h}", b.number.h >= 100f)
        assertTrue("graph ${b.graph!!.h}", b.graph!!.h >= 70f)
    }

    @Test fun `boxes stay inside the cell and do not overlap`() {
        for ((w, h) in listOf(238 to 126, 238 to 148, 238 to 202, 238 to 309, 478 to 126, 478 to 154, 478 to 212,
                478 to 309, 478 to 405, 478 to 642, 240 to 64)) {
            for (wants in listOf(all, all.copy(graph = false), all.copy(side = false), PanelLayout.Wants(false, false, false, edge = true, split = true))) {
                val b = PanelLayout.boxes(w, h, wants)
                val parts = listOfNotNull(b.number, b.low, b.bar, b.graph)
                for (p in parts + listOfNotNull(b.side, b.split)) assertTrue("$w x $h $wants: $p", p.l >= 0 && p.r <= w && p.t >= 0 && p.b <= h + 0.01f)
                for (i in parts.indices) for (j in i + 1 until parts.size)
                    assertTrue("$w x $h $wants overlap ${parts[i]} ${parts[j]}", parts[i].b <= parts[j].t + 0.01f)
            }
        }
    }
}
