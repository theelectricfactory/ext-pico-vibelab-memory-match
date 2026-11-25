package com.pico.theelectricfactory.vibelab.game

import kotlin.random.Random

/** Where the game is: the menu, a round in progress, the pause after a miss, or the end screen. */
enum class Phase { Menu, Playing, Locked, Won }

/**
 * One cube. A [Covered] cube hides its object; tapping it makes it [Revealed] (the cube disappears
 * and the object shows). A [Solved] cube stays revealed for the rest of the round.
 */
enum class CardState { Covered, Revealed, Solved }

/** Everything the UI needs to draw the game. Immutable: [MemoryGame] swaps in a new one per action. */
data class GameState(
    val phase: Phase = Phase.Menu,
    val difficulty: Difficulty = Difficulty.Easy,
    /** The object id under each cube, by position. Empty until a round starts. */
    val deck: List<Int> = emptyList(),
    val cards: List<CardState> = emptyList(),
    val solvedPairs: Int = 0,
    /**
     * Pairs found in a row, without a miss in between: 1 after any match, 2 and up is a combo. Back to 0
     * on a miss and on every new deal.
     */
    val streak: Int = 0,
    val startedAtMs: Long = 0,
    val finishedAtMs: Long = 0,
    val lockedUntilMs: Long = 0,
    /** When the round was paused, or 0 while it runs. A paused round's clock stands still. */
    val pausedAtMs: Long = 0,
) {
    val isPaused: Boolean
        get() = pausedAtMs != 0L

    val totalPairs: Int
        get() = difficulty.pairs

    /** Time on the clock: runs while playing, freezes on the win, zero outside a round. */
    fun elapsedMs(nowMs: Long): Long =
        when (phase) {
            Phase.Menu -> 0
            Phase.Playing,
            Phase.Locked -> ((if (isPaused) pausedAtMs else nowMs) - startedAtMs).coerceAtLeast(0)
            Phase.Won -> finishedAtMs - startedAtMs
        }
}

/** Whether [streak] pairs in a row count as a combo: a second match in a row and every one after. */
fun isCombo(streak: Int): Boolean = streak >= 2

/**
 * How long two mismatched cubes stay revealed before covering up again. It includes the second cube's
 * reveal animation, so the pair is on show for a little less than this.
 */
const val LOCK_MS = 1_400L

/**
 * The rules of Memory Match, with no SDK or UI in it.
 *
 * Time is always passed in (`nowMs`), never read from a clock, so the rules do not depend on real
 * time. The UI drives it: it calls [select] on a tap and [tick] regularly so the lock after a miss
 * can end.
 *
 * Flow: [Phase.Menu] → [start] → [Phase.Playing] → two mismatched cubes → [Phase.Locked] (taps are
 * ignored) → [tick] after [LOCK_MS] → back to Playing → the last pair → [Phase.Won]. [backToMenu]
 * leaves any round and drops its progress; [playAgain] restarts a won round at the same level.
 */
class MemoryGame(
    private val objectIds: List<Int> = List(OBJECT_COUNT) { it },
    private val random: Random = Random.Default,
) {
    var state: GameState = GameState()
        private set

    /** Picks the level whose wall is shown. Only possible in the menu: the level locks on start. */
    fun chooseDifficulty(difficulty: Difficulty) {
        if (state.phase != Phase.Menu) return
        state = state.copy(difficulty = difficulty)
    }

    /** Menu → Playing: deals a new wall for the chosen level and starts the clock. */
    fun start(nowMs: Long) {
        if (state.phase != Phase.Menu) return
        deal(state.difficulty, nowMs)
    }

    /** Taps the cube at [index]. Ignored unless a round is running and that cube is covered. */
    fun select(index: Int, nowMs: Long) {
        val s = state
        if (s.phase != Phase.Playing || s.isPaused) return
        if (index !in s.cards.indices || s.cards[index] != CardState.Covered) return

        val cards = s.cards.toMutableList()
        cards[index] = CardState.Revealed

        val firstOpen = s.cards.indexOf(CardState.Revealed)
        if (firstOpen == -1) {
            // First cube of an attempt: just leave it revealed.
            state = s.copy(cards = cards)
            return
        }

        if (s.deck[firstOpen] == s.deck[index]) {
            cards[firstOpen] = CardState.Solved
            cards[index] = CardState.Solved
            val solved = s.solvedPairs + 1
            state =
                if (solved == s.totalPairs) {
                    s.copy(
                        phase = Phase.Won,
                        cards = cards,
                        solvedPairs = solved,
                        streak = s.streak + 1,
                        finishedAtMs = nowMs,
                    )
                } else {
                    s.copy(cards = cards, solvedPairs = solved, streak = s.streak + 1)
                }
        } else {
            state = s.copy(phase = Phase.Locked, cards = cards, streak = 0, lockedUntilMs = nowMs + LOCK_MS)
        }
    }

    /** Ends the lock after a miss: covers the two revealed cubes and goes back to playing. */
    fun tick(nowMs: Long) {
        val s = state
        if (s.phase != Phase.Locked || s.isPaused || nowMs < s.lockedUntilMs) return
        state =
            s.copy(
                phase = Phase.Playing,
                cards = s.cards.map { if (it == CardState.Revealed) CardState.Covered else it },
            )
    }

    /**
     * Stops the clock of the round in progress, for the settings or the question before leaving it.
     * Taps are ignored until [resume].
     */
    fun pause(nowMs: Long) {
        val s = state
        if ((s.phase != Phase.Playing && s.phase != Phase.Locked) || s.isPaused) return
        state = s.copy(pausedAtMs = nowMs.coerceAtLeast(1))
    }

    /**
     * Restarts the clock where it stopped: the paused time does not count. A miss whose lock ran out
     * during the pause is uncovered by the next [tick].
     */
    fun resume(nowMs: Long) {
        val s = state
        if (!s.isPaused) return
        state = s.copy(startedAtMs = s.startedAtMs + (nowMs - s.pausedAtMs).coerceAtLeast(0), pausedAtMs = 0)
    }

    /** Leaves a round (abandoning it, or from the win screen) for the menu. Keeps the chosen level. */
    fun backToMenu() {
        if (state.phase == Phase.Menu) return
        state = GameState(difficulty = state.difficulty)
    }

    /** Win screen → a fresh round at the same level. */
    fun playAgain(nowMs: Long) {
        if (state.phase != Phase.Won) return
        deal(state.difficulty, nowMs)
    }

    private fun deal(difficulty: Difficulty, nowMs: Long) {
        state =
            GameState(
                phase = Phase.Playing,
                difficulty = difficulty,
                deck = buildDeck(difficulty, objectIds, random),
                cards = List(difficulty.cardCount) { CardState.Covered },
                startedAtMs = nowMs,
            )
    }
}
