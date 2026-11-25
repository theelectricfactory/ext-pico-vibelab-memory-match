package com.pico.theelectricfactory.vibelab.content

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.unit.dp
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.theelectricfactory.vibelab.R

/** The logo's size: its source image is 1200 x 716, so the height follows from the width. */
internal val LOGO_WIDTH = 320.dp
internal val LOGO_HEIGHT = LOGO_WIDTH * 716 / 1200

/**
 * The app's title: the "Memory Match" logo as a flat picture in the 3D scene, [width] × [height]
 * meters, facing the player.
 *
 * It is a textured plane rather than an attachment panel on purpose. The title often stands in front
 * of the dimmed, see-through wall, and a panel there hides the cubes behind its whole rectangle,
 * transparent corners included. As a transparent 3D surface it is sorted with the cubes by distance
 * and blends over them like any other see-through thing.
 */
internal fun createTitle(context: Context, width: Float, height: Float): Entity {
    val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
    val logo = BitmapFactory.decodeResource(context.resources, R.drawable.img_logo, options)
    val material =
        UnlitMaterial.create(BlendingMode.TRANSPARENT).apply {
            setBaseColorTexture(TextureResource.create(logo))
            // The logo's own colours, as the panels show them, without the scene's tone mapping.
            setApplyToneMapping(false)
            setCullingMode(MaterialCullingMode.NONE)
        }
    return Entity().apply { components.set(ModelComponent(MeshResource.createPlane(width, height), material)) }
}
