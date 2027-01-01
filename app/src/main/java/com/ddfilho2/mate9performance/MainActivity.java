package com.ddfilho2.mate9performance;

import android.app.Activity;
import android.os.Bundle;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private TextView status, report;
    private String reportA = "", reportB = "", reportC = "";
    @Override public void onCreate(Bundle state) {
        super.onCreate(state); buildUi(); runDiagnostics();
    }
    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(20), dp(18), dp(24)); scroll.addView(root);
        TextView title = new TextView(this); title.setText("Mate 9 Performance Engine");
        title.setTextSize(23); title.setTypeface(null, Typeface.BOLD); root.addView(title);
        TextView subtitle = new TextView(this); subtitle.setText("Diagnóstico rootless • somente leitura • Android 9+");
        subtitle.setTextSize(13); root.addView(subtitle);
        status = new TextView(this); status.setText("Preparando diagnóstico...");
        status.setPadding(0, dp(16), 0, dp(12)); root.addView(status);
        addButton(root, "Executar diagnóstico completo", v -> runDiagnostics());
        addButton(root, "Ver / copiar R1-A — aparelho e firmware", v -> show(reportA));
        addButton(root, "Ver / copiar R1-B — CPU e GPU", v -> show(reportB));
        addButton(root, "Ver / copiar R1-C — memória e sistema", v -> show(reportC));
        addButton(root, "Copiar todos os relatórios", v -> copy(reportA + "\n" + reportB + "\n" + reportC));
        report = new TextView(this); report.setTextSize(12); report.setTextIsSelectable(true);
        report.setPadding(0, dp(16), 0, 0); root.addView(report); setContentView(scroll);
    }
    private void runDiagnostics() {
        try {
            reportA = Diagnostics.hardwareReport(this); reportB = Diagnostics.cpuReport(this);
            reportC = Diagnostics.systemReport(this);
            status.setText("Diagnóstico concluído. Leituras restritas são identificadas no relatório.");
            report.setText("Selecione um relatório acima para visualizar ou copiar.\n\n" + reportA);
        } catch (Exception e) { status.setText("Diagnóstico parcial: " + e.getClass().getSimpleName()); }
    }
    private void show(String value) {
        report.setText(value.isEmpty() ? "Relatório ainda não gerado." : value);
        if (!value.isEmpty()) copy(value);
    }
    private void copy(String value) {
        if (value == null || value.trim().isEmpty()) return;
        ClipboardManager cm = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("Mate 9 Performance Engine", value));
        Toast.makeText(this, "Relatório copiado.", Toast.LENGTH_SHORT).show();
    }
    private void addButton(LinearLayout root, String label, View.OnClickListener listener) {
        Button b = new Button(this); b.setText(label); b.setAllCaps(false); b.setOnClickListener(listener);
        root.addView(b, new LinearLayout.LayoutParams(-1, -2));
    }
    private int dp(int v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
}
