package com.ddfilho2.mate9performance;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import java.io.File;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

final class PerformanceDiagnostics {
    private static volatile long blackHole;
    private static final long CPU_MS = 1000;
    private static final long MEMORY_MS = 900;
    private static final long GPU_MS = 900;

    private PerformanceDiagnostics() {}

    static String run(Context context, Consumer<String> progress) {
        long suiteStartNs = System.nanoTime();
        StringBuilder out = new StringBuilder("MATE 9 PERFORMANCE ENGINE - R1-E / BATERIA CONSOLIDADA\n");
        out.append("Execução: ").append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(new java.util.Date())).append("\n");
        out.append("Rootless • somente leitura • CPU R2-B • memória R2-C2 • GPU R2-D • sensores R1-G\n");
        out.append("Resultados sintéticos; não equivalem a FPS em jogos nem a largura de banda DRAM isolada.\n\n");
        String before = thermalSnapshot(context);
        out.append("Sensores antes dos testes:\n").append(before).append("\n");
        try {
            progress.accept("R2-B: aquecimento e teste CPU single-core...");
            out.append(cpuTest(1, CPU_MS, "CPU single-core")).append("\n");
        } catch (Throwable t) { out.append("CPU single-core: falha - ").append(error(t)).append("\n\n"); }
        try {
            progress.accept("R2-B: aquecimento e teste CPU single/parallel...");
            int available = Math.max(1, Math.min(8, Runtime.getRuntime().availableProcessors()));
            int[] workerCounts = {2, 4, 8};
            for (int count : workerCounts) {
                int workers = Math.min(count, available);
                if (workers < 2) continue;
                progress.accept("R1-E/R2-B: teste CPU com " + workers + " workers...");
                out.append(cpuTest(workers, CPU_MS, "CPU paralelo (" + workers + " workers)")).append("\n");
            }
        } catch (Throwable t) { out.append("CPU multicore: falha - ").append(error(t)).append("\n\n"); }
        try {
            progress.accept("R2-C: leitura, escrita e cópia de memória...");
            out.append(memoryTest()).append("\n");
        } catch (Throwable t) { out.append("Memória: falha - ").append(error(t)).append("\n\n"); }
        try {
            progress.accept("R1-E: teste gráfico Mali-G71...");
            out.append(gpuTest()).append("\n");
        } catch (Throwable t) { out.append("GPU: falha - ").append(error(t)).append("\n\n"); }
        progress.accept("R1-E: coletando sensores finais...");
        String after = thermalSnapshot(context);
        out.append("Sensores depois dos testes:\n").append(after).append("\n");
        out.append("Observações e limites:\n");
        out.append("- CPU: operações aritméticas sintéticas; o escalonador Android decide onde cada thread executa.\n");
        out.append("- Memória: leitura, escrita e cópia sequenciais; taxas lógicas não são largura de banda DRAM isolada.\n");
        out.append("- GPU: comandos de desenho offscreen; não representa FPS, consumo ou desempenho em jogos.\n");
        out.append("- Temperaturas dependem dos sensores expostos e acessíveis ao aplicativo.\n");
        out.append("- Resultados variam com carga em segundo plano, temperatura, bateria e política térmica.\n");
        out.append("Nenhuma frequência, governor, kernel ou configuração do sistema foi alterada.\n");
        out.append("Duração da bateria R1-E: ").append(String.format(Locale.US, "%.1f s", (System.nanoTime() - suiteStartNs) / 1_000_000_000.0)).append("\n");
        out.append("Indicador de validade: confira dispersão, integridade e disponibilidade de cada seção; falhas parciais não invalidam as demais medições.\n");
        return out.toString();
    }

    private static String cpuTest(int workers, long durationMs, String label) throws Exception {
        final int rounds = 3;
        long[] results = new long[rounds];
        double[] rates = new double[rounds];
        Map<String, CpuFrequencyStats> frequencyTotals = new TreeMap<>();
        StringBuilder placementReports = new StringBuilder();
        warmupCpu(workers, 250);
        for (int round = 0; round < rounds; round++) {
            final long[] deadlineNs = new long[1];
            final AtomicLong total = new AtomicLong();
            final CountDownLatch ready = new CountDownLatch(workers);
            final CountDownLatch done = new CountDownLatch(workers);
            final CountDownLatch startGate = new CountDownLatch(1);
            CpuThreadSampler placement = new CpuThreadSampler();
            for (int i = 0; i < workers; i++) {
                final int workerIndex = i;
                Thread t = new Thread(() -> {
                    long local = 0x1234ABCDL + workerIndex;
                    long localCount = 0;
                    placement.registerCurrentWorker("worker-" + workerIndex);
                    ready.countDown();
                    try {
                        startGate.await();
                        while (System.nanoTime() < deadlineNs[0]) {
                            local ^= (local << 13);
                            local ^= (local >>> 7);
                            local ^= (local << 17);
                            local += 0x9E3779B97F4A7C15L;
                            local = Long.rotateLeft(local, 11);
                            localCount++;
                        }
                        blackHole ^= local;
                        total.addAndGet(localCount);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally { done.countDown(); }
                }, "Mate9-CPU-" + round + "-" + i);
                t.setPriority(Thread.NORM_PRIORITY);
                t.start();
            }
            if (!ready.await(5, TimeUnit.SECONDS))
                throw new IllegalStateException("workers CPU não ficaram prontos");
            FrequencySampler sampler = new FrequencySampler();
            long startNs = System.nanoTime();
            deadlineNs[0] = startNs + TimeUnit.MILLISECONDS.toNanos(durationMs);
            sampler.start();
            placement.start();
            startGate.countDown();
            try {
                if (!done.await(durationMs + 5000, TimeUnit.MILLISECONDS))
                    throw new IllegalStateException("timeout das threads CPU");
            } finally {
                sampler.stop();
                placement.stop();
            }
            sampler.mergeInto(frequencyTotals);
            placementReports.append("  Rodada ").append(round + 1).append(":\n")
                .append(placement.report());
            double seconds = (System.nanoTime() - startNs) / 1_000_000_000.0;
            results[round] = total.get();
            rates[round] = results[round] / seconds;
        }
        double min = rates[0], max = rates[0], sum = 0;
        for (double rate : rates) { min = Math.min(min, rate); max = Math.max(max, rate); sum += rate; }
        StringBuilder out = new StringBuilder();
        out.append(label).append(" • 3 rodadas de ").append(durationMs / 1000.0).append(" s (após aquecimento de 250 ms):\n")
            .append("  Iterações por rodada: ").append(results[0]).append(" | ").append(results[1]).append(" | ").append(results[2]).append("\n")
            .append("  Média: ").append(String.format(Locale.US, "%.0f", sum / rounds)).append(" iterações/s\n")
            .append("  Variação entre rodadas: ").append(String.format(Locale.US, "%.1f", ((max - min) / (sum / rounds)) * 100.0)).append("%\n")
            .append("  Nota: carga aritmética sintética; escalonador livre; localização é observação pontual via procfs.\n")
            .append("  A amostragem procfs acrescenta overhead; compare resultados apenas com o mesmo método de instrumentação.\n");
        appendFrequencyReport(out, label, frequencyTotals);
        out.append(placementReports);
        return out.toString();
    }

    private static void warmupCpu(int workers, long durationMs) throws InterruptedException {
        CountDownLatch ready = new CountDownLatch(workers);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(workers);
        final long[] deadline = new long[1];
        for (int i = 0; i < workers; i++) {
            final int seed = i;
            Thread t = new Thread(() -> {
                long value = 0x55AA1234L + seed;
                ready.countDown();
                try {
                    startGate.await();
                    while (System.nanoTime() < deadline[0]) {
                        value ^= value << 13;
                        value ^= value >>> 7;
                        value ^= value << 17;
                        value = Long.rotateLeft(value + 0x9E3779B97F4A7C15L, 11);
                    }
                    blackHole ^= value;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally { done.countDown(); }
            }, "Mate9-CPU-Warmup-" + i);
            t.setPriority(Thread.NORM_PRIORITY);
            t.start();
        }
        if (!ready.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("warmup CPU sem prontidão");
        deadline[0] = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(durationMs);
        startGate.countDown();
        if (!done.await(durationMs + 5000, TimeUnit.MILLISECONDS))
            throw new IllegalStateException("timeout no aquecimento CPU");
    }

    private static void appendFrequencyReport(StringBuilder out, String label,
            Map<String, CpuFrequencyStats> totals) {
        out.append("  R1-F — frequências observadas durante ").append(label).append(":\n");
        out.append("  Coleta por domínio/policy cpufreq; uma leitura por política a cada ~100 ms.\n");
        out.append("  Não fixa afinidade nem controla clocks; a leitura não identifica qual worker executou em cada núcleo.\n");
        if (totals.isEmpty()) {
            out.append("    Indisponível/restrito: nenhuma política de frequência pôde ser lida.\n");
            return;
        }
        for (Map.Entry<String, CpuFrequencyStats> entry : totals.entrySet()) {
            CpuFrequencyStats stats = entry.getValue();
            out.append("    ").append(entry.getKey()).append(": CPUs ")
                .append(stats.cpuList == null || stats.cpuList.isEmpty() ? "não identificadas" : stats.cpuList);
            if (stats.governor != null) out.append(" | governor ").append(stats.governor);
            out.append("\n");
            out.append("      Limites: ");
            out.append(stats.minLimitKhz > 0 ? String.format(Locale.US, "%.0f", stats.minLimitKhz / 1000.0) + " MHz" : "mín indisponível");
            out.append(" – ");
            out.append(stats.maxKhz > 0 ? String.format(Locale.US, "%.0f", stats.maxKhz / 1000.0) + " MHz" : "máx indisponível");
            out.append("\n");
            if (stats.count == 0) {
                out.append("      Frequência atual: indisponível/restrita\n");
            } else {
                out.append("      Frequência observada: mín ")
                    .append(String.format(Locale.US, "%.0f", stats.minKhzObserved / 1000.0))
                    .append(" | média ").append(String.format(Locale.US, "%.0f", stats.sumKhz / (double) stats.count / 1000.0))
                    .append(" | máx ").append(String.format(Locale.US, "%.0f", stats.maxObservedKhz / 1000.0))
                    .append(" MHz | ").append(stats.count).append(" amostras\n");
            }
        }
        out.append("  Interpretação: CPUs listadas na mesma policy compartilham o domínio cpufreq exposto pelo kernel; não são medições independentes por núcleo.\n");
        out.append("  Limite: scaling_cur_freq/cpuinfo_cur_freq são snapshots do sysfs, não uma medição contínua do clock efetivo.\n");
    }

    private static final class CpuFrequencyStats {
        long minKhzObserved = Long.MAX_VALUE;
        long maxObservedKhz = Long.MIN_VALUE;
        long sumKhz = 0;
        long maxKhz = 0;
        long minLimitKhz = 0;
        int count = 0;
        String cpuList = "";
        String governor = null;

        void add(long valueKhz) {
            if (valueKhz <= 0) return;
            minKhzObserved = Math.min(minKhzObserved, valueKhz);
            maxObservedKhz = Math.max(maxObservedKhz, valueKhz);
            sumKhz += valueKhz;
            count++;
        }

        void merge(CpuFrequencyStats other) {
            if (other == null) return;
            if (other.count > 0) {
                minKhzObserved = Math.min(minKhzObserved, other.minKhzObserved);
                maxObservedKhz = Math.max(maxObservedKhz, other.maxObservedKhz);
                sumKhz += other.sumKhz;
                count += other.count;
            }
            if (other.maxKhz > 0) maxKhz = other.maxKhz;
            if (other.minLimitKhz > 0) minLimitKhz = other.minLimitKhz;
            if (other.cpuList != null && !other.cpuList.isEmpty()) cpuList = other.cpuList;
            if (other.governor != null) governor = other.governor;
        }
    }

    private static final class FrequencyDomain {
        final String label;
        final File cpufreqDir;
        final String cpuList;
        final CpuFrequencyStats stats = new CpuFrequencyStats();

        FrequencyDomain(String label, File cpufreqDir, String cpuList) {
            this.label = label;
            this.cpufreqDir = cpufreqDir;
            this.cpuList = cpuList;
            stats.cpuList = cpuList;
            stats.maxKhz = readLong(new File(cpufreqDir, "cpuinfo_max_freq"));
            if (stats.maxKhz <= 0) stats.maxKhz = readLong(new File(cpufreqDir, "scaling_max_freq"));
            stats.minLimitKhz = readLong(new File(cpufreqDir, "scaling_min_freq"));
            if (stats.minLimitKhz <= 0) stats.minLimitKhz = readLong(new File(cpufreqDir, "cpuinfo_min_freq"));
            stats.governor = readLine(new File(cpufreqDir, "scaling_governor"));
            if (stats.governor != null) stats.governor = stats.governor.trim();
        }
    }

    private static final class FrequencySampler {
        private final Map<String, FrequencyDomain> domains = new TreeMap<>();
        private volatile boolean running;
        private Thread thread;

        FrequencySampler() {
            File root = new File("/sys/devices/system/cpu/cpufreq");
            File[] policies = root.listFiles((dir, name) -> name.matches("policy[0-9]+"));
            if (policies != null) {
                for (File policy : policies) {
                    String cpus = readLine(new File(policy, "related_cpus"));
                    if (cpus == null || cpus.trim().isEmpty())
                        cpus = readLine(new File(policy, "affected_cpus"));
                    if (cpus == null) cpus = "";
                    domains.put(policy.getName(), new FrequencyDomain(policy.getName(), policy, cpus.trim()));
                }
            }
            // Fallback for kernels that do not expose policyN directories:
            // canonical paths collapse per-CPU symlinks that point to one shared policy.
            if (domains.isEmpty()) {
                File cpuRoot = new File("/sys/devices/system/cpu");
                File[] dirs = cpuRoot.listFiles((dir, name) -> name.matches("cpu[0-9]+"));
                if (dirs != null) {
                    for (File dir : dirs) {
                        File cpufreq = new File(dir, "cpufreq");
                        if (!cpufreq.exists()) continue;
                        try {
                            String key = cpufreq.getCanonicalPath();
                            String cpu = dir.getName().substring(3);
                            FrequencyDomain existing = domains.get(key);
                            if (existing == null) {
                                domains.put(key, new FrequencyDomain("sysfs-" + dir.getName(), cpufreq, cpu));
                            } else {
                                existing.stats.cpuList = existing.stats.cpuList + " " + cpu;
                            }
                        } catch (Exception ignored) { }
                    }
                }
            }
        }

        void start() {
            running = true;
            thread = new Thread(() -> {
                while (running) {
                    sampleOnce();
                    try { Thread.sleep(100); }
                    catch (InterruptedException ignored) { }
                }
            }, "Mate9-Cpufreq-Policy-Sampler");
            thread.setPriority(Thread.MIN_PRIORITY);
            thread.start();
        }

        private void sampleOnce() {
            for (FrequencyDomain domain : domains.values()) {
                String value = readLine(new File(domain.cpufreqDir, "scaling_cur_freq"));
                if (value == null) value = readLine(new File(domain.cpufreqDir, "cpuinfo_cur_freq"));
                try {
                    long khz = Long.parseLong(value.trim());
                    domain.stats.add(khz);
                } catch (Exception ignored) { }
            }
        }

        void stop() {
            running = false;
            if (thread != null) {
                thread.interrupt();
                try { thread.join(1000); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        }

        void mergeInto(Map<String, CpuFrequencyStats> destination) {
            for (Map.Entry<String, FrequencyDomain> entry : domains.entrySet()) {
                CpuFrequencyStats target = destination.computeIfAbsent(entry.getValue().label, key -> new CpuFrequencyStats());
                target.merge(entry.getValue().stats);
            }
        }
    }

    private static long readLong(File file) {
        String value = readLine(file);
        try { return value == null ? 0 : Long.parseLong(value.trim()); }
        catch (Exception e) { return 0; }
    }

    private static String memoryTest() {
        return MemoryDiagnostics.run();
    }

    private static String gpuTest() {
        EGLDisplay display = EGL14.EGL_NO_DISPLAY;
        EGLContext context = EGL14.EGL_NO_CONTEXT;
        EGLSurface surface = EGL14.EGL_NO_SURFACE;
        boolean initialized = false;
        int program = 0;
        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
            if (display == EGL14.EGL_NO_DISPLAY) throw new IllegalStateException("eglGetDisplay: " + eglError());
            int[] ver = new int[2];
            if (!EGL14.eglInitialize(display, ver, 0, ver, 1)) throw new IllegalStateException("eglInitialize: " + eglError());
            initialized = true;
            int[] cfgAttrs = {EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RENDERABLE_TYPE, 0x0040, EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_NONE};
            EGLConfig[] configs = new EGLConfig[1]; int[] count = new int[1];
            if (!EGL14.eglChooseConfig(display, cfgAttrs, 0, configs, 0, 1, count, 0) || count[0] == 0)
                throw new IllegalStateException("config EGL ES3 indisponível: " + eglError());
            int[] ctxAttrs = {EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE};
            context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, ctxAttrs, 0);
            if (context == EGL14.EGL_NO_CONTEXT) throw new IllegalStateException("eglCreateContext: " + eglError());
            int[] pbufferAttrs = {EGL14.EGL_WIDTH, 768, EGL14.EGL_HEIGHT, 768, EGL14.EGL_NONE};
            surface = EGL14.eglCreatePbufferSurface(display, configs[0], pbufferAttrs, 0);
            if (surface == EGL14.EGL_NO_SURFACE) throw new IllegalStateException("eglCreatePbufferSurface: " + eglError());
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) throw new IllegalStateException("eglMakeCurrent: " + eglError());

            String vertex = "attribute vec2 aPosition; void main(){ gl_Position=vec4(aPosition,0.0,1.0); }";
            String fragment = "precision mediump float; uniform float uPhase; void main(){ vec2 p=gl_FragCoord.xy*0.013; float v=0.0; for(int i=0;i<12;i++){ p=mat2(0.81,-0.58,0.58,0.81)*p+vec2(0.017,-0.013); v+=sin(p.x+uPhase)*cos(p.y-uPhase)*0.083; } gl_FragColor=vec4(0.5+v,0.35+v*0.5,0.65-v*0.25,1.0); }";
            int vs = compileShader(GLES20.GL_VERTEX_SHADER, vertex);
            int fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragment);
            program = GLES20.glCreateProgram();
            GLES20.glAttachShader(program, vs); GLES20.glAttachShader(program, fs);
            GLES20.glBindAttribLocation(program, 0, "aPosition");
            GLES20.glLinkProgram(program);
            int[] linked = new int[1]; GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linked, 0);
            String linkLog = GLES20.glGetProgramInfoLog(program);
            GLES20.glDeleteShader(vs); GLES20.glDeleteShader(fs);
            if (linked[0] == 0) throw new IllegalStateException("link do shader: " + linkLog);
            int phaseLoc = GLES20.glGetUniformLocation(program, "uPhase");
            float[] vertices = {-1f,-1f, 1f,-1f, -1f,1f, 1f,1f};
            FloatBuffer vertexBuffer = ByteBuffer.allocateDirect(vertices.length * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
            vertexBuffer.put(vertices).position(0);
            GLES20.glUseProgram(program);
            GLES20.glEnableVertexAttribArray(0);
            GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer);
            String renderer = GLES20.glGetString(GLES20.GL_RENDERER);
            String version = GLES20.glGetString(GLES20.GL_VERSION);
            StringBuilder out = new StringBuilder("GPU R2-D — submissão e conclusão de comandos offscreen:\n");
            out.append("  Renderer: ").append(renderer).append("\n  OpenGL ES: ").append(version).append("\n");
            out.append("  Lotes de 32 desenhos; glFinish após cada lote para aguardar conclusão.\n");
            int[] sizes = {256, 512, 768};
            for (int size : sizes) {
                GLES20.glViewport(0, 0, size, size);
                long start = System.nanoTime();
                long deadline = start + TimeUnit.MILLISECONDS.toNanos(GPU_MS);
                long draws = 0, batches = 0, submitNs = 0, finishNs = 0;
                while (System.nanoTime() < deadline) {
                    long submitStart = System.nanoTime();
                    for (int batch = 0; batch < 32; batch++) {
                        GLES20.glUniform1f(phaseLoc, (draws % 1000) * 0.001f);
                        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
                        draws++;
                    }
                    submitNs += System.nanoTime() - submitStart;
                    long finishStart = System.nanoTime();
                    GLES20.glFinish();
                    finishNs += System.nanoTime() - finishStart;
                    batches++;
                }
                long elapsed = System.nanoTime() - start;
                int error = GLES20.glGetError();
                if (error != GLES20.GL_NO_ERROR)
                    throw new IllegalStateException("GL error em " + size + "x" + size + ": " + String.format(Locale.US, "0x%04X", error));
                double seconds = elapsed / 1_000_000_000.0;
                out.append("  ").append(size).append("x").append(size).append(": ")
                    .append(draws).append(" desenhos concluídos em ").append(String.format(Locale.US, "%.3f s", seconds))
                    .append(" | ").append(String.format(Locale.US, "%.1f desenhos concluídos/s", draws / seconds)).append("\n");
                out.append("    Submissão CPU: ").append(String.format(Locale.US, "%.1f µs/desenho", submitNs / (double)Math.max(1, draws) / 1000.0))
                    .append(" | espera glFinish: ").append(String.format(Locale.US, "%.3f ms/lote", finishNs / (double)Math.max(1, batches) / 1_000_000.0))
                    .append(" | lotes ").append(batches).append(" | GL error: nenhum\n");
            }
            out.append("  Shader: compilado/vinculado; 12 iterações trigonométricas por fragmento.\n");
            out.append("  Interpretação: submissão mede custo no lado CPU; glFinish mede espera combinada por conclusão do trabalho pendente e sincronização do driver. Não separa tempo puro de GPU.\n");
            out.append("  Limite: carga combinada de shader, rasterização, driver e sincronização; não é FPS nem throughput isolado.\n");
            return out.toString();
        } finally {
            if (display != EGL14.EGL_NO_DISPLAY) {
                if (program != 0) {
                    try { GLES20.glDeleteProgram(program); } catch (Throwable ignored) {}
                }
                try { EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT); } catch (Throwable ignored) {}
                if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface);
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context);
                if (initialized) EGL14.eglTerminate(display);
            }
        }
    }

    private static int compileShader(int type, String source) {
        int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, source); GLES20.glCompileShader(shader);
        int[] ok = new int[1]; GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) {
            String log = GLES20.glGetShaderInfoLog(shader);
            GLES20.glDeleteShader(shader);
            throw new IllegalStateException("compilação do shader: " + log);
        }
        return shader;
    }

    private static String thermalSnapshot(Context c) {
        return ThermalDiagnostics.snapshot(c);
    }

    private static String readLine(File file) {
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) { return raf.readLine(); }
        catch (Exception e) { return null; }
    }

    private static String eglError() { return String.format(Locale.US, "0x%04X", EGL14.eglGetError()); }
    private static String error(Throwable t) { return t.getClass().getSimpleName() + ": " + (t.getMessage() == null ? "sem detalhe" : t.getMessage()); }
}
