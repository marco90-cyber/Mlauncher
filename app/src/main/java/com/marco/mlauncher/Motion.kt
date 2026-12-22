package com.marco.mlauncher

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing

/**
 * Curve e durate prese da Lawnchair / Launcher3 (Interpolators.java, config.xml,
 * FolderAnimationManager). Tutte le animazioni dell'app usano questi valori.
 */
object Motion {
    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    val Standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val StandardAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 1f, 1f)
    val StandardDecelerate: Easing = CubicBezierEasing(0f, 0f, 0f, 1f)

    // durate in ms (config.xml di Lawnchair)
    const val FOLDER = 200
    const val FOLDER_CLOSE = 150
    const val SHEET = 267            // config_bottomSheetOpen/CloseDuration
    const val ALL_APPS_OPEN = 400    // EXPAND_COLLAPSE_DURATION
    const val ALL_APPS_CLOSE = 300   // config_allAppsCloseDuration
    const val PAGE_SNAP = 300
    const val REORDER = 150          // REORDER_ANIMATION_DURATION
    const val FADE = 150             // CONTAINER_OPACITY_DURATION
}
