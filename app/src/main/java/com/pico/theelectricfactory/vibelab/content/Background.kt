package com.pico.theelectricfactory.vibelab.content

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.animation.EaseType
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PrimitiveSphereTopology
import com.pico.spatial.core.ecs.resource.SphereOption
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Vector3

/**
 * The optional backdrop: a large sphere around the player, seen from inside, painted with a vertical
 * gradient in the app's colours — a dusk of deep indigo overhead, violet, magenta and a warm gold
 * glow at the horizon behind the board, sinking back to indigo underfoot. It starts off; the player
 * turns it on in Settings, and it hides the room while it is on.
 *
 * It is seamless because the gradient only changes with height: every column of the texture is the
 * same, so the sphere's UV seam has nothing to show. It is unlit and skips tone mapping so the colours
 * come out as written.
 *
 * **The entrance runs top to bottom.** The sphere hangs from a pivot at its top pole, so stretching the
 * pivot's height from nothing lowers it like a dome coming down from the sky: it closes over the
 * player's head first and settles at their feet with a small bounce. Turning it off draws it back up.
 */
internal class Background private constructor(
    /** Add this to the scene. It sits at the sphere's top pole and is what the motion scales. */
    val root: Entity
) {
    /** Whether it is on, or on its way on. */
    var isOn = false
        private set

    /** Brings the dome down from above. */
    suspend fun show() {
        if (isOn) return
        isOn = true
        root.enabled = true
        root.animate(DROP_SECONDS) {
            sequence(
                stretch(height(1f + DROP_OVERSHOOT), DROP_SECONDS - 0.36f, EaseType.EASE_OUT_CUBIC, from = height(HIDDEN)),
                stretch(height(1f - DROP_OVERSHOOT * 0.4f), 0.2f, EaseType.EASE_INOUT),
                stretch(height(1f), 0.16f, EaseType.EASE_OUT),
            )
        }
        root.setHeight(1f)
    }

    /** Draws the dome back up out of sight, then switches it off. */
    suspend fun hide() {
        if (!isOn) return
        isOn = false
        root.animate(LIFT_SECONDS) { stretch(height(HIDDEN), LIFT_SECONDS, EaseType.EASE_IN_CUBIC, from = height(1f)) }
        root.setHeight(HIDDEN)
        // Unless it was turned on again meanwhile.
        if (!isOn) root.enabled = false
    }

    companion object {
        fun create(): Background {
            val material =
                UnlitMaterial.create(BlendingMode.OPAQUE).apply {
                    setBaseColorTexture(TextureResource.create(gradientBitmap()))
                    setApplyToneMapping(false)
                    // Seen from inside: draw both faces rather than rely on the sphere's winding.
                    setCullingMode(MaterialCullingMode.NONE)
                }
            val mesh = MeshResource.createSphere(SphereOption(RADIUS).setTopology(PrimitiveSphereTopology.LATLON))
            val sphere = Entity().apply { components.set(ModelComponent(mesh, material)) }
            // The sphere hangs below the pivot, whose place is the top pole; centred on the player's
            // head, so the horizon stays at eye level.
            sphere.place(Vector3(0f, -RADIUS, 0f))
            val pivot = Entity()
            pivot.place(Vector3(0f, EYE_HEIGHT + RADIUS, 0f))
            pivot.addChild(sphere)
            pivot.setHeight(HIDDEN)
            pivot.enabled = false
            return Background(pivot)
        }
    }
}

private fun height(value: Float) = Vector3(1f, value, 1f)

private fun Entity.setHeight(value: Float) {
    components[TransformComponent::class.java]?.setScaleVector(height(value))
}

/** The gradient as a texture: top row = straight up, bottom row = straight down. */
private fun gradientBitmap(): Bitmap {
    val bitmap = Bitmap.createBitmap(GRADIENT_WIDTH, GRADIENT_HEIGHT, Bitmap.Config.ARGB_8888)
    for (y in 0 until GRADIENT_HEIGHT) {
        val color = colorAt(y / (GRADIENT_HEIGHT - 1f))
        for (x in 0 until GRADIENT_WIDTH) bitmap.setPixel(x, y, color)
    }
    return bitmap
}

/** The colour at [t] along the gradient, 0 = top, 1 = bottom, eased between the stops. */
private fun colorAt(t: Float): Int {
    val upper = STOPS.indexOfFirst { it.first >= t }.coerceAtLeast(1)
    val (t0, c0) = STOPS[upper - 1]
    val (t1, c1) = STOPS[upper]
    val f = ((t - t0) / (t1 - t0)).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
    fun mix(shift: Int) = (((c0 shr shift) and 0xFF) * (1 - f) + ((c1 shr shift) and 0xFF) * f).toInt()
    return AndroidColor.rgb(mix(16), mix(8), mix(0))
}

/**
 * The gradient's stops, top to bottom, from the app's palette: the panels' indigo and violets, the
 * Quit pink, the gold of the buttons, and the timer's blue below the horizon.
 */
private val STOPS =
    listOf(
        // Spread over most of the sphere's height, so the colours fill the view rather than sitting
        // in a thin band at the horizon.
        0.0f to 0x0B0626, // overhead
        0.08f to 0x1A1047,
        0.2f to 0x3A189E,
        0.32f to 0x7B4DFF,
        0.42f to 0xD9408F, // magenta
        0.5f to 0xFFA35C, // the warm horizon, behind the board
        0.6f to 0xC2378F,
        0.7f to 0x4A22C9,
        0.82f to 0x1D3A8F, // a blue dusk below
        0.93f to 0x1A1047,
        1.0f to 0x0B0626, // underfoot
    )

private const val GRADIENT_WIDTH = 4
private const val GRADIENT_HEIGHT = 1024

/** Far enough that everything on the board sits well inside it. */
private const val RADIUS = 12f
private const val EYE_HEIGHT = 1.5f

/** The pivot's height while hidden: not zero, which would leave the transform degenerate. */
private const val HIDDEN = 0.001f

private const val DROP_SECONDS = 1.8f
private const val DROP_OVERSHOOT = 0.06f
private const val LIFT_SECONDS = 0.9f
