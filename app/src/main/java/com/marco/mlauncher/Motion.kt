package com.marco.mlauncher

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import kotlin.math.abs
import kotlin.math.sqrt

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

/** Molla senza rimbalzo che si ferma in circa [ms] millisecondi. */
fun settleSpring(ms: Float): SpringSpec<Float> {
    val omega = 8f / (ms.coerceAtLeast(1f) / 1000f)
    return spring(Spring.DampingRatioNoBouncy, omega * omega, 0.001f)
}

/**
 * Velocità con cui ripartire da [value] verso [target] (0-1) senza uscire dai bordi. Una molla smorzata non supera il
 * traguardo se ci va al massimo a omega * distanza; se invece se ne allontana, arriva al più a v / (e * omega).
 */
fun safeVelocity(value: Float, target: Float, velocity: Float, stiffness: Float): Float {
    val omega = sqrt(stiffness)
    val toTarget = target - value
    val max = if (velocity * toTarget > 0f) omega * abs(toTarget)
    else 2.7f * omega * (if (velocity < 0f) value else 1f - value).coerceAtLeast(0f)
    return velocity.coerceIn(-max, max)
}

/**
 * Porta un avanzamento 0-1 a [target]. Da fermo usa la curva di sempre; se si cambia idea a metà animazione continua
 * dalla velocità che aveva, invece di fermarsi e ripartire. Va lanciata senza cancellare prima quella in corso.
 */
suspend fun Animatable<Float, AnimationVector1D>.glideTo(target: Float, ms: Int, easing: Easing) {
    if (isRunning) {
        val sp = settleSpring(ms.toFloat())
        animateTo(target, sp, safeVelocity(value, target, velocity, sp.stiffness))
    } else animateTo(target, tween(ms.coerceAtLeast(1), easing = easing))
}
