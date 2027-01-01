package com.ddfilho2.mate9performance;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import java.io.File;
import java.io.RandomAccessFile;
import java.util.Locale;

final class ThermalDiagnostics {
    private ThermalDiagnostics() {}

    static String snapshot(Context context) {
        StringBuilder out = new StringBuilder();
        appendBatteryTemperature(out, context);
        File root = new File("/sys/class/thermal");
        File[] zones = root.listFiles((dir, name) -> name.matches("thermal_zone[0-9]+"));
        int readable = 0;
        int inaccessible = 0;
        if (zones != null) {
            for (File zone : zones) {
                String type = read(new File(zone, "type"));
                String raw = read(new File(zone, "temp"));
                if (raw == null) { inaccessible++; continue; }
                try {
                    double value = Double.parseDouble(raw.trim());
                    double celsius = Math.abs(value) >= 1000.0 ? value / 1000.0 : value;
                    if (!Double.isFinite(celsius) || celsius < -20.0 || celsius > 150.0) {
                        inaccessible++;
                        continue;
                    }
                    out.append("  Zona ").append(zone.getName()).append(" [")
                        .append(type == null || type.trim().isEmpty() ? "tipo não identificado" : type.trim())
                        .append("]: ").append(String.format(Locale.US, "%.1f °C", celsius)).append("\n");
                    readable++;
                } catch (NumberFormatException e) { inaccessible++; }
            }
        } else out.append("  Diretório /sys/class/thermal: indisponível/restrito\n");
        if (readable == 0) out.append("  Sensores térmicos SoC/GPU: nenhum valor legível/validável pelo aplicativo\n");
        else out.append("  Zonas térmicas legíveis: ").append(readable).append("\n");
        if (inaccessible > 0) out.append("  Zonas não legíveis ou com formato não reconhecido: ").append(inaccessible).append("\n");
        out.append("  Limite: nomes de zonas são fornecidos pelo kernel; não atribuímos uma zona à CPU/GPU sem identificação explícita.\n");
        return out.toString();
    }

    private static void appendBatteryTemperature(StringBuilder out, Context context) {
        try {
            Intent battery = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (battery != null && battery.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) {
                int raw = battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
                out.append("  Bateria: ").append(raw == Integer.MIN_VALUE ? "indisponível" :
                    String.format(Locale.US, "%.1f °C", raw / 10.0)).append("\n");
            } else out.append("  Bateria: indisponível\n");
        } catch (Exception e) { out.append("  Bateria: leitura restrita\n"); }
    }

    private static String read(File file) {
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) { return raf.readLine(); }
        catch (Exception e) { return null; }
    }
}
