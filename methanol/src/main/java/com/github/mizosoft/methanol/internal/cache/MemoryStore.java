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
package com.github.mizosoft.methanol.internal.cache;

import static com.github.mizosoft.methanol.internal.Validate.castNonNull;
import static com.github.mizosoft.methanol.internal.Validate.requireArgument;
import static com.github.mizosoft.methanol.internal.Validate.requireState;
import static java.util.Objects.requireNonNull;
import com.github.mizosoft.methanol.internal.Utils;
import com.google.errorprone.annotations.concurrent.GuardedBy;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import org.checkerframework.checker.nullness.qual.EnsuresNonNullIf;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * {@link Store} implementation that stores entries in memory.
 */
public final class MemoryStore implements Store {

    private static final ByteBuffer EMPTY_BUFFER = ByteBuffer.allocate(0);

    private final long maxSize;

    private final AtomicLong size = new AtomicLong();

    private final Map<String, Entry> entries = new LinkedHashMap<>(16, 0.75f, true);

    public MemoryStore(long maxSize) {
        requireArgument(maxSize > 0, "non-positive maxSize: %s", maxSize);
        this.maxSize = maxSize;
    }

    @Override
    public long maxSize() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public long size() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public Optional<Viewer> view(String key) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public CompletableFuture<Optional<Viewer>> view(String key, Executor executor) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public Optional<Editor> edit(String key) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public CompletableFuture<Optional<Editor>> edit(String key, Executor executor) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public Iterator<Viewer> iterator() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public boolean remove(String key) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public void clear() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public void dispose() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public void close() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public void flush() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public String toString() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Marks the given entry for eviction and decrements its last committed size. Called before
     * removal from the LRU map. Returns the current size after decrementing the evicted entry's size.
     */
    private long evict(Entry entry) {
        // Lock must be held to avoid concurrent decrements on `size` which can cause
        // evictExcessiveEntries() to evict more entries than necessary.
        assert Thread.holdsLock(entries);
        // Prevent the entry from increasing this store's size if an edit is yet to be committed.
        entry.markEvicted();
        var viewer = entry.view();
        return viewer != null ? size.addAndGet(-viewer.entrySize()) : size.get();
    }

    /**
     * Keeps evicting entries in LRU order till size becomes <= maxSize.
     */
    private void evictExcessiveEntries() {
        synchronized (entries) {
            long currentSize = size.get();
            var iter = entries.values().iterator();
            while (currentSize > maxSize && iter.hasNext()) {
                currentSize = evict(iter.next());
                iter.remove();
            }
        }
    }

    private final class ViewerIterator implements Iterator<Viewer> {

        /**
         * Iterator over a snapshot of currently available keys to avoid CMEs. This however will miss
         * keys added after this iterator is returned, which is acceptable.
         */
        private final Iterator<String> keysSnapshotIterator;

        @Nullable
        private MemoryViewer nextViewer;

        @Nullable
        private MemoryViewer currentViewer;

        ViewerIterator(Set<String> keysSnapshot) {
            keysSnapshotIterator = keysSnapshot.iterator();
        }

        @Override
        @EnsuresNonNullIf(expression = "nextViewer", result = true)
        public boolean hasNext() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Viewer next() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void remove() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @EnsuresNonNullIf(expression = "nextViewer", result = true)
        private boolean findNext() {
            assert nextViewer == null;
            synchronized (entries) {
                while (keysSnapshotIterator.hasNext()) {
                    var entry = entries.get(keysSnapshotIterator.next());
                    var viewer = entry != null ? entry.view() : null;
                    if (viewer != null) {
                        nextViewer = viewer;
                        return true;
                    }
                }
            }
            return false;
        }
    }

    private final class Entry {

        private static final int ANY_VERSION = -1;

        private final Lock lock = new ReentrantLock();

        final String key;

        private ByteBuffer metadata = EMPTY_BUFFER;

        private ByteBuffer data = EMPTY_BUFFER;

        @Nullable
        private MemoryEditor currentEditor;

        private boolean evicted;

        /**
         * This entry's version, also indicating the number of committed edits. A value of 0 means the
         * entry can't be viewed as it has had 0 edits. This is the case for newly created entries
         * living in the map during their first edit.
         */
        private int version;

        Entry(String key) {
            this.key = key;
        }

        @Nullable
        MemoryViewer view() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Nullable
        MemoryEditor edit(int targetVersion) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Tells this entry it's been evicted, which prevents any ongoing edit from committing changes.
         */
        void markEvicted() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        boolean versionEquals(int targetVersion) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        void commit(MemoryEditor editor, @Nullable ByteBuffer newMetadata, @Nullable ByteBuffer newData) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    private final class MemoryViewer implements Viewer {

        final Entry entry;

        private final int entryVersion;

        private final ByteBuffer data;

        private final ByteBuffer metadata;

        MemoryViewer(Entry entry, int entryVersion, ByteBuffer metadata, ByteBuffer data) {
            this.entry = entry;
            this.entryVersion = entryVersion;
            this.data = data;
            this.metadata = metadata;
        }

        @Override
        public String key() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public ByteBuffer metadata() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public EntryReader newReader() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public long dataSize() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public long entrySize() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Optional<Editor> edit() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public CompletableFuture<Optional<Editor>> edit(Executor executor) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public boolean removeEntry() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void close() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    private static final class MemoryEditor implements Editor, EntryWriter {

        private final Entry entry;

        private final Lock lock = new ReentrantLock();

        private final MemoryBuffer data = new MemoryBuffer();

        @GuardedBy("lock")
        private boolean isDataWritten;

        MemoryEditor(Entry entry) {
            this.entry = entry;
        }

        @Override
        public String key() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public EntryWriter writer() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public int write(ByteBuffer src) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public CompletableFuture<Integer> write(ByteBuffer src, Executor ignored) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public long write(List<ByteBuffer> srcs) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public CompletableFuture<Long> write(List<ByteBuffer> srcs, Executor executor) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void commit(ByteBuffer metadata) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public CompletableFuture<Void> commit(ByteBuffer metadata, Executor executor) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Nullable
        private ByteBuffer dataIfWritten() {
            lock.lock();
            try {
                return isDataWritten ? ByteBuffer.wrap(data.toByteArray()) : null;
            } finally {
                lock.unlock();
            }
        }

        @Override
        public void close() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private static final class MemoryBuffer extends ByteArrayOutputStream {

            MemoryBuffer() {
            }

            int write(ByteBuffer src) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }

            int write(List<ByteBuffer> srcs) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }
        }
    }
}
