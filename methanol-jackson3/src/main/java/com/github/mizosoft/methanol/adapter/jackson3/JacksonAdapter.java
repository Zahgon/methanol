/*
 * Copyright (c) 2025 Moataz Hussein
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
package com.github.mizosoft.methanol.adapter.jackson3;

import static java.util.Objects.requireNonNull;
import com.github.mizosoft.methanol.MediaType;
import com.github.mizosoft.methanol.TypeRef;
import com.github.mizosoft.methanol.adapter.AbstractBodyAdapter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodySubscriber;
import java.net.http.HttpResponse.BodySubscribers;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.function.Supplier;
import tools.jackson.core.exc.JacksonIOException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;
import tools.jackson.databind.ObjectWriter;

abstract class JacksonAdapter extends AbstractBodyAdapter {

    final ObjectMapper mapper;

    JacksonAdapter(ObjectMapper mapper, MediaType... mediaTypes) {
        super(mediaTypes);
        this.mapper = requireNonNull(mapper);
    }

    private abstract static class AbstractEncoder extends JacksonAdapter implements BaseEncoder {

        final ObjectWriterFactory writerFactory;

        AbstractEncoder(ObjectMapper mapper, ObjectWriterFactory writerFactory, MediaType... mediaTypes) {
            super(mapper, mediaTypes);
            this.writerFactory = requireNonNull(writerFactory);
        }

        @Override
        public boolean supportsType(TypeRef<?> typeRef) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public <T> BodyPublisher toBody(T value, TypeRef<T> typeRef, Hints hints) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        abstract byte[] getBytes(ObjectWriter objectWriter, Object value, Charset charset);
    }

    static final class TextFormatEncoder extends AbstractEncoder {

        TextFormatEncoder(ObjectMapper mapper, ObjectWriterFactory writerFactory, MediaType... mediaTypes) {
            super(mapper, writerFactory, mediaTypes);
        }

        @Override
        byte[] getBytes(ObjectWriter objectWriter, Object value, Charset charset) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    static final class BinaryFormatEncoder extends AbstractEncoder {

        BinaryFormatEncoder(ObjectMapper mapper, ObjectWriterFactory writerFactory, MediaType... mediaTypes) {
            super(mapper, writerFactory, mediaTypes);
        }

        @Override
        byte[] getBytes(ObjectWriter objectWriter, Object value, Charset ignored) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    private abstract static class AbstractDecoder extends JacksonAdapter implements BaseDecoder {

        final ObjectReaderFactory readerFactory;

        AbstractDecoder(ObjectMapper mapper, ObjectReaderFactory readerFactory, MediaType... mediaTypes) {
            super(mapper, mediaTypes);
            this.readerFactory = requireNonNull(readerFactory);
        }

        @Override
        public boolean supportsType(TypeRef<?> typeRef) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public <T> BodySubscriber<T> toObject(TypeRef<T> typeRef, Hints hints) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private <T> ObjectReader createReaderSafely(TypeRef<T> typeRef) {
            return readerFactory.createReader(mapper, typeRef);
        }

        @Override
        public <T> BodySubscriber<Supplier<T>> toDeferredObject(TypeRef<T> typeRef, Hints hints) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        abstract <T> T readValueUnchecked(ObjectReader reader, byte[] bytes, TypeRef<T> typeRef, Charset charset);

        abstract <T> T readValueUnchecked(ObjectReader reader, InputStream inputStream, TypeRef<T> typeRef, Charset charset);
    }

    static final class TextFormatDecoder extends AbstractDecoder {

        TextFormatDecoder(ObjectMapper mapper, ObjectReaderFactory readerFactory, MediaType... mediaTypes) {
            super(mapper, readerFactory, mediaTypes);
        }

        @Override
        <T> T readValueUnchecked(ObjectReader objectReader, byte[] bytes, TypeRef<T> typeRef, Charset charset) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        <T> T readValueUnchecked(ObjectReader objectReader, InputStream inputStream, TypeRef<T> typeRef, Charset charset) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    static final class BinaryFormatDecoder extends AbstractDecoder {

        BinaryFormatDecoder(ObjectMapper mapper, ObjectReaderFactory readerFactory, MediaType... mediaTypes) {
            super(mapper, readerFactory, mediaTypes);
        }

        @Override
        <T> T readValueUnchecked(ObjectReader objectReader, byte[] bytes, TypeRef<T> typeRef, Charset charset) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        <T> T readValueUnchecked(ObjectReader objectReader, InputStream inputStream, TypeRef<T> typeRef, Charset charset) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }
}
