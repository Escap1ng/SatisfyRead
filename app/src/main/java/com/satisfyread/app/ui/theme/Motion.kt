package com.satisfyread.app.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring

// 全 app 动效参数唯一出处：指示器/按压用弹簧（可中断），页签推过渡用同速 tween 避免淡入与位移脱节
object Motion {
    const val TAB_MS = 220
    const val GLOW_MS = 120

    fun <T> navIndicator() = spring<T>(dampingRatio = 0.9f, stiffness = 300f)
    fun <T> press() = spring<T>(dampingRatio = 0.55f, stiffness = 900f)
}
