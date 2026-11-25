package com.pico.theelectricfactory.vibelab.content

import android.content.Context

/**
 * The player's settings, kept on the device between sessions: the language, the two volumes, the
 * backdrop, and whether they have already seen how to play.
 */
internal class Settings(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** The player's language choice, or null if they have never made one (the app then follows the device). */
    var language: AppLanguage?
        get() = AppLanguage.fromTag(prefs.getString(KEY_LANGUAGE, null))
        set(value) = prefs.edit().putString(KEY_LANGUAGE, value?.tag).apply()

    /** The music volume, from 0 to 1. */
    var musicVolume: Float
        get() = prefs.getFloat(KEY_MUSIC, DEFAULT_VOLUME)
        set(value) = prefs.edit().putFloat(KEY_MUSIC, value).apply()

    /** The sound-effects volume, from 0 to 1. */
    var effectsVolume: Float
        get() = prefs.getFloat(KEY_EFFECTS, DEFAULT_VOLUME)
        set(value) = prefs.edit().putFloat(KEY_EFFECTS, value).apply()

    /** Whether the gradient backdrop is on. It starts off, showing the room. */
    var background: Boolean
        get() = prefs.getBoolean(KEY_BACKGROUND, false)
        set(value) = prefs.edit().putBoolean(KEY_BACKGROUND, value).apply()

    /** Whether the how-to-play instructions have been shown once; the first launch shows them. */
    var seenHowToPlay: Boolean
        get() = prefs.getBoolean(KEY_HOW_TO, false)
        set(value) = prefs.edit().putBoolean(KEY_HOW_TO, value).apply()

    private companion object {
        // The language was the first setting, saved under this file and key; they stay, so the choice
        // players already made is kept.
        const val PREFS_NAME = "settings"
        const val KEY_LANGUAGE = "language"
        const val KEY_MUSIC = "music_volume"
        const val KEY_EFFECTS = "effects_volume"
        const val KEY_HOW_TO = "seen_how_to_play"
        const val KEY_BACKGROUND = "background"
        const val DEFAULT_VOLUME = 1f
    }
}
