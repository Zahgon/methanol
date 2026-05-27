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
package com.github.mizosoft.methanol.adapter.gson;

import static java.util.Objects.requireNonNull;
import com.github.mizosoft.methanol.MediaType;
import com.github.mizosoft.methanol.MoreBodySubscribers;
import com.github.mizosoft.methanol.TypeRef;
import com.github.mizosoft.methanol.adapter.AbstractBodyAdapter;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodySubscriber;
import java.net.http.HttpResponse.BodySubscribers;
import java.util.function.Supplier;

abstract class GsonAdapter extends AbstractBodyAdapter {

    final Gson gson;

    GsonAdapter(Gson gson) {
        super(MediaType.APPLICATION_JSON);
        this.gson = requireNonNull(gson);
    }

    @Override
    public boolean supportsType(TypeRef<?> typeRef) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    static final class Encoder extends GsonAdapter implements BaseEncoder {

        Encoder(Gson gson) {
            super(gson);
        }

        @Override
        public <T> BodyPublisher toBody(T value, TypeRef<T> typeRef, Hints hints) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    static final class Decoder extends GsonAdapter implements BaseDecoder {

        Decoder(Gson gson) {
            super(gson);
        }

        @Override
        public <T> BodySubscriber<T> toObject(TypeRef<T> typeRef, Hints hints) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public <T> BodySubscriber<Supplier<T>> toDeferredObject(TypeRef<T> typeRef, Hints hints) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }
}
