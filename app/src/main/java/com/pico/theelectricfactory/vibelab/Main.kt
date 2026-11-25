package com.pico.theelectricfactory.vibelab

import com.pico.spatial.ui.foundation.dsl.DefaultStage
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.theelectricfactory.vibelab.content.FullSpaceStage
import com.pico.theelectricfactory.vibelab.theme.VibeLabTheme

/**
 * The app is full space only: its default container is a Stage, so launching opens it and puts the
 * app in full space straight away, with no way back to shared space. The
 * Stage's id and style live in the manifest (`pico.spatial.stage.*`).
 */
fun mainApp(scope: SpatialAppScope) =
    with(scope) { DefaultStage { VibeLabTheme { FullSpaceStage() } } }
