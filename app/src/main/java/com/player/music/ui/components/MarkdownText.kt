package com.player.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import com.player.music.ui.theme.Color
import com.player.music.ui.theme.Dimens

/**
 * 轻量 Markdown 渲染（AI 回复正文用）
 *
 * 支持：标题（# ~ ######）、无序/有序列表、代码块（```）、行内代码（`code`）、
 * 加粗（**x** / __x__）、斜体（*x* / _x_）、删除线（~~x~~）、链接（[text](url) 只显示文字）、
 * 引用（> x）、分割线（---），以及段落换行。
 *
 * 不引第三方库（项目没有 markdown 依赖），按行切块后用 AnnotatedString 做行内样式。
 */
@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    color: ComposeColor = Color.Black,
    fontSize: TextUnit = Dimens.normalFontSize
) {
    val blocks = remember(markdown) { MarkdownParser.parse(markdown) }
    if (blocks.isEmpty()) return

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(Dimens.smallGap)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> Text(
                    text = MarkdownParser.inline(block.text, color),
                    color = color,
                    fontSize = when (block.level) {
                        1 -> Dimens.mdH1
                        2 -> Dimens.mdH2
                        else -> Dimens.mdH3
                    },
                    fontWeight = FontWeight.Bold
                )

                is MarkdownBlock.Paragraph -> Text(
                    text = MarkdownParser.inline(block.text, color),
                    color = color,
                    fontSize = fontSize
                )

                is MarkdownBlock.Bullet -> Row(modifier = Modifier.fillMaxWidth()) {
                    Text(text = "•", color = color, fontSize = fontSize)
                    Spacer(modifier = Modifier.width(Dimens.smallGap))
                    Text(
                        text = MarkdownParser.inline(block.text, color),
                        color = color,
                        fontSize = fontSize,
                        modifier = Modifier.weight(1f)
                    )
                }

                is MarkdownBlock.Ordered -> Row(modifier = Modifier.fillMaxWidth()) {
                    Text(text = "${block.marker}.", color = color, fontSize = fontSize)
                    Spacer(modifier = Modifier.width(Dimens.smallGap))
                    Text(
                        text = MarkdownParser.inline(block.text, color),
                        color = color,
                        fontSize = fontSize,
                        modifier = Modifier.weight(1f)
                    )
                }

                is MarkdownBlock.Quote -> Text(
                    text = MarkdownParser.inline(block.text, Color.Secondary),
                    color = Color.Secondary,
                    fontSize = fontSize,
                    fontStyle = FontStyle.Italic
                )

                is MarkdownBlock.Code -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.PageBackground, RoundedCornerShape(Dimens.btnBorderRadius))
                        .padding(Dimens.smallGap)
                ) {
                    Text(
                        text = block.code,
                        color = color,
                        fontSize = Dimens.mdCodeFontSize,
                        fontFamily = FontFamily.Monospace
                    )
                }

                MarkdownBlock.Divider -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Dimens.borderSize)
                        .background(Color.Gray.copy(alpha = 0.4f))
                )
            }
        }
    }
}

/** Markdown 块类型 */
sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data class Bullet(val text: String) : MarkdownBlock
    data class Ordered(val marker: String, val text: String) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class Code(val code: String, val lang: String?) : MarkdownBlock
    data object Divider : MarkdownBlock
}

/**
 * 极简 Markdown 解析：按行切块 + 行内样式
 */
object MarkdownParser {

    private val headingRegex = Regex("^(#{1,6})\\s+(.*)$")
    private val bulletRegex = Regex("^\\s*[-*+]\\s+(.*)$")
    private val orderedRegex = Regex("^\\s*(\\d{1,3})[.)]\\s+(.*)$")
    private val quoteRegex = Regex("^\\s*>\\s?(.*)$")
    private val dividerRegex = Regex("^\\s*([-*_])(\\s*\\1){2,}\\s*$")
    private val fenceRegex = Regex("^\\s*```(.*)$")

    fun parse(markdown: String): List<MarkdownBlock> {
        if (markdown.isBlank()) return emptyList()
        val blocks = mutableListOf<MarkdownBlock>()
        val paragraph = StringBuilder()

        fun flushParagraph() {
            if (paragraph.isNotEmpty()) {
                blocks.add(MarkdownBlock.Paragraph(paragraph.toString().trim()))
                paragraph.setLength(0)
            }
        }

        val lines = markdown.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            val trimmed = line.trim()

            // 代码块 ```
            val fence = fenceRegex.find(line)
            if (fence != null) {
                flushParagraph()
                val lang = fence.groupValues[1].trim().ifEmpty { null }
                val code = StringBuilder()
                index += 1
                while (index < lines.size && fenceRegex.find(lines[index]) == null) {
                    if (code.isNotEmpty()) code.append('\n')
                    code.append(lines[index])
                    index += 1
                }
                blocks.add(MarkdownBlock.Code(code.toString(), lang))
                index += 1 // 跳过闭合 ```
                continue
            }

            when {
                trimmed.isEmpty() -> flushParagraph()

                dividerRegex.matches(line) -> {
                    flushParagraph()
                    blocks.add(MarkdownBlock.Divider)
                }

                headingRegex.matches(trimmed) -> {
                    flushParagraph()
                    val match = headingRegex.find(trimmed)!!
                    blocks.add(
                        MarkdownBlock.Heading(
                            level = match.groupValues[1].length,
                            text = match.groupValues[2].trim()
                        )
                    )
                }

                bulletRegex.matches(line) -> {
                    flushParagraph()
                    blocks.add(MarkdownBlock.Bullet(bulletRegex.find(line)!!.groupValues[1].trim()))
                }

                orderedRegex.matches(line) -> {
                    flushParagraph()
                    val match = orderedRegex.find(line)!!
                    blocks.add(
                        MarkdownBlock.Ordered(
                            marker = match.groupValues[1],
                            text = match.groupValues[2].trim()
                        )
                    )
                }

                quoteRegex.matches(line) -> {
                    flushParagraph()
                    blocks.add(MarkdownBlock.Quote(quoteRegex.find(line)!!.groupValues[1].trim()))
                }

                else -> {
                    if (paragraph.isNotEmpty()) paragraph.append('\n')
                    paragraph.append(trimmed)
                }
            }
            index += 1
        }
        flushParagraph()
        return blocks
    }

    private val codeSpanRegex = Regex("`([^`]+)`")
    private val boldRegex = Regex("(\\*\\*|__)(.+?)\\1")
    private val strikeRegex = Regex("~~(.+?)~~")
    private val italicRegex = Regex("(?<!\\*)\\*(?!\\*)(.+?)(?<!\\*)\\*(?!\\*)")
    private val linkRegex = Regex("\\[([^\\]]+)]\\(([^)]*)\\)")

    /**
     * 行内样式：`code` / **加粗** / ~~删除线~~ / *斜体* / [文字](链接)
     * 逐段扫描，命中后把内容交给对应样式，未命中按普通文字输出
     */
    fun inline(text: String, color: ComposeColor): AnnotatedString {
        if (text.isEmpty()) return AnnotatedString("")
        return buildAnnotatedString {
            var cursor = 0
            while (cursor < text.length) {
                val rest = text.substring(cursor)
                val code = codeSpanRegex.find(rest)?.takeIf { it.range.first == 0 }
                val bold = boldRegex.find(rest)?.takeIf { it.range.first == 0 }
                val strike = strikeRegex.find(rest)?.takeIf { it.range.first == 0 }
                val italic = italicRegex.find(rest)?.takeIf { it.range.first == 0 }
                val link = linkRegex.find(rest)?.takeIf { it.range.first == 0 }

                val hit = listOfNotNull(
                    code?.let { Triple(it, "code", it.groupValues[1]) },
                    bold?.let { Triple(it, "bold", it.groupValues[2]) },
                    strike?.let { Triple(it, "strike", it.groupValues[1]) },
                    italic?.let { Triple(it, "italic", it.groupValues[1]) },
                    link?.let { Triple(it, "link", it.groupValues[1]) }
                ).minByOrNull { it.first.range.first }

                if (hit == null) {
                    append(rest)
                    break
                }
                val (match, type, content) = hit
                if (match.range.first > 0) {
                    append(rest.substring(0, match.range.first))
                }
                when (type) {
                    "code" -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) {
                        append(content)
                    }
                    "bold" -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(inline(content, color))
                    }
                    "strike" -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                        append(inline(content, color))
                    }
                    "italic" -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(inline(content, color))
                    }
                    else -> withStyle(
                        SpanStyle(color = Color.Primary, textDecoration = TextDecoration.Underline)
                    ) {
                        append(content)
                    }
                }
                cursor += match.range.last + 1
            }
        }
    }
}
