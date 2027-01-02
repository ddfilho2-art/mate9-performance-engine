package com.ddfilho2.mate9performance.privileged;

import android.system.Os;
import android.system.OsConstants;
import android.system.StructStat;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

public final class PrivilegedOptimizerService extends IOptimizerService.Stub {
    private static final Pattern CPU_POLICY = Pattern.compile("policy[0-9]+");
    private static final Pattern CPU_DEVICE = Pattern.compile("cpu[0-9]+");
    private static final Pattern PACKAGE_NAME = Pattern.compile("[A-Za-z0-9_]+(\\\\.[A-Za-z0-9_]+)+");
    private static final String APP_PACKAGE = "com.ddfilho2.mate9performance";

    public PrivilegedOptimizerService() {}

    @Override
    public void destroy() {
        System.exit(0);
    }

    @Override
    public String getRuntimeIdentity() {
        StringBuilder out = new StringBuilder();
        out.append("BACKEND PRIVILEGIADO CONECTADO\\n");
        try {
            out.append("UID: ").append(Os.getuid()).append("\\n");
            out.append("GID: ").append(Os.getgid()).append("\\n");
            out.append("PID: ").append(Os.getpid()).append("\\n");
        } catch (Throwable t) {
            out.append("Identidade indisponível: ").append(t.getClass().getSimpleName()).append("\\n");
        }
        out.append("SELinux: ").append(readText("/proc/self/attr/current", 256)).append("\\n");
        out.append("UID 0 = root; UID 2000 = shell/ADB; outros = identidade diferente.\\n");
        out.append("ADB/shell não equivale a root.\\n");
        return out.toString();
    }

    @Override
    public String scanCpuGpuControls() {
        StringBuilder out = new StringBuilder();
        out.append("MATE 9 PERFORMANCE ENGINE — INVENTÁRIO DE CONTROLES\\n");
        out.append("Operação somente leitura. Nenhum parâmetro será escrito.\\n\\n");
        out.append(getRuntimeIdentity()).append("\\n");
        appendCpuPolicies(out);
        appendGpuDevfreq(out);
        out.append("\\nINTERPRETAÇÃO DE PERMISSÕES\\n");
        out.append("R_OK/W_OK = teste de acesso do processo atual (DAC + SELinux quando aplicável).\\n");
        out.append("W_OK não prova que uma escrita será aceita pelo driver; nenhum write foi tentado.\\n");
        out.append("Ajustes só serão habilitados após confirmação real, leitura posterior e rollback.\\n");
        return out.toString();
    }

    private void appendCpuPolicies(StringBuilder out) {
        out.append("=== CPU / CPUFREQ ===\\n");
        File root = new File("/sys/devices/system/cpu/cpufreq");
        File[] children = root.listFiles();
        List<File> policies = new ArrayList<>();
        if (children != null) {
            for (File child : children) {
                if (child.isDirectory() && CPU_POLICY.matcher(child.getName()).matches()) policies.add(child);
            }
        }
        Collections.sort(policies, Comparator.comparing(File::getName));
        if (policies.isEmpty()) {
            out.append("Nenhuma policyN legível em ").append(root.getAbsolutePath()).append("\\n");
        } else {
            for (File policy : policies) {
                out.append("\\n[").append(policy.getName()).append("] ").append(policy.getAbsolutePath()).append("\\n");
                appendAttributes(out, policy, new String[] {
                    "related_cpus", "affected_cpus",
                    "scaling_governor", "scaling_available_governors",
                    "scaling_min_freq", "scaling_max_freq", "scaling_cur_freq",
                    "scaling_available_frequencies", "cpuinfo_min_freq", "cpuinfo_max_freq"
                });
            }
        }

        out.append("\\nFallback por CPU individual:\\n");
        File cpuRoot = new File("/sys/devices/system/cpu");
        File[] cpus = cpuRoot.listFiles();
        int found = 0;
        if (cpus != null) {
            Arrays.sort(cpus, Comparator.comparing(File::getName));
            for (File cpu : cpus) {
                if (!cpu.isDirectory() || !CPU_DEVICE.matcher(cpu.getName()).matches()) continue;
                File cpufreq = new File(cpu, "cpufreq");
                if (!cpufreq.exists()) continue;
                found++;
                String value = readText(new File(cpufreq, "cpuinfo_max_freq").getAbsolutePath(), 80);
                out.append("  ").append(cpu.getName()).append(": cpuinfo_max_freq=")
                    .append(value == null ? "indisponível" : value.trim()).append("\\n");
                if (found >= 8) break;
            }
        }
        if (found == 0) out.append("  Nenhum nó cpuN/cpufreq disponível.\\n");
    }

    private void appendGpuDevfreq(StringBuilder out) {
        out.append("\\n=== GPU / DEVFREQ ===\\n");
        File root = new File("/sys/class/devfreq");
        File[] devices = root.listFiles();
        if (devices == null || devices.length == 0) {
            out.append("Diretório vazio, ausente ou restrito: ").append(root.getAbsolutePath()).append("\\n");
            return;
        }
        Arrays.sort(devices, Comparator.comparing(File::getName));
        int count = 0;
        for (File device : devices) {
            if (!device.isDirectory()) continue;
            count++;
            out.append("\\n[").append(device.getName()).append("] ").append(device.getAbsolutePath()).append("\\n");
            appendAttributes(out, device, new String[] {
                "name", "governor", "available_governors",
                "min_freq", "max_freq", "cur_freq", "available_frequencies",
                "polling_interval", "timer"
            });
        }
        if (count == 0) out.append("Nenhum dispositivo devfreq listado.\\n");
    }

    private void appendAttributes(StringBuilder out, File directory, String[] names) {
        for (String name : names) {
            File file = new File(directory, name);
            if (!file.exists()) continue;
            out.append("  ").append(name).append(": ");
            String value = readText(file.getAbsolutePath(), 2048);
            out.append(value == null || value.trim().isEmpty() ? "não legível" : oneLine(value.trim()));
            out.append(" | ").append(permissionSummary(file)).append("\\n");
        }
    }

    private String permissionSummary(File file) {
        boolean read = access(file.getAbsolutePath(), OsConstants.R_OK);
        boolean write = access(file.getAbsolutePath(), OsConstants.W_OK);
        try {
            StructStat stat = Os.stat(file.getAbsolutePath());
            return String.format(Locale.US, "mode=%04o uid=%d gid=%d R_OK=%s W_OK=%s",
                stat.st_mode & 0777, stat.st_uid, stat.st_gid, read ? "sim" : "não", write ? "sim" : "não");
        } catch (Throwable ignored) {
            return "R_OK=" + (read ? "sim" : "não") + " W_OK=" + (write ? "sim" : "não") + " stat=indisponível";
        }
    }

    private boolean access(String path, int mode) {
        try { return Os.access(path, mode); }
        catch (Throwable ignored) { return false; }
    }

    @Override
    public String optimizePackage(String packageName) {
        if (!validPackage(packageName)) return "ERRO: nome de pacote inválido.";
        return runPackageCommand(packageName, false);
    }

    @Override
    public String resetPackageOptimization(String packageName) {
        if (!validPackage(packageName)) return "ERRO: nome de pacote inválido.";
        return runPackageCommand(packageName, true);
    }

    private boolean validPackage(String packageName) {
        return packageName != null && packageName.length() <= 240
            && PACKAGE_NAME.matcher(packageName).matches() && !APP_PACKAGE.equals(packageName);
    }

    private String runPackageCommand(String packageName, boolean reset) {
        String[] command = reset
            ? new String[] {"/system/bin/cmd", "package", "compile", "--reset", packageName}
            : new String[] {"/system/bin/cmd", "package", "compile", "-m", "speed-profile", packageName};
        StringBuilder out = new StringBuilder();
        out.append("ART / DEXOPT — ").append(reset ? "RESTAURAÇÃO" : "OTIMIZAÇÃO SPEED-PROFILE").append("\\n");
        out.append("Pacote: ").append(packageName).append("\\n");
        out.append("Comando: ").append(reset ? "cmd package compile --reset" : "cmd package compile -m speed-profile").append("\\n");
        out.append("Nenhum dado pessoal ou APK será removido.\\n");
        java.lang.Process process = null;
        final StringBuilder commandOutput = new StringBuilder();
        Thread reader = null;
        try {
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.redirectErrorStream(true);
            process = builder.start();
            final InputStream stream = process.getInputStream();
            reader = new Thread(() -> {
                try (BufferedReader input = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = input.readLine()) != null) {
                        synchronized (commandOutput) {
                            if (commandOutput.length() < 6000) commandOutput.append(line).append('\\n');
                        }
                    }
                } catch (Exception ignored) {}
            }, "Mate9-Art-Output");
            reader.start();
            boolean finished = process.waitFor(120, TimeUnit.SECONDS);
            if (!finished) {
                process.destroy();
                out.append("RESULTADO: tempo limite de 120 s excedido.\\n");
                return out.toString();
            }
            reader.join(3000);
            int code = process.exitValue();
            out.append("Código de saída: ").append(code).append("\\n");
            synchronized (commandOutput) {
                if (commandOutput.length() > 0) out.append("Saída:\\n").append(commandOutput);
            }
            out.append(code == 0 ? "STATUS: comando concluído pelo Package Manager.\\n" :
                "STATUS: falha; consulte a saída (permissão ou suporte podem estar ausentes).\\n");
        } catch (Throwable t) {
            out.append("STATUS: falha ao executar Package Manager: ")
                .append(t.getClass().getSimpleName()).append(": ").append(t.getMessage()).append("\\n");
        } finally {
            if (process != null && process.isAlive()) process.destroy();
            if (reader != null && reader.isAlive()) reader.interrupt();
        }
        return out.toString();
    }

    private static String readText(String path, int maxBytes) {
        try (FileInputStream input = new FileInputStream(path)) {
            byte[] buffer = new byte[maxBytes];
            int count = input.read(buffer);
            if (count <= 0) return "";
            return new String(buffer, 0, count, StandardCharsets.UTF_8).replace('\u0000', ' ').trim();
        } catch (Throwable ignored) { return null; }
    }

    private static String oneLine(String value) {
        return value.replace('\\n', ' ').replace('\\r', ' ').replaceAll("\\\\s+", " ");
    }
}
