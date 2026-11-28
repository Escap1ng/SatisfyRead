package com.satisfyread.app.data.importer

import java.io.IOException
import org.w3c.dom.Element
import org.w3c.dom.Node

/**
 * DOCX → 纯文本：只读 word/document.xml，按段落（w:p）拼接 run 文本；
 * 表格内的段落同样按文档顺序提取。
 */
object DocxParser {

    private const val W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    private const val MAX_ENTRY_BYTES = 64L * 1024 * 1024

    fun extractText(bytes: ByteArray): String {
        if (!ZipSupport.looksLikeZip(bytes)) throw IOException("不是有效的 DOCX 文件")
        val documentBytes = ZipSupport.readEntry(bytes, "word/document.xml", MAX_ENTRY_BYTES)
            ?: throw IOException("不是有效的 DOCX：缺少 word/document.xml")
        val document = XmlSupport.parse(documentBytes)
            ?: throw IOException("DOCX 的 document.xml 解析失败")

        val builder = StringBuilder()
        val preferred = document.getElementsByTagNameNS(W_NS, "p")
        val paragraphs = if (preferred.length > 0) preferred else document.getElementsByTagNameNS("*", "p")
        for (index in 0 until paragraphs.length) {
            val paragraph = paragraphs.item(index) as? Element ?: continue
            appendParagraph(paragraph, builder)
            builder.append('\n')
        }
        return normalize(builder.toString())
    }

    private fun appendParagraph(paragraph: Element, out: StringBuilder) {
        val children = paragraph.childNodes
        for (index in 0 until children.length) {
            val node = children.item(index)
            if (node !is Element) continue
            when (node.localName ?: node.nodeName.substringAfterLast(':')) {
                "p" -> Unit
                "t" -> out.append(node.textContent)
                "tab" -> out.append('\t')
                "br", "cr" -> out.append('\n')
                "delText", "instrText" -> Unit
                else -> appendParagraph(node, out)
            }
        }
    }

    private fun normalize(raw: String): String {
        var text = raw.replace('\u00A0', ' ')
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        text = text.lines().joinToString("\n") { it.trim() }
        text = text.replace(Regex("[ \\t]+\\n"), "\n")
        text = text.replace(Regex("\\n{3,}"), "\n\n")
        return text.trim()
    }
}
