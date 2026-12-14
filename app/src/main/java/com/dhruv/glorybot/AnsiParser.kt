package com.dhruv.glorybot

import android.graphics.Color
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan

/** Tiny ANSI (SGR colours, clear screen, carriage return) renderer for the console view. */
class AnsiParser {
    private var fg = DEFAULT_FG
    private var bold = false
    private var dim = false
    private var carry = ""

    fun feed(sb: SpannableStringBuilder, input: String, onClear: () -> Unit) {
        val s = carry + input
        carry = ""
        val buf = StringBuilder()
        var i = 0

        fun flush() {
            if (buf.isEmpty()) return
            val start = sb.length
            sb.append(buf)
            val end = sb.length
            sb.setSpan(ForegroundColorSpan(effectiveColor()), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (bold) sb.setSpan(StyleSpan(Typeface.BOLD), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            buf.setLength(0)
        }

        while (i < s.length) {
            val c = s[i]
            if (c == '\u001b') {
                if (i + 1 >= s.length) {
                    carry = s.substring(i)
                    break
                }
                if (s[i + 1] == '[') {
                    var j = i + 2
                    while (j < s.length && (s[j].isDigit() || s[j] == ';' || s[j] == '?')) j++
                    if (j >= s.length) {
                        carry = s.substring(i)
                        break
                    }
                    val fin = s[j]
                    val params = s.substring(i + 2, j)
                    flush()
                    when (fin) {
                        'm' -> sgr(params)
                        'J' -> if (params == "2" || params == "3") onClear()
                        else -> Unit
                    }
                    i = j + 1
                    continue
                }
                i++
                continue
            }
            if (c == '\r') {
                if (i + 1 < s.length && s[i + 1] == '\n') {
                    i++
                    continue
                }
                flush()
                var k = sb.length - 1
                while (k >= 0 && sb[k] != '\n') k--
                sb.delete(k + 1, sb.length)
                i++
                continue
            }
            buf.append(c)
            i++
        }
        flush()
    }

    private fun effectiveColor(): Int {
        if (!dim) return fg
        val r = (Color.red(fg) * 0.55 + Color.red(BG) * 0.45).toInt()
        val g = (Color.green(fg) * 0.55 + Color.green(BG) * 0.45).toInt()
        val b = (Color.blue(fg) * 0.55 + Color.blue(BG) * 0.45).toInt()
        return Color.rgb(r, g, b)
    }

    private fun sgr(params: String) {
        val codes = if (params.isEmpty()) listOf(0) else params.split(';').map { it.toIntOrNull() ?: 0 }
        var i = 0
        while (i < codes.size) {
            val code = codes[i]
            when {
                code == 0 -> { fg = DEFAULT_FG; bold = false; dim = false }
                code == 1 -> bold = true
                code == 2 -> dim = true
                code == 22 -> { bold = false; dim = false }
                code == 39 -> fg = DEFAULT_FG
                code in 30..37 -> fg = BASIC[code - 30]
                code in 90..97 -> fg = BASIC[code - 90 + 8]
                code == 38 || code == 48 -> {
                    val mode = codes.getOrNull(i + 1)
                    if (mode == 5) {
                        val n = codes.getOrNull(i + 2) ?: 0
                        if (code == 38) fg = color256(n)
                        i += 2
                    } else if (mode == 2) {
                        if (code == 38) {
                            fg = Color.rgb(
                                (codes.getOrNull(i + 2) ?: 0).coerceIn(0, 255),
                                (codes.getOrNull(i + 3) ?: 0).coerceIn(0, 255),
                                (codes.getOrNull(i + 4) ?: 0).coerceIn(0, 255)
                            )
                        }
                        i += 4
                    }
                }
                else -> Unit
            }
            i++
        }
    }

    companion object {
        val BG = Color.rgb(0x0B, 0x0F, 0x14)
        val DEFAULT_FG = Color.rgb(0xD0, 0xD0, 0xD0)

        private val BASIC = intArrayOf(
            Color.rgb(0, 0, 0), Color.rgb(205, 49, 49), Color.rgb(13, 188, 121), Color.rgb(229, 229, 16),
            Color.rgb(36, 114, 200), Color.rgb(188, 63, 188), Color.rgb(17, 168, 205), Color.rgb(229, 229, 229),
            Color.rgb(102, 102, 102), Color.rgb(241, 76, 76), Color.rgb(35, 209, 139), Color.rgb(245, 245, 67),
            Color.rgb(59, 142, 234), Color.rgb(214, 112, 214), Color.rgb(41, 184, 219), Color.rgb(255, 255, 255)
        )

        fun color256(n: Int): Int {
            if (n < 16) return BASIC[n.coerceAtLeast(0)]
            if (n < 232) {
                val v = n - 16
                val lv = intArrayOf(0, 95, 135, 175, 215, 255)
                return Color.rgb(lv[v / 36], lv[(v / 6) % 6], lv[v % 6])
            }
            val g = (8 + 10 * (n - 232)).coerceIn(0, 255)
            return Color.rgb(g, g, g)
        }
    }
}
