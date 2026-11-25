package com.pico.theelectricfactory.vibelab.content

/**
 * The name of the group in the Spatial Editor scene that holds the objects, and the names of the
 * nodes inside it, one per object. Runtime code finds them by these names, so renaming one in the
 * Editor breaks the wall.
 *
 * The position in this list is the object's id: the deck deals ids `0 until OBJECT_COUNT`, and id N is
 * the Nth name here. Order does not matter beyond that, but the list must have exactly
 * `OBJECT_COUNT` distinct names.
 */
internal const val OBJECTS_GROUP = "Objects"

internal val OBJECT_NODE_NAMES =
    listOf(
        "watermelon",
        "strawberry",
        "raspberry",
        "pretzel",
        "pear",
        "peach",
        "orange",
        "mango",
        "loaf",
        "lemon",
        "grapes",
        "croissant",
        "cinnamon",
        "cherries",
        "bread",
        "braidedBun",
        "apple",
        "banana",
    )
