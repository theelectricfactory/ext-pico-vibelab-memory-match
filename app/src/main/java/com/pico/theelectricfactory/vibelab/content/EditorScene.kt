package com.pico.theelectricfactory.vibelab.content

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.AssetBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The packed scene in `app/src/main/assets/`. */
private const val SCENE_BUNDLE = "editor-asset.bundle"

/**
 * The scene's key in that bundle: its path under the Editor project's `Sources/`, without the
 * extension (`Sources/Scenes/MyScene.usda` → `Scenes/MyScene`), as `pico-cli editor pack` writes it.
 */
private const val SCENE_NAME = "Scenes/MyScene"

/**
 * Loads the scene authored in Spatial Editor, packed into [SCENE_BUNDLE].
 *
 * The bundle is committed already packed, so the build needs no Spatial Editor. Load off the main
 * thread, and close the bundle straight after — the [Entity] outlives the handle.
 *
 * Every call returns a fresh [Entity], so each caller owns its own copy.
 */
internal suspend fun loadEditorScene(): Entity {
    val bundle = withContext(Dispatchers.IO) { AssetBundle.load("asset://$SCENE_BUNDLE") }
    val scene = Entity.loadSuspend(modelName = SCENE_NAME, bundle = bundle)
    bundle.close()
    return scene
}
