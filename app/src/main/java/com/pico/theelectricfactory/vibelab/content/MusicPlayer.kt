package com.pico.theelectricfactory.vibelab.content

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import com.pico.theelectricfactory.vibelab.R
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * How loud the background music is at full music volume, so the game's sound effects stay on top of
 * it. The player's music setting scales it.
 */
private const val BACKGROUND_VOLUME = 0.35f

/** How long the background music takes to fade in once the intro has played. */
private const val BACKGROUND_FADE_IN_MS = 2_000L

/** How long one track overlaps the next as it fades out and the next fades in. */
private const val CROSSFADE_MS = 3_000L

/** How long the intro takes to fade out when it is cut short. */
private const val INTRO_FADE_OUT_MS = 400L
private const val FADE_STEP_MS = 50L

/** The background tracks, played one after the other, round and round. */
private val TRACKS = listOf(R.raw.music_1, R.raw.music_2, R.raw.music_3)

/**
 * The music: the intro sting that plays as the title appears, then the background tracks for the rest
 * of the session, one after another with a crossfade between them, starting from a random one so two
 * sessions do not open the same way. They are too long for a `SoundPool`, which [SoundPlayer] keeps
 * for the short effects, so each gets a [MediaPlayer].
 *
 * [volume] is the player's music setting, from 0 to 1. Call [pause] and [resume] as the app leaves and
 * comes back to the foreground, and [release] when done.
 */
internal class MusicPlayer(private val context: Context, private val scope: CoroutineScope) {
    private val intro = player(R.raw.intro)
    private var current: MediaPlayer? = null
    private var currentLevel = 0f
    private var next: MediaPlayer? = null
    private var nextLevel = 0f
    private var track = Random.nextInt(TRACKS.size)
    private var introLevel = 1f
    private var playlist: Job? = null
    private var introStarted = false
    private var started = false
    private var paused = false

    /** The player's music volume, from 0 to 1. Applies at once, to whatever is playing. */
    var volume: Float = 1f
        set(value) {
            val level = value.coerceIn(0f, 1f)
            if (level == field) return
            field = level
            applyVolumes()
        }

    /**
     * Plays the intro, and starts the background music, fading in, as the intro ends — or sooner, if
     * [endIntro] cuts it short.
     */
    fun playIntro() {
        intro.setOnCompletionListener { startBackground() }
        introStarted = true
        applyVolumes()
        intro.start()
    }

    /**
     * Ends the intro now, with a short fade, and brings the background music in. Does nothing once the
     * background has started.
     */
    fun endIntro() {
        if (started || !introStarted) return
        intro.setOnCompletionListener(null)
        startBackground()
        scope.launch {
            val steps = (INTRO_FADE_OUT_MS / FADE_STEP_MS).toInt()
            for (i in steps - 1 downTo 0) {
                delay(FADE_STEP_MS)
                introLevel = i.toFloat() / steps
                applyVolumes()
            }
            intro.pause()
        }
    }

    fun pause() {
        paused = true
        if (intro.isPlaying) intro.pause()
        current?.takeIf { it.isPlaying }?.pause()
        next?.takeIf { it.isPlaying }?.pause()
    }

    fun resume() {
        paused = false
        if (started) {
            current?.start()
            next?.start()
        } else if (introStarted) {
            // Left during the intro: finish it, and the background follows as usual.
            intro.start()
        }
    }

    fun release() {
        playlist?.cancel()
        intro.release()
        current?.release()
        next?.release()
        current = null
        next = null
    }

    /**
     * Starts the playlist: the first track fades in, and every track, as it nears its end, fades out
     * while the next one fades in over it.
     */
    private fun startBackground() {
        started = true
        playlist =
            scope.launch {
                val first = player(TRACKS[track])
                current = first
                currentLevel = 0f
                applyVolumes()
                if (!paused) first.start()
                fade(BACKGROUND_FADE_IN_MS) { currentLevel = it }
                while (isActive) {
                    delay(FADE_STEP_MS * 5)
                    val playing = current ?: break
                    if (paused || !playing.isPlaying) continue
                    if (playing.duration - playing.currentPosition > CROSSFADE_MS) continue
                    track = (track + 1) % TRACKS.size
                    val incoming = player(TRACKS[track])
                    next = incoming
                    nextLevel = 0f
                    applyVolumes()
                    incoming.start()
                    fade(CROSSFADE_MS) {
                        nextLevel = it
                        currentLevel = 1f - it
                    }
                    playing.release()
                    current = incoming
                    currentLevel = 1f
                    next = null
                    applyVolumes()
                }
            }
    }

    /** Runs [step] from 0 to 1 over [ms], a few times a second, reapplying the volumes each time. */
    private suspend fun fade(ms: Long, step: (Float) -> Unit) {
        val steps = (ms / FADE_STEP_MS).toInt()
        for (i in 1..steps) {
            delay(FADE_STEP_MS)
            step(i.toFloat() / steps)
            applyVolumes()
        }
    }

    private fun applyVolumes() {
        intro.level(introLevel * volume)
        current?.level(BACKGROUND_VOLUME * currentLevel * volume)
        next?.level(BACKGROUND_VOLUME * nextLevel * volume)
    }

    private fun MediaPlayer.level(value: Float) = setVolume(value, value)

    private fun player(resId: Int): MediaPlayer =
        MediaPlayer.create(
            context,
            resId,
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build(),
            context.getSystemService(AudioManager::class.java).generateAudioSessionId(),
        )
}
