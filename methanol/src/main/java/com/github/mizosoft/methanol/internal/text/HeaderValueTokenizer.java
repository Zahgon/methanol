/*
 * Copyright (c) 2024 Moataz Hussein
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package com.github.mizosoft.methanol.internal.text;

import static com.github.mizosoft.methanol.internal.Validate.requireArgument;
import static com.github.mizosoft.methanol.internal.Validate.requireState;
import static com.github.mizosoft.methanol.internal.text.HttpCharMatchers.OWS_MATCHER;
import static com.github.mizosoft.methanol.internal.text.HttpCharMatchers.QUOTED_PAIR_MATCHER;
import static com.github.mizosoft.methanol.internal.text.HttpCharMatchers.QUOTED_TEXT_MATCHER;
import static com.github.mizosoft.methanol.internal.text.HttpCharMatchers.TOKEN_MATCHER;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.nio.CharBuffer;

/**
 * Tokenizes delimited header values into individual components.
 */
public final class HeaderValueTokenizer {

    private final CharBuffer buffer;

    public HeaderValueTokenizer(String value) {
        this.buffer = CharBuffer.wrap(value);
    }

    public String nextToken() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public String nextTokenOrQuotedString() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public void consumeCharsMatching(CharMatcher matcher) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    public boolean consumeCharIfPresent(char c) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    public boolean consumeIfPresent(String value) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public String nextMatching(CharMatcher matcher) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public void requireCharacter(char c) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public char getCharacter() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public boolean hasRemaining() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public boolean consumeDelimiter(char delimiter) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public boolean consumeDelimiter(char delimiter, boolean requireDelimiter) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private String finishQuotedString() {
        var unescaped = new StringBuilder();
        while (!consumeCharIfPresent('"')) {
            char c = getCharacter();
            requireArgument(QUOTED_TEXT_MATCHER.matches(c) || c == '\\', "illegal char %#x in a quoted-string", (int) c);
            if (c == '\\') {
                // quoted-pair
                c = getCharacter();
                requireArgument(QUOTED_PAIR_MATCHER.matches(c), "illegal char %#x in a quoted-pair", (int) c);
            }
            unescaped.append(c);
        }
        return unescaped.toString();
    }
}
