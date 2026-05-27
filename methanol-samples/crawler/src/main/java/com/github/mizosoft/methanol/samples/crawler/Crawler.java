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
package com.github.mizosoft.methanol.samples.crawler;

import static com.github.mizosoft.methanol.MediaType.TEXT_HTML;
import com.github.mizosoft.methanol.AdapterCodec;
import com.github.mizosoft.methanol.MediaType;
import com.github.mizosoft.methanol.Methanol;
import com.github.mizosoft.methanol.MutableRequest;
import com.github.mizosoft.methanol.ResponsePayload;
import com.github.mizosoft.methanol.TypeRef;
import com.github.mizosoft.methanol.adapter.AbstractBodyAdapter;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodySubscriber;
import java.net.http.HttpResponse.BodySubscribers;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

public class Crawler {

    private final URI inceptionUri;

    private final int maxVisits;

    private final Methanol client = Methanol.newBuilder().defaultHeader("Accept", TEXT_HTML.toString()).followRedirects(Redirect.NORMAL).adapterCodec(AdapterCodec.newBuilder().basic().decoder(new JsoupDecoder()).build()).build();

    private final Set<URI> visited = new HashSet<>();

    private final Queue<URI> toVisit = new ArrayDeque<>();

    Crawler(URI inceptionUri, int maxVisits) {
        this.inceptionUri = inceptionUri;
        this.maxVisits = maxVisits;
    }

    void drain() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    boolean visit(URI uri) throws IOException, InterruptedException {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    void onPageReceived(URI uri, int responseCode, Document document) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Removes fragment to not visit the same page more than once but with different fragments.
     */
    private static URI withoutFragment(URI uri) {
        try {
            return new URI(uri.getScheme(), uri.getSchemeSpecificPart(), null);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("" + uri, e);
        }
    }

    public static void main(String[] args) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private static final class JsoupDecoder extends AbstractBodyAdapter implements AbstractBodyAdapter.BaseDecoder {

        JsoupDecoder() {
            super(MediaType.TEXT_HTML);
        }

        @Override
        public boolean supportsType(TypeRef<?> type) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public <T> BodySubscriber<T> toObject(TypeRef<T> typeRef, Hints hints) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }
}
