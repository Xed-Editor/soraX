/*******************************************************************************
 *    sora-editor - the awesome code editor for Android
 *    https://github.com/Rosemoe/sora-editor
 *    Copyright (C) 2020-2026  Rosemoe
 *
 *     This library is free software; you can redistribute it and/or
 *     modify it under the terms of the GNU Lesser General Public
 *     License as published by the Free Software Foundation; either
 *     version 2.1 of the License, or (at your option) any later version.
 *
 *     This library is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 *     Lesser General Public License for more details.
 *
 *     You should have received a copy of the GNU Lesser General Public
 *     License along with this library; if not, write to the Free Software
 *     Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301
 *     USA
 *
 *     Please contact Rosemoe by email 2073412493@qq.com if you need
 *     additional information or have any questions
 ******************************************************************************/

package io.github.rosemoe.sora.text

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.random.Random

class UnicodeOffsetMapperTest {

    /**
     * The conversion the mapper replaces: walk the line for every call.
     */
    private fun convertSlowly(text: CharSequence, offset: Int, hasSurrogate: Boolean): Int {
        if (hasSurrogate) {
            var codePoint = 0
            var i = 0
            while (i < text.length) {
                if (codePoint == offset) return i
                val ch = text[i]
                if (Character.isHighSurrogate(ch) && i + 1 < text.length && Character.isLowSurrogate(text[i + 1])) {
                    i++
                }
                codePoint++
                i++
            }
        }
        return offset
    }

    private fun hasSurrogate(text: CharSequence) = text.any { Character.isSurrogate(it) }

    private fun assertMatchesReference(text: CharSequence) {
        val mapper = UnicodeOffsetMapper.of(text)
        val surrogate = hasSurrogate(text)
        var codePoints = 0
        var i = 0
        while (i < text.length) {
            codePoints++
            if (Character.isHighSurrogate(text[i]) && i + 1 < text.length && Character.isLowSurrogate(text[i + 1])) {
                i++
            }
            i++
        }
        // In range offsets must be identical to the per call conversion
        for (offset in 0 until codePoints) {
            assertThat(mapper.toUtf16(offset)).isEqualTo(convertSlowly(text, offset, surrogate))
        }
        // The end of the line is the UTF-16 length (the per call conversion returned a bogus index here)
        assertThat(mapper.toUtf16(codePoints)).isEqualTo(text.length)
        // Out of range offsets are clamped on the surrogate path and pass through on the identity path
        if (!mapper.isIdentity) {
            assertThat(mapper.toUtf16(codePoints + 10)).isEqualTo(text.length)
            assertThat(mapper.toUtf16(-1)).isEqualTo(0)
        }
    }

    @Test
    fun `plain text maps to itself`() {
        val mapper = UnicodeOffsetMapper.of("plain ascii text")
        assertThat(mapper.isIdentity).isTrue()
        for (i in 0.."plain ascii text".length) {
            assertThat(mapper.toUtf16(i)).isEqualTo(i)
        }
    }

    @Test
    fun `surrogate pairs are taken from the line start`() {
        assertMatchesReference("a\uD83D\uDE00b")
        assertMatchesReference("\uD83D\uDE00")
        assertMatchesReference("a\uD83D\uDE00")
        assertMatchesReference("\uD83D\uDE00a")
        assertMatchesReference("pre\uD83D\uDE00mid\uD83D\uDE00post")
        assertMatchesReference("    \uD83D\uDE00 = 1;")
    }

    @Test
    fun `unpaired surrogates are not treated as pairs`() {
        assertMatchesReference("a\uD800b")
        assertMatchesReference("\uDC00")
    }

    @Test
    fun `empty line`() {
        val mapper = UnicodeOffsetMapper.of("")
        assertThat(mapper.isIdentity).isTrue()
        assertThat(mapper.toUtf16(0)).isEqualTo(0)
    }

    @Test
    fun `randomized lines match the reference conversion`() {
        val random = Random(20261129)
        repeat(2000) {
            val length = random.nextInt(24)
            val builder = StringBuilder()
            repeat(length) {
                when (random.nextInt(10)) {
                    in 0..5 -> builder.append(('a' + random.nextInt(26)))
                    in 6..7 -> builder.append((0x4e00 + random.nextInt(0x100)).toChar())
                    8 -> builder.append("\uD83D\uDE00")
                    else -> builder.append((0xD800 + random.nextInt(0x800)).toChar())
                }
            }
            assertMatchesReference(builder.toString())
        }
    }
}
