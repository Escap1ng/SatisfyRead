package com.satisfyread.app.core.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SentenceSplitterTest {

    @Test
    fun `splits by terminal punctuation and newlines`() {
        val text = "他说：“走吧。”然后离开。\n外面下雨了？"
        val sentences = SentenceSplitter.split(text, baseOffset = 100)
        assertEquals(3, sentences.size)
        assertEquals("他说：“走吧。”", sentences[0].text)
        assertEquals("然后离开。", sentences[1].text)
        assertEquals("外面下雨了？", sentences[2].text)
    }

    @Test
    fun `offsets point back into source`() {
        val text = "第一句。第二句！\n第三句？"
        val base = 50
        val sentences = SentenceSplitter.split(text, base)
        assertEquals(3, sentences.size)
        for (sentence in sentences) {
            assertEquals(
                sentence.text,
                text.substring(sentence.startOffset - base, sentence.endOffset - base),
            )
        }
    }

    @Test
    fun `splits long sentence at commas within limit`() {
        val text = "他慢慢地走进那间堆满旧书的房间，拉开窗帘，阳光照在桌面上，灰尘在光柱里浮动，远处传来若有若无的钟声。"
        val sentences = SentenceSplitter.split(text, baseOffset = 0)
        assertTrue(sentences.size > 1)
        assertTrue(sentences.all { it.text.length <= SentenceSplitter.MAX_SENTENCE_LENGTH })
    }

    @Test
    fun `keeps sentence without commas intact`() {
        val text = "这一句没有任何逗号所以无法继续拆分下去但它依然应该保持完整不能被强制切断。"
        assertTrue(text.length > SentenceSplitter.MAX_SENTENCE_LENGTH)
        val sentences = SentenceSplitter.split(text, 0)
        assertEquals(1, sentences.size)
        assertEquals(text, sentences[0].text)
    }
}
