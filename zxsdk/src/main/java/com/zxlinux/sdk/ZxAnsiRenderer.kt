package com.zxlinux.sdk

import android.graphics.Color
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan

/**
 * Pure Android ANSI escape sequence parser -> SpannableStringBuilder.
 * Renders Termux/Linux color output inside native selectable TextView with zero bloat.
 */
object ZxAnsiRenderer {
    private val ANSI_REGEX = Regex("\u001B\\[([0-9;]*)m")

    private val PALETTE_NORMAL = mapOf(
        30 to Color.parseColor("#2E3436"),
        31 to Color.parseColor("#EF4444"),
        32 to Color.parseColor("#4CAF50"),
        33 to Color.parseColor("#F59E0B"),
        34 to Color.parseColor("#3B82F6"),
        35 to Color.parseColor("#C084FC"),
        36 to Color.parseColor("#22D3EE"),
        37 to Color.parseColor("#E5E7EB"),
        90 to Color.parseColor("#6B7280"),
        91 to Color.parseColor("#F87171"),
        92 to Color.parseColor("#4ADE80"),
        93 to Color.parseColor("#FACC15"),
        94 to Color.parseColor("#60A5FA"),
        95 to Color.parseColor("#E879F9"),
        96 to Color.parseColor("#67E8F9"),
        97 to Color.WHITE
    )

    fun stripAnsi(input: String): String =
        input.replace(ANSI_REGEX, "").replace(Regex("\u001B\\[[0-9;?]*[A-Za-z]"), "")

    fun render(text: String, defaultColor: Int = Color.WHITE): SpannableStringBuilder {
        val sb = SpannableStringBuilder()
        var currentColor = defaultColor
        var isBold = false
        var lastIndex = 0

        fun appendSegment(seg: String) {
            if (seg.isEmpty()) return
            val start = sb.length
            sb.append(seg)
            val end = sb.length
            if (currentColor != defaultColor) {
                sb.setSpan(ForegroundColorSpan(currentColor), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (isBold) {
                sb.setSpan(StyleSpan(Typeface.BOLD), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }

        val cleaned = text.replace(Regex("\u001B\\[[0-9;?]*[A-LN-Za-z]"), "")
        for (match in ANSI_REGEX.findAll(cleaned)) {
            appendSegment(cleaned.substring(lastIndex, match.range.first))
            val codes = match.groupValues[1].split(';').mapNotNull { it.toIntOrNull() }
            if (codes.isEmpty()) {
                currentColor = defaultColor
                isBold = false
            } else {
                for (c in codes) {
                    when {
                        c == 0 -> { currentColor = defaultColor; isBold = false }
                        c == 1 -> isBold = true
                        c == 22 -> isBold = false
                        c == 39 -> currentColor = defaultColor
                        PALETTE_NORMAL.containsKey(c) -> currentColor = PALETTE_NORMAL[c]!!
                    }
                }
            }
            lastIndex = match.range.last + 1
        }
        appendSegment(cleaned.substring(lastIndex))
        return sb
    }
}
