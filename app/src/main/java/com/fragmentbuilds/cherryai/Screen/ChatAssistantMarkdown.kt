package com.fragmentbuilds.cherryai.Screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mikepenz.markdown.annotator.annotatorSettings
import com.mikepenz.markdown.annotator.buildMarkdownAnnotatedString
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.material.MarkdownBasicText
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.rememberMarkdownState
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import com.fragmentbuilds.cherryai.ui.theme.cherryUiColors
import org.intellij.markdown.flavours.gfm.GFMTokenTypes

private fun normalizeChatMarkdown(raw: String): String =
    raw.trim().replace("\r\n", "\n").replace("\r", "\n")

@Composable
fun AssistantMarkdownContent(
    markdown: String,
    textColor: Color,
    linkColor: Color,
    baseStyle: TextStyle,
    codeBackgroundHint: Color = Color(0xFFE0E0EA),
    immediate: Boolean = false
) {
    val normalized = normalizeChatMarkdown(markdown)
    // immediate parses synchronously, so a block never renders empty for a frame.
    val markdownState = rememberMarkdownState(
        content = normalized,
        immediate = immediate
    )

    val bodyStyle = baseStyle.merge(
        TextStyle(
            color = textColor,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        )
    )

    val bubbleColorScheme = MaterialTheme.colorScheme.copy(primary = linkColor)
    val ui = cherryUiColors()
    val tableBorderColor = ui.tableBorder
    val defaults = markdownComponents()

    MaterialTheme(colorScheme = bubbleColorScheme) {
        Markdown(
            markdownState = markdownState,
            modifier = Modifier.fillMaxWidth(),
            colors = markdownColor(
                text = textColor,
                codeBackground = codeBackgroundHint.copy(alpha = 0.45f),
                tableBackground = Color.Transparent
            ),
            typography = markdownTypography(
                text = bodyStyle,
                paragraph = bodyStyle,
                table = bodyStyle.copy(fontSize = 15.sp, lineHeight = 22.sp),
                h1 = bodyStyle.merge(TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp)),
                h2 = bodyStyle.merge(TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp)),
                h3 = bodyStyle.merge(TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 25.sp)),
                h4 = bodyStyle.merge(TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)),
                h5 = bodyStyle,
                h6 = bodyStyle,
                code = bodyStyle.merge(
                    TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                ),
                quote = bodyStyle.merge(TextStyle(color = textColor.copy(alpha = 0.88f))),
                ordered = bodyStyle,
                bullet = bodyStyle,
                list = bodyStyle
            ),
            components = markdownComponents(
                heading1 = { Box(Modifier.padding(bottom = 10.dp)) { defaults.heading1(it) } },
                heading2 = { Box(Modifier.padding(bottom = 10.dp)) { defaults.heading2(it) } },
                heading3 = { Box(Modifier.padding(bottom = 8.dp)) { defaults.heading3(it) } },
                horizontalRule = {
                    HorizontalDivider(Modifier.padding(vertical = 12.dp), color = tableBorderColor)
                },
                paragraph = { model ->
                    ScoresOrMarkdown(model.content, model.node, bodyStyle) { defaults.paragraph(model) }
                },
                unorderedList = { model ->
                    ScoresOrMarkdown(model.content, model.node, bodyStyle) { defaults.unorderedList(model) }
                },
                table = { model ->
                    ChatWrappedMarkdownTable(
                        content = model.content,
                        node = model.node,
                        cellStyle = model.typography.table,
                        borderColor = tableBorderColor
                    )
                }
            )
        )
    }
}

@Composable
fun StreamingAssistantMarkdownContent(
    markdown: String,
    textColor: Color,
    linkColor: Color,
    baseStyle: TextStyle,
    codeBackgroundHint: Color = Color(0xFFE0E0EA),
    immediate: Boolean = true
) {
    val normalized = remember(markdown) { normalizeChatMarkdown(markdown) }
    val blocks = remember(normalized) { splitMarkdownBlocks(normalized) }

    // Every block (including the one still being typed) goes through the same
    // Markdown renderer, and the finished message uses this same tree. So a
    // paragraph completing, or generation ending, changes nothing structurally:
    // no plain-text -> markdown swap, hence no reflow or flicker.
    Column(modifier = Modifier.fillMaxWidth()) {
        blocks.forEachIndexed { index, block ->
            androidx.compose.runtime.key(index) {
                if (index > 0) {
                    val gap = if (block.startsWith("#")) 24.dp else 14.dp
                    androidx.compose.foundation.layout.Spacer(Modifier.height(gap))
                }
                AssistantMarkdownContent(
                    markdown = block,
                    textColor = textColor,
                    linkColor = linkColor,
                    baseStyle = baseStyle,
                    codeBackgroundHint = codeBackgroundHint,
                    immediate = immediate
                )
            }
        }
    }
}

/** Splits on blank lines, but never inside a ``` / ~~~ fenced code block. */
private fun splitMarkdownBlocks(text: String): List<String> {
    val blocks = ArrayList<String>()
    val current = StringBuilder()
    var fence: String? = null
    for (line in text.split("\n")) {
        val trimmed = line.trimStart()
        val marker = when {
            trimmed.startsWith("```") -> "```"
            trimmed.startsWith("~~~") -> "~~~"
            else -> null
        }
        if (marker != null) {
            fence = when (fence) {
                null -> marker
                marker -> null
                else -> fence
            }
        }
        if (fence == null && marker == null && line.isBlank()) {
            if (current.isNotEmpty()) {
                blocks.add(current.toString())
                current.clear()
            }
        } else {
            if (current.isNotEmpty()) current.append('\n')
            current.append(line)
        }
    }
    if (current.isNotEmpty()) blocks.add(current.toString())
    return if (blocks.isEmpty()) listOf("") else blocks
}

@Composable
private fun ChatWrappedMarkdownTable(
    content: String,
    node: ASTNode,
    cellStyle: TextStyle,
    borderColor: Color
) {
    val rows = node.children.filter {
        it.type == GFMElementTypes.HEADER || it.type == GFMElementTypes.ROW
    }
    if (rows.isEmpty()) return

    val scores = rows.drop(1).map { row ->
        val cells = row.children.filter { it.type == GFMTokenTypes.CELL }
        if (cells.size != 2) return@map null
        val label = content.substring(cells[0].startOffset, cells[0].endOffset).trim()
        val value = content.substring(cells[1].startOffset, cells[1].endOffset).trim()
        if (label.contains('[') || label.contains(96.toChar())) return@map null
        parseScore("$label: $value")
    }
    if (scores.size >= 2 && scores.all { it != null }) {
        ChatMarkdownTableRow(
            content, rows.first(), cellStyle.copy(fontWeight = FontWeight.SemiBold)
        )
        HorizontalDivider(Modifier.padding(bottom = 12.dp), color = borderColor)
        ScoreBars(scores.filterNotNull(), cellStyle)
        return
    }

    Column(Modifier.fillMaxWidth()) {
        rows.forEachIndexed { index, rowNode ->
            val isHeader = rowNode.type == GFMElementTypes.HEADER
            ChatMarkdownTableRow(
                content = content,
                rowNode = rowNode,
                cellStyle = if (isHeader) {
                    cellStyle.merge(TextStyle(fontWeight = FontWeight.SemiBold))
                } else {
                    cellStyle
                }
            )
            if (index < rows.lastIndex) {
                HorizontalDivider(color = borderColor, thickness = 1.dp)
            }
        }
    }
}

@Composable
private fun ChatMarkdownTableRow(
    content: String,
    rowNode: ASTNode,
    cellStyle: TextStyle
) {
    val cells = rowNode.children.filter { it.type == GFMTokenTypes.CELL }
    if (cells.isEmpty()) return

    Row(modifier = Modifier.fillMaxWidth()) {
        cells.forEachIndexed { index, cell ->
            Box(
                modifier = Modifier
                    .weight(if (cells.size == 2 && index == 0) 0.7f else 1f)
                    .padding(start = if (index == 0) 0.dp else 14.dp, top = 9.dp, bottom = 9.dp)
            ) {
                val annotated = content.buildMarkdownAnnotatedString(
                    textNode = cell,
                    style = cellStyle,
                    annotatorSettings = annotatorSettings()
                )
                MarkdownBasicText(
                    text = annotated,
                    style = cellStyle,
                    modifier = Modifier.fillMaxWidth(),
                    softWrap = true,
                    maxLines = Int.MAX_VALUE,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

@Composable
private fun ScoresOrMarkdown(
    content: String,
    node: ASTNode,
    style: TextStyle,
    fallback: @Composable () -> Unit
) {
    val scores = remember(content, node) {
        content.substring(node.startOffset, node.endOffset).trim().lines().map(::parseScore)
    }
    if (scores.all { it != null }) {
        ScoreBars(scores.filterNotNull(), style)
    } else {
        fallback()
    }
}

private data class Score(val label: String, val value: String, val fraction: Float)

private val scorePattern = Regex("""^(.{1,80}?)\s*[:–—-]\s*(\d+(?:\.\d+)?)\s*/\s*(\d+(?:\.\d+)?)$""")

private fun parseScore(line: String): Score? {
    val plain = line.trim().removePrefix("- ").removePrefix("* ").removePrefix("+ ")
        .replace("**", "").trim()
    val match = scorePattern.matchEntire(plain) ?: return null
    val (label, value, maximum) = match.destructured
    val total = maximum.toFloatOrNull() ?: return null
    val amount = value.toFloatOrNull() ?: return null
    if (!total.isFinite() || total <= 0 || amount > total || label.isBlank()) return null
    return Score(label.trim(), "$value/$maximum", amount / total)
}

@Composable
private fun ScoreBars(scores: List<Score>, style: TextStyle) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        scores.forEach { score ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(score.label, style = style, modifier = Modifier.weight(1f).padding(end = 12.dp))
                Text(score.value, style = style, fontWeight = FontWeight.SemiBold)
            }
            Box(
                Modifier.padding(top = 7.dp).fillMaxWidth().height(7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(style.color.copy(alpha = 0.1f))
            ) {
                Box(
                    Modifier.fillMaxWidth(score.fraction).height(7.dp)
                        .clip(RoundedCornerShape(50)).background(Color(0xFF299873))
                )
            }
        }
    }
}
