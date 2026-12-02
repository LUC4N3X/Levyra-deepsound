package org.schabi.newpipe.extractor.services.youtube.sabr;

import com.sun.management.ThreadMXBean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.ByteArrayInputStream;
import java.lang.management.ManagementFactory;

import static org.junit.jupiter.api.Assertions.assertEquals;

@EnabledIfEnvironmentVariable(named = "LEVYRA_BENCHMARK_SABR", matches = "1")
class SabrResponseReaderBenchmarkTest {
    private static final int PAYLOAD_BYTES = 64;
    private static final int WARMUP_BATCHES = 60;
    private static final int SAMPLES = 31;
    private static volatile long checksum;

    @Test
    void readControlResponses() throws Exception {
        final ThreadMXBean metrics = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
        metrics.setThreadAllocatedMemoryEnabled(true);
        metrics.setThreadCpuTimeEnabled(true);
        measure(metrics, 8, 128, PAYLOAD_BYTES);
        measure(metrics, 64, 16, 11);
    }

    private static void measure(final ThreadMXBean metrics, final int parts,
                                final int responses, final int maxRead) throws Exception {
        final byte[] envelope = new byte[parts * (PAYLOAD_BYTES + 2)];
        for (int offset = 0; offset < envelope.length; offset += PAYLOAD_BYTES + 2) {
            envelope[offset] = 127;
            envelope[offset + 1] = PAYLOAD_BYTES;
        }
        final long expected = (long) parts * PAYLOAD_BYTES * responses;
        for (int i = 0; i < WARMUP_BATCHES; i++) {
            assertEquals(expected, readBatch(envelope, responses, maxRead));
        }

        final long thread = Thread.currentThread().getId();
        final long[] elapsed = new long[SAMPLES];
        final long[] cpu = new long[SAMPLES];
        final long[] allocated = new long[SAMPLES];
        for (int i = 0; i < SAMPLES; i++) {
            final long initialBytes = metrics.getThreadAllocatedBytes(thread);
            final long initialCpu = metrics.getCurrentThreadCpuTime();
            final long start = System.nanoTime();
            final long bytesRead = readBatch(envelope, responses, maxRead);
            elapsed[i] = System.nanoTime() - start;
            cpu[i] = metrics.getCurrentThreadCpuTime() - initialCpu;
            allocated[i] = metrics.getThreadAllocatedBytes(thread) - initialBytes;
            assertEquals(expected, bytesRead);
        }
        for (int i = 0; i < SAMPLES; i++) {
            System.out.printf("SABR_SAMPLE parts=%d max_read=%d responses=%d sample=%d "
                            + "elapsed_ns=%d cpu_ns=%d allocated_bytes=%d%n",
                    parts, maxRead, responses, i + 1, elapsed[i], cpu[i], allocated[i]);
        }
    }

    private static long readBatch(final byte[] envelope, final int responses,
                                  final int maxRead) throws Exception {
        long bytesRead = 0;
        for (int i = 0; i < responses; i++) {
            final ByteArrayInputStream source = new ByteArrayInputStream(envelope) {
                @Override
                public synchronized int read(final byte[] target, final int offset, final int length) {
                    return super.read(target, offset, Math.min(length, maxRead));
                }
            };
            bytesRead += SabrStreamingResponseReader.read(source).getControlPayloadBytes();
        }
        checksum = bytesRead;
        return checksum;
    }
}
