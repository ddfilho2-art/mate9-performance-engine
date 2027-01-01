package com.ddfilho2.mate9performance;

import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.util.Log;
import java.util.Locale;

final class EglDiagnostics {
    private static final String TAG = "Mate9EGL";
    private static final int EGL_OPENGL_ES3_BIT_KHR = 0x0040;
    private static final int EGL_OPENGL_ES2_BIT = 0x0004;

    private EglDiagnostics() {}

    static String run() {
        StringBuilder out = new StringBuilder("MATE 9 PERFORMANCE ENGINE - R1-D EGL/OPENGL ES\n");
        EGLDisplay display = EGL14.EGL_NO_DISPLAY;
        EGLContext context = EGL14.EGL_NO_CONTEXT;
        EGLSurface surface = EGL14.EGL_NO_SURFACE;
        boolean initialized = false;
        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
            if (display == EGL14.EGL_NO_DISPLAY) {
                return out.append("Resultado: EGL não disponibilizou um display. erro=")
                    .append(hex(EGL14.eglGetError())).append("\n").toString();
            }
            int[] versions = new int[2];
            if (!EGL14.eglInitialize(display, versions, 0, versions, 1)) {
                return out.append("Resultado: falha ao inicializar EGL. erro=")
                    .append(hex(EGL14.eglGetError())).append("\n").toString();
            }
            initialized = true;
            out.append("EGL inicializado: ").append(versions[0]).append(".").append(versions[1]).append("\n");
            out.append("EGL_VENDOR: ").append(safe(EGL14.eglQueryString(display, EGL14.EGL_VENDOR))).append("\n");
            out.append("EGL_VERSION: ").append(safe(EGL14.eglQueryString(display, EGL14.EGL_VERSION))).append("\n");
            out.append("EGL_EXTENSIONS: ").append(safe(EGL14.eglQueryString(display, EGL14.EGL_EXTENSIONS))).append("\n");

            EGLConfig config = chooseConfig(display, EGL_OPENGL_ES3_BIT_KHR);
            int clientVersion = 3;
            if (config == null) {
                out.append("Contexto ES 3.x: configuração EGL ES3 indisponível; tentando ES2.\n");
                config = chooseConfig(display, EGL_OPENGL_ES2_BIT);
                clientVersion = 2;
            }
            if (config == null) {
                out.append("Resultado: nenhuma configuração EGL pbuffer compatível foi encontrada. erro=")
                    .append(hex(EGL14.eglGetError())).append("\n");
                return out.toString();
            }

            int[] contextAttrs = {EGL14.EGL_CONTEXT_CLIENT_VERSION, clientVersion, EGL14.EGL_NONE};
            context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttrs, 0);
            if (context == EGL14.EGL_NO_CONTEXT && clientVersion == 3) {
                out.append("Criação do contexto ES3 falhou (").append(hex(EGL14.eglGetError()))
                    .append("); tentando ES2.\n");
                config = chooseConfig(display, EGL_OPENGL_ES2_BIT);
                if (config != null) {
                    contextAttrs[1] = 2;
                    clientVersion = 2;
                    context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttrs, 0);
                }
            }
            if (context == EGL14.EGL_NO_CONTEXT) {
                out.append("Resultado: não foi possível criar contexto OpenGL ES. erro=")
                    .append(hex(EGL14.eglGetError())).append("\n");
                return out.toString();
            }

            int[] surfaceAttrs = {EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE};
            surface = EGL14.eglCreatePbufferSurface(display, config, surfaceAttrs, 0);
            if (surface == EGL14.EGL_NO_SURFACE) {
                out.append("Resultado: contexto criado, mas pbuffer falhou. erro=")
                    .append(hex(EGL14.eglGetError())).append("\n");
                return out.toString();
            }
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) {
                out.append("Resultado: eglMakeCurrent falhou. erro=")
                    .append(hex(EGL14.eglGetError())).append("\n");
                return out.toString();
            }

            out.append("Contexto solicitado/criado: OpenGL ES ").append(clientVersion).append("\n");
            out.append("GL_VENDOR: ").append(glString(GLES20.GL_VENDOR)).append("\n");
            out.append("GL_RENDERER: ").append(glString(GLES20.GL_RENDERER)).append("\n");
            out.append("GL_VERSION: ").append(glString(GLES20.GL_VERSION)).append("\n");
            out.append("GLSL_VERSION: ").append(glString(GLES20.GL_SHADING_LANGUAGE_VERSION)).append("\n");
            appendLimit(out, "GL_MAX_TEXTURE_SIZE", GLES20.GL_MAX_TEXTURE_SIZE);
            appendLimit(out, "GL_MAX_CUBE_MAP_TEXTURE_SIZE", GLES20.GL_MAX_CUBE_MAP_TEXTURE_SIZE);
            appendLimit(out, "GL_MAX_RENDERBUFFER_SIZE", GLES20.GL_MAX_RENDERBUFFER_SIZE);
            appendLimit(out, "GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS", GLES20.GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS);
            appendLimit(out, "GL_MAX_TEXTURE_IMAGE_UNITS", GLES20.GL_MAX_TEXTURE_IMAGE_UNITS);
            appendLimit(out, "GL_MAX_VERTEX_ATTRIBS", GLES20.GL_MAX_VERTEX_ATTRIBS);
            appendLimit(out, "GL_MAX_VERTEX_UNIFORM_VECTORS", GLES20.GL_MAX_VERTEX_UNIFORM_VECTORS);
            appendLimit(out, "GL_MAX_FRAGMENT_UNIFORM_VECTORS", GLES20.GL_MAX_FRAGMENT_UNIFORM_VECTORS);
            int[] viewport = new int[2];
            GLES20.glGetIntegerv(GLES20.GL_MAX_VIEWPORT_DIMS, viewport, 0);
            out.append("GL_MAX_VIEWPORT_DIMS: ").append(viewport[0]).append(" x ").append(viewport[1]).append("\n");
            int glError = GLES20.glGetError();
            out.append("GL error após consultas: ").append(glError == GLES20.GL_NO_ERROR ? "nenhum" : hex(glError)).append("\n");
            String extensions = glString(GLES20.GL_EXTENSIONS);
            out.append("GL_EXTENSIONS (").append(extensions.isEmpty() ? 0 : extensions.split(" ").length).append("):\n");
            if (extensions.isEmpty()) out.append("  indisponível\n");
            else for (String extension : extensions.split(" ")) if (!extension.isEmpty()) out.append("  ").append(extension).append("\n");
            out.append("Observação: teste EGL pbuffer fora da tela; não mede FPS nem garante suporte a todos os recursos de cada extensão.\n");
        } catch (Throwable t) {
            Log.e(TAG, "Falha no diagnóstico EGL", t);
            out.append("Falha no diagnóstico EGL: ").append(t.getClass().getSimpleName())
                .append(": ").append(safe(t.getMessage())).append("\n");
        } finally {
            if (display != EGL14.EGL_NO_DISPLAY) {
                try { EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT); } catch (Throwable ignored) {}
                if (surface != EGL14.EGL_NO_SURFACE) try { EGL14.eglDestroySurface(display, surface); } catch (Throwable ignored) {}
                if (context != EGL14.EGL_NO_CONTEXT) try { EGL14.eglDestroyContext(display, context); } catch (Throwable ignored) {}
                if (initialized) try { EGL14.eglTerminate(display); } catch (Throwable ignored) {}
            }
        }
        return out.toString();
    }

    private static EGLConfig chooseConfig(EGLDisplay display, int renderableBit) {
        int[] attrs = {
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_RENDERABLE_TYPE, renderableBit,
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_NONE
        };
        EGLConfig[] configs = new EGLConfig[1];
        int[] count = new int[1];
        if (!EGL14.eglChooseConfig(display, attrs, 0, configs, 0, configs.length, count, 0) || count[0] < 1) return null;
        return configs[0];
    }

    private static void appendLimit(StringBuilder out, String name, int parameter) {
        int[] value = new int[1];
        GLES20.glGetIntegerv(parameter, value, 0);
        out.append(name).append(": ").append(value[0]).append("\n");
    }

    private static String glString(int name) {
        return safe(GLES20.glGetString(name));
    }

    private static String safe(String value) {
        return value == null || value.trim().isEmpty() ? "indisponível" : value;
    }

    private static String hex(int value) {
        return String.format(Locale.US, "0x%04X", value);
    }
}
