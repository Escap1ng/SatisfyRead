package com.satisfyread.app.data.importer

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpubParserTest {

    @Test
    fun `parses spine with ncx titles and cleaned text`() {
        val bytes = buildEpub(
            opf = """
                <?xml version="1.0" encoding="utf-8"?>
                <package xmlns="http://www.idpf.org/2007/opf" version="3.0">
                  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                    <dc:title>测试之书</dc:title>
                  </metadata>
                  <manifest>
                    <item id="c1" href="chap1.xhtml" media-type="application/xhtml+xml"/>
                    <item id="c2" href="chap2.xhtml" media-type="application/xhtml+xml"/>
                    <item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>
                  </manifest>
                  <spine toc="ncx">
                    <itemref idref="c1"/>
                    <itemref idref="c2"/>
                  </spine>
                </package>
            """.trimIndent(),
            extraFiles = mapOf(
                "toc.ncx" to """
                    <?xml version="1.0" encoding="utf-8"?>
                    <ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1">
                      <navMap>
                        <navPoint id="n1">
                          <navLabel><text>第一章 初见</text></navLabel>
                          <content src="chap1.xhtml#top"/>
                        </navPoint>
                        <navPoint id="n2">
                          <navLabel><text>第二章 再会</text></navLabel>
                          <content src="chap2.xhtml"/>
                        </navPoint>
                      </navMap>
                    </ncx>
                """.trimIndent(),
                "chap1.xhtml" to """
                    <html xmlns="http://www.w3.org/1999/xhtml"><head><title>不应出现</title><style>.x{}</style></head>
                    <body>
                      <h1>第一章 初见</h1>
                      <p>他推开门&amp;看见光。</p>
                      <script>alert('x')</script>
                      <p>第二段<br/>换行。</p>
                    </body></html>
                """.trimIndent(),
                "chap2.xhtml" to "<html><body><p>风停了。</p></body></html>",
            ),
        )

        val parsed = EpubParser.parse(bytes)
        assertEquals("测试之书", parsed.title)
        assertEquals(2, parsed.chapters.size)
        assertEquals("第一章 初见", parsed.chapters[0].title)
        assertEquals("第二章 再会", parsed.chapters[1].title)

        val first = parsed.text.substring(
            parsed.chapters[0].startOffset,
            parsed.chapters[0].endOffset,
        )
        assertTrue(first.contains("他推开门&看见光。"))
        assertTrue(first.contains("第二段\n换行。"))
        assertFalse(first.contains("alert"))
        assertFalse(first.contains("不应出现"))
        assertFalse(first.trimStart().startsWith("第一章"))

        val second = parsed.text.substring(
            parsed.chapters[1].startOffset,
            parsed.chapters[1].endOffset,
        )
        assertEquals("风停了。", second)
    }

    @Test
    fun `uses epub3 nav titles when ncx is absent`() {
        val bytes = buildEpub(
            opf = """
                <?xml version="1.0" encoding="utf-8"?>
                <package xmlns="http://www.idpf.org/2007/opf" version="3.0">
                  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>导航之书</dc:title></metadata>
                  <manifest>
                    <item id="c1" href="chap1.xhtml" media-type="application/xhtml+xml"/>
                    <item id="c2" href="chap2.xhtml" media-type="application/xhtml+xml"/>
                    <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
                  </manifest>
                  <spine>
                    <itemref idref="c1"/>
                    <itemref idref="c2"/>
                  </spine>
                </package>
            """.trimIndent(),
            extraFiles = mapOf(
                "nav.xhtml" to """
                    <html><body>
                    <nav epub:type="toc"><ol>
                      <li><a href="chap1.xhtml">序章</a></li>
                      <li><a href="chap2.xhtml#end">终章</a></li>
                    </ol></nav>
                    </body></html>
                """.trimIndent(),
                "chap1.xhtml" to "<html><body><p>开端。</p></body></html>",
                "chap2.xhtml" to "<html><body><p>收束。</p></body></html>",
            ),
        )

        val parsed = EpubParser.parse(bytes)
        assertEquals("序章", parsed.chapters[0].title)
        assertEquals("终章", parsed.chapters[1].title)
    }

    @Test
    fun `falls back to heading then file name`() {
        val bytes = buildEpub(
            opf = """
                <?xml version="1.0" encoding="utf-8"?>
                <package xmlns="http://www.idpf.org/2007/opf" version="3.0">
                  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/"/>
                  <manifest>
                    <item id="c1" href="chap1.xhtml" media-type="application/xhtml+xml"/>
                    <item id="c2" href="chap2.xhtml" media-type="application/xhtml+xml"/>
                  </manifest>
                  <spine>
                    <itemref idref="c1"/>
                    <itemref idref="c2"/>
                  </spine>
                </package>
            """.trimIndent(),
            extraFiles = mapOf(
                "chap1.xhtml" to "<html><body><h2>夜航</h2><p>正文一。</p></body></html>",
                "chap2.xhtml" to "<html><body><p>正文二。</p></body></html>",
            ),
        )

        val parsed = EpubParser.parse(bytes)
        assertEquals("夜航", parsed.chapters[0].title)
        assertEquals("chap2", parsed.chapters[1].title)
    }

    private fun buildEpub(opf: String, extraFiles: Map<String, String>): ByteArray {
        val entries = LinkedHashMap<String, String>()
        entries["META-INF/container.xml"] =
            """<?xml version="1.0"?><container xmlns="urn:oasis:names:tc:opendocument:xmlns:container" version="1.0"><rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles></container>"""
        entries["OEBPS/content.opf"] = opf
        extraFiles.forEach { (name, content) -> entries["OEBPS/$name"] = content }
        return buildZip(entries)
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
