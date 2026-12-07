package com.nowlsantos.imperial.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween

object ConciergeMotion {
    val SmoothEasing: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val DetailSheetEnterEasing: Easing = CubicBezierEasing(0.22f, 0.82f, 0.32f, 1f)
    val DetailSheetExitEasing: Easing = FastOutSlowInEasing

    const val PAGE_SLIDE_MS = 360
    const val SHEET_ENTER_MS = 380
    const val SHEET_EXIT_MS = 280
    const val DETAIL_SHEET_ENTER_MS = 520
    const val DETAIL_SHEET_EXIT_MS = 400
    const val MODAL_ENTER_MS = 320
    const val MODAL_EXIT_MS = 240
    const val FADE_IN_MS = 300
    const val FADE_OUT_MS = 240
    const val STATE_CHANGE_MS = 280
    const val SCROLL_GLIDE_MS = 650

    fun <T> pageSpec(durationMillis: Int = PAGE_SLIDE_MS): FiniteAnimationSpec<T> =
        tween(durationMillis = durationMillis, easing = SmoothEasing)

    fun <T> smoothTween(durationMillis: Int = STATE_CHANGE_MS): FiniteAnimationSpec<T> =
        tween(durationMillis = durationMillis, easing = SmoothEasing)
}
