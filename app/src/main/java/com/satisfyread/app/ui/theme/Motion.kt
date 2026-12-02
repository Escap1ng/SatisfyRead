package com.satisfyread.app.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring

// 全 app 动效参数唯一出处：位移/缩放一律弹簧（可中断、落位回弹），透明度用短 tween
object Motion {
    const val FADE_IN_MS = 220
    const val FADE_OUT_MS = 160
    const val GLOW_MS = 120

    fun <T> navIndicator() = spring<T>(dampingRatio = 0.7f, stiffness = 350f)
    fun <T> navIndicatorSettle() = spring<T>(dampingRatio = 0.6f, stiffness = 500f)
    fun <T> press() = spring<T>(dampingRatio = 0.55f, stiffness = 900f)
    fun <T> spatial() = spring<T>(dampingRatio = 0.85f, stiffness = 380f)
}
