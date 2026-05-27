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
package com.github.mizosoft.methanol.benchmarks;

import com.github.mizosoft.methanol.internal.cache.Store;
import com.github.mizosoft.methanol.testing.store.DiskStoreConfig;
import com.github.mizosoft.methanol.testing.store.StoreConfig.Execution;
import com.github.mizosoft.methanol.testing.store.StoreConfig.FileSystemType;
import com.github.mizosoft.methanol.testing.store.StoreContext;
import java.nio.ByteBuffer;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;

@State(Scope.Benchmark)
public class DiskStoreState {

    static final int METADATA_SIZE = 256;

    static final int DATA_SIZE = 4 * 1024;

    static final int ENTRY_SIZE = METADATA_SIZE + DATA_SIZE;

    StoreContext context;

    Store store;

    void setupStore(long maxSize) throws Exception {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @TearDown
    public void tearDown() throws Exception {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    ByteBuffer read(String key, ReadDst dst) throws Exception {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    void write(String key, WriteSrc src) throws Exception {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @State(Scope.Thread)
    public static class ReadDst {

        final ByteBuffer buffer = ByteBuffer.allocate(DATA_SIZE);
    }

    @State(Scope.Benchmark)
    public static class WriteSrc {

        private final ByteBuffer metadata = ByteBuffer.allocate(METADATA_SIZE);

        private final ByteBuffer data = ByteBuffer.allocate(DATA_SIZE);

        @Setup
        public void setUp() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        ByteBuffer data() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        ByteBuffer metadata() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }
}
