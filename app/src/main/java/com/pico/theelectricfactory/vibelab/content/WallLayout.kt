package com.pico.theelectricfactory.vibelab.content

/** Gap between neighbouring cubes, as a fraction of a cube's size. */
internal const val CUBE_GAP_RATIO = 0.07f

/** Distance between the centres of neighbouring cubes, for cubes [cubeSize] wide. */
internal fun pitchFor(cubeSize: Float): Float = cubeSize * (1 + CUBE_GAP_RATIO)

/** Where a cube's centre sits relative to the middle of the wall, in meters. */
internal data class CellOffset(val x: Float, val y: Float)

/**
 * The centre of cube [index] on a wall of [rows] × [columns], measured from the wall's own centre.
 *
 * Cubes are numbered row by row from the top-left, the same order as `GameState.deck` and
 * `GameState.cards`. +X is right and +Y is up, so row 0 is the top row.
 */
internal fun cellOffset(index: Int, rows: Int, columns: Int, pitch: Float): CellOffset {
    require(index in 0 until rows * columns) { "index $index outside a ${rows}x$columns wall" }
    val row = index / columns
    val column = index % columns
    return CellOffset(
        x = (column - (columns - 1) / 2f) * pitch,
        y = ((rows - 1) / 2f - row) * pitch,
    )
}

/** Time between one diagonal of the wall and the next as it builds up or clears away. */
internal const val WAVE_STEP_SECONDS = 0.05f

/** How long a single cube takes to pop in, landing bounce included. */
internal const val CUBE_POP_SECONDS = 0.6f

/**
 * When cube [index] starts popping in or out, in seconds after the wave starts. The wave runs
 * diagonally from the top-left corner, so every cube on one diagonal moves together.
 */
internal fun waveDelaySeconds(index: Int, columns: Int): Float {
    val row = index / columns
    val column = index % columns
    return (row + column) * WAVE_STEP_SECONDS
}

/** How long a whole wave takes on a wall of [rows] × [columns], from the first cube to the last one settling. */
internal fun waveSeconds(rows: Int, columns: Int): Float =
    (rows - 1 + columns - 1) * WAVE_STEP_SECONDS + CUBE_POP_SECONDS
