package com.satisfyread.app.data.importer

import com.satisfyread.app.core.text.ChapterParser
import com.satisfyread.app.core.text.TextEncoding
import java.io.ByteArrayOutputStream
import java.io.IOException
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node

/**
 * EPUB → 纯文本：解 container.xml / OPF，按 spine 顺序提取 XHTML 正文；
 * 章节标题优先取 NCX（EPUB2）或 nav（EPUB3），再退回文档内 h1–h3 与文件名。
 */
object EpubParser {

    data class ParsedBook(
        val title: String?,
        val text: String,
        val chapters: List<ChapterParser.ParsedChapter>,
    )

    private const val OPF_NS = "http://www.idpf.org/2007/opf"
    private const val DC_NS = "http://purl.org/dc/elements/1.1/"
    private const val CONTAINER_NS = "urn:oasis:names:tc:opendocument:xmlns:container"
    private val XHTML_TYPES = setOf("application/xhtml+xml", "text/html")
    private val ALLOWED_ENTRY = Regex("(?i).*\\.(xhtml|html|htm|xml|opf|ncx)$")
    private const val MAX_ENTRY_BYTES = 32L * 1024 * 1024
    private const val MAX_TOTAL_BYTES = 128L * 1024 * 1024

    fun parse(bytes: ByteArray): ParsedBook {
        if (!ZipSupport.looksLikeZip(bytes)) throw IOException("不是有效的 EPUB 文件")
        val entries = ZipSupport.readMatchingEntries(
            bytes = bytes,
            match = { ALLOWED_ENTRY.matches(it) },
            maxEntryBytes = MAX_ENTRY_BYTES,
            maxTotalBytes = MAX_TOTAL_BYTES,
        )
        val containerBytes = entries["META-INF/container.xml"]
            ?: throw IOException("不是有效的 EPUB：缺少 META-INF/container.xml")
        val opfPath = parseContainerPath(containerBytes)
            ?: throw IOException("EPUB 缺少 rootfile 声明")
        val opfBytes = entries[opfPath] ?: throw IOException("EPUB 缺少 OPF：$opfPath")
        val opf = parseOpf(opfBytes)
        val opfDir = opfPath.substringBeforeLast('/', "")

        val tocTitles = parseTocTitles(entries, opf, opfDir)
        val builder = StringBuilder()
        val chapters = mutableListOf<ChapterParser.ParsedChapter>()

        for (idref in opf.spineIds) {
            val item = opf.manifest[idref] ?: continue
            if (item.mediaType !in XHTML_TYPES) continue
            val docPath = resolvePath(opfDir, item.href)
            val docBytes = entries[docPath] ?: continue
            val raw = TextEncoding.decode(docBytes).text
            val extracted = extractText(raw)
            if (extracted.text.isBlank()) continue

            val title = tocTitles[docPath]?.takeIf { it.isNotBlank() }
                ?: extracted.heading?.takeIf { it.isNotBlank() }
                ?: docPath.substringAfterLast('/').substringBeforeLast('.')

            var body = extracted.text
            val withoutHeading = dropLeadingTitle(body, title)
            if (withoutHeading.isNotBlank()) body = withoutHeading
            if (body.isBlank()) continue

            if (builder.isNotEmpty()) builder.append("\n\n")
            val start = builder.length
            builder.append(body)
            val end = builder.length
            chapters += ChapterParser.ParsedChapter(title.trim(), start, end)
        }

        if (chapters.isEmpty()) throw IOException("EPUB 中没有可读文本")
        return ParsedBook(
            title = opf.title?.trim()?.takeIf { it.isNotEmpty() },
            text = builder.toString(),
            chapters = chapters,
        )
    }

    private data class ManifestItem(
        val href: String,
        val mediaType: String,
        val properties: String,
    )

    private data class OpfData(
        val title: String?,
        val manifest: Map<String, ManifestItem>,
        val spineIds: List<String>,
        val tocId: String?,
    )

    private fun parseContainerPath(bytes: ByteArray): String? {
        val doc = XmlSupport.parse(bytes) ?: return null
        val preferred = doc.getElementsByTagNameNS(CONTAINER_NS, "rootfile")
        val fallback = doc.getElementsByTagNameNS("*", "rootfile")
        val nodes = if (preferred.length > 0) preferred else fallback
        val element = nodes.item(0) as? Element ?: return null
        return element.getAttribute("full-path")
            .takeIf { it.isNotBlank() }
            ?.replace('\\', '/')
            ?.trimStart('/')
    }

    private fun parseOpf(bytes: ByteArray): OpfData {
        val doc = XmlSupport.parse(bytes) ?: throw IOException("EPUB 的 OPF 解析失败")
        val manifest = mutableMapOf<String, ManifestItem>()
        val items = doc.getElementsByTagNameNS("*", "item")
        for (index in 0 until items.length) {
            val element = items.item(index) as? Element ?: continue
            val id = element.getAttribute("id").takeIf { it.isNotBlank() } ?: continue
            val href = element.getAttribute("href").takeIf { it.isNotBlank() } ?: continue
            manifest[id] = ManifestItem(
                href = href,
                mediaType = element.getAttribute("media-type").trim().lowercase(),
                properties = element.getAttribute("properties"),
            )
        }
        val spineIds = mutableListOf<String>()
        val refs = doc.getElementsByTagNameNS("*", "itemref")
        for (index in 0 until refs.length) {
            val element = refs.item(index) as? Element ?: continue
            element.getAttribute("idref").takeIf { it.isNotBlank() }?.let(spineIds::add)
        }
        val spines = doc.getElementsByTagNameNS("*", "spine")
        val spine = if (spines.length > 0) spines.item(0) as? Element else null
        val tocId = spine?.getAttribute("toc")?.takeIf { it.isNotBlank() }
        val title = firstText(doc, DC_NS, "title") ?: firstText(doc, "*", "title")
        return OpfData(title, manifest, spineIds, tocId)
    }

    private fun parseTocTitles(
        entries: Map<String, ByteArray>,
        opf: OpfData,
        opfDir: String,
    ): Map<String, String> {
        val titles = LinkedHashMap<String, String>()
        val ncxItem = opf.tocId?.let { opf.manifest[it] }
            ?: opf.manifest.values.firstOrNull { it.mediaType == "application/x-dtbncx+xml" }
        if (ncxItem != null) {
            val ncxPath = resolvePath(opfDir, ncxItem.href)
            entries[ncxPath]?.let { parseNcxTitles(it, ncxPath.substringBeforeLast('/', ""), titles) }
        }
        if (titles.isEmpty()) {
            val navItem = opf.manifest.values.firstOrNull { item ->
                item.properties.split(' ').any { it == "nav" }
            }
            if (navItem != null) {
                val navPath = resolvePath(opfDir, navItem.href)
                entries[navPath]?.let { parseNavTitles(it, navPath.substringBeforeLast('/', ""), titles) }
            }
        }
        return titles
    }

    private fun parseNcxTitles(bytes: ByteArray, baseDir: String, out: MutableMap<String, String>) {
        val doc = XmlSupport.parse(bytes) ?: return
        val points = doc.getElementsByTagNameNS("*", "navPoint")
        for (index in 0 until points.length) {
            val point = points.item(index) as? Element ?: continue
            val label = directChild(point, "navLabel") ?: continue
            val textElement = firstDescendant(label, "text") ?: continue
            val title = textElement.textContent?.trim().orEmpty()
            if (title.isEmpty()) continue
            val content = directChild(point, "content") ?: continue
            val src = content.getAttribute("src").takeIf { it.isNotBlank() } ?: continue
            val path = resolvePath(baseDir, src)
            if (path !in out) out[path] = title
        }
    }

    private val ANCHOR = Regex("(?is)<a\\b[^>]*?href\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')[^>]*>(.*?)</a>")

    private fun parseNavTitles(bytes: ByteArray, baseDir: String, out: MutableMap<String, String>) {
        val html = TextEncoding.decode(bytes).text
        for (match in ANCHOR.findAll(html)) {
            val href = match.groupValues[1].ifBlank { match.groupValues[2] }.trim()
            if (href.isEmpty() || href.startsWith("http", ignoreCase = true)) continue
            val title = cleanInline(match.groupValues[3])
            if (title.isEmpty()) continue
            val path = resolvePath(baseDir, href)
            if (path !in out) out[path] = title
        }
    }

    private data class ExtractedText(val text: String, val heading: String?)

    private fun extractText(html: String): ExtractedText {
        var raw = html
        raw = raw.replace(Regex("(?is)<!--.*?-->"), "")
        raw = raw.replace(Regex("(?is)<head\\b.*?</head>"), "")
        raw = raw.replace(Regex("(?is)<(script|style)\\b.*?</\\1>"), "")

        val heading = Regex("(?is)<h[1-3][^>]*>(.*?)</h[1-3]>")
            .find(raw)?.groupValues?.get(1)
            ?.let(::cleanInline)
            ?.takeIf { it.isNotBlank() }

        var body = raw.replace(
            Regex("(?is)<br\\s*/?>|</p>|</div>|</h[1-6]>|</li>|</tr>|</blockquote>|</section>|</article>|</td>"),
            "\n",
        )
        body = body.replace(Regex("(?is)<[^>]+>"), "")
        body = decodeEntities(body)
        return ExtractedText(normalizeText(body), heading)
    }

    private fun cleanInline(fragment: String): String {
        val stripped = fragment.replace(Regex("(?is)<[^>]+>"), " ")
        return decodeEntities(stripped).replace(Regex("\\s+"), " ").trim()
    }

    private fun normalizeText(text: String): String {
        var normalized = text
            .replace('\u00A0', ' ')
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        normalized = normalized.lines().joinToString("\n") { it.trim() }
        normalized = normalized.replace(Regex("\\n{3,}"), "\n\n")
        return normalized.trim()
    }

    private fun dropLeadingTitle(text: String, title: String): String {
        val newline = text.indexOf('\n')
        val firstLine = (if (newline >= 0) text.substring(0, newline) else text).trim()
        if (firstLine.isEmpty() || firstLine != title.trim()) return text
        return text.substring(if (newline >= 0) newline + 1 else text.length).trim()
    }

    private fun decodeEntities(text: String): String = ENTITY.replace(text) { match ->
        val body = match.groupValues[1]
        when {
            body.startsWith("#x", ignoreCase = true) -> codePoint(body.substring(2), 16, match.value)
            body.startsWith("#") -> codePoint(body.substring(1), 10, match.value)
            else -> NAMED_ENTITIES[body.lowercase()] ?: match.value
        }
    }

    private fun codePoint(raw: String, radix: Int, fallback: String): String {
        val value = raw.toIntOrNull(radix) ?: return fallback
        if (!Character.isValidCodePoint(value)) return fallback
        return String(Character.toChars(value))
    }

    private fun resolvePath(baseDir: String, href: String): String {
        val cleaned = href.substringBefore('#').substringBefore('?')
        val decoded = percentDecode(cleaned)
        val segments = ArrayDeque<String>()
        if (!decoded.startsWith("/")) {
            baseDir.split('/').filter { it.isNotEmpty() }.forEach(segments::addLast)
        }
        for (segment in decoded.split('/')) {
            when (segment) {
                "", "." -> Unit
                ".." -> if (segments.isNotEmpty()) segments.removeLast()
                else -> segments.addLast(segment)
            }
        }
        return segments.joinToString("/")
    }

    private fun percentDecode(input: String): String {
        if ('%' !in input) return input
        val bytes = ByteArrayOutputStream(input.length)
        var index = 0
        while (index < input.length) {
            val ch = input[index]
            if (ch == '%' && index + 2 < input.length) {
                val value = input.substring(index + 1, index + 3).toIntOrNull(16)
                if (value != null) {
                    bytes.write(value)
                    index += 3
                    continue
                }
            }
            val encoded = ch.toString().toByteArray(Charsets.UTF_8)
            bytes.write(encoded, 0, encoded.size)
            index += 1
        }
        return bytes.toString(Charsets.UTF_8.name())
    }

    private fun firstText(doc: Document, namespace: String, localName: String): String? {
        val nodes = doc.getElementsByTagNameNS(namespace, localName)
        for (index in 0 until nodes.length) {
            val text = (nodes.item(index) as? Element)?.textContent?.trim()
            if (!text.isNullOrEmpty()) return text
        }
        return null
    }

    private fun directChild(element: Element, localName: String): Element? {
        val children = element.childNodes
        for (index in 0 until children.length) {
            val child = children.item(index) as? Element ?: continue
            if (child.localName == localName || child.nodeName.substringAfterLast(':') == localName) {
                return child
            }
        }
        return null
    }

    private fun firstDescendant(element: Element, localName: String): Element? {
        val children = element.childNodes
        for (index in 0 until children.length) {
            val child = children.item(index)
            if (child is Element) {
                if (child.localName == localName || child.nodeName.substringAfterLast(':') == localName) {
                    return child
                }
                firstDescendant(child, localName)?.let { return it }
            }
        }
        return null
    }

    private val ENTITY = Regex("&(#x?[0-9A-Fa-f]+|[a-zA-Z]+);")

    private val NAMED_ENTITIES = mapOf(
        "amp" to "&",
        "lt" to "<",
        "gt" to ">",
        "quot" to "\"",
        "apos" to "'",
        "nbsp" to " ",
        "mdash" to "—",
        "ndash" to "–",
        "hellip" to "…",
        "ldquo" to "“",
        "rdquo" to "”",
        "lsquo" to "‘",
        "rsquo" to "’",
        "middot" to "·",
    )
}
