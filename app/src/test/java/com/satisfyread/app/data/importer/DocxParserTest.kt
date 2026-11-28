package com.satisfyread.app.data.importer

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DocxParserTest {

    @Test
    fun `extracts paragraphs across runs and breaks`() {
        val document = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:r><w:t>第一</w:t></w:r><w:r><w:t>章 开始</w:t></w:r></w:p>
                <w:p><w:r><w:t>你好</w:t></w:r><w:br/><w:r><w:t>世界</w:t></w:r></w:p>
              </w:body>
            </w:document>
        """.trimIndent()

        val text = DocxParser.extractText(buildZip(mapOf("word/document.xml" to document)))
        assertEquals("第一章 开始\n你好\n世界", text)
    }

    @Test
    fun `throws when document xml is missing`() {
        val bytes = buildZip(mapOf("word/styles.xml" to "<x/>"))
        assertThrows(IOException::class.java) { DocxParser.extractText(bytes) }
    }

    private fun buildZip(entries: Map<String, String>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }
}
