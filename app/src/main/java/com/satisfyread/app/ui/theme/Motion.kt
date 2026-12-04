package com.satisfyread.app.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring

// 全 app 动效参数唯一出处：指示器/按压用弹簧（可中断），页签切换用短交叉淡入淡出
object Motion {
    const val TAB_MS = 150
    const val SUBPAGE_MS = 240
    const val GLOW_MS = 120

    fun <T> navIndicator() = spring<T>(dampingRatio = 0.82f, stiffness = 330f)
    fun <T> press() = spring<T>(dampingRatio = 0.55f, stiffness = 900f)
}
