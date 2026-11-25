package com.pico.theelectricfactory.vibelab.content

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pico.theelectricfactory.vibelab.game.Difficulty
import com.pico.theelectricfactory.vibelab.game.GameState
import com.pico.theelectricfactory.vibelab.game.MemoryGame

/**
 * Puts [MemoryGame] on the clock and makes its state observable by Compose.
 *
 * The rules are pure and take the time as an argument; this is the one place that reads the real
 * clock. Every action runs the rule, then publishes the new [state] so whatever reads it — the wall,
 * the panels — recomposes.
 */
internal class GameController(private val game: MemoryGame = MemoryGame()) {
    var state: GameState by mutableStateOf(game.state)
        private set

    fun now(): Long = SystemClock.elapsedRealtime()

    fun chooseDifficulty(difficulty: Difficulty) = update { it.chooseDifficulty(difficulty) }

    /**
     * Starts a round whose clock starts [clockDelayMs] from now, so the time the wall takes to build
     * does not count. Until then the timer reads zero.
     */
    fun start(clockDelayMs: Long = 0) = update { it.start(now() + clockDelayMs) }

    fun select(index: Int) = update { it.select(index, now()) }

    /** Lets the lock after a miss end. Call it once the lock's time is up. */
    fun tick() = update { it.tick(now()) }

    /** Stops the round's clock and its taps, for the settings or the question before leaving. */
    fun pause() = update { it.pause(now()) }

    fun resume() = update { it.resume(now()) }

    fun backToMenu() = update { it.backToMenu() }

    /** Replays the level; see [start] for [clockDelayMs]. */
    fun playAgain(clockDelayMs: Long = 0) = update { it.playAgain(now() + clockDelayMs) }

    private inline fun update(action: (MemoryGame) -> Unit) {
        action(game)
        state = game.state
    }
}
