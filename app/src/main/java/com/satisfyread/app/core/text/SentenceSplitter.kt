package com.satisfyread.app.core.text

import com.satisfyread.app.domain.model.Sentence

/**
 * 按句末标点分句；超过 [MAX_SENTENCE_LENGTH] 字的长句再按逗号拆分并向下合并，保证单屏可读。
 * 入参 [baseOffset] 为 chapterText 在全书中的起始偏移，输出偏移均为全书绝对值。
 */
object SentenceSplitter {

    const val MAX_SENTENCE_LENGTH = 26

    private const val TERMINAL_MARKS = "。！？!?"
    private const val CLOSING_MARKS = "”’」』）】》…"
    private const val SECONDARY_MARKS = "，,"

    fun split(chapterText: String, baseOffset: Int): List<Sentence> {
        val result = mutableListOf<Sentence>()
        var start = 0
        var index = 0
        while (index < chapterText.length) {
            val ch = chapterText[index]
            if (ch in TERMINAL_MARKS) {
                var end = index + 1
                while (end < chapterText.length && chapterText[end] in CLOSING_MARKS) end++
                emitRaw(chapterText, start until end, baseOffset, result)
                start = end
                index = end
                continue
            }
            if (ch == '\n') {
                emitRaw(chapterText, start until index, baseOffset, result)
                start = index + 1
            }
            index++
        }
        emitRaw(chapterText, start until chapterText.length, baseOffset, result)
        return result
    }

    private fun emitRaw(chapterText: String, range: IntRange, baseOffset: Int, out: MutableList<Sentence>) {
        if (range.isEmpty()) return
        val trimmed = trimRange(chapterText, range) ?: return
        if (trimmed.last - trimmed.first + 1 <= MAX_SENTENCE_LENGTH) {
            out += toSentence(chapterText, trimmed, baseOffset)
        } else {
            out += splitLongSentence(chapterText, trimmed, baseOffset)
        }
    }

    private fun splitLongSentence(chapterText: String, range: IntRange, baseOffset: Int): List<Sentence> {
        val parts = mutableListOf<IntRange>()
        var segmentStart = range.first
        for (index in range) {
            if (chapterText[index] in SECONDARY_MARKS) {
                trimRange(chapterText, segmentStart..index)?.let(parts::add)
                segmentStart = index + 1
            }
        }
        trimRange(chapterText, segmentStart..range.last)?.let(parts::add)
        if (parts.isEmpty()) return listOf(toSentence(chapterText, range, baseOffset))

        val merged = mutableListOf<Sentence>()
        var chunkStart = -1
        var chunkEnd = -1
        for (part in parts) {
            if (chunkStart < 0) {
                chunkStart = part.first
                chunkEnd = part.last
                continue
            }
            if (part.last - chunkStart + 1 <= MAX_SENTENCE_LENGTH) {
                chunkEnd = part.last
            } else {
                merged += toSentence(chapterText, chunkStart..chunkEnd, baseOffset)
                chunkStart = part.first
                chunkEnd = part.last
            }
        }
        if (chunkStart >= 0) merged += toSentence(chapterText, chunkStart..chunkEnd, baseOffset)
        return merged
    }

    private fun trimRange(text: String, range: IntRange): IntRange? {
        var start = range.first
        var end = range.last
        while (start <= end && text[start].isWhitespace()) start++
        while (end >= start && text[end].isWhitespace()) end--
        return if (start > end) null else start..end
    }

    private fun toSentence(chapterText: String, range: IntRange, baseOffset: Int): Sentence = Sentence(
        text = chapterText.substring(range.first, range.last + 1),
        startOffset = baseOffset + range.first,
        endOffset = baseOffset + range.last + 1,
    )
}
