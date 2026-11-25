package com.pico.theelectricfactory.vibelab.content

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.content.SpatialViewAttachments
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.theelectricfactory.vibelab.R
import com.pico.theelectricfactory.vibelab.game.CardState
import com.pico.theelectricfactory.vibelab.game.Phase
import com.pico.theelectricfactory.vibelab.game.RoundResult
import com.pico.theelectricfactory.vibelab.game.isCombo
import com.pico.theelectricfactory.vibelab.game.scoreRound
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The app's only content: the title, the wall of cubes and the panels, in full space, all on one
 * board (see Board.kt) floating in front of the player.
 *
 * A Stage has no boundary, so nothing here is ever clipped. Its coordinate origin is re-anchored each
 * time the Stage opens: the centre sits at the user's feet, +Y is up, and **−Z is the direction the
 * user was facing**. The board's root is placed in those coordinates; everything on the board is
 * placed in meters from the board's base.
 *
 * State lives in [GameController] and the panels stay stateless. What shows when is decided by
 * [visibleFor], and where the title goes by [titleAnchorFor]. The wall is event-driven — it only
 * changes on a tap or a state change, never per frame — so it is synced from the `update` block,
 * which only starts its animations; the engine plays them.
 *
 * The choreography, all of it screen-only (the rules know nothing about it):
 * - **Opening**: the title pops in alone in the middle, then bounces up as the wall builds under it
 *   corner to corner; once the wall has finished, the menu slides up (the first time, showing how to
 *   play), the wall dims behind it and the title settles on top.
 * - **Start / Play again**: the panel goes, the wall clears and builds again with the new deal, the
 *   title moves over the wall and the stats slide in. The clock starts once the wall is built.
 * - **Pairs**: pairs in a row are combos, with a burst of stars, a higher sound and more sparkles
 *   each time.
 * - **Win**: the last pair's match, then a short celebration with confetti, and only then the win
 *   panel, with the title settling over it.
 *
 * The title always stays the same distance above the topmost thing on the board, and bounces into
 * place whenever that changes.
 */
@Composable
fun FullSpaceStage() {
    val controller = remember { GameController() }
    val scope = rememberCoroutineScope()
    var stage by remember { mutableStateOf<StageEntities?>(null) }
    var intro by remember { mutableStateOf(Intro.Title) }
    var nowMs by remember { mutableLongStateOf(controller.now()) }
    val context = LocalContext.current
    val bestTimes = remember { BestTimes(context) }
    var result by remember { mutableStateOf<RoundResult?>(null) }
    // The round whose celebration is over, by its finish time.
    var celebratedRound by remember { mutableLongStateOf(-1L) }
    val navigator = LocalSpatialNavigator.current

    // The player's settings. The language starts as their saved choice, or the device's language the
    // first time; every change applies at once and is saved.
    val settings = remember { Settings(context) }
    var language by remember {
        mutableStateOf(startingLanguage(settings.language, context.resources.configuration.locales[0].language))
    }
    var musicVolume by remember { mutableFloatStateOf(settings.musicVolume) }
    var effectsVolume by remember { mutableFloatStateOf(settings.effectsVolume) }
    // The gradient backdrop starts off; the player turns it on in Settings.
    var backgroundOn by remember { mutableStateOf(settings.background) }
    // The first time the game opens, the menu panel shows how to play before anything else.
    var menuScreen by remember { mutableStateOf(if (settings.seenHowToPlay) MenuScreen.Main else MenuScreen.HowTo) }

    // Panels are authored in dp but placed in meters: let the converter size the gaps rather than
    // eyeballing them. The panels wrap their content, so their heights are measured.
    val converter = LocalPhysicalLengthConverter.current
    val density = LocalDensity.current
    fun meters(dp: Dp) = converter.dpToLength(dp, LengthUnit.Meters)
    val panelHalfWidth = meters(HUD_PANEL_WIDTH / 2)
    val logoHalfHeight = meters(LOGO_HEIGHT / 2)
    var menuHeight by remember { mutableStateOf(0.dp) }
    var winHeight by remember { mutableStateOf(0.dp) }
    var statsHeight by remember { mutableStateOf(0.dp) }

    val state = controller.state
    val celebrating = state.phase == Phase.Won && celebratedRound != state.finishedAtMs
    // The menu comes in only once the wall has finished building, then stays while the player
    // changes level.
    var menuReady by remember { mutableStateOf(false) }
    val wallSettled = stage?.wall?.isSettledFor(state) == true
    LaunchedEffect(state.phase, intro, wallSettled) {
        when {
            state.phase != Phase.Menu -> menuReady = false
            intro == Intro.Done && wallSettled -> menuReady = true
        }
    }
    val visible = visibleFor(state.phase, intro, celebrating, menuReady, paused = state.isPaused)
    // A panel stays enabled while it fades out; `visible` only says what it is fading towards.
    val menuOn = rememberStillOn(visible.menu)
    val statsOn = rememberStillOn(visible.stats)
    val winOn = rememberStillOn(visible.win)
    val wallOpacity = remember { Animatable(1f) }
    // The win panel asks before closing the game, in place of its own content.
    var winConfirmQuit by remember { mutableStateOf(false) }
    LaunchedEffect(visible.win) { if (visible.win) winConfirmQuit = false }

    // Once the menu panel has faded out, the screens that only make sense where it was opened — the
    // question before quitting, the settings opened mid-round — give way to the menu itself, so the
    // panel never comes back on them. How to play stays: the first launch opens on it before the menu
    // is up.
    LaunchedEffect(visible.menu) {
        if (!visible.menu) {
            delay(PANEL_FADE_MS.toLong())
            if (menuScreen != MenuScreen.HowTo) menuScreen = MenuScreen.Main
        }
    }

    // --- The board's layout, in meters from its base -------------------------------------------

    val layout =
        stage?.let { entities ->
            boardLayout(
                wallCentre = entities.wall.centreFor(state.difficulty),
                wallHalfHeight = entities.wall.halfHeight(state.difficulty),
                wallMaxHalfWidth = entities.wall.maxHalfWidth,
                menuHeight = meters(menuHeight),
                winHeight = meters(winHeight),
                statsHeight = meters(statsHeight),
                statsHalfWidth = panelHalfWidth,
            )
        }

    // Behind the menu or the win panel the cubes would just compete with it, so they are dimmed
    // there. The wall is a 3D entity, so its opacity is driven here, over the same time as the panels'
    // fade.
    LaunchedEffect(stage, visible.wallLit) {
        val opacity =
            stage?.wall?.root?.components?.get(OpacityControllerComponent::class.java)
                ?: return@LaunchedEffect
        wallOpacity.animateTo(if (visible.wallLit) 1f else WALL_DIMMED_OPACITY, tween(PANEL_FADE_MS)) {
            opacity.opacity = value
        }
    }

    // --- Sound ---------------------------------------------------------------------------------

    // Each player starts at the saved volume; a change in Settings is applied to it right there, in
    // the control's callback.
    val sounds = remember { SoundPlayer(context).apply { volume = settings.effectsVolume } }
    DisposableEffect(sounds) { onDispose { sounds.release() } }

    // The music: the intro as the title appears, until the menu comes up, then the background
    // tracks. It stops while the app is in the background and picks up again when it comes back.
    val music = remember { MusicPlayer(context, scope).apply { volume = settings.musicVolume } }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(music, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> music.pause()
                Lifecycle.Event.ON_RESUME -> music.resume()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            music.release()
        }
    }

    // The intro's music ends as the menu first comes up, and the background music takes over.
    LaunchedEffect(visible.menu) {
        if (visible.menu) music.endIntro()
    }

    // The win panel comes up with its own fanfare.
    LaunchedEffect(visible.win) {
        if (visible.win) sounds.playWin()
    }

    // --- Pairs and combos ----------------------------------------------------------------------

    // The cubes already solved, to tell which pair a new match is.
    val celebratedCubes = remember { mutableSetOf<Int>() }

    // A solved pair — the last one included, so finishing the game plays it too — sounds success as
    // the match animation starts. In a combo the sound climbs and a burst of stars, one per pair in
    // the row, rises out of the pair. Restarting resets the count to 0, which the guard skips.
    LaunchedEffect(state.solvedPairs) {
        if (state.solvedPairs == 0) {
            celebratedCubes.clear()
            return@LaunchedEffect
        }
        val streak = state.streak
        val level = state.difficulty
        val pair = state.cards.indices.filter { state.cards[it] == CardState.Solved && it !in celebratedCubes }
        celebratedCubes += pair
        delay(MATCH_DELAY_MS)
        sounds.playSuccess(streak)
        val entities = stage ?: return@LaunchedEffect
        if (isCombo(streak) && pair.size == 2) entities.wall.comboWave(pair[0], pair[1], level, streak)
    }

    // Each miss starts a new lock, so the lock's end time is what tells two misses in a row apart.
    LaunchedEffect(state.lockedUntilMs) {
        if (state.phase == Phase.Locked) sounds.playFailure()
    }

    // After a miss the wall is locked for a while; once that time is up the rules uncover the pair.
    LaunchedEffect(state.phase, state.lockedUntilMs, state.isPaused) {
        if (state.phase == Phase.Locked && !state.isPaused) {
            delay((state.lockedUntilMs - controller.now()).coerceAtLeast(0))
            controller.tick()
        }
    }

    // The timer on screen: refresh the clock a few times a second while a round is running.
    LaunchedEffect(state.phase, state.isPaused) {
        if ((state.phase == Phase.Playing || state.phase == Phase.Locked) && !state.isPaused) {
            while (true) {
                nowMs = controller.now()
                delay(TIMER_REFRESH_MS)
            }
        }
    }

    // A win: score it against the level's best, then celebrate with confetti before the win panel
    // comes up.
    LaunchedEffect(stage, state.phase, state.finishedAtMs) {
        val entities = stage ?: return@LaunchedEffect
        if (state.phase != Phase.Won) return@LaunchedEffect
        val scored = scoreRound(state.elapsedMs(state.finishedAtMs), bestTimes.get(state.difficulty))
        if (scored.isNewRecord) bestTimes.set(state.difficulty, scored.bestMs)
        result = scored
        delay(MATCH_DELAY_MS)
        entities.confetti.place(entities.wall.centreFor(state.difficulty))
        entities.wall.dropConfetti(entities.confetti, state.difficulty)
        delay(CELEBRATION_MS - MATCH_DELAY_MS)
        celebratedRound = state.finishedAtMs
    }

    // --- The opening ---------------------------------------------------------------------------

    // The title pops in alone, then the wall builds under it, then the menu comes.
    LaunchedEffect(stage) {
        val entities = stage ?: return@LaunchedEffect
        music.playIntro()
        entities.title.popIn()
        delay(INTRO_HOLD_MS)
        intro = Intro.Wall
        // The wall builds lit, and the title holds over it for a beat before the menu comes.
        delay(entities.wall.buildMs(state.difficulty) + TITLE_OVER_WALL_MS)
        intro = Intro.Done
    }

    // The backdrop comes down from above when turned on (at launch too, if it was left on) and goes
    // back up when turned off.
    LaunchedEffect(stage, backgroundOn) {
        val background = stage?.background ?: return@LaunchedEffect
        if (backgroundOn) background.show() else background.hide()
    }

    // --- The title and the panels --------------------------------------------------------------

    // The title bounces to wherever the topmost thing on the board now is.
    val titleSpot =
        layout?.let { l ->
            val clearance = TITLE_CLEARANCE + logoHalfHeight
            when (titleAnchorFor(visible)) {
                TitleAnchor.Centre -> Vector3(0f, l.wallCentre.y, 0f)
                TitleAnchor.Wall -> Vector3(0f, l.wallTop + clearance, 0f)
                TitleAnchor.Menu -> Vector3(0f, l.menuTop + clearance, PANEL_FRONT_OFFSET)
                TitleAnchor.Win -> Vector3(0f, l.winTop + clearance, PANEL_FRONT_OFFSET)
            }
        }
    LaunchedEffect(stage, titleSpot) {
        val spot = titleSpot ?: return@LaunchedEffect
        stage?.title?.bounceTo(spot)
    }

    // Panels slide into place as they come on show — the menu and the win panel rise a little, the
    // stats come in from the side of the wall — and bounce to their new place when it changes, such
    // as when the menu grows to show the settings.
    LaunchedEffect(stage, visible.menu) {
        val entities = stage ?: return@LaunchedEffect
        val rest = layout?.menuRest ?: return@LaunchedEffect
        if (visible.menu) entities.menu.slideIn(rest.below(PANEL_RISE), rest)
    }
    LaunchedEffect(layout?.menuRest) {
        val rest = layout?.menuRest ?: return@LaunchedEffect
        if (visible.menu) stage?.menu?.bounceTo(rest)
    }
    LaunchedEffect(stage, visible.win) {
        val entities = stage ?: return@LaunchedEffect
        val rest = layout?.winRest ?: return@LaunchedEffect
        if (visible.win) entities.win.slideIn(rest.below(PANEL_RISE), rest)
    }
    LaunchedEffect(layout?.winRest) {
        val rest = layout?.winRest ?: return@LaunchedEffect
        if (visible.win) stage?.win?.bounceTo(rest)
    }
    LaunchedEffect(stage, visible.stats) {
        val entities = stage ?: return@LaunchedEffect
        val rest = layout?.statsRest ?: return@LaunchedEffect
        if (visible.stats) entities.stats.slideIn(Vector3(rest.x - STATS_SLIDE, rest.y, rest.z), rest)
    }
    LaunchedEffect(layout?.statsRest) {
        val rest = layout?.statsRest ?: return@LaunchedEffect
        if (visible.stats) stage?.stats?.bounceTo(rest)
    }

    SpatialView(
        modifier =
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    detectSpatialTapGesture(context, TargetEntity.any()) { tap ->
                        tap.targetEntity?.let { stage?.wall?.indexOf(it) }?.let(controller::select)
                    }
                },
        update = { _, _ ->
            stage?.let { entities ->
                entities.wall.root.enabled = visible.wall
                entities.menu.enabled = menuOn.value
                entities.stats.enabled = statsOn.value
                entities.win.enabled = winOn.value
                // Not before the intro reaches it: the wall's first build is its entrance.
                if (visible.wall) entities.wall.sync(controller.state)
            }
        },
        initial = { content, attachments ->
            // The backdrop stays put around the player; it is not part of the board. It starts off.
            val background = Background.create()
            content.addEntity(background.root)

            val board = Entity().apply { setPose(START_POSE) }
            content.addEntity(board)

            val wall = Wall.load(scope)
            val wallCentre = wall.centreFor(controller.state.difficulty)
            wall.root.place(wallCentre)
            wall.root.components.set(OpacityControllerComponent(1f))
            wall.root.enabled = false
            board.addChild(wall.root)

            // The confetti hangs off its own root rather than the wall's, so dimming the wall behind
            // the win panel does not dim the confetti still falling.
            val confetti = Entity()
            confetti.place(wallCentre)
            board.addChild(confetti)

            val title = createTitle(context, meters(LOGO_WIDTH), meters(LOGO_HEIGHT))
            title.place(wallCentre)
            title.setScale(0f)
            board.addChild(title)

            val panelRest = Vector3(0f, wallCentre.y, PANEL_FRONT_OFFSET)
            val menu = attachments.addPanel(board, MENU_ID, panelRest)
            val win = attachments.addPanel(board, WIN_ID, panelRest)
            val statsRest = Vector3(-(wall.maxHalfWidth + PANEL_WALL_GAP + panelHalfWidth), wallCentre.y, 0f)
            val stats = attachments.addPanel(board, STATS_ID, statsRest)
            // It stands to the left of the wall, so it turns toward the player.
            stats.components[TransformComponent::class.java]
                ?.setEulerAngles(EulerAngles(yaw = STATS_YAW_DEGREES))

            stage =
                StageEntities(
                    board = board,
                    background = background,
                    wall = wall,
                    confetti = confetti,
                    title = title,
                    menu = menu,
                    stats = stats,
                    win = win,
                )
        },
        attachments = {
            // Each panel is its own Compose view, so each one is wrapped in the language itself.
            AttachmentPanel(id = MENU_ID) {
                Box(Modifier.onSizeChanged { menuHeight = with(density) { it.height.toDp() } }) {
                    FadeInOut(visible.menu) {
                        Localized(language) {
                            // Switching screens fades the new one in.
                            key(menuScreen) {
                                FadeInOut(true) {
                                    when (menuScreen) {
                                        MenuScreen.Main ->
                                            MenuPanel(
                                                difficulty = controller.state.difficulty,
                                                onChooseDifficulty = controller::chooseDifficulty,
                                                onStart = {
                                                    controller.start(clockDelayMs = stage?.wall?.rebuildMs(controller.state.difficulty) ?: 0)
                                                },
                                                onSettings = { menuScreen = MenuScreen.Settings },
                                                onQuit = { menuScreen = MenuScreen.ConfirmQuit },
                                            )
                                        MenuScreen.Settings ->
                                            SettingsPanel(
                                                language = language,
                                                onChooseLanguage = { chosen ->
                                                    language = chosen
                                                    settings.language = chosen
                                                },
                                                background = backgroundOn,
                                                onBackground = { on ->
                                                    backgroundOn = on
                                                    settings.background = on
                                                },
                                                musicVolume = musicVolume,
                                                onMusicVolume = { volume ->
                                                    musicVolume = volume
                                                    music.volume = volume
                                                    settings.musicVolume = volume
                                                },
                                                effectsVolume = effectsVolume,
                                                onEffectsVolume = { volume ->
                                                    effectsVolume = volume
                                                    sounds.volume = volume
                                                    settings.effectsVolume = volume
                                                    // A sample, so the player hears the level they picked.
                                                    sounds.playSuccess()
                                                },
                                                onHowToPlay = { menuScreen = MenuScreen.HowTo },
                                                // Mid-round, going back is going back to the round.
                                                onBack = {
                                                    if (controller.state.isPaused) controller.resume()
                                                    else menuScreen = MenuScreen.Main
                                                },
                                                paused = controller.state.isPaused,
                                            )
                                        MenuScreen.HowTo ->
                                            HowToPlayPanel(
                                                onDone = {
                                                    settings.seenHowToPlay = true
                                                    // Opened from the settings mid-round: back to them.
                                                    menuScreen =
                                                        if (controller.state.isPaused) MenuScreen.Settings else MenuScreen.Main
                                                }
                                            )
                                        MenuScreen.ConfirmQuit ->
                                            ConfirmQuitPanel(
                                                leavingRound = false,
                                                onStay = { menuScreen = MenuScreen.Main },
                                                onQuit = { scope.launch { navigator.closeStage() } },
                                            )
                                        MenuScreen.ConfirmLeave ->
                                            ConfirmQuitPanel(
                                                leavingRound = true,
                                                onStay = controller::resume,
                                                onQuit = controller::backToMenu,
                                            )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            AttachmentPanel(id = STATS_ID) {
                Box(Modifier.onSizeChanged { statsHeight = with(density) { it.height.toDp() } }) {
                    FadeInOut(visible.stats) {
                        Localized(language) {
                            StatsPanel(
                                solvedPairs = controller.state.solvedPairs,
                                totalPairs = controller.state.totalPairs,
                                streak = controller.state.streak,
                                time = formatTime(controller.state.elapsedMs(nowMs)),
                                // Both pause the round and bring the menu panel up over the wall.
                                onSettings = {
                                    menuScreen = MenuScreen.Settings
                                    controller.pause()
                                },
                                onAbandon = {
                                    menuScreen = MenuScreen.ConfirmLeave
                                    controller.pause()
                                },
                            )
                        }
                    }
                }
            }
            AttachmentPanel(id = WIN_ID) {
                Box(Modifier.onSizeChanged { winHeight = with(density) { it.height.toDp() } }) {
                    FadeInOut(visible.win) {
                        Localized(language) {
                            val time = result?.timeMs ?: controller.state.elapsedMs(nowMs)
                            // Asking before quitting fades in place of the win panel's content.
                            key(winConfirmQuit) {
                                FadeInOut(true) {
                                    if (winConfirmQuit) {
                                        ConfirmQuitPanel(
                                            leavingRound = false,
                                            onStay = { winConfirmQuit = false },
                                            onQuit = { scope.launch { navigator.closeStage() } },
                                        )
                                    } else {
                                        WinPanel(
                                            time = formatTime(time),
                                            best = formatTime(result?.bestMs ?: time),
                                            isNewRecord = result?.isNewRecord == true,
                                            difficulty = controller.state.difficulty,
                                            onPlayAgain = {
                                                controller.playAgain(
                                                    clockDelayMs = stage?.wall?.rebuildMs(controller.state.difficulty) ?: 0
                                                )
                                            },
                                            onGoToMenu = controller::backToMenu,
                                            onQuit = { winConfirmQuit = true },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
    )
}

/**
 * True while a panel is on show *or* still fading out, so its entity is not switched off in the
 * middle of the fade. Turning on is immediate; turning off waits [PANEL_FADE_MS].
 */
@Composable
private fun rememberStillOn(visible: Boolean): State<Boolean> {
    val on = remember { mutableStateOf(visible) }
    LaunchedEffect(visible) {
        if (visible) {
            on.value = true
        } else {
            delay(PANEL_FADE_MS.toLong())
            on.value = false
        }
    }
    return on
}

/** Everything in the scene the stage has to drive after it is built. */
private class StageEntities(
    /** The board's root: everything below hangs off it. */
    val board: Entity,
    val background: Background,
    val wall: Wall,
    /** Where confetti falls from: moved to the wall's centre before each shower. */
    val confetti: Entity,
    val title: Entity,
    val menu: Entity,
    val stats: Entity,
    val win: Entity,
)

/**
 * Where everything stands on the board, in meters from its base, for the current level and panel
 * sizes. Each panel stands on the base like the wall does, never lower than its own half height, and
 * at least as high as the wall's centre.
 */
private data class BoardLayout(
    val wallCentre: Vector3,
    val wallTop: Float,
    val menuRest: Vector3,
    val menuTop: Float,
    val winRest: Vector3,
    val winTop: Float,
    val statsRest: Vector3,
)

private fun boardLayout(
    wallCentre: Vector3,
    wallHalfHeight: Float,
    wallMaxHalfWidth: Float,
    menuHeight: Float,
    winHeight: Float,
    statsHeight: Float,
    statsHalfWidth: Float,
): BoardLayout {
    fun centreFor(height: Float) = maxOf(wallCentre.y, height / 2 + PANEL_BASE_LIFT)
    val menuY = centreFor(menuHeight)
    val winY = centreFor(winHeight)
    val statsY = centreFor(statsHeight)
    return BoardLayout(
        wallCentre = wallCentre,
        wallTop = wallCentre.y + wallHalfHeight,
        menuRest = Vector3(0f, menuY, PANEL_FRONT_OFFSET),
        menuTop = menuY + menuHeight / 2,
        winRest = Vector3(0f, winY, PANEL_FRONT_OFFSET),
        winTop = winY + winHeight / 2,
        statsRest = Vector3(-(wallMaxHalfWidth + PANEL_WALL_GAP + statsHalfWidth), statsY, 0f),
    )
}

private fun Vector3.below(distance: Float): Vector3 = Vector3(x, y - distance, z)

/** Looks the panel [id] up as an entity, puts it at [position] on [board] and adds it there. */
private fun SpatialViewAttachments.addPanel(board: Entity, id: String, position: Vector3): Entity {
    val panel = checkNotNull(entity(id = id)) { "attachment panel '$id' is missing" }
    panel.place(position)
    board.addChild(panel)
    return panel
}

private const val MENU_ID = "menu_panel"
private const val STATS_ID = "stats_panel"
private const val WIN_ID = "win_panel"

/** How far the menu and win panels stand in front of the wall, toward the user. */
private const val PANEL_FRONT_OFFSET = 0.3f

/** How far above the board's base a panel's bottom edge stays, at the lowest. */
private const val PANEL_BASE_LIFT = 0.02f

/** Space between the wall and the stats panel beside it. */
private const val PANEL_WALL_GAP = 0.1f

/** Space between the top of whatever the title sits over and the bottom of the title. */
private const val TITLE_CLEARANCE = 0.04f

/** How far the stats panel is turned about the vertical axis, toward the player. */
private const val STATS_YAW_DEGREES = 22.5f

/** How visible the wall is behind the menu and the win panel: there to be seen, not to compete. */
private const val WALL_DIMMED_OPACITY = 0.2f

/** How far below its place a panel starts as it rises in, and how far out the stats slide from. */
private const val PANEL_RISE = 0.06f
private const val STATS_SLIDE = 0.12f

/** In the opening, how long the title sits over the freshly built wall before the menu comes in. */
private const val TITLE_OVER_WALL_MS = 500L

/** How long the title stays alone in the middle once it has popped in. */
private const val INTRO_HOLD_MS = 800L

/**
 * From the last pair's tap to the win panel: the cube opening, the match and some of the confetti.
 * The confetti keeps falling after the panel is up.
 */
private const val CELEBRATION_MS = 1_900L

private const val TIMER_REFRESH_MS = 250L
