package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CodeBlockBg
import com.example.ui.theme.CodeComment
import com.example.ui.theme.CodeKeyword
import com.example.ui.theme.CodeNumber
import com.example.ui.theme.CodeString
import com.example.ui.theme.CodeType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonCyanContainer
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceObsidian
import com.example.ui.theme.SurfaceSlate
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

private sealed interface MarkdownSegment {
    data class TextBlock(val markdown: String) : MarkdownSegment
    data class CodeBlock(val language: String, val code: String) : MarkdownSegment
    data class TableBlock(val headers: List<String>, val rows: List<List<String>>) : MarkdownSegment
}

@Composable
fun MarkdownMessageContent(
    markdown: String,
    modifier: Modifier = Modifier,
) {
    val segments = remember(markdown) { splitMarkdownSegments(markdown) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        segments.forEach { segment ->
            when (segment) {
                is MarkdownSegment.TextBlock -> {
                    SelectionContainer {
                        RichMarkdownText(text = segment.markdown)
                    }
                }

                is MarkdownSegment.CodeBlock -> {
                    CodeBlockCard(
                        language = segment.language,
                        code = segment.code,
                    )
                }

                is MarkdownSegment.TableBlock -> {
                    MarkdownTableCard(
                        headers = segment.headers,
                        rows = segment.rows,
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeBlockCard(
    language: String,
    code: String,
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }

    val lines = remember(code) { code.lines() }
    val highlighted = remember(code, language) { highlightCode(code) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = CodeBlockBg,
        border = BorderStroke(1.dp, BorderHairline),
    ) {
        Column {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceSlate)
                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Terminal,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = language.ifBlank { "code" }.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = NeonCyan,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "· ${lines.size} lines",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = TextMuted,
                    )
                }

                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(code))
                        copied = true
                    },
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("copy_code_block_button"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                        contentDescription = "Copy code block",
                        tint = if (copied) StatusOnline else TextSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (copied) "Copied" else "Copy",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (copied) StatusOnline else TextSecondary,
                    )
                }
            }

            // Code Content with Line Numbers
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp),
            ) {
                // Line Number Gutter
                Column(
                    modifier = Modifier.padding(end = 12.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    lines.forEachIndexed { idx, _ ->
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                            ),
                            color = TextMuted.copy(alpha = 0.5f),
                        )
                    }
                }

                // Code Lines
                SelectionContainer {
                    Text(
                        text = highlighted,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun MarkdownTableCard(
    headers: List<String>,
    rows: List<List<String>>,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = SurfaceObsidian,
        border = BorderStroke(1.dp, BorderHairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            // Header Row
            Row(
                modifier = Modifier
                    .background(SurfaceSlate)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                headers.forEach { header ->
                    Text(
                        text = header,
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonCyan,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.widthIn(min = 90.dp),
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = BorderGlass)

            // Table Data Rows
            rows.forEachIndexed { index, row ->
                val rowBg = if (index % 2 == 1) SurfaceSlate.copy(alpha = 0.5f) else Color.Transparent
                Row(
                    modifier = Modifier
                        .background(rowBg)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    row.forEach { cell ->
                        Text(
                            text = cell,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.widthIn(min = 90.dp),
                        )
                    }
                }
                if (index < rows.lastIndex) {
                    HorizontalDivider(thickness = 0.5.dp, color = BorderHairline)
                }
            }
        }
    }
}

@Composable
private fun RichMarkdownText(text: String) {
    val annotated = remember(text) { parseInlineAndBlocks(text) }
    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyLarge,
        color = TextPrimary,
    )
}

private fun splitMarkdownSegments(input: String): List<MarkdownSegment> {
    val result = mutableListOf<MarkdownSegment>()
    val fenceRegex = Regex("```([a-zA-Z0-9_+.-]*)\\s*\\n([\\s\\S]*?)```")
    var cursor = 0

    for (match in fenceRegex.findAll(input)) {
        if (match.range.first > cursor) {
            val chunk = input.substring(cursor, match.range.first).trim()
            if (chunk.isNotEmpty()) {
                parseTextAndTables(chunk, result)
            }
        }
        val lang = match.groupValues[1].trim()
        val code = match.groupValues[2].trimEnd('\n')
        result += MarkdownSegment.CodeBlock(lang, code)
        cursor = match.range.last + 1
    }

    if (cursor < input.length) {
        val tail = input.substring(cursor).trim()
        if (tail.isNotEmpty()) {
            parseTextAndTables(tail, result)
        }
    }

    if (result.isEmpty() && input.isNotBlank()) {
        result += MarkdownSegment.TextBlock(input.trim())
    }
    return result
}

private fun parseTextAndTables(chunk: String, output: MutableList<MarkdownSegment>) {
    val lines = chunk.lines()
    val textBuffer = mutableListOf<String>()
    var i = 0

    while (i < lines.size) {
        val line = lines[i].trim()
        // Check if line looks like markdown table header: | A | B | and next line has dashes: |---|---|
        if (line.startsWith("|") && line.endsWith("|") && i + 1 < lines.size && lines[i + 1].trim().startsWith("|") && lines[i + 1].contains("-")) {
            // Flush text buffer
            if (textBuffer.isNotEmpty()) {
                output += MarkdownSegment.TextBlock(textBuffer.joinToString("\n"))
                textBuffer.clear()
            }
            val headers = line.split("|").map { it.trim() }.filter { it.isNotEmpty() }
            i += 2 // skip header and separator
            val tableRows = mutableListOf<List<String>>()
            while (i < lines.size && lines[i].trim().startsWith("|") && lines[i].trim().endsWith("|")) {
                val rowCells = lines[i].trim().split("|").map { it.trim() }.filter { it.isNotEmpty() }
                if (rowCells.isNotEmpty()) {
                    tableRows.add(rowCells)
                }
                i++
            }
            output += MarkdownSegment.TableBlock(headers, tableRows)
        } else {
            textBuffer.add(lines[i])
            i++
        }
    }

    if (textBuffer.isNotEmpty()) {
        output += MarkdownSegment.TextBlock(textBuffer.joinToString("\n"))
    }
}

private fun parseInlineAndBlocks(raw: String): AnnotatedString {
    val lines = raw.lines()
    return buildAnnotatedString {
        lines.forEachIndexed { index, rawLine ->
            val line = rawLine.trimEnd()
            when {
                line.startsWith("### ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp, color = NeonCyan)) {
                        appendInlineFormatted(line.removePrefix("### "))
                    }
                }
                line.startsWith("## ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NeonCyan)) {
                        appendInlineFormatted(line.removePrefix("## "))
                    }
                }
                line.startsWith("# ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp, color = NeonCyan)) {
                        appendInlineFormatted(line.removePrefix("# "))
                    }
                }
                line.startsWith("> ") -> {
                    withStyle(SpanStyle(color = TextSecondary, fontStyle = FontStyle.Italic)) {
                        append("│ ")
                        appendInlineFormatted(line.removePrefix("> "))
                    }
                }
                line.startsWith("- ") || line.startsWith("* ") -> {
                    withStyle(SpanStyle(color = NeonCyan, fontWeight = FontWeight.Bold)) {
                        append("• ")
                    }
                    appendInlineFormatted(line.drop(2))
                }
                else -> appendInlineFormatted(line)
            }
            if (index < lines.lastIndex) append("\n")
        }
    }
}

private fun AnnotatedString.Builder.appendInlineFormatted(text: String) {
    val tokenRegex = Regex("(`[^`]+`|\\*\\*[^*]+\\*\\*|\\*[^*]+\\*)")
    var cursor = 0
    for (match in tokenRegex.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        val token = match.value
        when {
            token.startsWith("`") && token.endsWith("`") && token.length >= 2 -> {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        color = NeonCyan,
                        background = Color(0xFF0A1A24),
                    ),
                ) {
                    append(" ${token.substring(1, token.length - 1)} ")
                }
            }
            token.startsWith("**") && token.endsWith("**") && token.length >= 4 -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = TextPrimary)) {
                    append(token.substring(2, token.length - 2))
                }
            }
            token.startsWith("*") && token.endsWith("*") && token.length >= 2 -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = TextSecondary)) {
                    append(token.substring(1, token.length - 1))
                }
            }
            else -> append(token)
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

private val CODE_KEYWORDS = setOf(
    "fun", "val", "var", "class", "object", "interface", "enum", "sealed", "data",
    "if", "else", "when", "for", "while", "return", "suspend", "import", "package",
    "const", "let", "function", "async", "await", "export", "default", "from",
    "def", "try", "catch", "except", "finally", "throw", "true", "false", "null",
    "local", "then", "fi", "do", "done", "esac", "case", "in", "echo", "set", "exit",
    "private", "public", "override", "launch", "withContext", "remember", "Composable",
    "SELECT", "INSERT", "UPDATE", "DELETE", "FROM", "WHERE", "JOIN", "TABLE",
)

private fun highlightCode(code: String): AnnotatedString {
    val tokenRegex = Regex(
        "(#.*$|//.*$|\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'|\\b\\d+(?:\\.\\d+)?\\b|\\b[A-Z][A-Za-z0-9_]*\\b|\\b[a-z_][a-zA-Z0-9_]*\\b)",
        RegexOption.MULTILINE,
    )
    return buildAnnotatedString {
        var cursor = 0
        for (match in tokenRegex.findAll(code)) {
            if (match.range.first > cursor) {
                withStyle(SpanStyle(color = TextPrimary)) {
                    append(code.substring(cursor, match.range.first))
                }
            }
            val token = match.value
            val color = when {
                token.startsWith("#") || token.startsWith("//") -> CodeComment
                token.startsWith("\"") || token.startsWith("'") -> CodeString
                token.first().isDigit() -> CodeNumber
                token in CODE_KEYWORDS -> CodeKeyword
                token.first().isUpperCase() -> CodeType
                else -> TextPrimary
            }
            withStyle(SpanStyle(color = color)) {
                append(token)
            }
            cursor = match.range.last + 1
        }
        if (cursor < code.length) {
            withStyle(SpanStyle(color = TextPrimary)) {
                append(code.substring(cursor))
            }
        }
    }
}
