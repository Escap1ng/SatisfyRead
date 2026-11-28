package com.satisfyread.app.domain.model

/**
 * 朗读分句；偏移为全书绝对值，[endOffset] 为开区间。
 */
data class Sentence(
    val text: String,
    val startOffset: Int,
    val endOffset: Int,
)
