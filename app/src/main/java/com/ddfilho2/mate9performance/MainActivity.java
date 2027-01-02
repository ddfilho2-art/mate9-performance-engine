package com.ddfilho2.mate9performance;

import android.app.Activity;
import android.os.Bundle;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import android.graphics.Typeface;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private TextView status, report;
    private String reportA = "", reportB = "", reportC = "", reportD = "", reportE = "";
    private boolean suiteRunning = false;
    private static final int CREATE_REPORT_REQUEST = 4208;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        runBasicDiagnostics();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(20), dp(18), dp(24));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Mate 9 Performance Engine");
        title.setTextSize(23);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Bateria consolidada • rootless • somente leitura");
        subtitle.setTextSize(13);
        root.addView(subtitle);

        status = new TextView(this);
        status.setText("Preparando diagnóstico...");
        status.setPadding(0, dp(16), 0, dp(12));
        root.addView(status);

        addButton(root, "EXECUTAR BATERIA CONSOLIDADA COMPLETA", v -> runConsolidatedSuite());
        addButton(root, "Copiar relatório consolidado", v -> copy(allReports()));
        addButton(root, "Salvar relatório consolidado em TXT", v -> saveAllReports());
        addButton(root, "Atualizar diagnóstico básico", v -> runBasicDiagnostics());
        addButton(root, "Ver R1-A — aparelho e firmware", v -> show(reportA));
        addButton(root, "Ver R1-B — CPU e GPU", v -> show(reportB));
        addButton(root, "Ver R1-C — memória e sistema", v -> show(reportC));
        addButton(root, "Ver R1-D — EGL / OpenGL ES", v -> show(reportD));
        addButton(root, "Ver R1-E — bateria de desempenho", v -> show(reportE));

        report = new TextView(this);
        report.setTextSize(12);
        report.setTextIsSelectable(true);
        report.setPadding(0, dp(16), 0, 0);
        root.addView(report);
        setContentView(scroll);
    }

    private void runBasicDiagnostics() {
        if (suiteRunning) return;
        try {
            reportA = Diagnostics.hardwareReport(this);
            reportB = Diagnostics.cpuReport(this);
            reportC = Diagnostics.systemReport(this);
            status.setText("Diagnóstico básico pronto. Execute a bateria consolidada para gerar o relatório completo.");
            report.setText("A bateria completa ainda não foi executada.\n\n" + reportA);
        } catch (Exception e) {
            status.setText("Diagnóstico parcial: " + e.getClass().getSimpleName());
        }
    }

    private void runConsolidatedSuite() {
        if (suiteRunning) {
            Toast.makeText(this, "A bateria consolidada já está em execução.", Toast.LENGTH_SHORT).show();
            return;
        }
        suiteRunning = true;
        reportD = "";
        reportE = "";
        status.setText("Iniciando bateria consolidada. Mantenha o aparelho sem jogos ou aplicativos pesados.");
        report.setText("Bateria consolidada em andamento...");
        new Thread(() -> {
            StringBuilder failures = new StringBuilder();
            try { reportA = Diagnostics.hardwareReport(this); }
            catch (Throwable t) { failures.append("R1-A: ").append(error(t)).append("\n"); }
            try { reportB = Diagnostics.cpuReport(this); }
            catch (Throwable t) { failures.append("R1-B: ").append(error(t)).append("\n"); }
            try { reportC = Diagnostics.systemReport(this); }
            catch (Throwable t) { failures.append("R1-C: ").append(error(t)).append("\n"); }
            runOnUiThread(() -> status.setText("Bateria consolidada: diagnóstico EGL/OpenGL ES completo..."));
            try { reportD = EglDiagnostics.run(); }
            catch (Throwable t) { reportD = "R1-D EGL/OpenGL ES — falha: " + error(t); }
            String performance;
            try {
                performance = PerformanceDiagnostics.run(this,
                    message -> runOnUiThread(() -> status.setText(message)));
            } catch (Throwable t) {
                performance = "R1-E — falha geral: " + error(t);
            }
            reportE = performance;
            final String failureText = failures.toString();
            runOnUiThread(() -> {
                suiteRunning = false;
                String all = allReports();
                if (!failureText.isEmpty()) all += "\nFalhas de coleta básica:\n" + failureText;
                report.setText(all);
                status.setText("BATERIA CONSOLIDADA CONCLUÍDA. Copie ou salve um único TXT.");
            });
        }, "Mate9-Consolidated-Suite").start();
    }

    private void saveAllReports() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TITLE, "Mate9-Performance-Engine-relatorio-consolidado.txt");
        try {
            startActivityForResult(intent, CREATE_REPORT_REQUEST);
        } catch (Exception e) {
            Toast.makeText(this, "Seletor de arquivos indisponível: " + e.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != CREATE_REPORT_REQUEST || resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        try (OutputStream stream = getContentResolver().openOutputStream(uri);
             OutputStreamWriter writer = new OutputStreamWriter(stream, "UTF-8")) {
            if (writer == null) throw new IllegalStateException("não foi possível abrir o arquivo");
            writer.write(allReports());
            writer.flush();
            Toast.makeText(this, "Relatório TXT consolidado salvo.", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Falha ao salvar TXT: " + e.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
    }

    private String allReports() {
        return "MATE 9 PERFORMANCE ENGINE — RELATÓRIO CONSOLIDADO\n\n" +
            (reportA.isEmpty() ? "R1-A: ainda não coletado.\n" : reportA + "\n") +
            (reportB.isEmpty() ? "R1-B: ainda não coletado.\n" : reportB + "\n") +
            (reportC.isEmpty() ? "R1-C: ainda não coletado.\n" : reportC + "\n") +
            (reportD.isEmpty() ? "R1-D: ainda não executado.\n" : reportD + "\n") +
            (reportE.isEmpty() ? "R1-E: ainda não executado.\n" : reportE);
    }

    private void show(String value) {
        report.setText(value.isEmpty() ? "Relatório ainda não gerado." : value);
    }

    private void copy(String value) {
        if (value == null || value.trim().isEmpty()) return;
        ClipboardManager cm = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("Mate 9 Performance Engine", value));
        Toast.makeText(this, "Relatório consolidado copiado.", Toast.LENGTH_SHORT).show();
    }

    private void addButton(LinearLayout root, String label, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(listener);
        root.addView(b, new LinearLayout.LayoutParams(-1, -2));
    }

    private String error(Throwable t) {
        return t.getClass().getSimpleName() + ": " + (t.getMessage() == null ? "sem detalhe" : t.getMessage());
    }

    private int dp(int v) {
        return (int)(v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
