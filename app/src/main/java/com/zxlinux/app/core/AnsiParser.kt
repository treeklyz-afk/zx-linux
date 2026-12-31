package com.zxlinux.app.core

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration

/**
 * Parses ANSI SGR escape sequences (16-color, bright, 256-color, truecolor, bold, italic, underline)
 * into a Compose [AnnotatedString] so neofetch, ls --color, apt, python, gcc render vividly.
 */
object AnsiParser {

    private val ANSI_REGEX = Regex("""\u001B\[([0-9;?]*)([A-Za-z])""")
    private val OSC_REGEX = Regex("""\u001B\][^\u0007\u001B]*(?:\u0007|\u001B\\)""")

    private val standardColors = listOf(
        Color(0xFF1E1E2E), // 0 black
        Color(0xFFEF4444), // 1 red
        Color(0xFF22C55E), // 2 green
        Color(0xFFF59E0B), // 3 yellow
        Color(0xFF3B82F6), // 4 blue
        Color(0xFFA855F7), // 5 magenta
        Color(0xFF22D3EE), // 6 cyan
        Color(0xFFE2E8F0)  // 7 white
    )

    private val brightColors = listOf(
        Color(0xFF64748B), // 8 bright black
        Color(0xFFF87171), // 9 bright red
        Color(0xFF4ADE80), // 10 bright green
        Color(0xFFFACC15), // 11 bright yellow
        Color(0xFF60A5FA), // 12 bright blue
        Color(0xFFC084FC), // 13 bright magenta
        Color(0xFF67E8F9), // 14 bright cyan
        Color(0xFFFFFFFF)  // 15 bright white
    )

    fun parse(input: String, defaultColor: Color = Color(0xFFE5E7EB)): AnnotatedString {
        // Strip OSC sequences (window title sets etc.) and carriage returns
        val cleaned = OSC_REGEX.replace(input, "").replace("\r", "")
        if (!cleaned.contains('\u001B')) {
            return AnnotatedString(cleaned, SpanStyle(color = defaultColor))
        }

        return buildAnnotatedString {
            var currentColor = defaultColor
            var currentBg: Color? = null
            var isBold = false
            var isItalic = false
            var isUnderline = false
            var isDim = false

            fun currentStyle(): SpanStyle {
                val fg = if (isDim) currentColor.copy(alpha = 0.65f) else currentColor
                return SpanStyle(
                    color = fg,
                    background = currentBg ?: Color.Transparent,
                    fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                    textDecoration = if (isUnderline) TextDecoration.Underline else TextDecoration.None
                )
            }

            var lastIndex = 0
            for (match in ANSI_REGEX.findAll(cleaned)) {
                if (match.range.first > lastIndex) {
                    val segment = cleaned.substring(lastIndex, match.range.first)
                    pushStyle(currentStyle())
                    append(segment)
                    pop()
                }
                val paramsStr = match.groupValues[1]
                val command = match.groupValues[2]
                if (command == "m") {
                    val codes = if (paramsStr.isEmpty()) listOf(0)
                    else paramsStr.split(";").mapNotNull { it.toIntOrNull() }
                    var i = 0
                    while (i < codes.size) {
                        when (val code = codes[i]) {
                            0 -> {
                                currentColor = defaultColor
                                currentBg = null
                                isBold = false
                                isItalic = false
                                isUnderline = false
                                isDim = false
                            }
                            1 -> isBold = true
                            2 -> isDim = true
                            3 -> isItalic = true
                            4 -> isUnderline = true
                            22 -> { isBold = false; isDim = false }
                            23 -> isItalic = false
                            24 -> isUnderline = false
                            in 30..37 -> currentColor = standardColors[code - 30]
                            39 -> currentColor = defaultColor
                            in 40..47 -> currentBg = standardColors[code - 40]
                            49 -> currentBg = null
                            in 90..97 -> currentColor = brightColors[code - 90]
                            in 100..107 -> currentBg = brightColors[code - 100]
                            38 -> {
                                if (i + 2 < codes.size && codes[i + 1] == 5) {
                                    currentColor = xterm256Color(codes[i + 2])
                                    i += 2
                                } else if (i + 4 < codes.size && codes[i + 1] == 2) {
                                    currentColor = Color(
                                        codes[i + 2].coerceIn(0, 255),
                                        codes[i + 3].coerceIn(0, 255),
                                        codes[i + 4].coerceIn(0, 255)
                                    )
                                    i += 4
                                }
                            }
                            48 -> {
                                if (i + 2 < codes.size && codes[i + 1] == 5) {
                                    currentBg = xterm256Color(codes[i + 2])
                                    i += 2
                                } else if (i + 4 < codes.size && codes[i + 1] == 2) {
                                    currentBg = Color(
                                        codes[i + 2].coerceIn(0, 255),
                                        codes[i + 3].coerceIn(0, 255),
                                        codes[i + 4].coerceIn(0, 255)
                                    )
                                    i += 4
                                }
                            }
                        }
                        i++
                    }
                }
                lastIndex = match.range.last + 1
            }

            if (lastIndex < cleaned.length) {
                pushStyle(currentStyle())
                append(cleaned.substring(lastIndex))
                pop()
            }
        }
    }

    fun stripAnsi(input: String): String {
        return OSC_REGEX.replace(ANSI_REGEX.replace(input, ""), "").replace("\r", "")
    }

    private fun xterm256Color(index: Int): Color {
        val c = index.coerceIn(0, 255)
        return when {
            c < 8 -> standardColors[c]
            c < 16 -> brightColors[c - 8]
            c < 232 -> {
                val n = c - 16
                val r = (n / 36)
                val g = (n % 36) / 6
                val b = n % 6
                fun comp(v: Int) = if (v == 0) 0 else 55 + v * 40
                Color(comp(r), comp(g), comp(b))
            }
            else -> {
                val gray = 8 + (c - 232) * 10
                Color(gray, gray, gray)
            }
        }
    }
}
