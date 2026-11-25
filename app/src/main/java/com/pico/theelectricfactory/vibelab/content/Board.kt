package com.pico.theelectricfactory.vibelab.content

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3

/*
 * The board: everything the game shows — the wall, the title, the panels — hangs off one root entity,
 * so the whole layout lives in one place.
 *
 * The root sits at the board's base: the point under the middle of the wall's bottom edge, floating in
 * front of the player. Inside it, +Z points at the player and +Y is up, so every part is placed in
 * meters from the base.
 */

/** Where the board's base is, in the Stage's coordinates, and how far it is turned about +Y. */
internal data class BoardPose(val base: Vector3, val yaw: Float)

/** Where the board stands: floating in front of the player, about a meter up. */
internal val START_POSE = BoardPose(Vector3(0f, 1.0f, -1.8f), 0f)

/** Puts the board's root at [pose]. */
internal fun Entity.setPose(pose: BoardPose) {
    place(pose.base)
    components[TransformComponent::class.java]?.setEulerAngles(EulerAngles(yaw = pose.yaw))
}
