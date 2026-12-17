package com.anpaiss.karoopanels

import android.content.res.Configuration

/** What every extension of ours shares about the panels' look (Andrea 17/12/2026: "stili COERENTI"). */
object PanelTheme {

    /** The two styles' names, the same in every app's style list. */
    const val PANELS = "Panels"
    const val BACKGROUND_PANEL = "Background panel"

    /**
     * Night when the Karoo says night, and only then: the same rule as res/values-night, so the panels match the
     * native fields and the extensions drawn from XML (UNDEFINED, as on a Karoo 2, is day; Antigravity, Stili 02).
     */
    fun isNight(c: Configuration): Boolean =
        c.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
}
