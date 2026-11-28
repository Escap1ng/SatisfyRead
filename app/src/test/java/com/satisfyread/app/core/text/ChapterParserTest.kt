package com.satisfyread.app.core.text

import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterParserTest {

    @Test
    fun `parses chapters with preamble and titles`() {
        val text = "旧版简介文字\n\n第一章 初见\n内容一。\n第二章 再会\n内容二。"
        val chapters = ChapterParser.parse(text)
        assertEquals(3, chapters.size)

        assertEquals("前言", chapters[0].title)
        assertEquals(0, chapters[0].startOffset)

        assertEquals("第一章 初见", chapters[1].title)
        assertEquals("第二章 再会", chapters[2].title)

        assertEquals(
            "第一章 初见\n内容一。\n",
            text.substring(chapters[1].startOffset, chapters[1].endOffset),
        )
        assertEquals(
            "第二章 再会\n内容二。",
            text.substring(chapters[2].startOffset, chapters[2].endOffset),
        )
    }

    @Test
    fun `falls back to single chapter without headers`() {
        val text = "只有正文，没有标题。"
        val chapters = ChapterParser.parse(text)
        assertEquals(1, chapters.size)
        assertEquals("全文", chapters[0].title)
        assertEquals(0, chapters[0].startOffset)
        assertEquals(text.length, chapters[0].endOffset)
    }

    @Test
    fun `ignores inline mentions`() {
        val text = "他翻到第三章的时候已经是深夜了，书页在台灯下泛黄。\n正文继续。"
        val chapters = ChapterParser.parse(text)
        assertEquals(1, chapters.size)
        assertEquals("全文", chapters[0].title)
    }
}
