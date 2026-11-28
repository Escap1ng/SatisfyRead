package com.satisfyread.app.core.text

import java.nio.charset.Charset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextEncodingTest {

    @Test
    fun `decodes plain utf8 chinese`() {
        val original = "第一章 初见。你好，世界。"
        val decoded = TextEncoding.decode(original.toByteArray(Charsets.UTF_8))
        assertEquals("UTF-8", decoded.charsetName)
        assertEquals(original, decoded.text)
    }

    @Test
    fun `falls back to gb18030 for legacy chinese`() {
        val gb = Charset.forName("GB18030")
        val original = "第三章 旧梦：他说“走吧”。"
        val decoded = TextEncoding.decode(original.toByteArray(gb))
        assertTrue(Charset.isSupported("GB18030"))
        assertEquals("GB18030", decoded.charsetName)
        assertEquals(original, decoded.text)
    }

    @Test
    fun `strips utf8 bom`() {
        val body = "简介".toByteArray(Charsets.UTF_8)
        val withBom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + body
        val decoded = TextEncoding.decode(withBom)
        assertEquals("UTF-8", decoded.charsetName)
        assertEquals("简介", decoded.text)
    }

    @Test
    fun `ascii is valid utf8`() {
        val decoded = TextEncoding.decode("hello world\n".toByteArray(Charsets.US_ASCII))
        assertEquals("UTF-8", decoded.charsetName)
        assertEquals("hello world\n", decoded.text)
    }
}
