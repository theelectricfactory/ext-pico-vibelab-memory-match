package com.pico.theelectricfactory.vibelab.content

import com.pico.theelectricfactory.vibelab.game.Phase

/**
 * How far the opening has got: the title alone in the middle, then the wall building up under it,
 * then everything else. It is only about the screen, not the rules, so it lives outside [Phase].
 */
internal enum class Intro { Title, Wall, Done }

/** Which parts of the scene are on show right now. The title is always up, so it is not here. */
internal data class Visible(
    val wall: Boolean,
    /** The wall at full strength. Behind the menu and the win panel it is dimmed instead. */
    val wallLit: Boolean,
    val menu: Boolean,
    val stats: Boolean,
    val win: Boolean,
)

/**
 * What the player sees for a given game [phase].
 *
 * Until [intro] is [Intro.Done] the game is in its menu phase but the menu does not show: first only
 * the title, then the wall building at full strength. Even then the menu waits for [menuReady]: the
 * wall must have finished building since the menu phase began, so the menu never comes in over a
 * wall still popping in (and the title gets its moment over the cubes first). Once up, the menu stays
 * while the player changes level, although that rebuilds the wall.
 *
 * [celebrating] is the pause after the last pair, before the win panel: the round still looks like a
 * round — wall lit, stats up — so the last match and the confetti can be seen.
 *
 * The wall is at full strength while it is the show — building in the intro, and during a round —
 * and dimmed whenever the menu or the win panel is, or is about to be, in front of it. Coming back to
 * the menu it dims straight away, before the menu is up, so there is no flash of a lit wall first.
 *
 * A [paused] round brings the menu panel up over the dimmed wall — showing the settings, or the
 * question before leaving the round — while the stats stay up beside it with the clock stopped.
 */
internal fun visibleFor(
    phase: Phase,
    intro: Intro,
    celebrating: Boolean,
    menuReady: Boolean,
    paused: Boolean = false,
): Visible {
    val wall = intro != Intro.Title
    val menuPhase = intro == Intro.Done && phase == Phase.Menu
    val menu = (menuPhase && menuReady) || paused
    val win = phase == Phase.Won && !celebrating
    return Visible(
        wall = wall,
        wallLit = wall && !menuPhase && !win && !paused,
        menu = menu,
        stats = phase == Phase.Playing || phase == Phase.Locked || (phase == Phase.Won && celebrating),
        win = win,
    )
}

/** What the title sits over: nothing yet, the wall, or the panel in front of the wall. */
internal enum class TitleAnchor { Centre, Wall, Menu, Win }

/**
 * The title always stays the same distance above the topmost thing in the scene: a panel when one is
 * up in front of the wall, otherwise the wall. The stats panel stands beside the wall, not over it,
 * so it does not count.
 */
internal fun titleAnchorFor(visible: Visible): TitleAnchor =
    when {
        visible.menu -> TitleAnchor.Menu
        visible.win -> TitleAnchor.Win
        visible.wall -> TitleAnchor.Wall
        else -> TitleAnchor.Centre
    }
