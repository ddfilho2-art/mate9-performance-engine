package com.ddfilho2.mate9performance;

import android.os.Process;
import java.io.BufferedReader;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Best-effort observation of worker thread placement through procfs.
 * It never changes affinity or scheduling policy. CPU values are sampled
 * snapshots of the last CPU reported by Linux for each thread.
 */
final class CpuThreadSampler {
    private final Map<Integer, WorkerStats> workers = new ConcurrentHashMap<>();
    private volatile boolean running;
    private Thread sampler;

    void registerCurrentWorker(String label) {
        int tid = Process.myTid();
        workers.put(tid, new WorkerStats(label, tid));
    }

    void start() {
        running = true;
        sampler = new Thread(() -> {
            while (running) {
                sampleOnce();
                try { Thread.sleep(50); }
                catch (InterruptedException ignored) { }
            }
            sampleOnce();
        }, "Mate9-Thread-Placement-Sampler");
        sampler.setPriority(Thread.MIN_PRIORITY);
        sampler.start();
    }

    void stop() {
        running = false;
        if (sampler != null) {
            sampler.interrupt();
            try { sampler.join(1000); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
    }

    private void sampleOnce() {
        for (WorkerStats worker : workers.values()) {
            ProcStat stat = readStat(worker.tid);
            if (stat == null) continue;
            synchronized (worker) {
                worker.lastCpu = stat.cpu;
                worker.cpuSamples++;
                worker.cpuCounts.put(stat.cpu, worker.cpuCounts.getOrDefault(stat.cpu, 0) + 1);
                worker.userTicks = stat.userTicks;
                worker.systemTicks = stat.systemTicks;
                worker.readable = true;
            }
        }
    }

    String report() {
        StringBuilder out = new StringBuilder();
        out.append("  R2-B — observação de posicionamento dos workers (procfs):\n");
        if (workers.isEmpty()) {
            out.append("    Nenhum worker registrado.\n");
            return out.toString();
        }
        Map<Integer, Integer> cpuSamples = new TreeMap<>();
        int readableWorkers = 0;
        ArrayList<WorkerStats> ordered = new ArrayList<>(workers.values());
        Collections.sort(ordered, (a, b) -> a.label.compareTo(b.label));
        for (WorkerStats worker : ordered) {
            synchronized (worker) {
                if (worker.readable) {
                    readableWorkers++;
                    for (Map.Entry<Integer, Integer> entry : worker.cpuCounts.entrySet()) {
                        cpuSamples.put(entry.getKey(), cpuSamples.getOrDefault(entry.getKey(), 0) + entry.getValue());
                    }
                    out.append("    ").append(worker.label).append(" (TID ").append(worker.tid)
                        .append("): último CPU observado ").append(worker.lastCpu)
                        .append(" | amostras ").append(worker.cpuSamples).append("\n");
                } else {
                    out.append("    ").append(worker.label).append(" (TID ").append(worker.tid)
                        .append("): procfs indisponível/restrito\n");
                }
            }
        }
        out.append("    Workers com leitura válida: ").append(readableWorkers).append("/")
            .append(workers.size()).append("\n");
        if (!cpuSamples.isEmpty()) {
            out.append("    Distribuição das amostras por último CPU observado: ");
            boolean first = true;
            for (Map.Entry<Integer, Integer> entry : cpuSamples.entrySet()) {
                if (!first) out.append(" | ");
                out.append("CPU").append(entry.getKey()).append(": ").append(entry.getValue());
                first = false;
            }
            out.append("\n");
        }
        out.append("    Limite: cada amostra registra o último CPU reportado naquele instante; não é histórico completo de migração nem prova de afinidade.\n");
        out.append("    Nenhuma afinidade, prioridade ou política de escalonamento foi alterada.\n");
        return out.toString();
    }

    private static ProcStat readStat(int tid) {
        try (BufferedReader reader = new BufferedReader(
                new FileReader("/proc/self/task/" + tid + "/stat"))) {
            String line = reader.readLine();
            if (line == null) return null;
            int close = line.lastIndexOf(')');
            if (close < 0 || close + 2 >= line.length()) return null;
            String[] fields = line.substring(close + 2).trim().split("\\s+");
            // fields[0] is proc stat field 3 (state); utime/stime are 14/15;
            // processor is field 39.
            if (fields.length <= 36) return null;
            long user = Long.parseLong(fields[11]);
            long system = Long.parseLong(fields[12]);
            int cpu = Integer.parseInt(fields[36]);
            return new ProcStat(cpu, user, system);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static final class ProcStat {
        final int cpu;
        final long userTicks;
        final long systemTicks;
        ProcStat(int cpu, long userTicks, long systemTicks) {
            this.cpu = cpu;
            this.userTicks = userTicks;
            this.systemTicks = systemTicks;
        }
    }

    private static final class WorkerStats {
        final String label;
        final int tid;
        int lastCpu = -1;
        int cpuSamples;
        long userTicks;
        long systemTicks;
        boolean readable;
        final Map<Integer, Integer> cpuCounts = new TreeMap<>();
        WorkerStats(String label, int tid) { this.label = label; this.tid = tid; }
    }
}
