package com.mizan.atlas.ui.theme

import android.animation.ValueAnimator
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalInspectionMode

object Motion {
    const val FAST_MS = 150
    const val STANDARD_MS = 260
    const val EMPHASIZED_MS = 400

    val standardEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    fun <T> fastSpec(reducedMotion: Boolean): FiniteAnimationSpec<T> =
        tween(durationMillis = if (reducedMotion) 0 else FAST_MS, easing = standardEasing)

    fun <T> standardSpec(reducedMotion: Boolean): FiniteAnimationSpec<T> =
        tween(durationMillis = if (reducedMotion) 0 else STANDARD_MS, easing = standardEasing)

    fun <T> emphasizedSpec(reducedMotion: Boolean): FiniteAnimationSpec<T> =
        if (reducedMotion) {
            tween(durationMillis = 0)
        } else {
            tween(durationMillis = EMPHASIZED_MS, easing = standardEasing)
        }

    fun <T> sheetSpring(reducedMotion: Boolean): FiniteAnimationSpec<T> =
        if (reducedMotion) {
            tween(durationMillis = 0)
        } else {
            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
        }
}

@Composable
fun rememberReducedMotion(): Boolean {
    val inPreview = LocalInspectionMode.current
    return remember(inPreview) {
        if (inPreview) {
            false
        } else {
            !ValueAnimator.areAnimatorsEnabled()
        }
    }
}
