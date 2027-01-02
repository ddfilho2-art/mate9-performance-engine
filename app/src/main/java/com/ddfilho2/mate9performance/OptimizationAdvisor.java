package com.ddfilho2.mate9performance;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.usage.StorageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.PowerManager;
import android.os.StatFs;
import android.os.storage.StorageManager;
import android.provider.Settings;

import java.io.File;
import java.util.Locale;

final class OptimizationAdvisor {
    private static final String HUAWEI_PHONE_MANAGER = "com.huawei.systemmanager";
    private OptimizationAdvisor() {}

    static Snapshot read(Context context) {
        Snapshot s = new Snapshot();
        try {
            ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            if (am != null) {
                am.getMemoryInfo(mi);
                s.ramTotal = mi.totalMem;
                s.ramAvailable = mi.availMem;
                s.lowMemory = mi.lowMemory;
            }
        } catch (Exception ignored) {}

        try {
            File data = Environment.getDataDirectory();
            StatFs fs = new StatFs(data.getAbsolutePath());
            s.storageTotal = fs.getTotalBytes();
            s.storageAvailable = fs.getAvailableBytes();
        } catch (Exception ignored) {}

        try {
            BatteryManager bm = (BatteryManager) context.getSystemService(Context.BATTERY_SERVICE);
            if (bm != null) s.batteryPercent = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        } catch (Exception ignored) {}

        try {
            Intent battery = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (battery != null && battery.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) {
                int raw = battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
                if (raw != Integer.MIN_VALUE) s.batteryTemperatureC = raw / 10.0;
            }
        } catch (Exception ignored) {}

        try {
            PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                s.powerSaveMode = pm.isPowerSaveMode();
                s.sustainedPerformanceSupported = pm.isSustainedPerformanceModeSupported();
                s.powerManagerReadable = true;
            }
        } catch (Exception ignored) {}
        return s;
    }

    static boolean openHuaweiPhoneManager(Activity activity) {
        try {
            PackageManager pm = activity.getPackageManager();
            Intent launch = pm.getLaunchIntentForPackage(HUAWEI_PHONE_MANAGER);
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                activity.startActivity(launch);
                return true;
            }
        } catch (Exception ignored) {}
        try {
            activity.startActivity(new Intent(Settings.ACTION_SETTINGS));
            return false;
        } catch (Exception ignored) {
            return false;
        }
    }

    static void openStorageCleanup(Activity activity) {
        try {
            Intent manage = new Intent(StorageManager.ACTION_MANAGE_STORAGE);
            manage.putExtra(StorageManager.EXTRA_REQUESTED_BYTES, 3L * 1024L * 1024L * 1024L);
            if (manage.resolveActivity(activity.getPackageManager()) != null) {
                activity.startActivity(manage);
                return;
            }
        } catch (Exception ignored) {}
        try {
            activity.startActivity(new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS));
        } catch (Exception ignored) {
            try { activity.startActivity(new Intent(Settings.ACTION_SETTINGS)); }
            catch (Exception ignoredAgain) {}
        }
    }

    static void openApplicationDetails(Activity activity, String packageName) {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.fromParts("package", packageName, null));
            activity.startActivity(intent);
        } catch (Exception ignored) {}
    }

    static final class Snapshot {
        long ramTotal = -1L;
        long ramAvailable = -1L;
        boolean lowMemory;
        long storageTotal = -1L;
        long storageAvailable = -1L;
        int batteryPercent = Integer.MIN_VALUE;
        double batteryTemperatureC = Double.NaN;
        boolean powerSaveMode;
        boolean sustainedPerformanceSupported;
        boolean powerManagerReadable;

        double storageFreePercent() {
            if (storageTotal <= 0 || storageAvailable < 0) return -1;
            return storageAvailable * 100.0 / storageTotal;
        }

        String dashboardText() {
            StringBuilder out = new StringBuilder();
            out.append("ESTADO DO APARELHO\n\n");

            if (storageTotal > 0 && storageAvailable >= 0) {
                double freePct = storageFreePercent();
                out.append("ARMAZENAMENTO: ").append(formatGb(storageAvailable)).append(" livres de ")
                    .append(formatGb(storageTotal)).append(" (")
                    .append(String.format(Locale.US, "%.1f%%", freePct)).append(").\n");
                if (storageAvailable < 2L * 1024L * 1024L * 1024L || freePct < 10.0) {
                    out.append("ALERTA: pouco espaço livre. Esta é a prioridade de manutenção.\n");
                } else {
                    out.append("Espaço livre: situação adequada.\n");
                }
            } else out.append("Armazenamento: leitura indisponível.\n");

            if (ramTotal > 0 && ramAvailable >= 0) {
                out.append("RAM: ").append(formatGb(ramAvailable)).append(" disponíveis de ")
                    .append(formatGb(ramTotal)).append(". ");
                out.append(lowMemory ? "Android sinaliza pressão de memória.\n" : "Sem sinal de baixa memória pelo Android.\n");
            } else out.append("RAM: leitura indisponível.\n");

            out.append("BATERIA: ");
            if (batteryPercent >= 0 && batteryPercent <= 100) out.append(batteryPercent).append("%");
            else out.append("nível indisponível");
            if (Double.isFinite(batteryTemperatureC)) out.append(" · ").append(String.format(Locale.US, "%.1f °C", batteryTemperatureC));
            out.append(".\n");

            if (powerManagerReadable) {
                out.append("Economia de energia: ").append(powerSaveMode ? "ATIVADA" : "desativada").append(".\n");
                out.append("Modo sustentado de desempenho: ")
                    .append(sustainedPerformanceSupported ? "suportado pelo firmware" : "não declarado como suportado")
                    .append(".\n");
            }

            out.append("\nRECOMENDAÇÃO: ");
            if (storageTotal > 0 && storageAvailable >= 0 &&
                (storageAvailable < 2L * 1024L * 1024L * 1024L || storageFreePercent() < 10.0)) {
                out.append("liberar espaço primeiro. O armazenamento livre está baixo; isso pode atrapalhar atualizações, instalação e uso normal. Revise vídeos, downloads e aplicativos grandes.");
            } else if (lowMemory) {
                out.append("revisar aplicativos que iniciam junto com o sistema e os que consomem bateria em segundo plano usando as ferramentas da Huawei. Não use limpadores agressivos de RAM.");
            } else {
                out.append("manter o Gerenciador do telefone em dia, revisar aplicativos pouco usados e ativar o modo de desempenho somente quando necessário.");
            }
            out.append("\n\nIMPORTANTE: o Android gerencia a RAM automaticamente. Encerrar processos indiscriminadamente costuma ser temporário e pode aumentar consumo ao reabrir os aplicativos.");
            return out.toString();
        }

        private static String formatGb(long bytes) {
            return String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
        }
    }
}
