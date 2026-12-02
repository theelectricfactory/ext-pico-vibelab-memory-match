package com.pico.theelectricfactory.vibelab.content

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.DirectionalLightComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EnvironmentLightingSettingsComponent
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.animation.EaseType
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.theelectricfactory.vibelab.game.CardState
import com.pico.theelectricfactory.vibelab.game.Difficulty
import com.pico.theelectricfactory.vibelab.game.GameState
import com.pico.theelectricfactory.vibelab.game.OBJECT_COUNT
import com.pico.theelectricfactory.vibelab.game.Phase
import java.io.Closeable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAG = "Wall"

/**
 * How much light each object gives off by itself, as a fraction of its own colour: 0 is none, 1 is
 * fully self-lit (flat, no shading). It replaces whatever emission the Editor scene carries. Higher
 * makes the objects brighter and more saturated, but also flatter.
 */
private const val OBJECT_GLOW = 0.12f

/**
 * How much of the room's own light (the system's image-based lighting) the cubes and the objects take,
 * where 1 is as much as anything else in the room. The objects get more, so their colours stay vivid
 * against a dim room.
 */
private const val CUBE_ROOM_LIGHT = 1.2f
private const val OBJECT_ROOM_LIGHT = 1.5f

/**
 * The key light: one directional light from above, in front and to the left of the player, so each
 * face of a cube gets a different amount of light and the cubes read as solid. Its strength is in
 * lux; it is the number to change if the cubes look washed out or too dark.
 */
private const val KEY_LIGHT_LUX = 1500f
private val KEY_LIGHT_COLOR = Color4(1f, 0.97f, 0.92f, 1f)
private val KEY_LIGHT_DIRECTION = EulerAngles(pitch = -40f, yaw = -30f, roll = 0f)

/**
 * The node in the Spatial Editor scene (`MyScene`) that is the cube. Runtime code finds it by this
 * name, so renaming it in the Editor breaks the wall.
 */
private const val CUBE_NODE = "MemoryCube"

/**
 * Only used if the SDK reports an empty bounding box for the cube (it logs a warning when it does):
 * the mesh is ±14.54 wide and the Editor scene scales it by 0.002, which makes about 5.8 cm.
 */
private const val FALLBACK_CUBE_SIZE = 0.0582f

/**
 * The violet the cubes are painted: the panels' own deep violet (#2D1D74, the top of their gradient),
 * so the wall and the panels read as one set. The key light brightens the faces it hits.
 */
private val CUBE_COLOR = Color4(0.176f, 0.114f, 0.455f, 1f)

/** A tapped cube grows by this much before it fades out, and comes back from it after a miss. */
private const val CUBE_BUMP_SCALE = 1.12f
private const val CUBE_GONE_SCALE = 1.22f

/** How long a cube takes to open: the bump, then the fade. */
private const val BUMP_SECONDS = 0.12f
private const val FADE_SECONDS = 0.22f
private const val REVEAL_SECONDS = BUMP_SECONDS + FADE_SECONDS

/** From the tap on a pair's second cube to the start of the match animation, in milliseconds. */
internal const val MATCH_DELAY_MS = (REVEAL_SECONDS * 1000).toLong()
private const val COVER_SECONDS = 0.3f

/** How far a revealed object floats up and down, as a fraction of the cube's size, and how fast. */
private const val FLOAT_RATIO = 0.06f
private const val FLOAT_HALF_PERIOD_SECONDS = 0.9f

/**
 * The match, in the object's own size: it crouches (squashed), jumps this high (a fraction of the
 * cube's size) stretching and growing to [MATCH_SCALE], falls, lands squashed, bounces once, settles.
 */
private const val MATCH_JUMP_RATIO = 0.2f
/** Kept modest: much bigger and the object reaches into the cubes beside it. */
private const val MATCH_SCALE = 1.15f

/** The turn: once round, carrying this far past it before swinging back. */
private const val MATCH_OVERSHOOT_DEGREES = 20f

/** How long the whole match takes; the parts below add up to it. */
private const val MATCH_SECONDS = 1.15f

/** How long a cube takes to shrink away when the wall clears. */
private const val CLEAR_SECONDS = 0.3f

/**
 * The wall of cubes in the scene: one card per cube position, rebuilt whenever the level or the deal
 * changes, and kept in step with the game's cube states.
 *
 * The cube itself is authored in the Spatial Editor, so its size and look are whatever is set there:
 * the wall clones the `MemoryCube` node and measures it ([cubeSize]) rather than assuming a size, and
 * derives the spacing and the collider from that. Change the cube's scale in the Editor and the wall
 * follows.
 *
 * Each position is a `card` entity that owns the collider and the interaction. Taps therefore land on
 * the card, and [indexOf] says which cube that is. Under it:
 * - `cube`, a wrapper around the Editor's cube, which bumps and fades;
 * - `edges`, the thin gold outline with twinkling corner stars left in its place once it is open;
 * - `item`, the object it hides, in two wrappers: the outer one floats, the inner one plays the match,
 *   so the two never fight over the same transform. Inside is a copy of the Editor's `Objects` group,
 *   so the object keeps the transform it was given in the Editor.
 *
 * Everything that changes is animated, and [sync] only starts the change: it compares each cube's state
 * with what it shows and plays the step between the two. Rebuilding plays a wave: the old cubes
 * shrink away corner to corner and the new ones pop in the same way. Taps are off until it ends.
 */
internal class Wall private constructor(
    /** Kept so the cloned cubes' shared resources stay alive for as long as the wall does. */
    private val scene: Entity,
    private val cubeTemplate: Entity,
    /** The Editor's `Objects` group. Only its transform is used: it is copied without its children. */
    private val objectsGroup: Entity,
    /** The object nodes, indexed by object id (see [OBJECT_NODE_NAMES]). */
    private val objects: List<Entity>,
    /** Edge length of one cube in meters, as measured from the Editor scene. */
    val cubeSize: Float,
    private val effects: Effects,
    /** Runs the animations. It must have a frame clock, for the fades. */
    private val scope: CoroutineScope,
) {
    /** Add this to the scene; every card hangs under it. */
    val root = Entity().apply { addChild(keyLight()) }

    /** Distance between the centres of neighbouring cubes. */
    private val pitch = pitchFor(cubeSize)

    /** Half the width of the widest wall, so a panel beside it clears it whichever level is chosen. */
    val maxHalfWidth: Float = Difficulty.entries.maxOf { halfWidth(it) }

    fun halfWidth(level: Difficulty): Float = (level.columns - 1) * pitch / 2 + cubeSize / 2

    fun halfHeight(level: Difficulty): Float = (level.rows - 1) * pitch / 2 + cubeSize / 2

    /**
     * Where the wall's centre sits for [level], in the board's coordinates: the wall stands on the
     * board's base, so its centre is half its height up, plus a hair so the bottom cubes clear the
     * surface it rests on. A taller level grows upward.
     */
    fun centreFor(level: Difficulty): Vector3 = Vector3(0f, halfHeight(level) + WALL_BASE_LIFT, 0f)

    /** The centre of cube [index] on a wall at [level], in the wall's own coordinates. */
    fun cardCentre(index: Int, level: Difficulty): Vector3 {
        val at = cellOffset(index, level.rows, level.columns, pitch)
        return Vector3(at.x, at.y, 0f)
    }

    /** How long the wall takes to build up from empty at [level], in milliseconds. */
    fun buildMs(level: Difficulty): Long = (waveSeconds(level.rows, level.columns) * 1000).toLong()

    /**
     * How long it takes to clear a wall at [level] and build a new one at the same level, as starting
     * or replaying a round does, in milliseconds. Taps are off until then.
     */
    fun rebuildMs(level: Difficulty): Long {
        val lastDelay = waveSeconds(level.rows, level.columns) - CUBE_POP_SECONDS
        return ((lastDelay + CLEAR_SECONDS) * 1000).toLong() + buildMs(level)
    }

    /**
     * The combo wave for the pair at cubes [a] and [b] on a wall at [level], the [streak]th pair in a
     * row: a shimmer of stars spreading over the wall from the middle of the pair, reaching further the
     * longer the streak.
     */
    fun comboWave(a: Int, b: Int, level: Difficulty, streak: Int) {
        val spots = (0 until level.cardCount).map { cardCentre(it, level) }
        val first = cardCentre(a, level)
        val second = cardCentre(b, level)
        // One ripple, out of the middle of the pair, so both cubes of the pair flash first.
        val head = kotlin.math.hypot(first.x - second.x, first.y - second.y) / pitch / 2
        effects.comboWave(root, scope, (first + second) * 0.5f, spots, pitch, streak, head)
    }

    /** Drops confetti over a wall at [level], under [parent], whose origin must be the wall's centre. */
    fun dropConfetti(parent: Entity, level: Difficulty) {
        val halfHeight = halfHeight(level)
        effects.confetti(parent, scope, halfWidth(level), top = halfHeight, bottom = -halfHeight, z = 0f)
    }

    private val cards = mutableListOf<Card>()
    private val indexByCard = HashMap<Entity, Int>()

    // Compose state, so whoever asks [isSettledFor] hears when the answer changes.
    private var builtDifficulty: Difficulty? by mutableStateOf(null)
    private var builtDeck: List<Int>? by mutableStateOf(null)
    private var waving by mutableStateOf(false)

    /**
     * Whether the wall on show is the one for [state] and has finished building. While false a new
     * wall is still to come or still popping in.
     */
    fun isSettledFor(state: GameState): Boolean =
        !waving && state.difficulty == builtDifficulty && state.deck == builtDeck

    /** The last state [sync] was given, to apply once a rebuild is over. */
    private var latest = GameState()

    /** The rebuild wave in progress, if any. Taps are off while it runs. */
    private var rebuilding: Job? = null

    /** Whether the cards currently take taps. See [setInteractive]. */
    private var interactive = false

    /** Which cube a tapped entity is, or null if it is not one of this wall's cards. */
    fun indexOf(entity: Entity): Int? = indexByCard[entity]

    /**
     * Brings the wall in line with [state]: starts a rebuild if the level or deal changed, otherwise
     * animates each cube whose state changed. Calling it again with the same state does nothing.
     */
    fun sync(state: GameState) {
        latest = state
        if (state.difficulty != builtDifficulty || state.deck != builtDeck) rebuild(state)
        if (rebuilding?.isActive == true) return
        // Not while the round is paused either: the settings or the question before leaving stand in
        // front of the wall then.
        setInteractive((state.phase == Phase.Playing || state.phase == Phase.Locked) && !state.isPaused)
        cards.forEach { card ->
            card.show(state.cards.getOrNull(card.index))
        }
    }

    /** Sparkles out of the middle of [card], for a match: more of them, further out, on a combo. */
    private fun sparkle(card: Card) = effects.sparkle(card.entity, scope, comboIntensity(latest.streak))

    /**
     * The cards only take taps during a round that is not paused, and not while the wall is building.
     * In the menu, on the win screen and in a paused round a panel stands in front of the wall, and the system gives a tap to an
     * interactable 3D entity ahead of a 2D panel that is nearer — so the cubes behind would swallow
     * every tap meant for the panel's buttons. The hover highlight needs the card to be interactable
     * too, so a cube behind a panel does not light up under the controller either.
     */
    private fun setInteractive(on: Boolean) {
        if (on == interactive) return
        interactive = on
        cards.forEach { it.entity.setInteractive(on) }
    }

    /**
     * Swaps the cards for a new level or deal: the old ones shrink away in a wave, the new ones pop in
     * in another. A rebuild that interrupts another one drops whatever is left of it.
     */
    private fun rebuild(state: GameState) {
        builtDifficulty = state.difficulty
        builtDeck = state.deck
        rebuilding?.cancel()
        waving = true
        setInteractive(false)
        // Whatever an interrupted rebuild was still clearing goes at once.
        clearing.forEach { root.removeChild(it.entity) }
        clearing.clear()
        val leaving = cards.toList()
        val leavingColumns = builtColumns
        leaving.forEach { it.stop() }
        clearing += leaving
        cards.clear()
        indexByCard.clear()

        rebuilding =
            scope.launch {
                clearAway(leaving, leavingColumns)
                leaving.forEach { root.removeChild(it.entity) }
                clearing -= leaving.toSet()

                val level = state.difficulty
                // Between the two waves, with nothing on show: the new wall stands on the same base.
                root.place(centreFor(level))
                build(level, state.deck)
                coroutineScope {
                    cards.forEach { card -> launch { card.entity.popIn(waveDelaySeconds(card.index, level.columns)) } }
                }
                rebuilding = null
                waving = false
                sync(latest)
            }
    }

    /** Cards on their way out, still on show until their wave ends. */
    private val clearing = mutableListOf<Card>()

    /** The column count of the cards on show, for the clearing wave. */
    private var builtColumns = 1

    /** Shrinks [leaving] away corner to corner, on a wall [columns] wide. */
    private suspend fun clearAway(leaving: List<Card>, columns: Int) = coroutineScope {
        leaving.forEach { card ->
            val delay = waveDelaySeconds(card.index, columns)
            launch {
                card.entity.animate(delay + CLEAR_SECONDS) { scale(0f, CLEAR_SECONDS, EaseType.EASE_IN, delay = delay) }
            }
        }
    }

    private fun build(level: Difficulty, dealt: List<Int>) {
        for (i in 0 until level.cardCount) {
            val card = Entity()
            val at = cellOffset(i, level.rows, level.columns, pitch)
            card.place(Vector3(at.x, at.y, 0f))
            card.setScale(0f)
            card.components.set(
                CollisionComponent(
                    collisionShape =
                        listOf(ShapeResource.createBox(Vector3(cubeSize, cubeSize, cubeSize))),
                    physicsMaterial = PhysicsMaterialResource(),
                )
            )
            card.components.set(HoverEffectComponent())

            // The clone keeps the transform the Editor gave the cube (its scale and rotation); the
            // wrapper is what bumps and fades. The clone also keeps the node's visibility, and
            // `MemoryCube` is hidden in the Editor scene (it is only a template), so it must be
            // switched on here or the cube never shows.
            val cube = Entity().apply { components.set(OpacityControllerComponent(1f)) }
            val cubeModel = checkNotNull(cubeTemplate.clone(CLONE_OPTIONS)) { "could not clone the cube" }
            cubeModel.enabled = true
            cube.addChild(cubeModel)
            card.addChild(cube)

            val edges = effects.edges().apply { entity.components.set(OpacityControllerComponent(0f)) }
            card.addChild(edges.entity)

            val item =
                dealt.getOrNull(i)?.let { objectId ->
                    // The object sits inside a copy of the Editor's group, so it gets the group's own
                    // transform and lands where it was placed in the Editor, not at the card's origin.
                    val holder = checkNotNull(objectsGroup.clone(SHELL_OPTIONS)) { "could not clone the group" }
                    holder.addChild(
                        checkNotNull(objects[objectId].clone(CLONE_OPTIONS)) { "could not clone the object" }
                    )
                    // Two wrappers: `item` floats, `pose` (inside it) plays the match, so the match never has
                    // to stop the floating and the object never jumps.
                    val pose = Entity().apply { addChild(holder) }
                    Item(
                        float = Entity().apply {
                            addChild(pose)
                            enabled = false
                            card.addChild(this)
                        },
                        pose = pose,
                    )
                }

            root.addChild(card)
            cards += Card(i, card, cube, edges, item)
            indexByCard[card] = i
        }
        builtColumns = level.columns
    }

    /** One cube position and what it currently shows. */
    private inner class Card(
        val index: Int,
        val entity: Entity,
        val cube: Entity,
        val edges: Effects.Edges,
        /** The object, or null on a wall with no deal (the menu's preview). */
        val item: Item?,
    ) {
        /** What the card shows: null and [CardState.Covered] both look covered. */
        private var shown: CardState? = null
        private var job: Job? = null
        private var floating: Closeable? = null

        fun show(target: CardState?) {
            val from = shown.open
            val to = target.open
            val matching = target == CardState.Solved && shown != CardState.Solved
            if (target == shown || (from == to && !matching)) {
                shown = target
                return
            }
            shown = target
            job?.cancel()
            job =
                scope.launch {
                    when {
                        !to -> cover()
                        !from -> {
                            reveal()
                            if (matching) match()
                        }
                        // Already open: this is the first cube of the pair. Wait for the second one
                        // to finish opening so the two spin together.
                        else -> {
                            delay((REVEAL_SECONDS * 1000).toLong())
                            match()
                        }
                    }
                }
        }

        /**
         * Stops whatever the card is doing, for when it is about to be cleared away. An open card's
         * object and stars go at once: the old wall must not flash its objects at full strength
         * while it clears, as it lights up for the next round.
         */
        fun stop() {
            job?.cancel()
            floating?.close()
            floating = null
            edges.still()
            edges.entity.enabled = false
            item?.float?.enabled = false
        }

        /** The cube bumps, then fades out as the gold edges and the floating object take its place. */
        private suspend fun reveal() = coroutineScope {
            cube.enabled = true
            edges.entity.enabled = true
            edges.twinkle()
            item?.float?.enabled = true
            startFloating()
            launch {
                cube.animate(REVEAL_SECONDS) {
                    sequence(
                        scale(CUBE_BUMP_SCALE, BUMP_SECONDS, EaseType.EASE_OUT, from = 1f),
                        scale(CUBE_GONE_SCALE, FADE_SECONDS, EaseType.EASE_OUT),
                    )
                }
            }
            delay((BUMP_SECONDS * 1000).toLong())
            launch { edges.entity.fadeTo(1f, (FADE_SECONDS * 1000).toInt()) }
            cube.fadeTo(0f, (FADE_SECONDS * 1000).toInt())
            cube.enabled = false
        }

        /** The opposite of [reveal]: the cube comes back from big to its size as it fades in. */
        private suspend fun cover() = coroutineScope {
            stopFloating()
            cube.enabled = true
            cube.setOpacity(0f)
            launch {
                cube.animate(COVER_SECONDS) {
                    scale(1f, COVER_SECONDS, EaseType.EASE_OUT_CUBIC, from = CUBE_GONE_SCALE)
                }
                cube.setScale(1f)
            }
            launch { edges.entity.fadeTo(0f, (FADE_SECONDS * 1000).toInt()) }
            cube.fadeTo(1f, (FADE_SECONDS * 1000).toInt())
            delay(((COVER_SECONDS - FADE_SECONDS) * 1000).toLong())
            edges.still()
            edges.entity.enabled = false
            item?.float?.enabled = false
        }

        /**
         * The match, played on the object's inner `pose` while it keeps floating. Every part eases into
         * the next at the same speed, so it flows rather than steps: a crouch, a stretched jump up while
         * it turns, a fall that speeds up like a real one, a squashed landing, one small bounce and a
         * wobble back to rest. The turn speeds up, holds its speed, carries a little past a full turn
         * and swings back. Everything starts and ends at rest, so nothing snaps afterwards.
         */
        private suspend fun match() {
            val pose = item?.pose ?: return
            val rest = Vector3(0f, 0f, 0f)
            val crouch = Vector3(0f, -cubeSize * 0.04f, 0f)
            val top = Vector3(0f, cubeSize * MATCH_JUMP_RATIO, 0f)
            val rebound = Vector3(0f, cubeSize * 0.05f, 0f)
            val big = MATCH_SCALE
            fun size(wide: Float, tall: Float) = Vector3(wide, tall, wide)
            sparkle(this)
            try {
                pose.animate(MATCH_SECONDS) {
                    group(
                        // 0.14 crouch, 0.32 up, 0.28 down, 0.12 + 0.12 rebound, then still.
                        sequence(
                            position(crouch, 0.14f, EaseType.EASE_INOUT, from = rest),
                            position(top, 0.32f, EaseType.EASE_OUT_CUBIC),
                            position(rest, 0.28f, EaseType.EASE_IN),
                            position(rebound, 0.12f, EaseType.EASE_OUT),
                            position(rest, 0.12f, EaseType.EASE_IN),
                        ),
                        // Squash to crouch, stretch on the way up, round and big at the top, squash on
                        // landing, then a wobble that settles: 0.14 + 0.32 + 0.28 + 0.1 + 0.15 + 0.16.
                        sequence(
                            stretch(size(1.12f, 0.82f), 0.14f, EaseType.EASE_INOUT, from = size(1f, 1f)),
                            stretch(size(big * 0.92f, big * 1.12f), 0.32f, EaseType.EASE_OUT_CUBIC),
                            stretch(size(big * 0.85f, big * 0.9f), 0.28f, EaseType.EASE_INOUT),
                            stretch(size(1.15f, 0.85f), 0.1f, EaseType.EASE_OUT),
                            stretch(size(0.96f, 1.06f), 0.15f, EaseType.EASE_INOUT),
                            stretch(size(1f, 1f), 0.16f, EaseType.EASE_INOUT),
                        ),
                        // From the crouch on. The speed-up leg ends at 900°/s and the steady leg keeps
                        // it, and the slow-down leg starts at it, so the turn never jerks. Every leg is
                        // under half a turn, so it goes the right way however angles are interpolated.
                        sequence(
                            turn(EulerAngles(yaw = 0f), EulerAngles(yaw = 90f), 0.2f, EaseType.EASE_IN, delay = 0.14f),
                            turn(EulerAngles(yaw = 90f), EulerAngles(yaw = 250f), 0.178f),
                            turn(
                                EulerAngles(yaw = 250f),
                                EulerAngles(yaw = 360f + MATCH_OVERSHOOT_DEGREES),
                                0.29f,
                                EaseType.EASE_OUT,
                            ),
                            turn(
                                EulerAngles(yaw = 360f + MATCH_OVERSHOOT_DEGREES),
                                EulerAngles(yaw = 360f),
                                0.22f,
                                EaseType.EASE_INOUT,
                            ),
                        ),
                    )
                }
            } finally {
                pose.setScale(1f)
                pose.place(rest)
                pose.components[TransformComponent::class.java]?.setEulerAngles(EulerAngles())
            }
        }

        /**
         * Floats the object round the middle of the cube: first up from the middle, then down past it
         * and back up, for ever, the same distance either side.
         */
        private fun startFloating() {
            val float = item?.float ?: return
            if (floating != null) return
            val reach = cubeSize * FLOAT_RATIO
            val up = Vector3(0f, reach, 0f)
            val down = Vector3(0f, -reach, 0f)
            var swinging: Closeable? = null
            val rising =
                scope.launch {
                    val rise = FLOAT_HALF_PERIOD_SECONDS / 2
                    float.animate(rise) { position(up, rise, EaseType.EASE_OUT, from = Vector3(0f, 0f, 0f)) }
                    float.place(up)
                    swinging = float.loop { swing(up, down, FLOAT_HALF_PERIOD_SECONDS) }
                }
            floating = Closeable {
                rising.cancel()
                swinging?.close()
            }
        }

        /** Stops floating and puts the object back at the middle of the cube, for when it is covered. */
        private fun stopFloating() {
            floating?.close()
            floating = null
            item?.float?.place(Vector3(0f, 0f, 0f))
        }
    }

    /** A cube's object: [float] floats it up and down, [pose], inside it, plays the match. */
    private class Item(val float: Entity, val pose: Entity)

    companion object {
        private val CLONE_OPTIONS =
            Entity.CloneOptions(recursive = true, shouldShareMaterialInstance = true)

        /** Copies an entity alone, with its transform but none of its children. */
        private val SHELL_OPTIONS =
            Entity.CloneOptions(recursive = false, shouldShareMaterialInstance = true)

        /**
         * Loads the Editor scene, finds the cube and the objects in it and measures the cube. Loading
         * is heavy and runs off the main thread inside [loadEditorScene]; the rest must stay on the
         * main one. [scope] runs the wall's animations, so it must be a Compose scope.
         */
        suspend fun load(scope: CoroutineScope): Wall {
            val scene = loadEditorScene()
            val cube = scene.node(CUBE_NODE)
            val group = scene.node(OBJECTS_GROUP)
            val objects = OBJECT_NODE_NAMES.map { scene.node(it) }
            check(objects.size == OBJECT_COUNT) {
                "the Editor scene has ${objects.size} objects, the game needs $OBJECT_COUNT"
            }
            paint(cube, violetMaterial())
            roomLight(cube, CUBE_ROOM_LIGHT)
            objects.forEach {
                glow(it)
                roomLight(it, OBJECT_ROOM_LIGHT)
            }
            val size = measuredSize(cube)
            // Only ever cloned from here on; it must not stay in the scene it came from.
            cube.removeFromParent()
            val fx = Effects.create(size, CONFETTI_COLORS)
            return Wall(scene, cube, group, objects, size, fx, scope)
        }

        private fun Entity.node(name: String): Entity =
            checkNotNull(findEntity(name)) { "node '$name' not found in the Editor scene" }

        private fun violetMaterial(): Material =
            PhysicallyBasedMaterial.create().apply {
                setBaseColor(CUBE_COLOR)
                // A little glossier than matte, so the key light leaves a highlight on the faces it hits.
                setRoughness(0.3f)
                setMetallic(0f)
                // Global for the same reason as the balls: every rebuilt cube is a clone sharing it.
                toGlobal()
            }

        private fun keyLight(): Entity =
            Entity().apply {
                components.set(DirectionalLightComponent(KEY_LIGHT_COLOR, KEY_LIGHT_LUX, castsShadowEnabled = true))
                // The light shines along its own -Z: turned down and across the wall.
                components[TransformComponent::class.java]?.setEulerAngles(KEY_LIGHT_DIRECTION)
            }

        /**
         * Puts [material] on every mesh under [entity]. The Editor's cube is a model with its own
         * materials; this replaces them, once, on the template — the clones share the result.
         */
        private fun paint(entity: Entity, material: Material) {
            entity.components[ModelComponent::class.java]?.let { model ->
                for (slot in 0 until model.materials.size) model.materials[slot] = material
            }
            entity.getChildren().forEach { paint(it, material) }
        }

        /**
         * Sets how much of the room's light every mesh under [entity] takes. The setting is per entity
         * — it does not pass down to children — so each mesh gets its own.
         */
        private fun roomLight(entity: Entity, scale: Float) {
            if (entity.components[ModelComponent::class.java] != null) {
                entity.components.set(EnvironmentLightingSettingsComponent(scale))
            }
            entity.getChildren().forEach { roomLight(it, scale) }
        }

        /**
         * Makes every material under [entity] give off a little light of its own colour, replacing the
         * emission the Editor scene carries. The material's own base-colour texture is reused as its
         * emission texture, which keeps the colours and the detail instead of washing them out with a
         * flat glow; [OBJECT_GLOW] is how strong it is. Done once on the template — the clones share
         * these materials.
         */
        private fun glow(entity: Entity) {
            entity.components[ModelComponent::class.java]?.let { model ->
                for (slot in 0 until model.materials.size) {
                    val material = model.materials[slot] as? PhysicallyBasedMaterial ?: continue
                    val texture = runCatching { material.getBaseColorTexture() }.getOrNull()
                    if (texture != null) {
                        material.setEmissiveTexture(texture)
                        material.setEmissiveColor(Color4(OBJECT_GLOW, OBJECT_GLOW, OBJECT_GLOW, 1f))
                    } else {
                        // No texture to borrow: glow in the flat base colour instead.
                        val base = material.getBaseColor()
                        material.setEmissiveColor(
                            Color4(base.red * OBJECT_GLOW, base.green * OBJECT_GLOW, base.blue * OBJECT_GLOW, 1f)
                        )
                    }
                    model.materials[slot] = material
                }
            }
            entity.getChildren().forEach { glow(it) }
        }

        /** The cube's edge length in meters, scale and rotation included. */
        private fun measuredSize(cube: Entity): Float {
            val size = cube.getVisualBounds(null).size
            val edge = maxOf(size.x, size.y, size.z)
            if (edge > 0f) return edge
            Log.w(TAG, "empty bounds for '$CUBE_NODE'; using the fallback size $FALLBACK_CUBE_SIZE m")
            return FALLBACK_CUBE_SIZE
        }
    }
}

/** How far above the board's base the wall's bottom edge sits, in meters. */
internal const val WALL_BASE_LIFT = 0.015f

/** How much bigger a match's sparkle is for a pair that is the [streak]th in a row: 1 for a lone pair. */
internal fun comboIntensity(streak: Int): Float = (1f + 0.35f * (streak - 1).coerceAtLeast(0)).coerceAtMost(2.5f)

/** Whether the card shows its object rather than its cube. */
private val CardState?.open: Boolean
    get() = this == CardState.Revealed || this == CardState.Solved

/**
 * Whether this card takes taps. The hover highlight ([HoverEffectComponent]) is added once, when the
 * card is built, and never touched again: it only does anything on an interactable entity, so it
 * comes and goes with the tap without being added and removed on every round.
 */
private fun Entity.setInteractive(on: Boolean) {
    if (on) components.set(InteractableComponent())
    else components.remove(InteractableComponent::class.java)
}
