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
    private boolean performanceRunning = false;
    private boolean eglRunning = false;
    private static final int CREATE_REPORT_REQUEST = 4208;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        runDiagnostics();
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
        subtitle.setText("Diagnóstico rootless • somente leitura • Android 9+");
        subtitle.setTextSize(13);
        root.addView(subtitle);

        status = new TextView(this);
        status.setText("Preparando diagnóstico...");
        status.setPadding(0, dp(16), 0, dp(12));
        root.addView(status);

        addButton(root, "Executar diagnóstico completo", v -> runDiagnostics());
        addButton(root, "Testar EGL / OpenGL ES (GPU real)", v -> runEglDiagnostics());
        addButton(root, "Executar bateria de desempenho R1-E", v -> runPerformanceSuite());
        addButton(root, "Ver / copiar R1-A — aparelho e firmware", v -> show(reportA));
        addButton(root, "Ver / copiar R1-B — CPU e GPU", v -> show(reportB));
        addButton(root, "Ver / copiar R1-C — memória e sistema", v -> show(reportC));
        addButton(root, "Ver / copiar R1-D — EGL / OpenGL ES", v -> show(reportD));
        addButton(root, "Ver / copiar R1-E — desempenho", v -> show(reportE));
        addButton(root, "Copiar todos os relatórios", v -> copy(allReports()));
        addButton(root, "Salvar todos os relatórios em TXT", v -> saveAllReports());

        report = new TextView(this);
        report.setTextSize(12);
        report.setTextIsSelectable(true);
        report.setPadding(0, dp(16), 0, 0);
        root.addView(report);
        setContentView(scroll);
    }

    private void runDiagnostics() {
        try {
            reportA = Diagnostics.hardwareReport(this);
            reportB = Diagnostics.cpuReport(this);
            reportC = Diagnostics.systemReport(this);
            status.setText("Diagnóstico básico concluído. Execute também o teste EGL/OpenGL ES.");
            report.setText("Selecione um relatório acima para visualizar ou copiar.\n\n" + reportA);
        } catch (Exception e) {
            status.setText("Diagnóstico parcial: " + e.getClass().getSimpleName());
        }
    }

    private void runEglDiagnostics() {
        if (eglRunning || performanceRunning) {
            Toast.makeText(this, "Outro teste gráfico/desempenho já está em execução.", Toast.LENGTH_SHORT).show();
            return;
        }
        eglRunning = true;
        status.setText("Testando EGL/OpenGL ES em contexto fora da tela...");
        reportD = "MATE 9 PERFORMANCE ENGINE - R1-D EGL/OPENGL ES\nTeste em andamento...";
        new Thread(() -> {
            String result = EglDiagnostics.run();
            runOnUiThread(() -> {
                reportD = result;
                eglRunning = false;
                status.setText("Teste EGL concluído. Confira o relatório R1-D.");
                report.setText(reportD);
                copy(reportD);
            });
        }, "Mate9-EGL-Diagnostics").start();
    }

    private void runPerformanceSuite() {
        if (performanceRunning || eglRunning) {
            Toast.makeText(this, "Outro teste gráfico/desempenho já está em execução.", Toast.LENGTH_SHORT).show();
            return;
        }
        performanceRunning = true;
        reportE = "MATE 9 PERFORMANCE ENGINE - R1-E\\nTeste em andamento...";
        status.setText("Preparando bateria de desempenho...");
        new Thread(() -> {
            String result;
            try {
                result = PerformanceDiagnostics.run(this, message -> runOnUiThread(() -> status.setText(message)));
            } catch (Throwable t) {
                result = "MATE 9 PERFORMANCE ENGINE - R1-E\\nFalha geral: " + t.getClass().getSimpleName() + ": " + t.getMessage();
            }
            final String finalResult = result;
            runOnUiThread(() -> {
                reportE = finalResult;
                performanceRunning = false;
                status.setText("Bateria R1-E concluída. Confira o relatório de desempenho.");
                report.setText(reportE);
                copy(reportE);
            });
        }, "Mate9-Performance-Suite").start();
    }

    private void saveAllReports() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TITLE, "Mate9-Performance-Engine-relatorio.txt");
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
            Toast.makeText(this, "Relatório TXT salvo.", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Falha ao salvar TXT: " + e.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
    }

    private String allReports() {
        return reportA + "\n" + reportB + "\n" + reportC + "\n" +
            (reportD.isEmpty() ? "R1-D: teste EGL/OpenGL ES ainda não executado.\n" : reportD) + "\n" +
            (reportE.isEmpty() ? "R1-E: bateria de desempenho ainda não executada.\n" : reportE);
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
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(listener);
        root.addView(b, new LinearLayout.LayoutParams(-1, -2));
    }

    private int dp(int v) {
        return (int)(v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
