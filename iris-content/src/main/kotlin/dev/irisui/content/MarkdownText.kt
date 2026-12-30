package dev.irisui.content

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.irisui.core.IrisTheme
import dev.irisui.core.SmoothRoundedCornerShape

/** Block AST elements parsed by [IrisMarkdownParser]. */
sealed interface MarkdownBlock {
    data class Heading(val level: Int, val inlines: List<MarkdownInline>) : MarkdownBlock
    data class BulletItem(
        val indentLevel: Int,
        val orderedMarker: String?,
        val inlines: List<MarkdownInline>,
    ) : MarkdownBlock
    data class Quote(val inlines: List<MarkdownInline>) : MarkdownBlock
    data class CodeBlock(val code: String) : MarkdownBlock
    data class Table(
        val headers: List<List<MarkdownInline>>,
        val rows: List<List<List<MarkdownInline>>>,
    ) : MarkdownBlock
    data object Divider : MarkdownBlock
    data class Paragraph(val inlines: List<MarkdownInline>) : MarkdownBlock
}

/** Inline AST elements parsed by [IrisMarkdownParser]. */
sealed interface MarkdownInline {
    data class Text(val text: String) : MarkdownInline
    data class Bold(val children: List<MarkdownInline>) : MarkdownInline
    data class Italic(val children: List<MarkdownInline>) : MarkdownInline
    data class Strikethrough(val children: List<MarkdownInline>) : MarkdownInline
    data class Code(val code: String) : MarkdownInline
    data class Link(val label: String, val url: String) : MarkdownInline
}

/**
 * Pure-Kotlin, zero-dependency Markdown parser designed for GitHub Release notes.
 * Safely falls back to literal text on unclosed markers and guards `_` inside identifiers
 * such as `app_universal_release.apk`.
 */
object IrisMarkdownParser {
    private val headingRegex = Regex("""^(#{1,6})\s+(.*)$""")
    private val dividerRegex = Regex("""^([-*_])(\s*\1){2,}$""")
    private val unorderedListRegex = Regex("""^([ \t]*)([-*+])\s+(.*)$""")
    private val orderedListRegex = Regex("""^([ \t]*)(\d+[.)])\s+(.*)$""")
    private val tableSepRegex = Regex("""^\|?\s*:?-{2,}:?\s*(\|\s*:?-{2,}:?\s*)+\|?\s*$|^\|?\s*:?-{2,}:?\s*\|$""")

    fun parse(markdown: String): List<MarkdownBlock> {
        if (markdown.isBlank()) return emptyList()
        val lines = markdown.replace("\r\n", "\n").replace("\r", "\n").split('\n')
        val blocks = mutableListOf<MarkdownBlock>()
        var i = 0

        while (i < lines.size) {
            val rawLine = lines[i]
            val trimmed = rawLine.trim()

            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // Fenced code block
            if (trimmed.startsWith("```")) {
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines += lines[i]
                    i++
                }
                if (i < lines.size) i++
                blocks += MarkdownBlock.CodeBlock(codeLines.joinToString("\n"))
                continue
            }

            // Horizontal divider
            if (dividerRegex.matches(trimmed)) {
                blocks += MarkdownBlock.Divider
                i++
                continue
            }

            // Heading (#, ##, ###)
            headingRegex.matchEntire(trimmed)?.let { m ->
                val level = m.groupValues[1].length.coerceIn(1, 3)
                blocks += MarkdownBlock.Heading(level, parseInlines(m.groupValues[2].trim()))
                i++
                continue
            }

            // GFM table (header line + separator line)
            if (trimmed.contains('|') && i + 1 < lines.size && tableSepRegex.matches(lines[i + 1].trim())) {
                val headerCells = splitTableRow(trimmed).map { parseInlines(it) }
                val colCount = headerCells.size.coerceAtLeast(1)
                val rows = mutableListOf<List<List<MarkdownInline>>>()
                i += 2
                while (i < lines.size) {
                    val rowTrimmed = lines[i].trim()
                    if (rowTrimmed.isEmpty() || !rowTrimmed.contains('|')) break
                    val parsedCells = splitTableRow(rowTrimmed)
                    val normalized = List(colCount) { idx ->
                        parseInlines(parsedCells.getOrElse(idx) { "" })
                    }
                    rows += normalized
                    i++
                }
                blocks += MarkdownBlock.Table(headerCells, rows)
                continue
            }

            // Blockquote
            if (trimmed.startsWith(">")) {
                val quoteLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    quoteLines += lines[i].trim().removePrefix(">").trimStart()
                    i++
                }
                blocks += MarkdownBlock.Quote(parseInlines(quoteLines.joinToString("\n")))
                continue
            }

            // Unordered list item
            unorderedListRegex.matchEntire(rawLine)?.let { m ->
                val indent = countIndentSpaces(m.groupValues[1]) / 2
                blocks += MarkdownBlock.BulletItem(indent, null, parseInlines(m.groupValues[3].trim()))
                i++
                continue
            }

            // Ordered list item
            orderedListRegex.matchEntire(rawLine)?.let { m ->
                val indent = countIndentSpaces(m.groupValues[1]) / 2
                blocks += MarkdownBlock.BulletItem(indent, m.groupValues[2], parseInlines(m.groupValues[3].trim()))
                i++
                continue
            }

            // Paragraph (group consecutive plain lines)
            val paraLines = mutableListOf<String>()
            while (i < lines.size) {
                val cur = lines[i]
                val curTrim = cur.trim()
                if (curTrim.isEmpty() || isBlockStarter(cur, curTrim, lines, i)) break
                paraLines += curTrim
                i++
            }
            if (paraLines.isNotEmpty()) {
                blocks += MarkdownBlock.Paragraph(parseInlines(paraLines.joinToString("\n")))
            } else {
                // Defensive advance to avoid infinite loop
                blocks += MarkdownBlock.Paragraph(parseInlines(trimmed))
                i++
            }
        }
        return blocks
    }

    private fun countIndentSpaces(ws: String): Int =
        ws.sumOf { if (it == '\t') 2L else 1L }.toInt()

    private fun isBlockStarter(rawLine: String, trimmed: String, lines: List<String>, index: Int): Boolean {
        if (trimmed.startsWith("```") || trimmed.startsWith(">")) return true
        if (dividerRegex.matches(trimmed)) return true
        if (headingRegex.matches(trimmed)) return true
        if (unorderedListRegex.matches(rawLine) || orderedListRegex.matches(rawLine)) return true
        if (trimmed.contains('|') && index + 1 < lines.size && tableSepRegex.matches(lines[index + 1].trim())) {
            return true
        }
        return false
    }

    private fun splitTableRow(line: String): List<String> {
        var working = line.trim()
        if (working.startsWith("|")) working = working.substring(1)
        if (working.endsWith("|") && !working.endsWith("\\|")) working = working.dropLast(1)
        val cells = mutableListOf<String>()
        val sb = StringBuilder()
        var idx = 0
        while (idx < working.length) {
            val ch = working[idx]
            if (ch == '\\' && idx + 1 < working.length && working[idx + 1] == '|') {
                sb.append('|')
                idx += 2
            } else if (ch == '|') {
                cells += sb.toString().trim()
                sb.setLength(0)
                idx++
            } else {
                sb.append(ch)
                idx++
            }
        }
        cells += sb.toString().trim()
        return cells
    }

    fun parseInlines(input: String): List<MarkdownInline> {
        if (input.isEmpty()) return emptyList()
        val result = mutableListOf<MarkdownInline>()
        val plain = StringBuilder()
        var i = 0

        fun flushPlain() {
            if (plain.isNotEmpty()) {
                result += MarkdownInline.Text(plain.toString())
                plain.setLength(0)
            }
        }

        while (i < input.length) {
            val ch = input[i]

            // Inline code `...`
            if (ch == '`') {
                val close = input.indexOf('`', startIndex = i + 1)
                if (close > i + 1 && input.indexOf('\n', i + 1).let { it == -1 || it > close }) {
                    flushPlain()
                    result += MarkdownInline.Code(input.substring(i + 1, close))
                    i = close + 1
                    continue
                }
            }

            // Link [label](url)
            if (ch == '[') {
                val closeBracket = input.indexOf(']', startIndex = i + 1)
                if (closeBracket > i + 1 && closeBracket + 1 < input.length && input[closeBracket + 1] == '(') {
                    val closeParen = input.indexOf(')', startIndex = closeBracket + 2)
                    if (closeParen > closeBracket + 2) {
                        val label = input.substring(i + 1, closeBracket)
                        val url = input.substring(closeBracket + 2, closeParen)
                        flushPlain()
                        result += MarkdownInline.Link(label, url)
                        i = closeParen + 1
                        continue
                    }
                }
            }

            // Strikethrough ~~...~~
            if (ch == '~' && i + 1 < input.length && input[i + 1] == '~') {
                val close = findClosingMarker(input, i + 2, "~~", requireWordBoundary = false)
                if (close > i + 2) {
                    flushPlain()
                    result += MarkdownInline.Strikethrough(parseInlines(input.substring(i + 2, close)))
                    i = close + 2
                    continue
                }
            }

            // Bold **...** or __...__
            if ((ch == '*' || ch == '_') && i + 1 < input.length && input[i + 1] == ch) {
                val marker = "$ch$ch"
                val guardWord = ch == '_'
                val prevOk = !guardWord || i == 0 || !isWordChar(input[i - 1])
                if (prevOk) {
                    val close = findClosingMarker(input, i + 2, marker, requireWordBoundary = guardWord)
                    if (close > i + 2) {
                        flushPlain()
                        result += MarkdownInline.Bold(parseInlines(input.substring(i + 2, close)))
                        i = close + 2
                        continue
                    }
                }
            }

            // Italic *...* or _..._ (underscore strictly guarded at non-word boundaries)
            if (ch == '*' || ch == '_') {
                val guardWord = ch == '_'
                val prevOk = !guardWord || i == 0 || !isWordChar(input[i - 1])
                val nextOk = i + 1 < input.length && !input[i + 1].isWhitespace() && input[i + 1] != ch
                if (prevOk && nextOk) {
                    val close = findClosingSingleItalic(input, i + 1, ch, guardWord)
                    if (close > i + 1) {
                        flushPlain()
                        result += MarkdownInline.Italic(parseInlines(input.substring(i + 1, close)))
                        i = close + 1
                        continue
                    }
                }
            }

            plain.append(ch)
            i++
        }

        flushPlain()
        return result
    }

    private fun findClosingMarker(
        input: String,
        start: Int,
        marker: String,
        requireWordBoundary: Boolean,
    ): Int {
        var idx = start
        while (idx <= input.length - marker.length) {
            val found = input.indexOf(marker, startIndex = idx)
            if (found == -1) return -1
            if (found > start && !input[found - 1].isWhitespace()) {
                val afterIdx = found + marker.length
                val afterOk = !requireWordBoundary || afterIdx >= input.length || !isWordChar(input[afterIdx])
                if (afterOk) return found
            }
            idx = found + 1
        }
        return -1
    }

    private fun findClosingSingleItalic(
        input: String,
        start: Int,
        delim: Char,
        requireWordBoundary: Boolean,
    ): Int {
        var idx = start
        while (idx < input.length) {
            val c = input[idx]
            if (c == '`') {
                val closeCode = input.indexOf('`', startIndex = idx + 1)
                if (closeCode != -1) {
                    idx = closeCode + 1
                    continue
                }
            }
            if (c == delim && idx > start && !input[idx - 1].isWhitespace()) {
                val prevNotSame = input[idx - 1] != delim
                val nextNotSame = idx + 1 >= input.length || input[idx + 1] != delim
                val afterOk = !requireWordBoundary || idx + 1 >= input.length || !isWordChar(input[idx + 1])
                if (prevNotSame && nextNotSame && afterOk) {
                    return idx
                }
            }
            idx++
        }
        return -1
    }

    private fun isWordChar(c: Char): Boolean = c.isLetterOrDigit() || c == '_'
}

/**
 * Lightweight zero-dependency Compose Markdown renderer tailored for release notes inside Iris popups.
 * Parses once per distinct [markdown] string via `remember(markdown)`.
 */
@Composable
fun IrisMarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    textColor: Color = IrisTheme.colors.content,
    secondaryColor: Color = IrisTheme.colors.contentSecondary,
    accentColor: Color = IrisTheme.colors.accentText,
) {
    val colors = IrisTheme.colors
    val bodyFont = IrisTheme.typography.body.fontFamily
    val blocks = remember(markdown) { IrisMarkdownParser.parse(markdown) }
    val codeBg = colors.surfaceVariant
    val dividerColor = colors.divider

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        blocks.forEachIndexed { idx, block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> TextStyle(
                            fontFamily = bodyFont,
                            fontSize = 16.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                        )
                        2 -> TextStyle(
                            fontFamily = bodyFont,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                        )
                        else -> TextStyle(
                            fontFamily = bodyFont,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor,
                        )
                    }
                    if (idx > 0 && block.level <= 2) {
                        Spacer(Modifier.height(2.dp))
                    }
                    BasicText(
                        text = buildMarkdownAnnotatedString(block.inlines, accentColor, codeBg),
                        style = style,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                is MarkdownBlock.BulletItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indentLevel * 14).dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        if (block.orderedMarker != null) {
                            BasicText(
                                text = block.orderedMarker,
                                style = TextStyle(
                                    fontFamily = bodyFont,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentColor,
                                    fontFeatureSettings = "tnum",
                                ),
                                modifier = Modifier.padding(end = 6.dp),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .padding(top = 7.dp, end = 8.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(if (block.indentLevel == 0) accentColor else secondaryColor),
                            )
                        }
                        BasicText(
                            text = buildMarkdownAnnotatedString(block.inlines, accentColor, codeBg),
                            style = TextStyle(
                                fontFamily = bodyFont,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = textColor,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                is MarkdownBlock.Quote -> {
                    val shape = SmoothRoundedCornerShape(8.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(codeBg.copy(alpha = if (colors.isDark) 0.55f else 0.7f))
                            .padding(vertical = 8.dp, horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(18.dp)
                                .clip(SmoothRoundedCornerShape(2.dp))
                                .background(accentColor),
                        )
                        Spacer(Modifier.width(8.dp))
                        BasicText(
                            text = buildMarkdownAnnotatedString(block.inlines, accentColor, codeBg),
                            style = TextStyle(
                                fontFamily = bodyFont,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                                color = secondaryColor,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                is MarkdownBlock.CodeBlock -> {
                    val shape = SmoothRoundedCornerShape(8.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(codeBg)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        BasicText(
                            text = block.code,
                            style = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = textColor,
                            ),
                        )
                    }
                }

                is MarkdownBlock.Table -> {
                    val shape = SmoothRoundedCornerShape(10.dp)
                    val colCount = block.headers.size.coerceAtLeast(1)
                    val minColWidth = 96.dp
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .border(0.5.dp, dividerColor, shape),
                    ) {
                        val colWidth = if (constraints.hasBoundedWidth && maxWidth / colCount >= minColWidth) {
                            maxWidth / colCount
                        } else {
                            minColWidth
                        }
                        val tableWidth = colWidth * colCount
                        Column(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .width(tableWidth),
                        ) {
                            // Header row
                            Row(
                                modifier = Modifier
                                    .width(tableWidth)
                                    .background(codeBg.copy(alpha = 0.7f))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                block.headers.forEach { cell ->
                                    BasicText(
                                        text = buildMarkdownAnnotatedString(cell, accentColor, codeBg),
                                        style = TextStyle(
                                            fontFamily = bodyFont,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = textColor,
                                        ),
                                        modifier = Modifier.width(colWidth - 16.dp / colCount).padding(end = 6.dp),
                                    )
                                }
                            }
                            // Data rows
                            block.rows.forEach { row ->
                                Box(Modifier.width(tableWidth).height(0.5.dp).background(dividerColor))
                                Row(
                                    modifier = Modifier
                                        .width(tableWidth)
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                ) {
                                    row.forEach { cell ->
                                        BasicText(
                                            text = buildMarkdownAnnotatedString(cell, accentColor, codeBg),
                                            style = TextStyle(
                                                fontFamily = bodyFont,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                color = secondaryColor,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            modifier = Modifier.width(colWidth - 16.dp / colCount).padding(end = 6.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                MarkdownBlock.Divider -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .height(1.dp)
                            .background(dividerColor),
                    )
                }

                is MarkdownBlock.Paragraph -> {
                    BasicText(
                        text = buildMarkdownAnnotatedString(block.inlines, accentColor, codeBg),
                        style = TextStyle(
                            fontFamily = bodyFont,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = secondaryColor,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

private fun buildMarkdownAnnotatedString(
    inlines: List<MarkdownInline>,
    accentColor: Color,
    codeBackground: Color,
): AnnotatedString = buildAnnotatedString {
    fun appendInlines(nodes: List<MarkdownInline>) {
        nodes.forEach { node ->
            when (node) {
                is MarkdownInline.Text -> append(node.text)
                is MarkdownInline.Bold -> {
                    val start = length
                    appendInlines(node.children)
                    addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, length)
                }
                is MarkdownInline.Italic -> {
                    val start = length
                    appendInlines(node.children)
                    addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, length)
                }
                is MarkdownInline.Strikethrough -> {
                    val start = length
                    appendInlines(node.children)
                    addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), start, length)
                }
                is MarkdownInline.Code -> {
                    val start = length
                    append(" ${node.code} ")
                    addStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = accentColor,
                            background = codeBackground,
                        ),
                        start,
                        length,
                    )
                }
                is MarkdownInline.Link -> {
                    val safeUrl = node.url.trim()
                    val isOpenable = safeUrl.startsWith("https://", ignoreCase = true) ||
                        safeUrl.startsWith("http://", ignoreCase = true) ||
                        safeUrl.startsWith("mailto:", ignoreCase = true)
                    val linkStyle = SpanStyle(
                        color = accentColor,
                        textDecoration = TextDecoration.Underline,
                    )
                    if (isOpenable) {
                        pushLink(
                            LinkAnnotation.Url(
                                url = safeUrl,
                                styles = TextLinkStyles(style = linkStyle),
                            ),
                        )
                        append(node.label)
                        pop()
                    } else {
                        val start = length
                        append(node.label)
                        addStyle(linkStyle, start, length)
                    }
                }
            }
        }
    }
    appendInlines(inlines)
}
