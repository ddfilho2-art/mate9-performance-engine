package com.ddfilho2.mate9performance;

import android.app.ActivityManager;
import android.content.Context;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.app.ActivityManager.MemoryInfo;
import java.io.File;
import java.io.RandomAccessFile;
import java.util.Locale;

final class Diagnostics {
    private Diagnostics() {}
    static String hardwareReport(Context c) {
        return "MATE 9 PERFORMANCE ENGINE - R1-A\n" +
            "Fabricante: " + Build.MANUFACTURER + "\nModelo: " + Build.MODEL +
            "\nDispositivo: " + Build.DEVICE + "\nProduto: " + Build.PRODUCT +
            "\nPlaca: " + Build.BOARD + "\nHardware: " + Build.HARDWARE +
            "\nAndroid: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")" +
            "\nEMUI/build: " + Build.DISPLAY + "\nFingerprint: " + Build.FINGERPRINT +
            "\nABI primária: " + Build.SUPPORTED_ABIS[0] +
            "\nProcessadores reportados: " + Runtime.getRuntime().availableProcessors() + "\n";
    }
    static String cpuReport(Context c) {
        StringBuilder s = new StringBuilder("MATE 9 PERFORMANCE ENGINE - R1-B\n");
        s.append("Núcleos visíveis à VM: ").append(Runtime.getRuntime().availableProcessors()).append("\n");
        s.append("Arquiteturas: ").append(join(Build.SUPPORTED_ABIS)).append("\n");
        s.append("Frequências sysfs (MHz; leitura best-effort):\n");
        File[] cpus = new File("/sys/devices/system/cpu").listFiles((dir, name) -> name.matches("cpu[0-9]+"));
        if (cpus == null || cpus.length == 0) s.append("  Indisponível para este aplicativo\n");
        else for (File cpu : cpus) {
            String value = read(cpu.getPath() + "/cpufreq/scaling_cur_freq");
            if (value == null) value = read(cpu.getPath() + "/cpufreq/cpuinfo_cur_freq");
            s.append("  ").append(cpu.getName()).append(": ");
            try { s.append(String.format(Locale.US, "%.0f", Long.parseLong(value.trim()) / 1000.0)); }
            catch (Exception e) { s.append("indisponível/restrito"); }
            s.append("\n");
        }
        ActivityManager am = (ActivityManager)c.getSystemService(Context.ACTIVITY_SERVICE);
        s.append("OpenGL ES solicitado pelo sistema: ");
        s.append(String.format(Locale.US, "0x%08X", am.getDeviceConfigurationInfo().reqGlEsVersion)).append("\n");
        s.append("Renderer/version GL ativo: pendente de teste EGL/OpenGL dedicado.\n");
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
            s.append("Bateria - nível (%): ").append(bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)).append("\n");
            s.append("Bateria - corrente (µA): ").append(bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)).append("\n");
            s.append("Bateria - energia (nWh): ").append(bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER)).append("\n");
        } else s.append("Bateria: serviço indisponível\n");
        try {
            StatFs st = new StatFs(Environment.getDataDirectory().getAbsolutePath());
            s.append("Armazenamento interno total: ").append(mb(st.getTotalBytes())).append("\n");
            s.append("Armazenamento interno livre: ").append(mb(st.getAvailableBytes())).append("\n");
        } catch (Exception e) { s.append("Armazenamento: indisponível\n"); }
        s.append("Root: não solicitado / não utilizado\n");
        s.append("Temperatura: não inferida; Android API 28 não oferece Thermal API pública.\n");
        return s.toString();
    }
    private static String read(String path) {
        try (RandomAccessFile f = new RandomAccessFile(path, "r")) { return f.readLine(); }
        catch (Exception e) { return null; }
    }
    private static String mb(long bytes) { return String.format(Locale.US, "%.1f MB", bytes / 1048576.0); }
    private static String join(String[] a) {
        StringBuilder b = new StringBuilder();
        for (String v : a) { if (b.length() > 0) b.append(", "); b.append(v); }
        return b.toString();
    }
}
