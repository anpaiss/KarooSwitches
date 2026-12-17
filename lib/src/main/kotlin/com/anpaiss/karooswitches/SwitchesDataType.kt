package com.anpaiss.karooswitches

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.anpaiss.karoopanels.Align
import com.anpaiss.karoopanels.NumberFont
import com.anpaiss.karoopanels.PanelLayout
import com.anpaiss.karoopanels.PanelModel
import com.anpaiss.karoopanels.PanelNight
import com.anpaiss.karoopanels.PanelTheme
import com.anpaiss.karoopanels.PanelView
import io.hammerhead.karooext.extension.DataTypeImpl
import io.hammerhead.karooext.internal.ViewEmitter
import io.hammerhead.karooext.models.UpdateGraphicConfig
import io.hammerhead.karooext.models.ViewConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The "Switches" data field: the host's name on top, the state of its own
 * switch below (green ON / red OFF; a [TimeReceiver] shows its time while ON), a tap
 * anywhere opens [SwitchesPopup] with the switches of every installed extension.
 *
 * The host declares it in extension_info.xml with typeId "switches" and adds
 * `SwitchesDataType(extension)` to its `types`.
 */
class SwitchesDataType(extension: String) : DataTypeImpl(extension, "switches") {

    override fun startView(context: Context, config: ViewConfig, emitter: ViewEmitter) {
        // In the profile editor the tap must stay with the Karoo (it opens "change this field"):
        // a clickable field there could never be replaced or removed (Andrea, 25/10).
        val tap = if (config.preview) null else PendingIntent.getBroadcast(
            context, 0,
            Intent(context, OpenSwitchesReceiver::class.java).setAction(OpenSwitchesReceiver.ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val appName = context.applicationInfo.loadLabel(context.packageManager).toString().uppercase()
        val (w, h) = config.viewSize
        /**
         * The panels' look, the same in every extension of ours (Andrea 17/12/2026, "stili COERENTI"): white by day,
         * black at night as the Karoo; ON a green edge, OFF red, a warning orange, an unknown state grey.
         */
        var night = PanelTheme.isNight(context.resources.configuration)
        fun show(caption: String, text: String, zone: Int?, missing: Boolean = false) {
            val m = PanelModel(w = w, h = h, wants = PanelLayout.Wants(side = false, bar = false, graph = false),
                title = caption, text = text, template = "OFF", align = Align.CENTER, font = NumberFont.CONDENSED,
                digitH = 0f, textZone = zone, missing = missing, side = emptyList(), bar = null, graph = null, edge = zone,
                split = null, night = night)
            emitter.updateView(PanelView.field(context, m.copy(digitH = PanelView.digitHeight(context, m)), band = false, tap = tap))
        }
        val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
        scope.launch {
            emitter.onNext(UpdateGraphicConfig(showHeader = false))
            // a switch changed, or the day turned to night (the host sets PanelNight, Antigravity Stili 05)
            kotlinx.coroutines.flow.combine(Switches.changes, PanelNight.of(context, config.preview)) { _, n -> n }.collect { n ->
                night = n
                val own = SwitchesClient.own(context)
                when {
                    !Settings.canDrawOverlays(context) -> show(appName, "ALLOW OVERLAY", 4)
                    own == null -> show(appName, "SWITCHES", null)
                    own.isTime -> SwitchesClient.sendTime(context, own, Switches.OP_GET) { state ->
                        if (!scope.isActive) return@sendTime
                        // "BETTERETA · MTA", not "BETTERETA": OFF under the bare app name read as the app being off
                        val caption = "$appName · ${own.label.uppercase()}"
                        when {
                            state == null -> show(caption, "?", null, missing = true)
                            !state.on -> show(caption, "OFF", 5)
                            state.text.isEmpty() -> show(caption, "--:--", null, missing = true)
                            else -> show(caption, state.text, null)
                        }
                    }
                    else -> SwitchesClient.send(context, own, Switches.OP_GET) { on ->
                        // The answer comes through the main Handler, possibly after the field was removed
                        if (!scope.isActive) return@send
                        when (on) { true -> show(appName, "ON", 3); false -> show(appName, "OFF", 5); null -> show(appName, "?", null, missing = true) }
                    }
                }
            }
        }
        emitter.setCancellable { scope.cancel() }
    }
}
