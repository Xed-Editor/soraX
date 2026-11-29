/*
 *    sora-editor - the awesome code editor for Android
 *    https://github.com/Rosemoe/sora-editor
 *    Copyright (C) 2020-2025  Rosemoe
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
 */
package io.github.rosemoe.sora.text;

import androidx.annotation.NonNull;

/**
 * Converts Unicode (code point) offsets of a single line to UTF-16 offsets in linear time.
 *
 * <p>Tokenizers such as TextMate and Monarch report token boundaries as Unicode offsets, while the editor works with
 * UTF-16 indices, so every token boundary has to be converted. Converting a single offset by walking the line is
 * O(n) per call, which makes processing a line O(n * tokenCount) and gets expensive on lines with many tokens.
 *
 * <p>Building a mapper once per line makes every conversion O(1). It is cheap on the common path: when the line
 * contains no surrogate pairs the mapping is the identity and no array is allocated at all.
 *
 * @author Rosemoe
 */
public final class UnicodeOffsetMapper {

    /**
     * Used when the text has no surrogate pairs, where UTF-16 offsets equal Unicode offsets
     */
    private static final UnicodeOffsetMapper IDENTITY = new UnicodeOffsetMapper(null);

    /**
     * {@code utf16Offsets[i]} is the UTF-16 offset of the Unicode offset {@code i}. Null for {@link #IDENTITY}.
     */
    private final int[] utf16Offsets;

    private UnicodeOffsetMapper(int[] utf16Offsets) {
        this.utf16Offsets = utf16Offsets;
    }

    /**
     * Create a mapper for the given text. The text must not be changed afterwards.
     */
    @NonNull
    public static UnicodeOffsetMapper of(@NonNull CharSequence text) {
        final int length = text.length();
        var codePoints = length;
        for (var i = 0; i + 1 < length; i++) {
            if (Character.isHighSurrogate(text.charAt(i)) && Character.isLowSurrogate(text.charAt(i + 1))) {
                codePoints--;
                i++;
            }
        }
        if (codePoints == length) {
            return IDENTITY;
        }
        final var offsets = new int[codePoints + 1];
        var codePoint = 0;
        for (var i = 0; i < length; i++) {
            offsets[codePoint++] = i;
            if (i + 1 < length && Character.isHighSurrogate(text.charAt(i)) && Character.isLowSurrogate(text.charAt(i + 1))) {
                i++;
            }
        }
        offsets[codePoints] = length;
        return new UnicodeOffsetMapper(offsets);
    }

    /**
     * Convert a Unicode offset to the matching UTF-16 offset.
     *
     * <p>When the line contains surrogate pairs, out of range offsets are clamped to the text bounds so that the
     * result is always safe to use as a string index. The identity mapping returns the offset unchanged, which is
     * exactly what the per call conversion did before and keeps the common path allocation free.
     */
    public int toUtf16(int codePointOffset) {
        final var offsets = utf16Offsets;
        if (offsets == null) {
            return codePointOffset;
        }
        if (codePointOffset <= 0) {
            return 0;
        }
        if (codePointOffset >= offsets.length) {
            return offsets[offsets.length - 1];
        }
        return offsets[codePointOffset];
    }

    /**
     * @return Whether this mapper is the identity mapping, that is, the text contains no surrogate pairs
     */
    public boolean isIdentity() {
        return utf16Offsets == null;
    }
}
