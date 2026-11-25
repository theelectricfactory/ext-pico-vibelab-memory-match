package com.pico.theelectricfactory.vibelab.content

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.pico.theelectricfactory.vibelab.R

/** How much higher the pair sound plays for each pair of a combo, and the most it goes up. */
private const val COMBO_PITCH_STEP = 0.06f
private const val COMBO_PITCH_MAX = 1.5f

/**
 * Plays the game's short sound effects: a pair, a miss, and the win as its panel comes up. [SoundPool]
 * suits short, low-latency clips; the clips load in the background, so a play right after creation may
 * be silent. [volume] is the player's effects setting, from 0 to 1. Call [release] when done.
 */
internal class SoundPlayer(context: Context) {
    private val pool =
        SoundPool.Builder()
            .setMaxStreams(3)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
    private val success = pool.load(context, R.raw.success, 1)
    private val failure = pool.load(context, R.raw.failure, 1)
    private val win = pool.load(context, R.raw.win, 1)

    /** The player's effects volume, from 0 to 1. Applies to the next sound played. */
    var volume: Float = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
        }

    /**
     * The pair sound. [streak] is how many pairs in a row this one makes: from the second on, each
     * plays a little higher, so a combo climbs.
     */
    fun playSuccess(streak: Int = 1) =
        play(success, rate = (1f + COMBO_PITCH_STEP * (streak - 1).coerceAtLeast(0)).coerceAtMost(COMBO_PITCH_MAX))

    fun playFailure() = play(failure)

    fun playWin() = play(win)

    fun release() = pool.release()

    private fun play(soundId: Int, rate: Float = 1f) {
        if (volume <= 0f) return
        pool.play(soundId, volume, volume, 1, 0, rate)
    }
}
