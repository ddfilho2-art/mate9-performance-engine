package com.ddfilho2.mate9performance;

import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

final class MemoryDiagnostics {
    private static final int[] SIZES = {64 * 1024, 1024 * 1024, 8 * 1024 * 1024};
    private static final int ROUNDS = 3;
    private static final long ROUND_MS = 300;
    private static volatile long sink;

    private MemoryDiagnostics() {}

    static String run() {
        StringBuilder out = new StringBuilder("Memória - cópia sequencial, repetibilidade e integridade:\n");
        out.append("Método: 3 rodadas por tamanho; cada rodada temporizada por 300 ms.\n");
        for (int bytes : SIZES) {
            byte[] source = new byte[bytes];
            byte[] target = new byte[bytes];
            for (int i = 0; i < bytes; i++) source[i] = (byte)((i * 31 + 17) & 0xff);
            long warmEnd = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(40);
            while (System.nanoTime() < warmEnd) System.arraycopy(source, 0, target, 0, bytes);
            double[] rates = new double[ROUNDS];
            long[] copiesByRound = new long[ROUNDS];
            boolean valid = true;
            for (int round = 0; round < ROUNDS; round++) {
                long start = System.nanoTime();
                long deadline = start + TimeUnit.MILLISECONDS.toNanos(ROUND_MS);
                long copies = 0;
                while (System.nanoTime() < deadline) {
                    System.arraycopy(source, 0, target, 0, bytes);
                    copies++;
                }
                long elapsed = System.nanoTime() - start;
                copiesByRound[round] = copies;
                rates[round] = (copies * (double) bytes / (1024.0 * 1024.0)) /
                    (elapsed / 1_000_000_000.0);
                valid &= verifySampled(source, target);
                sink ^= target[(int)(copies % target.length)];
            }
            double[] sorted = rates.clone();
            Arrays.sort(sorted);
            double spread = sorted[1] > 0 ? ((sorted[2] - sorted[0]) / sorted[1]) * 100.0 : 0;
            long totalCopies = copiesByRound[0] + copiesByRound[1] + copiesByRound[2];
            out.append("  Buffer ").append(bytes / 1024).append(" KiB: ")
                .append(String.format(Locale.US, "mín %.1f | mediana %.1f | máx %.1f MiB/s", sorted[0], sorted[1], sorted[2]))
                .append(" | dispersão ").append(String.format(Locale.US, "%.1f%%", spread))
                .append(" | cópias ").append(copiesByRound[0]).append(" / ")
                .append(copiesByRound[1]).append(" / ").append(copiesByRound[2])
                .append(" (total ").append(totalCopies).append(")")
                .append(" | integridade amostral: ").append(valid ? "OK" : "FALHOU").append("\n");
            if (!valid) throw new IllegalStateException("integridade da cópia falhou");
            if (spread > 15.0) out.append("    Atenção: resultado variável entre rodadas; não usar como referência estável.\n");
        }
        out.append("  Nota: System.arraycopy; taxa efetiva inclui caches e otimizações da plataforma.\n");
        out.append("  A mediana representa a rodada central; dispersão elevada indica condição de teste instável.\n");
        return out.toString();
    }

    private static boolean verifySampled(byte[] source, byte[] target) {
        int step = Math.max(1, source.length / 4096);
        for (int i = 0; i < source.length; i += step) if (source[i] != target[i]) return false;
        return source[source.length - 1] == target[target.length - 1];
    }
}
