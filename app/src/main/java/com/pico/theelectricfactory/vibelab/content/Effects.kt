package com.pico.theelectricfactory.vibelab.content

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.animation.EaseType
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import java.io.Closeable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * The scene's extra effects, all built in code: the twinkling stars on a revealed cube, the sparkles of
 * a match, the wave of a combo and the confetti of a win.
 *
 * The sparkles and the confetti are small entities moved by tweens. Their meshes and materials are
 * made once and shared by every piece.
 */

/** The twinkling stars on the corners of a revealed cube: near white, glowing over whatever is behind. */
private val GLINT_COLOR = Color4(1f, 0.95f, 0.75f, 1f)

/** A corner star's size from tip to centre, as a fraction of the cube's size. */
private const val GLINT_RADIUS_RATIO = 0.09f

/** How long a star takes to grow or shrink, at the slowest and the fastest. */
private const val GLINT_MIN_SECONDS = 0.45f
private const val GLINT_MAX_SECONDS = 0.85f

/**
 * The match's magic: a burst of the same four-pointed stars as on the corners, in gold and warm white,
 * that fly out and drift up, turning and twinkling as they fade. They are solid, not added light like
 * the corner stars: added light washes out against a bright room, and these must read at a glance.
 */
private val MAGIC_COLORS = listOf(Color4(1f, 0.78f, 0.12f, 1f), Color4(1f, 0.96f, 0.8f, 1f), Color4(1f, 0.6f, 0.1f, 1f))
private const val MAGIC_STAR_COUNT = 30

/** Each star's size, as a multiple of a corner star. */
private const val MAGIC_SIZE_MIN = 0.9f
private const val MAGIC_SIZE_MAX = 1.8f

/** How far towards the player the burst leans, so the stars are not hidden in the cubes around. */
private const val MAGIC_FORWARD_RATIO = 0.5f

/** How far the stars fly from the object's centre, as a fraction of the cube's size, and how far they rise. */
private const val MAGIC_REACH_MIN = 0.5f
private const val MAGIC_REACH_MAX = 1.4f
private const val MAGIC_RISE_RATIO = 0.6f

/** How long one star lives, and the spread of moments they start at. */
private const val MAGIC_MIN_SECONDS = 1.1f
private const val MAGIC_MAX_SECONDS = 1.7f
private const val MAGIC_SPREAD_SECONDS = 0.35f

/**
 * The combo wave: how many cubes away from the pair it reaches on the second pair in a row, how much
 * further each pair after that, and how long it takes to travel one cube.
 */
private const val COMBO_REACH_START = 1.6f
private const val COMBO_REACH_STEP = 1.2f
private const val COMBO_STEP_SECONDS = 0.08f

/**
 * The wave's stars: the match's magic stars again, a few on each cube's face as the wave passes,
 * smaller than the match's and short-lived, so the wave reads as a shimmer running across the grid.
 */
private const val WAVE_STARS_PER_CUBE = 2
private const val WAVE_STAR_SIZE_MIN = 0.6f
private const val WAVE_STAR_SIZE_MAX = 1.0f
private const val WAVE_STAR_SECONDS = 0.7f
private const val WAVE_STAR_JITTER_SECONDS = 0.08f

/** How far over a cube's face the wave's stars sit, as fractions of the cube's size. */
private const val WAVE_SPREAD_RATIO = 0.32f
private const val WAVE_FRONT_RATIO = 0.6f
private const val WAVE_RISE_RATIO = 0.18f

/** One piece of confetti, in meters: a little flat rectangle like the ones on the Win panel. */
private val CONFETTI_SIZE = Vector3(0.016f, 0.009f, 0.0015f)
private const val CONFETTI_COUNT = 70

/** How long confetti keeps being dropped, and how long one piece takes to fall. */
private const val CONFETTI_SPAWN_SECONDS = 1.0f
private const val CONFETTI_FALL_MIN_SECONDS = 2.4f
private const val CONFETTI_FALL_MAX_SECONDS = 3.4f

/** The shared meshes and materials every effect is made of. Build once with [create]. */
internal class Effects private constructor(
    private val glintMesh: MeshResource,
    private val glintMaterial: Material,
    private val magicMaterials: List<Material>,
    private val confettiMesh: MeshResource,
    private val confettiMaterials: List<Material>,
    private val cubeSize: Float,
) {
    /**
     * The stars of a revealed cube, centred on its origin: one on each corner.
     * Starts hidden. The stars only twinkle between [Edges.twinkle] and [Edges.still].
     */
    fun edges(): Edges {
        val outline = Entity().apply { enabled = false }
        val half = cubeSize / 2
        val stars =
            corners(half).map { corner ->
                Entity().apply {
                    components.set(ModelComponent(glintMesh, glintMaterial))
                    place(corner)
                    setScale(0f)
                    outline.addChild(this)
                }
            }
        return Edges(outline, stars)
    }

    /** A cube's outline. Show and fade [entity]; the stars inside it come and go with it. */
    inner class Edges(val entity: Entity, private val stars: List<Entity>) {
        private var twinkling: List<Closeable> = emptyList()

        /** Sets every star twinkling, each at its own pace and starting at its own moment. */
        fun twinkle() {
            if (twinkling.isNotEmpty()) return
            twinkling =
                stars.map { star ->
                    val halfPeriod = Random.nextFloat().between(GLINT_MIN_SECONDS, GLINT_MAX_SECONDS)
                    star.loop { pulse(0.15f, 1f, halfPeriod, delay = Random.nextFloat() * halfPeriod) }
                }
        }

        /** Stops the stars and hides them, for when the cube covers up again. */
        fun still() {
            twinkling.forEach { it.close() }
            twinkling = emptyList()
            stars.forEach { it.setScale(0f) }
        }
    }

    /**
     * A burst of magic stars out of the centre of [parent], in its own coordinates. Each one pops up,
     * flies out and drifts upwards while it turns and twinkles, then shrinks away and removes itself.
     * [intensity] scales the burst: 1 for a pair, more for a combo — more stars, flying further.
     */
    fun sparkle(parent: Entity, scope: CoroutineScope, intensity: Float = 1f) {
        val count = (MAGIC_STAR_COUNT * intensity).toInt()
        val farther = kotlin.math.sqrt(intensity)
        repeat(count) { i ->
            val star = piece(glintMesh, magicMaterials[i % magicMaterials.size])
            parent.addChild(star)
            val reach = cubeSize * farther * Random.nextFloat().between(MAGIC_REACH_MIN, MAGIC_REACH_MAX)
            val forward = Vector3(0f, 0f, cubeSize * MAGIC_FORWARD_RATIO)
            val out = randomDirection() * reach + forward
            val end = out + Vector3(0f, cubeSize * MAGIC_RISE_RATIO * Random.nextFloat(), 0f)
            val size = Random.nextFloat().between(MAGIC_SIZE_MIN, MAGIC_SIZE_MAX)
            val life = Random.nextFloat().between(MAGIC_MIN_SECONDS, MAGIC_MAX_SECONDS)
            val delay = Random.nextFloat() * MAGIC_SPREAD_SECONDS
            val roll = Random.nextFloat() * 90f
            val pop = 0.15f
            val twinkle = (life - pop) / 4
            scope.launch {
                try {
                    star.animate(delay + life) {
                        group(
                            // Out fast, then a slow drift up.
                            sequence(
                                position(out, life * 0.4f, EaseType.EASE_OUT_CUBIC, from = Vector3(0f, 0f, 0f), delay = delay),
                                position(end, life * 0.6f, EaseType.EASE_INOUT),
                            ),
                            sequence(
                                scale(size, pop, EaseType.EASE_OUT_CUBIC, from = 0f, delay = delay),
                                scale(size * 0.6f, twinkle, EaseType.EASE_INOUT),
                                scale(size, twinkle, EaseType.EASE_INOUT),
                                scale(size * 0.6f, twinkle, EaseType.EASE_INOUT),
                                scale(0f, twinkle, EaseType.EASE_IN),
                            ),
                            turn(EulerAngles(roll = roll), EulerAngles(roll = roll + 170f), life, EaseType.EASE_OUT, delay = delay),
                        )
                    }
                } finally {
                    star.removeFromParent()
                }
            }
        }
    }

    /**
     * Confetti falling over a wall [halfWidth] wide whose top is at [top] and bottom at [bottom], in the
     * coordinates of [parent], with the wall's face at z = [z]. Pieces fall in front of the wall,
     * tumbling, and remove themselves at the bottom.
     */
    fun confetti(parent: Entity, scope: CoroutineScope, halfWidth: Float, top: Float, bottom: Float, z: Float) {
        repeat(CONFETTI_COUNT) { i ->
            scope.launch {
                delay((Random.nextFloat() * CONFETTI_SPAWN_SECONDS * 1000).toLong())
                val x = Random.nextFloat().between(-halfWidth - 0.1f, halfWidth + 0.1f)
                val from = Vector3(x, top + Random.nextFloat().between(0.1f, 0.3f), z + Random.nextFloat().between(0.02f, 0.3f))
                val to = Vector3(x + Random.nextFloat().between(-0.08f, 0.08f), bottom - 0.2f, from.z)
                val seconds = Random.nextFloat().between(CONFETTI_FALL_MIN_SECONDS, CONFETTI_FALL_MAX_SECONDS)
                val spin = EulerAngles(Random.nextFloat() * 360f, Random.nextFloat() * 360f, Random.nextFloat() * 360f)

                val piece = piece(confettiMesh, confettiMaterials[i % confettiMaterials.size])
                piece.place(from)
                parent.addChild(piece)
                try {
                    piece.animate(seconds) {
                        group(
                            position(to, seconds, EaseType.LINEAR, from = from),
                            // Each leg turns less than half a turn, so it tumbles the way it is told
                            // however the engine interpolates the angles.
                            sequence(
                                turn(spin, spin.plus(170f, 120f, 150f), seconds / 2),
                                turn(spin.plus(170f, 120f, 150f), spin.plus(340f, 240f, 300f), seconds / 2),
                            ),
                            sequence(
                                scale(1f, 0.15f, EaseType.EASE_OUT, from = 0f),
                                scale(1f, seconds - 0.45f),
                                scale(0f, 0.3f, EaseType.EASE_IN),
                            ),
                        )
                    }
                } finally {
                    piece.removeFromParent()
                }
            }
        }
    }

    /**
     * The combo wave, for the [streak]th pair found in a row: a shimmer of the match's magic stars that
     * spreads over the grid from the pair at [from], like a ripple in water. As it passes a cube, a few
     * small stars twinkle on its face, drift up a little and go — the nearer cubes first, fewer and
     * smaller towards the edge. The longer the streak, the further it spreads; from about the fifth pair
     * it covers a whole hard wall. [from] and [spots] are cube centres in [parent]'s coordinates,
     * [pitch] the distance between two neighbouring cubes. [head], in cubes, adds to the reach, for a
     * wave that starts between two cubes far apart and must still take both in.
     */
    fun comboWave(parent: Entity, scope: CoroutineScope, from: Vector3, spots: List<Vector3>, pitch: Float, streak: Int, head: Float = 0f) {
        val reach = head + COMBO_REACH_START + COMBO_REACH_STEP * (streak - 2).coerceAtLeast(0)
        val spread = cubeSize * WAVE_SPREAD_RATIO
        spots.forEach { spot ->
            val cells = kotlin.math.hypot(spot.x - from.x, spot.y - from.y) / pitch
            if (cells > reach) return@forEach
            // Weaker towards the edge of the wave.
            val strength = 1f - 0.45f * (cells / reach)
            repeat(WAVE_STARS_PER_CUBE) {
                val start =
                    spot + Vector3(
                        Random.nextFloat().between(-spread, spread),
                        Random.nextFloat().between(-spread, spread),
                        cubeSize * WAVE_FRONT_RATIO,
                    )
                val end = start + Vector3(0f, cubeSize * WAVE_RISE_RATIO, 0f)
                val size = strength * Random.nextFloat().between(WAVE_STAR_SIZE_MIN, WAVE_STAR_SIZE_MAX)
                val delay = cells * COMBO_STEP_SECONDS + Random.nextFloat() * WAVE_STAR_JITTER_SECONDS
                val roll = Random.nextFloat() * 90f
                val life = WAVE_STAR_SECONDS
                val star = piece(glintMesh, magicMaterials[Random.nextInt(magicMaterials.size)])
                star.place(start)
                parent.addChild(star)
                scope.launch {
                    try {
                        star.animate(delay + life) {
                            group(
                                position(end, life, EaseType.EASE_OUT, from = start, delay = delay),
                                sequence(
                                    scale(size, life * 0.25f, EaseType.EASE_OUT_CUBIC, from = 0f, delay = delay),
                                    scale(size * 0.6f, life * 0.25f, EaseType.EASE_INOUT),
                                    scale(0f, life * 0.5f, EaseType.EASE_IN),
                                ),
                                turn(EulerAngles(roll = roll), EulerAngles(roll = roll + 120f), life, EaseType.EASE_OUT, delay = delay),
                            )
                        }
                    } finally {
                        star.removeFromParent()
                    }
                }
            }
        }
    }

    private fun piece(mesh: MeshResource, material: Material): Entity =
        Entity().apply {
            components.set(ModelComponent(mesh, material))
            setScale(0f)
        }

    companion object {
        /** Builds the shared meshes and materials for cubes [cubeSize] meters wide. */
        fun create(cubeSize: Float, confettiColors: List<Long>): Effects =
            Effects(
                glintMesh = global(MeshResource.createWithMeshModel(star(cubeSize * GLINT_RADIUS_RATIO), name = "glint")),
                // Added onto what is behind it, so it reads as light rather than as a yellow shape.
                glintMaterial = unlit(GLINT_COLOR, BlendingMode.ADD),
                magicMaterials = MAGIC_COLORS.map { unlit(it) },
                confettiMesh = global(MeshResource.createBox(CONFETTI_SIZE)),
                confettiMaterials = confettiColors.map { unlit(it.toColor4()) },
                cubeSize = cubeSize,
            )

        private fun global(mesh: MeshResource) = mesh.apply { toGlobal() }

        private fun unlit(color: Color4, blending: BlendingMode = BlendingMode.OPAQUE): Material =
            UnlitMaterial.create(blending).apply {
                setBaseColor(color)
                // Flat bits are seen from both sides as they turn.
                setCullingMode(MaterialCullingMode.NONE)
                toGlobal()
            }
    }
}

/** The eight corners of a cube [half] wide each way from its centre. */
private fun corners(half: Float): List<Vector3> =
    listOf(-half, half).flatMap { x ->
        listOf(-half, half).flatMap { y -> listOf(-half, half).map { z -> Vector3(x, y, z) } }
    }

/**
 * A four-pointed star [radius] from centre to tip, the classic glint. It is drawn twice, once facing
 * forward and once facing sideways, so it still reads as a star when seen at an angle.
 */
private fun star(radius: Float): MeshModel {
    val waist = radius * 0.22f
    val positions = mutableListOf<Vector3>()
    val normals = mutableListOf<Vector3>()
    val indices = mutableListOf<Int>()
    // Each plane: the centre, then round the outline tip, waist, tip, waist...
    listOf(Vector3(0f, 0f, 1f), Vector3(1f, 0f, 0f)).forEach { normal ->
        val centre = positions.size
        positions += Vector3(0f, 0f, 0f)
        normals += normal
        for (i in 0 until 8) {
            val angle = i * PI.toFloat() / 4
            val r = if (i % 2 == 0) radius else waist
            val across = r * cos(angle)
            val up = r * sin(angle)
            positions += if (normal.z != 0f) Vector3(across, up, 0f) else Vector3(0f, up, across)
            normals += normal
        }
        for (i in 0 until 8) indices += listOf(centre, centre + 1 + i, centre + 1 + (i + 1) % 8)
    }
    return MeshModel(positions = positions, triangleIndices = indices, normals = normals)
}

private fun Float.between(low: Float, high: Float) = low + this * (high - low)

/** A random direction, spread evenly over the sphere. */
private fun randomDirection(): Vector3 {
    val y = Random.nextFloat() * 2 - 1
    val angle = Random.nextFloat() * 2 * PI.toFloat()
    val ring = kotlin.math.sqrt(1 - y * y)
    return Vector3(ring * cos(angle), y, ring * sin(angle))
}

private fun EulerAngles.plus(pitch: Float, yaw: Float, roll: Float) =
    EulerAngles(this.pitch + pitch, this.yaw + yaw, this.roll + roll)

private fun Long.toColor4(): Color4 =
    Color4(
        ((this shr 16) and 0xFF) / 255f,
        ((this shr 8) and 0xFF) / 255f,
        (this and 0xFF) / 255f,
        ((this shr 24) and 0xFF) / 255f,
    )
