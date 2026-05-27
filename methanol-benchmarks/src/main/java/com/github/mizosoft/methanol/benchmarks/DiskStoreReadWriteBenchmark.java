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

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Group;
import org.openjdk.jmh.annotations.GroupThreads;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Threads;
import org.openjdk.jmh.annotations.Warmup;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.OptionsBuilder;

@Fork(value = 1)
@Warmup(iterations = 5, time = 5)
@Measurement(iterations = 5, time = 5)
@OutputTimeUnit(TimeUnit.SECONDS)
@BenchmarkMode(Mode.Throughput)
@State(Scope.Benchmark)
public class DiskStoreReadWriteBenchmark extends DiskStoreState {

    private static final int KEY_COUNT = 8;

    private static final int KEY_DISTRIBUTION_SIZE = 8 * KEY_COUNT;

    private static final int KEY_DISTRIBUTION_SIZE_MASK = // Assumes a power of two.
    KEY_DISTRIBUTION_SIZE - 1;

    private List<String> keyDistribution;

    @Setup
    public void setUp(WriteSrc src) throws Exception {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private ByteBuffer read(ThreadLocalInt index, ReadDst dst) throws Exception {
        var key = keyDistribution.get(index.getAndIncrement() & KEY_DISTRIBUTION_SIZE_MASK);
        return super.read(key, dst);
    }

    private void write(ThreadLocalInt index, WriteSrc src) throws Exception {
        var key = keyDistribution.get(index.getAndIncrement() & KEY_DISTRIBUTION_SIZE_MASK);
        super.write(key, src);
    }

    @Benchmark
    public ByteBuffer read_singleThreaded(ThreadLocalInt index, ReadDst dst) throws Exception {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Benchmark
    public void write_singleThreaded(ThreadLocalInt index, WriteSrc src) throws Exception {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Benchmark
    @Threads(8)
    public ByteBuffer read_multiThreaded(ThreadLocalInt index, ReadDst dst) throws Exception {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Benchmark
    @Group("readWrite")
    @GroupThreads(6)
    public ByteBuffer readWrite_reader(ThreadLocalInt index, ReadDst dst) throws Exception {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Benchmark
    @Group("readWrite")
    // Can only have one writer for the same entry.
    @GroupThreads(1)
    public void readWrite_writer(ThreadLocalInt index, WriteSrc src) throws Exception {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @State(Scope.Thread)
    public static class ThreadLocalInt {

        private int index;

        int getAndIncrement() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    public static void main(String[] args) throws RunnerException {
        throw new UnsupportedOperationException("STUB: not implemented");
    }
}
