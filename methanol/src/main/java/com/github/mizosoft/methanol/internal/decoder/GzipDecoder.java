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
package com.github.mizosoft.methanol.internal.decoder;

import static java.lang.String.format;
import com.github.mizosoft.methanol.decoder.AsyncDecoder;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.zip.CRC32;
import java.util.zip.Inflater;
import java.util.zip.ZipException;

/**
 * {@code AsyncDecoder} for <a href="https://datatracker.ietf.org/doc/html/rfc1952">gzip</a>.
 */
final class GzipDecoder implements AsyncDecoder {

    static final String ENCODING = "gzip";

    /**
     * ID1 and ID2 as a little-endian short.
     */
    private static final int GZIP_MAGIC = 0x8B1F;

    private static final int CM_DEFLATE = 8;

    private static final int HEADER_SIZE = 10;

    private static final int HEADER_SKIPPED_SIZE = 6;

    private static final int TRAILER_SIZE = 8;

    private static final int TEMP_BUFFER_SIZE = 10;

    private static final int MIN_GZIP_STREAM_SIZE = HEADER_SIZE + TRAILER_SIZE + 2;

    private static final int BYTE_MASK = 0xFF;

    private static final int SHORT_MASK = 0xFFFF;

    private static final long INT_MASK = 0xFFFFFFFFL;

    // Gzip has its own wrapping method.
    private final Inflater inflater = new Inflater(true);

    private final ByteBuffer tempBuffer = ByteBuffer.allocate(TEMP_BUFFER_SIZE).order(// Multi-byte gzip values are little-endian.
    ByteOrder.LITTLE_ENDIAN);

    private final CRC32 crc = new CRC32();

    /**
     * Whether to compute the CRC of data upto, but not including, the compressed stream, in case
     * {@link Flag#HCRC} is set.
     */
    private boolean computeHcrc;

    private State state = State.BEGIN;

    /**
     * The gzip stream flags. Set after the header is read.
     */
    private int flags;

    /**
     * The extra field length in bytes. Used if {@link Flag#EXTRA} is set.
     */
    private int fieldLength;

    /**
     * The current position in the extra field. Used if {@link Flag#EXTRA} is set.
     */
    private int fieldPosition;

    GzipDecoder() {
    }

    @Override
    public String encoding() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public void decode(ByteSource source, ByteSink sink) throws IOException {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public void close() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private ByteBuffer read(ByteSource source, int byteCount) {
        // This is guaranteed by caller.
        assert source.remaining() >= byteCount;
        source.pullBytes(tempBuffer.rewind().limit(byteCount));
        if (computeHcrc) {
            crc.update(tempBuffer.rewind());
        }
        return tempBuffer.rewind();
    }

    private int getUByte(ByteSource source) {
        return read(source, Byte.BYTES).get() & BYTE_MASK;
    }

    private int getUShort(ByteSource source) {
        return read(source, Short.BYTES).getShort() & SHORT_MASK;
    }

    private long getUInt(ByteSource source) {
        return read(source, Integer.BYTES).getInt() & INT_MASK;
    }

    private void readHeader(ByteSource source) throws IOException {
        // +---+---+---+---+---+---+---+---+---+---+
        // |ID1|ID2|CM |FLG|     MTIME     |XFL|OS | (more-->)
        // +---+---+---+---+---+---+---+---+---+---+
        checkValue(GZIP_MAGIC, getUShort(source), "Not in gzip format");
        checkValue(CM_DEFLATE, getUByte(source), "Unsupported compression method");
        int flags = getUByte(source);
        if (Flag.RESERVED.isEnabled(flags)) {
            throw new ZipException(format("Unsupported flags: %#x", flags));
        }
        if (!Flag.HCRC.isEnabled(flags)) {
            computeHcrc = false;
        }
        // Save for subsequent states.
        this.flags = flags;
        // Other header fields are ignored.
        read(source, HEADER_SKIPPED_SIZE);
    }

    private void readTrailer(ByteSource source) throws IOException {
        // +---+---+---+---+---+---+---+---+
        // |     CRC32     |     ISIZE     |
        // +---+---+---+---+---+---+---+---+
        checkValue(crc.getValue(), getUInt(source), "Corrupt gzip stream (CRC32)");
        checkValue(// Mask for modulo 2^32.
        inflater.getBytesWritten() & INT_MASK, getUInt(source), "Corrupt gzip stream (ISIZE)");
    }

    private boolean trySkipExtraField(ByteSource source) {
        // +=================================+
        // |...XLEN bytes of "extra field"...| (more-->)
        // +=================================+
        while (source.hasRemaining() && fieldPosition < fieldLength) {
            var buffer = source.currentSource();
            int skipped = Math.min(buffer.remaining(), fieldLength - fieldPosition);
            int updatedPosition = buffer.position() + skipped;
            if (computeHcrc) {
                int originalLimit = buffer.limit();
                // Consumes to updatedPosition.
                crc.update(buffer.limit(updatedPosition));
                buffer.limit(originalLimit);
            } else {
                buffer.position(updatedPosition);
            }
            fieldPosition += skipped;
        }
        return fieldPosition >= fieldLength;
    }

    private boolean tryConsumeToZeroByte(ByteSource source) {
        // Skip zero-terminated fields: FCOMMENT or FNAME
        // +==========================================================+
        // |...(file comment | original file name), zero-terminated...| (more-->)
        // +==========================================================+
        while (source.hasRemaining()) {
            var buffer = source.currentSource();
            if (computeHcrc) {
                buffer.mark();
            }
            int zeroPosition = -1;
            while (buffer.hasRemaining()) {
                if (buffer.get() == 0) {
                    zeroPosition = buffer.position() - 1;
                    break;
                }
            }
            int originalLimit = -1;
            if (zeroPosition >= 0) {
                originalLimit = buffer.limit();
                buffer.limit(zeroPosition + 1);
            }
            if (computeHcrc) {
                crc.update(buffer.reset());
            }
            if (zeroPosition >= 0) {
                buffer.limit(originalLimit);
                return true;
            }
        }
        return false;
    }

    private static void checkValue(long expected, long found, String msg) throws IOException {
        if (expected != found) {
            throw new ZipException(format("%s; expected: %#x, found: %#x", msg, expected, found));
        }
    }

    private enum State {

        BEGIN {

            @Override
            void onPrepare(GzipDecoder decoder) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }
        }
        ,
        HEADER {

            @Override
            void onPrepare(GzipDecoder decoder) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }
        }
        ,
        FLG_EXTRA_LEN {

            @Override
            void onPrepare(GzipDecoder decoder) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }
        }
        ,
        FLG_EXTRA_DATA {

            @Override
            void onPrepare(GzipDecoder decoder) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }
        }
        ,
        FLG_ZERO_TERMINATED_FIELD {

            @Override
            void onPrepare(GzipDecoder decoder) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }
        }
        ,
        FLG_HCRC {

            @Override
            void onPrepare(GzipDecoder decoder) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }
        }
        ,
        DEFLATED {

            @Override
            void onPrepare(GzipDecoder decoder) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }
        }
        ,
        TRAILER {

            @Override
            void onPrepare(GzipDecoder decoder) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }
        }
        ,
        POSSIBLY_CONCATENATED_HEADER {

            @Override
            void onPrepare(GzipDecoder decoder) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }
        }
        ,
        END {

            @Override
            void onPrepare(GzipDecoder decoder) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }
        }
        ;

        abstract void onPrepare(GzipDecoder decoder);

        @CanIgnoreReturnValue
        final State prepare(GzipDecoder decoder) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns the next state from as known from the flag byte & clears the corresponding bit.
         */
        private static State fromNextFlag(GzipDecoder decoder) {
            var flag = Flag.nextEnabled(decoder.flags);
            decoder.flags = flag.clear(decoder.flags);
            return flag.prepareState(decoder);
        }
    }

    /**
     * Flags in the FLG byte.
     */
    private enum Flag {

        // Order of declaration is important!
        // 1110_0000
        RESERVED(// 1110_0000
        0xE0, // 1110_0000
        State.END) {

            @Override
            boolean isEnabled(int flags) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }
        }
        ,
        EXTRA(4, State.FLG_EXTRA_LEN),
        NAME(8, State.FLG_ZERO_TERMINATED_FIELD),
        COMMENT(16, State.FLG_ZERO_TERMINATED_FIELD),
        HCRC(2, State.FLG_HCRC),
        // Only a marker, doesn't have a dedicated state
        TEXT(1, State.DEFLATED),
        NONE(0, State.DEFLATED);

        final int value;

        final State state;

        Flag(int value, State state) {
            this.value = value;
            this.state = state;
        }

        boolean isEnabled(int flags) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        int clear(int flags) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        State prepareState(GzipDecoder decoder) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        static Flag nextEnabled(int flags) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }
}
