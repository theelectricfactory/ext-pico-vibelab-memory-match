package com.pico.theelectricfactory.vibelab.content

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pico.theelectricfactory.vibelab.R
import com.pico.theelectricfactory.vibelab.game.isCombo

/**
 * The numbers of the round in progress, the settings (which pause it), and the way out of it. While pairs are being found in a row,
 * the pair count carries the combo.
 */
@Composable
fun StatsPanel(solvedPairs: Int, totalPairs: Int, streak: Int, time: String, onSettings: () -> Unit, onAbandon: () -> Unit) {
    GlassPanel(width = HUD_PANEL_WIDTH) {
        StatTile(
            kind = StatKind.Pairs,
            value = "$solvedPairs / $totalPairs",
            progress = if (totalPairs > 0) solvedPairs.toFloat() / totalPairs else 0f,
            tag = if (isCombo(streak)) text(R.string.combo_tag, streak) else null,
        )
        StatTile(kind = StatKind.Timer, value = time)
        ButtonRow {
            CompactButton(
                kind = ButtonKind.Secondary,
                title = text(R.string.settings_title),
                onClick = onSettings,
                icon = R.drawable.ic_settings,
                modifier = Modifier.weight(1f),
            )
            QuitButton(onClick = onAbandon)
        }
    }
}
