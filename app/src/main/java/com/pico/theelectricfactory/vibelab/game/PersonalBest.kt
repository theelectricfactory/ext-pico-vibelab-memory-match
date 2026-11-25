package com.pico.theelectricfactory.vibelab.game

/** How a won round compares with the best time for its level. */
data class RoundResult(
    val timeMs: Long,
    /** The best time for the level, this round included. */
    val bestMs: Long,
    /** True when this round set [bestMs]: the first win at a level always does. */
    val isNewRecord: Boolean,
)

/**
 * Scores a round won in [timeMs] against [previousBestMs], the best time for its level before it, or
 * null if the level had never been won. Only a strictly faster time is a new record; matching the
 * best is not.
 */
fun scoreRound(timeMs: Long, previousBestMs: Long?): RoundResult {
    val isNewRecord = previousBestMs == null || timeMs < previousBestMs
    return RoundResult(
        timeMs = timeMs,
        bestMs = if (isNewRecord) timeMs else checkNotNull(previousBestMs),
        isNewRecord = isNewRecord,
    )
}
