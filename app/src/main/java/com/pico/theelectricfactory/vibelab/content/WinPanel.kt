package com.pico.theelectricfactory.vibelab.content

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pico.theelectricfactory.vibelab.R
import com.pico.theelectricfactory.vibelab.game.Difficulty

/**
 * Shown over the wall when every pair is found: the final time, the best time for the level, and the
 * ways to carry on: again, back to the menu, or out of the game. A round that beat the best (or the
 * first win at a level) is tagged as a new record.
 */
@Composable
fun WinPanel(
    time: String,
    best: String,
    isNewRecord: Boolean,
    difficulty: Difficulty,
    onPlayAgain: () -> Unit,
    onGoToMenu: () -> Unit,
    onQuit: () -> Unit,
) {
    GlassPanel(horizontalAlignment = Alignment.CenterHorizontally, decoration = { WinBurst() }) {
        HeroSpace()
        WinTitle(text(R.string.win_title))
        WinSubtitle(text(R.string.win_subtitle, difficulty.pairs))
        StatTile(
            kind = StatKind.Result,
            value = time,
            badge = difficulty.label(),
            tag = if (isNewRecord) text(R.string.new_record) else null,
        )
        StatTile(kind = StatKind.Best, value = best, badge = difficulty.label())
        ActionButton(
            title = text(R.string.play_again_title),
            subtitle = text(R.string.play_again_subtitle, difficulty.label()),
            onClick = onPlayAgain,
        )
        ButtonRow {
            CompactButton(
                kind = ButtonKind.Secondary,
                title = text(R.string.go_to_menu_title),
                onClick = onGoToMenu,
                icon = R.drawable.ic_home,
                modifier = Modifier.weight(1f),
            )
            QuitButton(onClick = onQuit)
        }
    }
}
