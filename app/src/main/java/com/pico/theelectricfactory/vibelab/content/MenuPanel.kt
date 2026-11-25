package com.pico.theelectricfactory.vibelab.content

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pico.theelectricfactory.vibelab.R
import com.pico.theelectricfactory.vibelab.game.Difficulty

/** What the menu panel is showing: the menu itself, the settings, or how to play. */
internal enum class MenuScreen {
    Main,
    Settings,
    HowTo,
    /** Before closing the game from the menu. */
    ConfirmQuit,
    /** Before leaving a round for the menu; the round is paused meanwhile. */
    ConfirmLeave,
}

/**
 * Pick a difficulty and start. The current choice is highlighted, and the wall behind the panel
 * already shows that level, so changing it here changes the wall right away. Below the start button:
 * the settings, and the way out of the game.
 */
@Composable
internal fun MenuPanel(
    difficulty: Difficulty,
    onChooseDifficulty: (Difficulty) -> Unit,
    onStart: () -> Unit,
    onSettings: () -> Unit,
    onQuit: () -> Unit,
) {
    GlassPanel {
        PanelHeader(title = text(R.string.menu_title), subtitle = text(R.string.menu_subtitle))
        Difficulty.entries.forEach { level ->
            DifficultyCard(level = level, selected = level == difficulty, onClick = { onChooseDifficulty(level) })
        }
        PanelDivider()
        ActionButton(
            title = text(R.string.start_title),
            subtitle = text(R.string.start_subtitle, difficulty.label(), difficulty.pairs),
            onClick = onStart,
        )
        ButtonRow {
            CompactButton(
                kind = ButtonKind.Secondary,
                title = text(R.string.settings_title),
                onClick = onSettings,
                icon = R.drawable.ic_settings,
                modifier = Modifier.weight(1f),
            )
            QuitButton(onClick = onQuit)
        }
    }
}

/** The settings, in place of the menu: language and backdrop, the two volumes, how to play, and back. */
@Composable
internal fun SettingsPanel(
    language: AppLanguage,
    onChooseLanguage: (AppLanguage) -> Unit,
    background: Boolean,
    onBackground: (Boolean) -> Unit,
    musicVolume: Float,
    onMusicVolume: (Float) -> Unit,
    effectsVolume: Float,
    onEffectsVolume: (Float) -> Unit,
    onHowToPlay: () -> Unit,
    onBack: () -> Unit,
    paused: Boolean = false,
) {
    GlassPanel {
        PanelHeader(
            title = text(R.string.settings_title),
            subtitle = if (paused) text(R.string.settings_paused) else null,
        )
        SettingsRow {
            SettingCell(text(R.string.settings_language)) { LanguageToggle(selected = language, onSelect = onChooseLanguage) }
            SettingCell(text(R.string.settings_background)) { OnOffToggle(on = background, onChange = onBackground) }
        }
        SettingLabel(text(R.string.settings_music))
        VolumeControl(level = musicVolume, onChange = onMusicVolume)
        SettingLabel(text(R.string.settings_effects))
        VolumeControl(level = effectsVolume, onChange = onEffectsVolume)
        PanelDivider()
        ButtonRow {
            CompactButton(
                kind = ButtonKind.Secondary,
                title = text(R.string.how_to_title),
                onClick = onHowToPlay,
                icon = R.drawable.ic_cards,
                modifier = Modifier.weight(1f),
            )
            CompactButton(
                kind = ButtonKind.Secondary,
                title = text(R.string.back_title),
                onClick = onBack,
                icon = R.drawable.ic_back,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * How to play, in place of the menu: shown by itself the first time the game opens, and again from
 * the settings.
 */
@Composable
internal fun HowToPlayPanel(onDone: () -> Unit) {
    GlassPanel {
        PanelHeader(title = text(R.string.how_to_title))
        listOf(
                R.string.how_to_step_1,
                R.string.how_to_step_2,
                R.string.how_to_step_3,
                R.string.how_to_step_4,
            )
            .forEachIndexed { i, step -> HowToStep(number = i + 1, text = text(step)) }
        PanelDivider()
        ActionButton(
            title = text(R.string.how_to_done_title),
            subtitle = text(R.string.how_to_done_subtitle),
            onClick = onDone,
        )
    }
}

/**
 * The question before quitting: carrying on is the main action, so a stray tap on Quit never ends
 * anything by itself. [leavingRound] asks about leaving the round in progress; otherwise about closing
 * the game.
 */
@Composable
internal fun ConfirmQuitPanel(leavingRound: Boolean, onStay: () -> Unit, onQuit: () -> Unit) {
    GlassPanel {
        PanelHeader(
            title = text(if (leavingRound) R.string.confirm_leave_title else R.string.confirm_quit_title),
            subtitle = text(if (leavingRound) R.string.confirm_leave_subtitle else R.string.confirm_quit_subtitle),
        )
        PanelDivider()
        ActionButton(
            title = text(R.string.keep_playing_title),
            subtitle = text(R.string.keep_playing_subtitle),
            onClick = onStay,
        )
        ButtonRow { QuitButton(onClick = onQuit) }
    }
}

/** Closes the game: a quiet button beside another in a [ButtonRow]. */
@Composable
internal fun RowScope.QuitButton(onClick: () -> Unit) {
    CompactButton(
        kind = ButtonKind.Danger,
        title = text(R.string.quit_title),
        onClick = onClick,
        modifier = Modifier.weight(1f),
    )
}
