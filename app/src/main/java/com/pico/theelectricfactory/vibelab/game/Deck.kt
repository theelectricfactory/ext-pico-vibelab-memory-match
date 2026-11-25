package com.pico.theelectricfactory.vibelab.game

import kotlin.random.Random

/**
 * Builds the shuffled wall for [difficulty]: the object id hidden under each cube, by position.
 *
 * Takes [Difficulty.pairs] distinct ids out of [objectIds] and puts each one under exactly two
 * cubes, so an object never shows up in more than one pair. [random] can be passed in to pin
 * the shuffle.
 */
fun buildDeck(difficulty: Difficulty, objectIds: List<Int>, random: Random = Random.Default): List<Int> {
    require(objectIds.distinct().size >= difficulty.pairs) {
        "${difficulty.name} needs ${difficulty.pairs} distinct objects, got ${objectIds.distinct().size}"
    }
    val chosen = objectIds.distinct().shuffled(random).take(difficulty.pairs)
    return (chosen + chosen).shuffled(random)
}
