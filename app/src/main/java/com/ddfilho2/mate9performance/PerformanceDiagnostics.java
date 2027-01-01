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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

final class PerformanceDiagnostics {
    private static volatile long blackHole;
    private static final long CPU_MS = 1200;
    private static final long MEMORY_MS = 1500;
    private static final long GPU_MS = 1500;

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
                    blackHole = local;
                    total.addAndGet(localCount);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally { done.countDown(); }
            }, "Mate9-CPU-" + i);
            t.setPriority(Thread.NORM_PRIORITY);
            t.start();
        }
        long startNs = System.nanoTime();
        deadlineNs[0] = startNs + TimeUnit.MILLISECONDS.toNanos(durationMs);
        start.countDown();
        if (!done.await(durationMs + 5000, TimeUnit.MILLISECONDS)) throw new IllegalStateException("timeout das threads CPU");
        long elapsed = System.nanoTime() - startNs;
        double seconds = elapsed / 1_000_000_000.0;
        long ops = total.get();
        return label + ":\n  Duração: " + String.format(Locale.US, "%.2f s", seconds) +
            "\n  Iterações: " + ops +
            "\n  Iterações/s: " + String.format(Locale.US, "%.0f", ops / seconds) +
            "\n  Nota: métrica sintética; não é pontuação comparável diretamente a outros benchmarks.\n";
    }

    private static String memoryTest() {
        final int bytes = 8 * 1024 * 1024;
        byte[] source = new byte[bytes];
        byte[] target = new byte[bytes];
        for (int i = 0; i < source.length; i += 4096) source[i] = (byte)(i * 31);
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(MEMORY_MS);
        long copies = 0;
        long start = System.nanoTime();
        while (System.nanoTime() < deadline) {
            System.arraycopy(source, 0, target, 0, bytes);
            copies++;
        }
        long elapsed = System.nanoTime() - start;
        blackHole += target[(int)(copies % target.length)];
        double seconds = elapsed / 1_000_000_000.0;
        double mb = (copies * (double)bytes) / (1024.0 * 1024.0);
        return "Memória - cópia sequencial:\n  Buffer: 8 MiB\n  Cópias: " + copies +
            "\n  Dados copiados: " + String.format(Locale.US, "%.1f MiB", mb) +
            "\n  Taxa efetiva: " + String.format(Locale.US, "%.1f MiB/s", mb / seconds) +
            "\n  Duração: " + String.format(Locale.US, "%.2f s", seconds) + "\n";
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
                EGL14.EGL_RENDERABLE_TYPE, 0x0040,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_NONE};
            EGLConfig[] configs = new EGLConfig[1]; int[] count = new int[1];
            if (!EGL14.eglChooseConfig(display, cfgAttrs, 0, configs, 0, 1, count, 0) || count[0] == 0)
                throw new IllegalStateException("config EGL ES3 indisponível: " + eglError());
            int[] ctxAttrs = {EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE};
            context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, ctxAttrs, 0);
            if (context == EGL14.EGL_NO_CONTEXT) throw new IllegalStateException("eglCreateContext: " + eglError());
            int[] pbufferAttrs = {EGL14.EGL_WIDTH, 256, EGL14.EGL_HEIGHT, 256, EGL14.EGL_NONE};
            surface = EGL14.eglCreatePbufferSurface(display, configs[0], pbufferAttrs, 0);
            if (surface == EGL14.EGL_NO_SURFACE) throw new IllegalStateException("eglCreatePbufferSurface: " + eglError());
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) throw new IllegalStateException("eglMakeCurrent: " + eglError());

            String vertex = "attribute vec2 aPosition; void main(){ gl_Position=vec4(aPosition,0.0,1.0); }";
            String fragment = "precision mediump float; uniform vec4 uColor; void main(){ gl_FragColor=uColor; }";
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
            int colorLoc = GLES20.glGetUniformLocation(program, "uColor");
            float[] vertices = {-0.9f,-0.9f, 0.9f,-0.9f, 0.0f,0.9f};
            FloatBuffer vertexBuffer = ByteBuffer.allocateDirect(vertices.length * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
            vertexBuffer.put(vertices).position(0);
            GLES20.glViewport(0, 0, 256, 256);
            GLES20.glUseProgram(program);
            GLES20.glEnableVertexAttribArray(0);
            GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer);
            long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(GPU_MS);
            long frames = 0;
            while (System.nanoTime() < deadline) {
                float c = (frames % 100) / 100.0f;
                GLES20.glClearColor(c, 0.2f, 0.4f, 1.0f);
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
                GLES20.glUniform4f(colorLoc, 1.0f - c, c, 0.6f, 1.0f);
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3);
                frames++;
            }
            GLES20.glFinish();
            int error = GLES20.glGetError();
            String renderer = GLES20.glGetString(GLES20.GL_RENDERER);
            String version = GLES20.glGetString(GLES20.GL_VERSION);
            double seconds = (System.nanoTime() - (deadline - TimeUnit.MILLISECONDS.toNanos(GPU_MS))) / 1_000_000_000.0;
            if (error != GLES20.GL_NO_ERROR) throw new IllegalStateException("GL error " + String.format(Locale.US, "0x%04X", error));
            return "GPU - renderização offscreen 256x256:\n  Renderer: " + renderer +
                "\n  OpenGL ES: " + version +
                "\n  Desenhos concluídos (sincronização por desenho): " + frames +
                "\n  Taxa de conclusão: " + String.format(Locale.US, "%.1f desenhos/s", frames / seconds) +
                "\n  Shader: compilado e vinculado com sucesso\n  GL error: nenhum\n";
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
