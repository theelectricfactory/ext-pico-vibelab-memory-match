package com.pico.theelectricfactory.vibelab.content

import android.content.Context
import com.pico.theelectricfactory.vibelab.game.Difficulty

/** The best time for each level, kept on the device between sessions. */
internal class BestTimes(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** The best time for [level] in milliseconds, or null if it has never been won. */
    fun get(level: Difficulty): Long? = prefs.getLong(key(level), NONE).takeIf { it != NONE }

    fun set(level: Difficulty, timeMs: Long) {
        prefs.edit().putLong(key(level), timeMs).apply()
    }

    private fun key(level: Difficulty) = "best_ms_${level.name}"

    private companion object {
        const val PREFS_NAME = "best_times"
        const val NONE = -1L
    }
}
