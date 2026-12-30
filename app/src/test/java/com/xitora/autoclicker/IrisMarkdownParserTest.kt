package com.xitora.autoclicker

import dev.irisui.content.IrisMarkdownParser
import dev.irisui.content.MarkdownBlock
import dev.irisui.content.MarkdownInline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IrisMarkdownParserTest {

    @Test
    fun parsesHeadingsDividersAndBullets() {
        val md = """
            # Release Title
            ## Highlights
            ### Details
            ---
            - Top bullet
              - Nested bullet
            1. First step
            2. Second step
        """.trimIndent()

        val blocks = IrisMarkdownParser.parse(md)
        assertEquals(8, blocks.size)
        assertEquals(1, (blocks[0] as MarkdownBlock.Heading).level)
        assertEquals(2, (blocks[1] as MarkdownBlock.Heading).level)
        assertEquals(3, (blocks[2] as MarkdownBlock.Heading).level)
        assertTrue(blocks[3] is MarkdownBlock.Divider)

        val topBullet = blocks[4] as MarkdownBlock.BulletItem
        assertEquals(0, topBullet.indentLevel)
        assertNull(topBullet.orderedMarker)

        val nestedBullet = blocks[5] as MarkdownBlock.BulletItem
        assertEquals(1, nestedBullet.indentLevel)

        val ordered1 = blocks[6] as MarkdownBlock.BulletItem
        assertEquals("1.", ordered1.orderedMarker)
    }

    @Test
    fun parsesInlineFormattingAndGuardsUnderscoresInIdentifiers() {
        val inlines = IrisMarkdownParser.parseInlines(
            "Updated **theme** with *spring*, ~~old~~, `app_universal_release.apk`, and v5_5_0 [notes](https://example.com)!"
        )
        assertTrue(inlines.any { it is MarkdownInline.Bold })
        assertTrue(inlines.any { it is MarkdownInline.Italic })
        assertTrue(inlines.any { it is MarkdownInline.Strikethrough })
        assertTrue(inlines.any { it is MarkdownInline.Code && it.code == "app_universal_release.apk" })
        assertTrue(inlines.any { it is MarkdownInline.Link && it.label == "notes" && it.url == "https://example.com" })
        assertTrue(inlines.any { it is MarkdownInline.Text && it.text.contains("v5_5_0") })
    }

    @Test
    fun parsesSnakeCaseWithoutItalicCorruption() {
        val inlines = IrisMarkdownParser.parseInlines("Download app_universal_release.apk now")
        assertEquals(1, inlines.size)
        assertEquals(MarkdownInline.Text("Download app_universal_release.apk now"), inlines[0])
    }

    @Test
    fun parsesQuotesCodeBlocksAndGfmTables() {
        val md = """
            > 중요 안내: 재설치 없이 업데이트됩니다.

            ```bash
            adb install -r app.apk
            ```

            | 앱 | 버전 | 상태 |
            | --- | :---: | ---: |
            | 오토클리커 | `v5.5.0` | **완료** |
            | 알바토라 | `v4.5.0` | 완료 |
        """.trimIndent()

        val blocks = IrisMarkdownParser.parse(md)
        assertEquals(3, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.Quote)
        val codeBlock = blocks[1] as MarkdownBlock.CodeBlock
        assertEquals("adb install -r app.apk", codeBlock.code)
        val table = blocks[2] as MarkdownBlock.Table
        assertEquals(3, table.headers.size)
        assertEquals(2, table.rows.size)
        assertTrue(table.rows[0][1].any { it is MarkdownInline.Code && it.code == "v5.5.0" })
        assertTrue(table.rows[0][2].any { it is MarkdownInline.Bold })
    }

    @Test
    fun handlesMalformedAndEmptyMarkdownGracefully() {
        assertTrue(IrisMarkdownParser.parse("").isEmpty())
        assertTrue(IrisMarkdownParser.parse("   \r\n  ").isEmpty())
        val unclosed = IrisMarkdownParser.parse("**unclosed `code [link](")
        assertEquals(1, unclosed.size)
        assertTrue(unclosed[0] is MarkdownBlock.Paragraph)
    }
}
