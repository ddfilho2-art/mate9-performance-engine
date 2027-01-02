package com.ddfilho2.mate9performance;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.graphics.Typeface;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class MainActivity extends Activity {
    private TextView status, report;
    private String reportA = "", reportB = "", reportC = "", reportD = "", reportE = "";
    private volatile boolean suiteRunning = false;
    private static final int CREATE_REPORT_REQUEST = 4208;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        showHome();
    }

    @Override protected void onResume() {
        super.onResume();
        // Atualiza as recomendações quando o usuário volta das telas do Android/Huawei.
        if (status != null && !suiteRunning) status.setText(OptimizationAdvisor.read(this).dashboardText());
    }

    private void showHome() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = pageRoot();
        scroll.addView(root);

        TextView title = heading("Mate 9 Performance Engine");
        root.addView(title);
        TextView subtitle = body("Central de otimização • MHA-AL00 / Kirin 960 • Android 9");
        root.addView(subtitle);

        status = body(OptimizationAdvisor.read(this).dashboardText());
        status.setTextSize(14);
        status.setPadding(dp(14), dp(14), dp(14), dp(14));
        status.setBackgroundColor(0xFFF0F3F7);
        root.addView(status, matchWrap());

        addButton(root, "ABRIR OTIMIZADOR / GERENCIADOR DA HUAWEI", v -> {
            boolean opened = OptimizationAdvisor.openHuaweiPhoneManager(this);
            if (!opened) toast("Gerenciador Huawei não localizado. Configurações do Android abertas.");
        });
        addButton(root, "LIBERAR ESPAÇO COM FERRAMENTAS DO ANDROID", v -> OptimizationAdvisor.openStorageCleanup(this));
        addButton(root, "REVISAR APLICATIVOS INSTALADOS", v -> showApplications());
        addButton(root, "CONFIGURAR MODO DE DESEMPENHO PARA JOGOS", v -> showPerformanceModeGuide());
        addButton(root, "ATUALIZAR SITUAÇÃO DO APARELHO", v -> {
            status.setText(OptimizationAdvisor.read(this).dashboardText());
            toast("Situação atualizada.");
        });

        TextView note = body("\nO QUE ESTA VERSÃO FAZ\nAbre as ferramentas nativas que podem executar manutenção real, identifica o principal gargalo e orienta ajustes que você confirma no próprio Android/EMUI. Nenhum arquivo pessoal é apagado automaticamente.\n\nO QUE ELA NÃO FINGE FAZER\nNão promete liberar RAM com um botão, não encerra processos essenciais, não faz overclock e não altera governor/kernel sem autorização e privilégio apropriado.");
        note.setTextSize(12);
        root.addView(note);

        addButton(root, "DIAGNÓSTICO TÉCNICO (ÁREA AVANÇADA)", v -> showDiagnostics());
        setContentView(scroll);
    }

    private void showPerformanceModeGuide() {
        new AlertDialog.Builder(this)
            .setTitle("Modo de desempenho da Huawei")
            .setMessage("No EMUI, abra o Otimizador/Gerenciador do telefone e procure Bateria > Modo de desempenho. O nome ou a disponibilidade pode variar conforme a versão do firmware.\n\nEsse modo prioriza desempenho e pode aumentar o consumo de bateria e a temperatura. Ative apenas quando precisar, especialmente para jogos, e desative depois.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Abrir Otimizador Huawei", (d, w) -> OptimizationAdvisor.openHuaweiPhoneManager(this))
            .show();
    }

    private void showApplications() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = pageRoot();
        scroll.addView(root);
        root.addView(heading("Revisar aplicativos"));
        root.addView(body("Selecione um aplicativo para abrir a página oficial de informações do Android. Lá você pode revisar armazenamento, bateria, permissões e, quando apropriado, desinstalar ou forçar parada. Não recomendamos desativar componentes do sistema."));
        addButton(root, "VOLTAR", v -> showHome());

        List<ApplicationInfo> apps = new ArrayList<>();
        PackageManager pm = getPackageManager();
        try {
            for (ApplicationInfo info : pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
                boolean system = (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                boolean updatedSystem = (info.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
                if (!system || updatedSystem) apps.add(info);
            }
        } catch (Exception ignored) {}

        Collections.sort(apps, Comparator.comparing(
            info -> String.valueOf(pm.getApplicationLabel(info)).toLowerCase(java.util.Locale.ROOT)));

        List<String> labels = new ArrayList<>();
        for (ApplicationInfo info : apps) {
            labels.add(pm.getApplicationLabel(info) + "\n" + info.packageName);
        }
        if (labels.isEmpty()) {
            root.addView(body("Não foi possível listar os aplicativos instalados."));
        } else {
            ListView list = new ListView(this);
            list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels));
            list.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(420)));
            root.addView(list);
            list.setOnItemClickListener((parent, view, position, id) -> {
                ApplicationInfo selected = apps.get(position);
                String label = String.valueOf(pm.getApplicationLabel(selected));
                new AlertDialog.Builder(this)
                    .setTitle(label)
                    .setMessage("Abrir informações deste aplicativo? As alterações feitas na próxima tela serão controladas pelo Android.")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Abrir informações", (d, w) ->
                        OptimizationAdvisor.openApplicationDetails(this, selected.packageName))
                    .show();
            });
        }
        setContentView(scroll);
    }

    private void showDiagnostics() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = pageRoot();
        scroll.addView(root);
        root.addView(heading("Diagnóstico técnico avançado"));
        root.addView(body("Esta área é secundária. Use-a para medir o resultado de mudanças, não como finalidade principal do aplicativo."));
        status = body("Preparando leituras...");
        root.addView(status);
        addButton(root, "EXECUTAR BATERIA TÉCNICA COMPLETA", v -> runConsolidatedSuite());
        addButton(root, "COPIAR RELATÓRIO CONSOLIDADO", v -> copy(allReports()));
        addButton(root, "SALVAR RELATÓRIO TXT", v -> saveAllReports());
        addButton(root, "ATUALIZAR DIAGNÓSTICO BÁSICO", v -> runBasicDiagnostics());
        addButton(root, "VOLTAR AO OTIMIZADOR", v -> showHome());
        report = body("A bateria técnica ainda não foi executada.");
        report.setTextIsSelectable(true);
        root.addView(report);
        setContentView(scroll);
        runBasicDiagnostics();
    }

    private void runBasicDiagnostics() {
        if (suiteRunning) return;
        try {
            reportA = Diagnostics.hardwareReport(this);
            reportB = Diagnostics.cpuReport(this);
            reportC = Diagnostics.systemReport(this);
            status.setText("Leituras básicas atualizadas.");
            if (report != null) report.setText(reportA + "\n" + reportB + "\n" + reportC);
        } catch (Exception e) {
            status.setText("Diagnóstico parcial: " + e.getClass().getSimpleName());
        }
    }

    private void runConsolidatedSuite() {
        if (suiteRunning) {
            toast("A bateria técnica já está em execução.");
            return;
        }
        suiteRunning = true;
        reportD = "";
        reportE = "";
        status.setText("Executando bateria técnica. Evite usar outros aplicativos durante as medições.");
        report.setText("Bateria em andamento...");
        new Thread(() -> {
            StringBuilder failures = new StringBuilder();
            try { reportA = Diagnostics.hardwareReport(this); }
            catch (Throwable t) { failures.append("R1-A: ").append(error(t)).append("\n"); }
            try { reportB = Diagnostics.cpuReport(this); }
            catch (Throwable t) { failures.append("R1-B: ").append(error(t)).append("\n"); }
            try { reportC = Diagnostics.systemReport(this); }
            catch (Throwable t) { failures.append("R1-C: ").append(error(t)).append("\n"); }
            runOnUiThread(() -> status.setText("Coletando diagnóstico EGL/OpenGL ES..."));
            try { reportD = EglDiagnostics.run(); }
            catch (Throwable t) { reportD = "R1-D EGL/OpenGL ES — falha: " + error(t); }
            try {
                reportE = PerformanceDiagnostics.run(this,
                    message -> runOnUiThread(() -> status.setText(message)));
            } catch (Throwable t) {
                reportE = "R1-E — falha geral: " + error(t);
            }
            final String failureText = failures.toString();
            runOnUiThread(() -> {
                suiteRunning = false;
                String all = allReports();
                if (!failureText.isEmpty()) all += "\nFalhas de coleta básica:\n" + failureText;
                report.setText(all);
                status.setText("Bateria técnica concluída. Copie ou salve o TXT.");
            });
        }, "Mate9-Consolidated-Suite").start();
    }

    private void saveAllReports() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TITLE, "Mate9-Performance-Engine-relatorio.txt");
        try { startActivityForResult(intent, CREATE_REPORT_REQUEST); }
        catch (Exception e) { toast("Seletor de arquivos indisponível."); }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != CREATE_REPORT_REQUEST || resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        try (OutputStream stream = getContentResolver().openOutputStream(uri);
             OutputStreamWriter writer = new OutputStreamWriter(stream, "UTF-8")) {
            if (stream == null) throw new IllegalStateException("Não foi possível abrir o arquivo.");
            writer.write(allReports());
            writer.flush();
            toast("Relatório TXT salvo.");
        } catch (Exception e) { toast("Falha ao salvar TXT: " + e.getClass().getSimpleName()); }
    }

    private String allReports() {
        return "MATE 9 PERFORMANCE ENGINE — RELATÓRIO CONSOLIDADO\n\n" +
            (reportA.isEmpty() ? "R1-A: ainda não coletado.\n" : reportA + "\n") +
            (reportB.isEmpty() ? "R1-B: ainda não coletado.\n" : reportB + "\n") +
            (reportC.isEmpty() ? "R1-C: ainda não coletado.\n" : reportC + "\n") +
            (reportD.isEmpty() ? "R1-D: ainda não executado.\n" : reportD + "\n") +
            (reportE.isEmpty() ? "R1-E: ainda não executado.\n" : reportE);
    }

    private LinearLayout pageRoot() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(20), dp(18), dp(24));
        return root;
    }

    private TextView heading(String value) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(23);
        t.setTypeface(null, Typeface.BOLD);
        t.setPadding(0, 0, 0, dp(8));
        return t;
    }

    private TextView body(String value) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(13);
        t.setPadding(0, 0, 0, dp(12));
        return t;
    }

    private LinearLayout.LayoutParams matchWrap() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(12);
        return p;
    }

    private void addButton(LinearLayout root, String label, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(listener);
        root.addView(b, new LinearLayout.LayoutParams(-1, -2));
    }

    private void copy(String value) {
        if (value == null || value.trim().isEmpty()) return;
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Mate 9 Performance Engine", value));
        toast("Relatório copiado.");
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private String error(Throwable t) {
        return t.getClass().getSimpleName() + ": " + (t.getMessage() == null ? "sem detalhe" : t.getMessage());
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
