package com.ddfilho2.mate9performance;

import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

final class MemoryDiagnostics {
    private static final int[] SIZES = {64 * 1024, 256 * 1024, 1024 * 1024, 8 * 1024 * 1024, 16 * 1024 * 1024};
    private static final int ROUNDS = 3;
    private static final long ROUND_MS = 150;
    private static final long WARMUP_MS = 120;
    private static volatile long sink;

    private MemoryDiagnostics() {}

    static String run() {
        StringBuilder out = new StringBuilder("R2-C2 — benchmark integrado de memória\n");
        out.append("Método: 5 working sets (64 KiB a 16 MiB), 3 rodadas por operação, 150 ms por rodada e aquecimento de 120 ms.\n");
        out.append("Ordem dos tamanhos alternada deterministicamente entre rodadas para reduzir viés de ordem/aquecimento.\n");
        out.append("Operações: leitura sequencial, escrita sequencial e cópia System.arraycopy.\n");
        out.append("Taxa lógica de bytes úteis; cópia estima 2 fluxos. Não equivale à largura de banda física da DRAM.\n");
        double[][][] rates = new double[SIZES.length][3][ROUNDS];
        long[][][] counts = new long[SIZES.length][3][ROUNDS];
        for (int round = 0; round < ROUNDS; round++) {
            for (int position = 0; position < SIZES.length; position++) {
                int sizeIndex = (position + round) % SIZES.length;
                int bytes = SIZES[sizeIndex];
                byte[] source = new byte[bytes];
                byte[] target = new byte[bytes];
                for (int i = 0; i < bytes; i++) source[i] = (byte)((i * 31 + 17) & 0xff);
                for (int operation = 0; operation < 3; operation++) {
                    Sample sample = measure(source, target, bytes, operation);
                    rates[sizeIndex][operation][round] = sample.rate;
                    counts[sizeIndex][operation][round] = sample.iterations;
                    if (!verify(source, target, bytes, operation)) {
                        throw new IllegalStateException("integridade falhou em " + (bytes / 1024) + " KiB, operação " + operation);
                    }
                }
            }
        }
        String[] labels = {"Leitura sequencial", "Escrita sequencial", "Cópia System.arraycopy"};
        for (int sizeIndex = 0; sizeIndex < SIZES.length; sizeIndex++) {
            out.append("\n  Working set ").append(SIZES[sizeIndex] / 1024).append(" KiB");
            if (SIZES[sizeIndex] >= 1024 * 1024) out.append(" (").append(SIZES[sizeIndex] / (1024 * 1024)).append(" MiB)");
            out.append(":\n");
            for (int operation = 0; operation < 3; operation++) {
                double[] sorted = rates[sizeIndex][operation].clone();
                Arrays.sort(sorted);
                double median = sorted[1];
                double spread = median > 0 ? ((sorted[2] - sorted[0]) / median) * 100.0 : 0;
                double traffic = median * (operation == 2 ? 2.0 : 1.0);
                out.append("    ").append(labels[operation]).append(": ")
                    .append(String.format(Locale.US, "mín %.1f | mediana %.1f | máx %.1f MiB/s", sorted[0], median, sorted[2]))
                    .append(" | dispersão ").append(String.format(Locale.US, "%.1f%%", spread))
                    .append(" | iterações ").append(counts[sizeIndex][operation][0]).append("/")
                    .append(counts[sizeIndex][operation][1]).append("/").append(counts[sizeIndex][operation][2])
                    .append(" | tráfego lógico ").append(String.format(Locale.US, "%.1f MiB/s", traffic))
                    .append(" | integridade OK\n");
                if (spread > 15.0) out.append("      Atenção: dispersão elevada; resultado não deve ser usado como referência estável.\n");
            }
        }
        out.append("\nValidação: amostragem de até 4096 posições por rodada e último byte; falha interrompe a bateria.\n");
        out.append("Limites: os buffers podem residir parcialmente em cache; resultados incluem runtime/JIT, loop, escalonador e controlador de memória.\n");
        out.append("Os 16 MiB ampliam o working set, mas não garantem acesso exclusivo à DRAM.\n");
        return out.toString();
    }

    private static Sample measure(byte[] source, byte[] target, int bytes, int operation) {
        warmup(source, target, bytes, operation);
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
        double rate = (iterations * (double) bytes / (1024.0 * 1024.0)) / (elapsed / 1_000_000_000.0);
        return new Sample(rate, iterations);
    }

    private static void warmup(byte[] source, byte[] target, int bytes, int operation) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(WARMUP_MS);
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
            byte expected = operation == 1 ? (byte)((i * 17 + 31) & 0xff) : (byte)((i * 31 + 17) & 0xff);
            byte actual = operation == 0 ? source[i] : target[i];
            if (actual != expected) return false;
        }
        int last = bytes - 1;
        byte expected = operation == 1 ? (byte)((last * 17 + 31) & 0xff) : (byte)((last * 31 + 17) & 0xff);
        return (operation == 0 ? source[last] : target[last]) == expected;
    }

    private static final class Sample {
        final double rate;
        final long iterations;
        Sample(double rate, long iterations) { this.rate = rate; this.iterations = iterations; }
    }
}
