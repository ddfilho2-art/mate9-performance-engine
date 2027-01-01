package com.ddfilho2.mate9performance;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.app.ActivityManager.MemoryInfo;
import java.io.File;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

final class Diagnostics {
    private Diagnostics() {}

    static String hardwareReport(Context c) {
        String[] abis = Build.SUPPORTED_ABIS;
        String primaryAbi = abis != null && abis.length > 0 ? abis[0] : "indisponível";
        return "MATE 9 PERFORMANCE ENGINE - R1-A\n" +
            "Fabricante: " + Build.MANUFACTURER + "\nModelo: " + Build.MODEL +
            "\nDispositivo: " + Build.DEVICE + "\nProduto: " + Build.PRODUCT +
            "\nPlaca: " + Build.BOARD + "\nHardware: " + Build.HARDWARE +
            "\nAndroid: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")" +
            "\nEMUI/build: " + Build.DISPLAY + "\nFingerprint: " + Build.FINGERPRINT +
            "\nABI primária: " + primaryAbi +
            "\nProcessadores reportados: " + Runtime.getRuntime().availableProcessors() + "\n";
    }

    static String cpuReport(Context c) {
        StringBuilder s = new StringBuilder("MATE 9 PERFORMANCE ENGINE - R1-B\n");
        s.append("Núcleos visíveis à VM: ").append(Runtime.getRuntime().availableProcessors()).append("\n");
        s.append("Arquiteturas: ").append(join(Build.SUPPORTED_ABIS)).append("\n");
        s.append("Frequências sysfs (MHz; leitura best-effort):\n");
        File[] cpus = new File("/sys/devices/system/cpu").listFiles((dir, name) -> name.matches("cpu[0-9]+"));
        Map<Long, List<String>> clusters = new TreeMap<>();
        if (cpus == null || cpus.length == 0) s.append("  Indisponível para este aplicativo\n");
        else for (File cpu : cpus) {
            String current = read(cpu.getPath() + "/cpufreq/scaling_cur_freq");
            if (current == null) current = read(cpu.getPath() + "/cpufreq/cpuinfo_cur_freq");
            s.append("  ").append(cpu.getName()).append(": ");
            try {
                s.append(String.format(Locale.US, "%.0f", Long.parseLong(current.trim()) / 1000.0));
            } catch (Exception e) { s.append("indisponível/restrito"); }
            s.append("\n");

            String maximum = read(cpu.getPath() + "/cpufreq/cpuinfo_max_freq");
            if (maximum == null) maximum = read(cpu.getPath() + "/cpufreq/scaling_max_freq");
            try {
                long maxKHz = Long.parseLong(maximum.trim());
                clusters.computeIfAbsent(maxKHz, key -> new ArrayList<>()).add(cpu.getName());
            } catch (Exception ignored) {}
        }
        s.append("Agrupamento de núcleos por frequência máxima observável:\n");
        if (clusters.isEmpty()) s.append("  Indisponível/restrito; não foi possível inferir clusters.\n");
        else {
            int group = 1;
            for (Map.Entry<Long, List<String>> entry : clusters.entrySet()) {
                s.append("  Grupo ").append(group++).append(": núcleos ")
                    .append(join(entry.getValue().toArray(new String[0])))
                    .append(" | máximo observado: ")
                    .append(String.format(Locale.US, "%.0f MHz", entry.getKey() / 1000.0)).append("\n");
            }
            s.append("  Nota: agrupamento inferido por frequência máxima; não identifica sozinho o modelo Cortex de cada núcleo.\n");
        }
        ActivityManager am = (ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE);
        s.append("OpenGL ES declarado pelo sistema: ");
        s.append(String.format(Locale.US, "0x%08X", am.getDeviceConfigurationInfo().reqGlEsVersion)).append("\n");
        s.append("Renderer/version GL ativo: consulte o relatório R1-D EGL/OpenGL ES.\n");
        return s.toString();
    }

    static String systemReport(Context c) {
        StringBuilder s = new StringBuilder("MATE 9 PERFORMANCE ENGINE - R1-C\n");
        ActivityManager am = (ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE);
        MemoryInfo mi = new MemoryInfo(); am.getMemoryInfo(mi);
        s.append("RAM total do sistema: ").append(mb(mi.totalMem)).append("\n");
        s.append("RAM disponível: ").append(mb(mi.availMem)).append("\n");
        s.append("Baixa memória: ").append(mi.lowMemory).append("\n");
        s.append("Limiar de baixa memória: ").append(mb(mi.threshold)).append("\n");

        BatteryManager bm = (BatteryManager)c.getSystemService(Context.BATTERY_SERVICE);
        if (bm != null) {
            int capacity = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            int current = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            long energy = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER);
            s.append("Bateria - nível (%): ").append(intProperty(capacity, "%")).append("\n");
            s.append("Bateria - corrente (µA): ").append(intProperty(current, "µA")).append("\n");
            s.append("Bateria - energia (nWh): ").append(energy == Long.MIN_VALUE ? "indisponível/não suportado" : Long.toString(energy)).append("\n");
        } else s.append("Bateria: serviço indisponível\n");

        try {
            Intent battery = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (battery != null && battery.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) {
                int tenthsC = battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
                if (tenthsC != Integer.MIN_VALUE) {
                    s.append("Temperatura da bateria: ")
                        .append(String.format(Locale.US, "%.1f °C", tenthsC / 10.0)).append("\n");
                } else s.append("Temperatura da bateria: indisponível\n");
            } else s.append("Temperatura da bateria: indisponível no broadcast do sistema\n");
        } catch (Exception e) {
            s.append("Temperatura da bateria: leitura indisponível/restrita\n");
        }

        try {
            StatFs st = new StatFs(Environment.getDataDirectory().getAbsolutePath());
            s.append("Armazenamento interno total: ").append(mb(st.getTotalBytes())).append("\n");
            s.append("Armazenamento interno livre: ").append(mb(st.getAvailableBytes())).append("\n");
        } catch (Exception e) { s.append("Armazenamento: indisponível\n"); }
        s.append("Root: não solicitado / não utilizado\n");
        s.append("Temperatura do SoC/GPU: não inferida; leitura térmica dedicada ainda não implementada.\n");
        return s.toString();
    }

    private static String intProperty(int value, String unit) {
        return value == Integer.MIN_VALUE ? "indisponível/não suportado" : value + " " + unit;
    }

    private static String read(String path) {
        try (RandomAccessFile f = new RandomAccessFile(path, "r")) { return f.readLine(); }
        catch (Exception e) { return null; }
    }

    private static String mb(long bytes) { return String.format(Locale.US, "%.1f MB", bytes / 1048576.0); }

    private static String join(String[] a) {
        if (a == null || a.length == 0) return "indisponível";
        StringBuilder b = new StringBuilder();
        for (String v : a) { if (b.length() > 0) b.append(", "); b.append(v); }
        return b.toString();
    }
}
