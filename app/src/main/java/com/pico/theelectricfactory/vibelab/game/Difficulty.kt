package com.pico.theelectricfactory.vibelab.game

/**
 * The three levels. The only thing that varies between them is the size of the wall of cubes.
 *
 * Every pair has its own object, so a level needs [pairs] distinct objects, and the biggest level
 * sets how many the app must have: [OBJECT_COUNT].
 */
enum class Difficulty(val pairs: Int, val rows: Int, val columns: Int) {
    Easy(pairs = 6, rows = 3, columns = 4),
    Medium(pairs = 10, rows = 4, columns = 5),
    Hard(pairs = 18, rows = 6, columns = 6);

    /** Two cubes per pair; always equal to `rows * columns`. */
    val cardCount: Int
        get() = pairs * 2
}

/** Distinct hidden objects the app needs: one per pair of the biggest level. */
val OBJECT_COUNT: Int = Difficulty.entries.maxOf { it.pairs }
