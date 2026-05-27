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
package com.github.mizosoft.methanol.internal.cache;

import static java.nio.charset.StandardCharsets.UTF_8;
import com.github.mizosoft.methanol.MutableRequest;
import com.github.mizosoft.methanol.ResponseBuilder;
import com.github.mizosoft.methanol.TrackedResponse;
import com.github.mizosoft.methanol.internal.extensions.HeadersBuilder;
import com.github.mizosoft.methanol.internal.text.HeaderValueTokenizer;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient.Version;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.security.Principal;
import java.security.cert.Certificate;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSessionContext;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * Metadata for each response entry in the cache.
 */
public final class CacheResponseMetadata {

    private static final int VARINT_SHIFT = 7;

    private static final int VARINT_MASK = 0x7F;

    private static final int VARINT_HAS_MORE_MASK = 0xFF & ~VARINT_MASK;

    private static final long INT_MASK = 0xFFFFFFFFL;

    private static final int FLAG_HAS_SSL_INFO = 0x1;

    private final URI uri;

    private final String requestMethod;

    private final HttpHeaders varyHeaders;

    private final int statusCode;

    private final HttpHeaders responseHeaders;

    private final Instant timeRequestSent;

    private final Instant timeResponseReceived;

    @Nullable
    private final SSLSession sslSession;

    private CacheResponseMetadata(URI uri, String requestMethod, HttpHeaders varyHeaders, int statusCode, HttpHeaders responseHeaders, Instant timeRequestSent, Instant timeResponseReceived, @Nullable SSLSession sslSession) {
        this.uri = uri;
        this.requestMethod = requestMethod;
        this.varyHeaders = varyHeaders;
        this.statusCode = statusCode;
        this.responseHeaders = responseHeaders;
        this.timeRequestSent = timeRequestSent;
        this.timeResponseReceived = timeResponseReceived;
        this.sslSession = sslSession;
    }

    HttpHeaders varyHeadersForTesting() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public URI uri() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public boolean matches(HttpRequest request) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private boolean selectedBy(HttpHeaders requestHeaders) {
        // TODO this won't work for ["Value1, Value2"] with ["Value1", "Value2"]
        return varyFields(responseHeaders).stream().allMatch(name -> unorderedEquals(varyHeaders.allValues(name), requestHeaders.allValues(name)));
    }

    private static boolean unorderedEquals(List<String> left, List<String> right) {
        if (left.size() != right.size()) {
            return false;
        }
        var mutableOther = new ArrayList<>(right);
        for (var value : left) {
            int i = mutableOther.indexOf(value);
            if (i < 0) {
                return false;
            }
            mutableOther.remove(i);
        }
        return true;
    }

    public ByteBuffer encode() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public ResponseBuilder<?> toResponseBuilder() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public static CacheResponseMetadata decode(ByteBuffer metadataBuffer) throws IOException {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private static URI parseUri(String uri) throws IOException {
        try {
            return new URI(uri);
        } catch (URISyntaxException e) {
            throw new IOException("invalid URI", e);
        }
    }

    public static CacheResponseMetadata from(TrackedResponse<?> response) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public static Set<String> varyFields(HttpHeaders headers) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private static HttpHeaders varyHeaders(HttpHeaders requestHeaders, HttpHeaders responseHeaders) {
        var builder = new HeadersBuilder();
        for (var name : varyFields(responseHeaders)) {
            requestHeaders.allValues(name).forEach(value -> builder.addLenient(name, value));
        }
        return builder.build();
    }

    private static final class MetadataReader {

        private final ByteBuffer buffer;

        MetadataReader(ByteBuffer buffer) {
            // Slice to start with position = 0 to report read bytes when EOF is reached prematurely.
            this.buffer = buffer.slice();
        }

        int readInt() throws IOException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private long readLong() throws IOException {
            return readVarint(Long.SIZE);
        }

        private long readVarint(int sizeInBits) throws IOException {
            long value = 0L;
            for (int shift = 0; shift < sizeInBits; shift += VARINT_SHIFT) {
                // Use long as shift might exceed 32.
                long currentByte = requireByte() & 0xFF;
                value |= (currentByte & VARINT_MASK) << shift;
                if ((currentByte & VARINT_HAS_MORE_MASK) == 0) {
                    return value;
                }
            }
            throw new IOException("wrong varint format");
        }

        private byte requireByte() throws EOFException {
            try {
                return buffer.get();
            } catch (BufferUnderflowException e) {
                throw endOfInput();
            }
        }

        private CharBuffer readUtf8Chars() throws IOException {
            int length = readInt();
            int originalLimit = buffer.limit();
            try {
                buffer.limit(buffer.position() + length);
            } catch (IllegalArgumentException e) {
                throw endOfInput();
            }
            var value = UTF_8.decode(buffer);
            buffer.limit(originalLimit);
            return value;
        }

        String readUtf8String() throws IOException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        HttpHeaders readHeaders() throws IOException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private void addHeader(HeadersBuilder builder, CharBuffer header) throws IOException {
            int separatorIndex = indexOfHeaderSeparator(header, 0);
            if (separatorIndex == 0) {
                // Colon is the first character, this can occur in two cases:
                //   - The header is an HTTP2 pseudo-header
                //   - The header has an empty name
                // #2 is never expected as it's not allowed (header names must be non-empty tokens).
                // AFAIK the client ignores these so they are never written to the cache and hence
                // are treated as cache corruption.
                separatorIndex = indexOfHeaderSeparator(header, 1);
            }
            if (separatorIndex <= 0) {
                throw new IOException("malformed header");
            }
            int originalLimit = header.limit();
            var name = header.limit(separatorIndex).toString();
            var value = header.limit(originalLimit).position(separatorIndex + 1).toString();
            builder.add(name.trim(), value.trim());
        }

        private int indexOfHeaderSeparator(CharBuffer buffer, int offset) {
            for (int p = offset; p < buffer.limit(); p++) {
                if (buffer.get(p) == ':') {
                    return p;
                }
            }
            return -1;
        }

        private byte[] readByteArray() throws IOException {
            int length = readInt();
            var array = new byte[length];
            try {
                buffer.get(array);
            } catch (BufferUnderflowException e) {
                throw new EOFException("expected " + length + " bytes (position = " + buffer.position() + ")");
            }
            return array;
        }

        private List<X509Certificate> readCertificates(CertificateFactory factory) throws IOException, CertificateException {
            var certificates = new ArrayList<X509Certificate>();
            for (int i = 0, count = readInt(); i < count; i++) {
                var certBytes = readByteArray();
                certificates.add((X509Certificate) factory.generateCertificate(new ByteArrayInputStream(certBytes)));
            }
            return Collections.unmodifiableList(certificates);
        }

        SSLSession readSSLSession() throws IOException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        Instant readInstant() throws IOException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private EOFException endOfInput() {
            return new EOFException("unexpected end of input (position = " + buffer.position() + ")");
        }
    }

    private static final class MetadataWriter {

        private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();

        MetadataWriter() {
        }

        void writeInt(int value) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private void writeLong(long value) {
            writeVarint(value);
        }

        private void writeByteArray(byte[] array) {
            writeInt(array.length);
            buffer.write(array, 0, array.length);
        }

        void writeUtf8(String value) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private void writeVarint(long value) {
            while ((value & ~VARINT_MASK) != 0) {
                // Value requires more than one varint byte?
                buffer.write(((int) value & VARINT_MASK) | VARINT_HAS_MORE_MASK);
                value >>>= VARINT_SHIFT;
            }
            // Last varint byte
            buffer.write((int) value);
        }

        void writeInstant(Instant instant) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        void writeHeaders(HttpHeaders headers) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        void writeSSLSession(SSLSession session) throws IOException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private void writeCertificates(Certificate[] certificates) throws IOException {
            writeInt(certificates.length);
            try {
                for (var cert : certificates) {
                    writeByteArray(cert.getEncoded());
                }
            } catch (CertificateEncodingException e) {
                throw new IOException(e);
            }
        }

        ByteBuffer snapshot() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    private static final class CacheRecoveredSSLSession implements SSLSession {

        private final String cipherSuite;

        private final String protocol;

        private final List<X509Certificate> peerCertificates;

        private final List<X509Certificate> localCertificates;

        CacheRecoveredSSLSession(String cipherSuite, String protocol, List<X509Certificate> peerCertificates, List<X509Certificate> localCertificates) {
            this.cipherSuite = cipherSuite;
            this.protocol = protocol;
            this.localCertificates = localCertificates;
            this.peerCertificates = peerCertificates;
        }

        @Override
        public String getCipherSuite() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public String getProtocol() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Certificate[] getPeerCertificates() throws SSLPeerUnverifiedException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Certificate @Nullable [] getLocalCertificates() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Principal getPeerPrincipal() throws SSLPeerUnverifiedException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        @Nullable
        public Principal getLocalPrincipal() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private void requireAuthenticatedPeer() throws SSLPeerUnverifiedException {
            if (peerCertificates.isEmpty()) {
                throw new SSLPeerUnverifiedException("peer not authenticated");
            }
        }

        private static Principal x509principal(List<X509Certificate> certificates) {
            return certificates.get(0).getSubjectX500Principal();
        }

        // The following properties are not cached and hence either throw
        // UnsupportedOperationException or return a default value if possible
        @Override
        public byte[] getId() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        @Nullable
        public SSLSessionContext getSessionContext() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public long getCreationTime() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public long getLastAccessedTime() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void invalidate() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public boolean isValid() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void putValue(String name, Object value) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        @Nullable
        public Object getValue(String name) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void removeValue(String name) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public String[] getValueNames() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @SuppressWarnings({ "removal", "deprecation", "RedundantSuppression" })
        @Override
        public javax.security.cert.X509Certificate[] getPeerCertificateChain() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        @Nullable
        public String getPeerHost() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public int getPeerPort() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public int getPacketBufferSize() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public int getApplicationBufferSize() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private static UnsupportedOperationException unsupported() {
            throw new UnsupportedOperationException("SSLSession recovered from cache doesn't support this method");
        }
    }
}
