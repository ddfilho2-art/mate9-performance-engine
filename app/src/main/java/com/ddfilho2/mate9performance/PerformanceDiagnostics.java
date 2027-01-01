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
        StringBuilder out = new StringBuilder("MATE 9 PERFORMANCE ENGINE - R1-E\n");
        out.append("Bateria automatizada de desempenho • rootless • somente leitura\n");
        out.append("Método: testes curtos e temporizados; resultados não equivalem a FPS em jogos.\n\n");
        String before = thermalSnapshot(context);
        out.append("Sensores antes dos testes:\n").append(before).append("\n");
        try {
            progress.accept("R1-E: teste CPU single-core...");
            out.append(cpuTest(1, CPU_MS, "CPU single-core")).append("\n");
        } catch (Throwable t) { out.append("CPU single-core: falha - ").append(error(t)).append("\n\n"); }
        try {
            progress.accept("R1-E: teste CPU multicore...");
            int workers = Math.max(1, Math.min(8, Runtime.getRuntime().availableProcessors()));
            out.append(cpuTest(workers, CPU_MS, "CPU multicore (" + workers + " workers)")).append("\n");
        } catch (Throwable t) { out.append("CPU multicore: falha - ").append(error(t)).append("\n\n"); }
        try {
            progress.accept("R1-E: teste de memória...");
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
        out.append("- Memória: cópia sequencial em RAM; não é uma medição isolada da largura de banda física.\n");
        out.append("- GPU: comandos de desenho offscreen; não representa FPS, consumo ou desempenho em jogos.\n");
        out.append("- Temperaturas dependem dos sensores expostos e acessíveis ao aplicativo.\n");
        out.append("- Resultados variam com carga em segundo plano, temperatura, bateria e política térmica.\n");
        out.append("Nenhuma frequência, governor, kernel ou configuração do sistema foi alterada.\n");
        return out.toString();
    }

    private static String cpuTest(int workers, long durationMs, String label) throws Exception {
        final int rounds = 3;
        long[] results = new long[rounds];
        double[] rates = new double[rounds];
        Map<Integer, CpuFrequencyStats> frequencyTotals = new TreeMap<>();
        for (int round = 0; round < rounds; round++) {
            final long[] deadlineNs = new long[1];
            final AtomicLong total = new AtomicLong();
            final CountDownLatch done = new CountDownLatch(workers);
            final CountDownLatch start = new CountDownLatch(1);
            for (int i = 0; i < workers; i++) {
                Thread t = new Thread(() -> {
                    long local = 0x1234ABCDL;
                    long localCount = 0;
                    try {
                        start.await();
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
            FrequencySampler sampler = new FrequencySampler();
            long startNs = System.nanoTime();
            deadlineNs[0] = startNs + TimeUnit.MILLISECONDS.toNanos(durationMs);
            sampler.start();
            start.countDown();
            try {
                if (!done.await(durationMs + 5000, TimeUnit.MILLISECONDS))
                    throw new IllegalStateException("timeout das threads CPU");
            } finally {
                sampler.stop();
            }
            sampler.mergeInto(frequencyTotals);
            double seconds = (System.nanoTime() - startNs) / 1_000_000_000.0;
            results[round] = total.get();
            rates[round] = results[round] / seconds;
        }
        double min = rates[0], max = rates[0], sum = 0;
        for (double rate : rates) { min = Math.min(min, rate); max = Math.max(max, rate); sum += rate; }
        StringBuilder out = new StringBuilder();
        out.append(label).append(" • 3 rodadas de ").append(durationMs / 1000.0).append(" s:\n")
            .append("  Iterações por rodada: ").append(results[0]).append(" | ").append(results[1]).append(" | ").append(results[2]).append("\n")
            .append("  Média: ").append(String.format(Locale.US, "%.0f", sum / rounds)).append(" iterações/s\n")
            .append("  Variação entre rodadas: ").append(String.format(Locale.US, "%.1f", ((max - min) / (sum / rounds)) * 100.0)).append("%\n")
            .append("  Nota: carga aritmética sintética; não é pontuação padronizada nem identifica em qual cluster cada worker executou.\n");
        appendFrequencyReport(out, label, frequencyTotals);
        return out.toString();
    }

    private static void appendFrequencyReport(StringBuilder out, String label,
            Map<Integer, CpuFrequencyStats> totals) {
        out.append("  R1-F — frequências observadas durante ").append(label).append(":\n");
        out.append("  Amostragem sysfs aproximada a cada 100 ms; não fixa afinidade nem controla clocks.\n");
        out.append("  A coleta acrescenta pequena carga; as taxas de CPU não devem ser comparadas diretamente às versões anteriores sem R1-F.\n");
        if (totals.isEmpty()) {
            out.append("    Indisponível/restrito: nenhuma frequência de núcleo pôde ser lida.\n");
            return;
        }
        for (Map.Entry<Integer, CpuFrequencyStats> entry : totals.entrySet()) {
            CpuFrequencyStats stats = entry.getValue();
            long maxKhz = stats.maxKhz;
            out.append("    cpu").append(entry.getKey());
            if (maxKhz > 0) out.append(" (grupo inferido, máximo ").append(maxKhz / 1000).append(" MHz)");
            out.append(": ");
            if (stats.count == 0) {
                out.append("frequência atual indisponível\n");
            } else {
                out.append("mín ").append(String.format(Locale.US, "%.0f", stats.minKhz / 1000.0))
                    .append(" | média ").append(String.format(Locale.US, "%.0f", stats.sumKhz / (double) stats.count / 1000.0))
                    .append(" | máx ").append(String.format(Locale.US, "%.0f", stats.maxObservedKhz / 1000.0))
                    .append(" MHz | ").append(stats.count).append(" amostras\n");
            }
        }
        out.append("  Limite: leitura por núcleo é uma fotografia do sysfs; não prova qual núcleo executou cada thread nem garante frequência efetiva contínua.\n");
    }

    private static final class CpuFrequencyStats {
        long minKhz = Long.MAX_VALUE;
        long maxObservedKhz = Long.MIN_VALUE;
        long sumKhz = 0;
        long maxKhz = 0;
        int count = 0;

        void add(long valueKhz) {
            if (valueKhz <= 0) return;
            minKhz = Math.min(minKhz, valueKhz);
            maxObservedKhz = Math.max(maxObservedKhz, valueKhz);
            sumKhz += valueKhz;
            count++;
        }

        void merge(CpuFrequencyStats other) {
            if (other == null) return;
            if (other.count > 0) {
                minKhz = Math.min(minKhz, other.minKhz);
                maxObservedKhz = Math.max(maxObservedKhz, other.maxObservedKhz);
                sumKhz += other.sumKhz;
                count += other.count;
            }
            if (other.maxKhz > 0) maxKhz = other.maxKhz;
        }
    }

    private static final class FrequencySampler {
        private final Map<Integer, File> cpuDirs = new TreeMap<>();
        private final Map<Integer, Long> maxFrequencies = new TreeMap<>();
        private final Map<Integer, CpuFrequencyStats> samples = new TreeMap<>();
        private volatile boolean running;
        private Thread thread;

        FrequencySampler() {
            File root = new File("/sys/devices/system/cpu");
            File[] dirs = root.listFiles((dir, name) -> name.matches("cpu[0-9]+"));
            if (dirs == null) return;
            for (File dir : dirs) {
                try {
                    int id = Integer.parseInt(dir.getName().substring(3));
                    cpuDirs.put(id, dir);
                    String max = readLine(new File(dir, "cpufreq/cpuinfo_max_freq"));
                    if (max == null) max = readLine(new File(dir, "cpufreq/scaling_max_freq"));
                    long maxKhz = max == null ? 0 : Long.parseLong(max.trim());
                    maxFrequencies.put(id, maxKhz);
                } catch (Exception ignored) {}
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
            }, "Mate9-CPU-Frequency-Sampler");
            thread.setPriority(Thread.MIN_PRIORITY);
            thread.start();
        }

        private void sampleOnce() {
            for (Map.Entry<Integer, File> entry : cpuDirs.entrySet()) {
                File cpufreq = new File(entry.getValue(), "cpufreq");
                String value = readLine(new File(cpufreq, "scaling_cur_freq"));
                if (value == null) value = readLine(new File(cpufreq, "cpuinfo_cur_freq"));
                try {
                    long khz = Long.parseLong(value.trim());
                    if (khz > 0) {
                        CpuFrequencyStats stats = samples.computeIfAbsent(entry.getKey(), key -> new CpuFrequencyStats());
                        stats.add(khz);
                        stats.maxKhz = maxFrequencies.getOrDefault(entry.getKey(), 0L);
                    }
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

        void mergeInto(Map<Integer, CpuFrequencyStats> destination) {
            for (Map.Entry<Integer, CpuFrequencyStats> entry : samples.entrySet()) {
                CpuFrequencyStats target = destination.computeIfAbsent(entry.getKey(), key -> new CpuFrequencyStats());
                target.merge(entry.getValue());
            }
            for (Map.Entry<Integer, Long> entry : maxFrequencies.entrySet()) {
                CpuFrequencyStats target = destination.computeIfAbsent(entry.getKey(), key -> new CpuFrequencyStats());
                target.maxKhz = entry.getValue();
            }
        }
    }

    private static String memoryTest() {
        int[] sizes = {64 * 1024, 1024 * 1024, 8 * 1024 * 1024};
        StringBuilder out = new StringBuilder("Memória - cópia sequencial e integridade:\n");
        for (int bytes : sizes) {
            byte[] source = new byte[bytes];
            byte[] target = new byte[bytes];
            for (int i = 0; i < bytes; i++) source[i] = (byte)((i * 31 + 17) & 0xff);
            long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(MEMORY_MS);
            long copies = 0;
            long start = System.nanoTime();
            while (System.nanoTime() < deadline) {
                System.arraycopy(source, 0, target, 0, bytes);
                copies++;
            }
            long elapsed = System.nanoTime() - start;
            boolean valid = true;
            for (int i = 0; i < bytes; i += Math.max(1, bytes / 4096)) {
                if (source[i] != target[i]) { valid = false; break; }
            }
            if (valid && source[bytes - 1] != target[bytes - 1]) valid = false;
            blackHole ^= target[(int)(copies % target.length)];
            double seconds = elapsed / 1_000_000_000.0;
            double mib = copies * (double)bytes / (1024.0 * 1024.0);
            out.append("  Buffer ").append(bytes / 1024).append(" KiB: ")
                .append(String.format(Locale.US, "%.1f MiB/s", mib / seconds))
                .append(" | ").append(copies).append(" cópias | integridade amostral: ")
                .append(valid ? "OK" : "FALHOU").append("\n");
            if (!valid) throw new IllegalStateException("integridade da cópia falhou");
        }
        out.append("  Nota: System.arraycopy; taxa efetiva inclui caches e otimizações da plataforma.\n");
        return out.toString();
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
            StringBuilder out = new StringBuilder("GPU - renderização offscreen com shader computacionalmente mais intenso:\n");
            out.append("  Renderer: ").append(renderer).append("\n  OpenGL ES: ").append(version).append("\n");
            int[] sizes = {256, 512, 768};
            for (int size : sizes) {
                GLES20.glViewport(0, 0, size, size);
                long start = System.nanoTime();
                long deadline = start + TimeUnit.MILLISECONDS.toNanos(GPU_MS);
                long draws = 0;
                while (System.nanoTime() < deadline) {
                    for (int batch = 0; batch < 32; batch++) {
                        GLES20.glUniform1f(phaseLoc, (draws % 1000) * 0.001f);
                        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
                        draws++;
                    }
                    GLES20.glFinish();
                }
                long elapsed = System.nanoTime() - start;
                int error = GLES20.glGetError();
                if (error != GLES20.GL_NO_ERROR)
                    throw new IllegalStateException("GL error em " + size + "x" + size + ": " + String.format(Locale.US, "0x%04X", error));
                double seconds = elapsed / 1_000_000_000.0;
                out.append("  ").append(size).append("x").append(size).append(": ")
                    .append(draws).append(" desenhos concluídos; ")
                    .append(String.format(Locale.US, "%.1f desenhos/s", draws / seconds))
                    .append("; glFinish a cada 32 desenhos; GL error: nenhum\n");
            }
            out.append("  Shader: compilado e vinculado; 12 iterações trigonométricas por fragmento.\n");
            out.append("  Nota: carga combinada de fragment shader, rasterização e sincronização; não é FPS nem throughput isolado da GPU.\n");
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
        StringBuilder s = new StringBuilder();
        try {
            Intent battery = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (battery != null && battery.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) {
                int value = battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
                s.append("  Bateria: ").append(value == Integer.MIN_VALUE ? "indisponível" :
                    String.format(Locale.US, "%.1f °C", value / 10.0)).append("\n");
            } else s.append("  Bateria: indisponível\n");
        } catch (Exception e) { s.append("  Bateria: leitura restrita\n"); }
        File dir = new File("/sys/class/thermal");
        File[] zones = dir.listFiles((d, n) -> n.matches("thermal_zone[0-9]+"));
        int found = 0;
        if (zones != null) {
            for (File zone : zones) {
                String type = readLine(new File(zone, "type"));
                String raw = readLine(new File(zone, "temp"));
                try {
                    if (raw == null) continue;
                    double temp = Double.parseDouble(raw.trim());
                    if (Math.abs(temp) > 1000) temp /= 1000.0;
                    if (temp < -20 || temp > 150) continue;
                    s.append("  ").append(type == null ? zone.getName() : type.trim())
                        .append(": ").append(String.format(Locale.US, "%.1f °C", temp)).append("\n");
                    found++;
                } catch (Exception ignored) {}
            }
        }
        if (found == 0) s.append("  Sensores térmicos SoC/GPU: indisponíveis ou restritos\n");
        return s.toString();
    }

    private static String readLine(File file) {
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) { return raf.readLine(); }
        catch (Exception e) { return null; }
    }

    private static String eglError() { return String.format(Locale.US, "0x%04X", EGL14.eglGetError()); }
    private static String error(Throwable t) { return t.getClass().getSimpleName() + ": " + (t.getMessage() == null ? "sem detalhe" : t.getMessage()); }
}
