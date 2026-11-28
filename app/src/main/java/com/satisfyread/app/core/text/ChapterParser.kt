package com.satisfyread.app.core.text

/**
 * 按常见章节标题行切分全文；章节区间为 [startOffset, endOffset) 的绝对偏移。
 */
object ChapterParser {

    private val CHAPTER_LINE = Regex(
        pattern = "^[ \\t\\u3000]*(第[零一二三四五六七八九十百千万亿0-9０-９]{1,12}[章回节][^\\n]{0,30})[ \\t\\u3000]*$",
        options = setOf(RegexOption.MULTILINE),
    )

    data class ParsedChapter(
        val title: String,
        val startOffset: Int,
        val endOffset: Int,
    )

    fun parse(text: String): List<ParsedChapter> {
        if (text.isEmpty()) return listOf(ParsedChapter("全文", 0, 0))
        val matches = CHAPTER_LINE.findAll(text).toList()
        if (matches.isEmpty()) return listOf(ParsedChapter("全文", 0, text.length))

        val chapters = mutableListOf<ParsedChapter>()
        val firstStart = matches.first().range.first
        if (text.substring(0, firstStart).isNotBlank()) {
            chapters += ParsedChapter("前言", 0, firstStart)
        }
        matches.forEachIndexed { index, match ->
            val start = match.range.first
            val end = if (index + 1 < matches.size) matches[index + 1].range.first else text.length
            chapters += ParsedChapter(match.groupValues[1].trim(), start, end)
        }
        return chapters
    }
}
