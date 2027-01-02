package com.ddfilho2.mate9performance;

import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

final class MemoryDiagnostics {
    private static final int[] SIZES = {64 * 1024, 256 * 1024, 1024 * 1024, 8 * 1024 * 1024};
    private static final int ROUNDS = 3;
    private static final long ROUND_MS = 200;
    private static volatile long sink;

    private MemoryDiagnostics() {}

    static String run() {
        StringBuilder out = new StringBuilder("Memória R2-C — leitura, escrita e cópia sequencial:\n");
        out.append("Método: 4 tamanhos; 3 rodadas de 200 ms por operação; aquecimento de 30 ms por operação.\n");
        out.append("Taxa lógica = bytes úteis processados por segundo; cópia estima 2 fluxos (leitura + escrita), sem afirmar largura de banda DRAM.\n");
        for (int bytes : SIZES) {
            byte[] source = new byte[bytes];
            byte[] target = new byte[bytes];
            for (int i = 0; i < bytes; i++) source[i] = (byte)((i * 31 + 17) & 0xff);
            out.append("\n  Buffer ").append(bytes / 1024).append(" KiB:\n");
            appendOperation(out, "Leitura sequencial", source, target, bytes, 0);
            appendOperation(out, "Escrita sequencial", source, target, bytes, 1);
            appendOperation(out, "Cópia System.arraycopy", source, target, bytes, 2);
        }
        out.append("\n  Integridade: verificação amostral após cada rodada; falha interrompe o teste.\n");
        out.append("  Limite: resultados incluem caches, runtime, escalonamento e efeitos do próprio loop; não são medida isolada da DRAM.\n");
        return out.toString();
    }

    private static void appendOperation(StringBuilder out, String label, byte[] source,
            byte[] target, int bytes, int operation) {
        warmup(source, target, bytes, operation);
        double[] rates = new double[ROUNDS];
        long[] counts = new long[ROUNDS];
        for (int round = 0; round < ROUNDS; round++) {
            long start = System.nanoTime();
            long deadline = start + TimeUnit.MILLISECONDS.toNanos(ROUND_MS);
            long iterations = 0;
            long checksum = 0;
            while (System.nanoTime() < deadline) {
                if (operation == 0) {
                    for (int i = 0; i < bytes; i++) checksum += source[i] & 0xff;
                } else if (operation == 1) {
                    for (int i = 0; i < bytes; i++) target[i] = (byte)((i * 17 + 31) & 0xff);
                } else {
                    System.arraycopy(source, 0, target, 0, bytes);
                }
                iterations++;
            }
            long elapsed = System.nanoTime() - start;
            sink ^= checksum;
            sink ^= target[(int)(iterations % target.length)];
            counts[round] = iterations;
            rates[round] = (iterations * (double) bytes / (1024.0 * 1024.0)) /
                (elapsed / 1_000_000_000.0);
            if (!verify(source, target, bytes, operation))
                throw new IllegalStateException("integridade falhou em " + label + " / " + (bytes / 1024) + " KiB");
        }
        double[] sorted = rates.clone();
        Arrays.sort(sorted);
        double median = sorted[1];
        double spread = median > 0 ? ((sorted[2] - sorted[0]) / median) * 100.0 : 0;
        double estimatedTraffic = median * (operation == 2 ? 2.0 : 1.0);
        out.append("    ").append(label).append(": ")
            .append(String.format(Locale.US, "mín %.1f | mediana %.1f | máx %.1f MiB/s", sorted[0], median, sorted[2]))
            .append(" | dispersão ").append(String.format(Locale.US, "%.1f%%", spread))
            .append(" | rodadas ").append(counts[0]).append("/").append(counts[1]).append("/").append(counts[2])
            .append(" | tráfego lógico estimado ").append(String.format(Locale.US, "%.1f MiB/s", estimatedTraffic))
            .append(" | integridade OK\n");
        if (spread > 15.0)
            out.append("      Atenção: dispersão elevada; não usar como referência estável.\n");
    }

    private static void warmup(byte[] source, byte[] target, int bytes, int operation) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(30);
        long checksum = 0;
        while (System.nanoTime() < deadline) {
            if (operation == 0) {
                for (int i = 0; i < bytes; i++) checksum += source[i] & 0xff;
            } else if (operation == 1) {
                for (int i = 0; i < bytes; i++) target[i] = (byte)((i * 17 + 31) & 0xff);
            } else {
                System.arraycopy(source, 0, target, 0, bytes);
            }
        }
        sink ^= checksum;
    }

    private static boolean verify(byte[] source, byte[] target, int bytes, int operation) {
        int step = Math.max(1, bytes / 4096);
        for (int i = 0; i < bytes; i += step) {
            byte expected = operation == 1 ? (byte)((i * 17 + 31) & 0xff) :
                (byte)((i * 31 + 17) & 0xff);
            byte actual = operation == 0 ? source[i] : target[i];
            if (actual != expected) return false;
        }
        int last = bytes - 1;
        byte expected = operation == 1 ? (byte)((last * 17 + 31) & 0xff) :
            (byte)((last * 31 + 17) & 0xff);
        return (operation == 0 ? source[last] : target[last]) == expected;
    }
}
