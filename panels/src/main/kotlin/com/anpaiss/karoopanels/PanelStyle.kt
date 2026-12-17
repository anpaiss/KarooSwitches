package com.anpaiss.karoopanels

import android.app.Service
import android.content.Context
import android.content.res.Configuration
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf

/**
 * The styles of the extensions that had none to choose before the panels (boschRange, BoschData, RideSafe…):
 * the two panel styles, the same names as everywhere, and the extension's own earlier look as Classic.
 * Saved by name: a later entry never changes what a rider chose.
 */
enum class PanelStyle(val label: String) {
    PANELS(PanelTheme.PANELS),
    BACKGROUND_PANEL(PanelTheme.BACKGROUND_PANEL),
    CLASSIC("Classic"),
    ;

    val isPanel: Boolean get() = this != CLASSIC
    /** Progress along the route as the panel's background instead of a bar. */
    val fill: Boolean get() = this == BACKGROUND_PANEL

    companion object {
        val DEFAULT = PANELS
        fun of(name: String?): PanelStyle = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/**
 * The Karoo's day or night, live: the extension sets it in onCreate and onConfigurationChanged. A view drawn
 * outside the extension (an app's preview with its own forced theme) reads its own context.
 */
object PanelNight {
    private val flow = MutableStateFlow<Boolean?>(null)

    fun set(c: Configuration) { flow.value = PanelTheme.isNight(c) }

    fun of(context: Context, preview: Boolean): Flow<Boolean> =
        if (preview || !inService(context) || flow.value == null) flowOf(PanelTheme.isNight(context.resources.configuration))
        else flow.filterNotNull()

    /** The extension itself, even wrapped (Antigravity, Stili 04); a preview's configuration context is not. */
    private fun inService(context: Context): Boolean {
        var c: Context? = context
        while (c is android.content.ContextWrapper) { if (c is Service) return true; c = c.baseContext }
        return false
    }
}
