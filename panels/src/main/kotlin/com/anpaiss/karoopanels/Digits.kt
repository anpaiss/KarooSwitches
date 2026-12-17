package com.anpaiss.karoopanels

/** How a number sits in its area. */
enum class Align { LEFT, CENTER, RIGHT }

/**
 * The numbers' typeface. Barlow Condensed (OFL, assets/kp_OFL-BarlowCondensed.txt) gives digits ~36 % taller than
 * the Karoo's own IBM Plex in a half page row, where the width is the limit (BigFields, 25/09).
 */
enum class NumberFont(val label: String) {
    CONDENSED("Condensed (Barlow)"),
    KAROO("Karoo"),
    ;

    companion object {
        val DEFAULT = CONDENSED
    }
}

/** The digits' geometry: on their true outline, not the text line (BigFields' CellGeometry, first test 25/09). */
object DigitFit {

    /** Share of the area's width and height the digits may take. */
    const val FILL_W = 0.96f
    const val FILL_H = 0.86f

    /**
     * The tallest digits for the template to fit the area. [tplW]/[tplH] the template's outline and [digitH] one
     * digit's height, all measured at the same reference size.
     */
    fun maxDigitHeight(tplW: Float, tplH: Float, digitH: Float, areaW: Int, areaH: Int): Float {
        if (tplW <= 0f || tplH <= 0f || digitH <= 0f) return 0f
        return digitH * minOf(areaW * FILL_W / tplW, areaH * FILL_H / tplH)
    }
}
