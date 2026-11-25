package com.pico.theelectricfactory.vibelab.content

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.pico.theelectricfactory.vibelab.R
import com.pico.theelectricfactory.vibelab.game.Difficulty

/*
 * The panels' language, switchable while the app runs.
 *
 * The strings live in the usual resources (res/values for English, res/values-zh for Chinese), but
 * they are not looked up in the device's locale: [Localized] looks them up in the language the player
 * picked. Changing it recomposes the panels in the new language at once — the activity is not
 * recreated, so the Stage, the wall and the round in progress are untouched.
 */

/** The language the panels below are shown in. [PanelStyle] reads it to pick the typeface. */
internal val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.English }

private val LocalUiResources = staticCompositionLocalOf<Resources?> { null }

/** Shows [content] in [language]: its strings, and the typeface that suits it. */
@Composable
internal fun Localized(language: AppLanguage, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val resources = remember(context, language) { context.resourcesIn(language) }
    CompositionLocalProvider(
        LocalAppLanguage provides language,
        LocalUiResources provides resources,
        content = content,
    )
}

/** The string [id] in the panels' language, with [args] filled in. */
@Composable
@ReadOnlyComposable
internal fun text(@StringRes id: Int, vararg args: Any): String {
    val resources = LocalUiResources.current ?: LocalContext.current.resources
    return resources.getString(id, *args)
}

/** The level's name, as the panels show it. */
@Composable
@ReadOnlyComposable
internal fun Difficulty.label(): String =
    text(
        when (this) {
            Difficulty.Easy -> R.string.difficulty_easy
            Difficulty.Medium -> R.string.difficulty_medium
            Difficulty.Hard -> R.string.difficulty_hard
        }
    )

private fun Context.resourcesIn(language: AppLanguage): Resources {
    val config = Configuration(resources.configuration).apply { setLocale(language.locale) }
    return createConfigurationContext(config).resources
}
