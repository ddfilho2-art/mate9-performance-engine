package com.ddfilho2.mate9performance;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.IBinder;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import rikka.shizuku.Shizuku;
import com.ddfilho2.mate9performance.privileged.IOptimizerService;
import com.ddfilho2.mate9performance.privileged.PrivilegedOptimizerService;

public class MainActivity extends Activity {
    private static final int REQUEST_SHIZUKU_PERMISSION = 9101;
    private static final int CREATE_REPORT_REQUEST = 9102;
    private static final String SHIZUKU_MANAGER = "moe.shizuku.privileged.api";
    private static final String SHIZUKU_DOWNLOAD = "https://shizuku.rikka.app/download/";

    private TextView backendStatus;
    private TextView output;
    private Spinner appSpinner;
    private Button scanButton;
    private Button optimizeButton;
    private Button resetButton;
    private IOptimizerService privilegedService;
    private boolean serviceBinding;
    private String lastOutput = "Nenhuma operação executada.";
    private String reportA = "", reportB = "", reportC = "", reportD = "", reportE = "";
    private boolean suiteRunning;

    private final Shizuku.OnBinderReceivedListener binderReceivedListener =
        () -> runOnUiThread(this::refreshBackendStatus);
    private final Shizuku.OnBinderDeadListener binderDeadListener =
        () -> runOnUiThread(() -> {
            privilegedService = null;
            serviceBinding = false;
            refreshBackendStatus();
        });
    private final Shizuku.OnRequestPermissionResultListener permissionResultListener =
        (requestCode, grantResult) -> runOnUiThread(() -> {
            if (requestCode != REQUEST_SHIZUKU_PERMISSION) return;
            if (grantResult == PackageManager.PERMISSION_GRANTED) bindPrivilegedService();
            else setStatus("Autorização Shizuku negada. Nenhuma operação foi executada.");
        });

    private final ServiceConnection privilegedConnection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            serviceBinding = false;
            privilegedService = IOptimizerService.Stub.asInterface(binder);
            refreshBackendStatus();
            if (privilegedService != null) runRemote("Identificando o backend...", IOptimizerService::getRuntimeIdentity);
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            privilegedService = null;
            serviceBinding = false;
            refreshBackendStatus();
        }
    };

    private final Shizuku.UserServiceArgs userServiceArgs =
        new Shizuku.UserServiceArgs(new ComponentName(
            "com.ddfilho2.mate9performance", PrivilegedOptimizerService.class.getName()))
            .daemon(false)
            .processNameSuffix("optimizer")
            .debuggable(false)
            .version(11);

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        loadUserApps();
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener);
        Shizuku.addBinderDeadListener(binderDeadListener);
        Shizuku.addRequestPermissionResultListener(permissionResultListener);
        refreshBackendStatus();
        updateActionButtons();
    }

    @Override protected void onDestroy() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener);
        Shizuku.removeBinderDeadListener(binderDeadListener);
        Shizuku.removeRequestPermissionResultListener(permissionResultListener);
        if (serviceBinding || privilegedService != null) {
            try { Shizuku.unbindUserService(userServiceArgs, privilegedConnection, true); }
            catch (Throwable ignored) {}
        }
        privilegedService = null;
        super.onDestroy();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = pageRoot();
        scroll.addView(root);

        root.addView(heading("Mate 9 Performance Engine"));
        root.addView(body("Motor de otimização • Kirin 960 / Mali-G71 • Android 9 / EMUI 9.1"));

        root.addView(section("1. Backend de controle"));
        backendStatus = body("Verificando Shizuku...");
        backendStatus.setTextSize(14);
        backendStatus.setPadding(dp(12), dp(12), dp(12), dp(12));
        backendStatus.setBackgroundColor(0xFFF0F3F7);
        root.addView(backendStatus, matchWrap());
        addButton(root, "CONECTAR / AUTORIZAR SHIZUKU", v -> connectShizuku());
        scanButton = addButton(root, "MAPEAR CONTROLES CPU E GPU (SOMENTE LEITURA)", v -> scanHardwareControls());

        root.addView(section("2. Otimização de aplicativos"));
        root.addView(body("ART speed-profile recompila o código DEX do aplicativo escolhido usando o perfil de execução disponível. Pode melhorar abertura e execução em alguns apps, mas não altera clocks nem garante ganho em jogos. A restauração retorna o pacote ao estado de compilação pós-instalação."));
        appSpinner = new Spinner(this);
        root.addView(appSpinner, matchWrap());
        optimizeButton = addButton(root, "OTIMIZAR APLICATIVO SELECIONADO", v -> confirmArtAction(false));
        resetButton = addButton(root, "RESTAURAR COMPILAÇÃO PADRÃO", v -> confirmArtAction(true));

        root.addView(section("3. Motor CPU / GPU"));
        root.addView(body("Os perfis Equilibrado, Desempenho e Jogos só serão habilitados quando o inventário confirmar controles graváveis e um mecanismo seguro de restauração. Nesta versão, nenhum clock, governor ou parâmetro do kernel será alterado."));
        addButton(root, "COPIAR RELATÓRIO / RESULTADO", v -> copy(lastOutput));
        addButton(root, "SALVAR RELATÓRIO TXT", v -> saveOutput());

        root.addView(section("4. Diagnóstico técnico avançado"));
        root.addView(body("Os testes de CPU, memória, GPU e EGL ficam em área avançada para validação, não como finalidade do aplicativo."));
        addButton(root, "EXECUTAR BATERIA TÉCNICA CONSOLIDADA", v -> runConsolidatedSuite());

        output = body(lastOutput);
        output.setTextIsSelectable(true);
        output.setTextSize(12);
        output.setPadding(0, dp(14), 0, dp(20));
        root.addView(output);
        setContentView(scroll);
    }

    private void connectShizuku() {
        if (!Shizuku.pingBinder()) {
            openShizukuManagerOrGuide();
            setStatus("Servidor Shizuku não está ativo. Inicie-o pelo aplicativo Shizuku e volte aqui.");
            return;
        }
        if (Shizuku.isPreV11()) {
            setStatus("Versão antiga do Shizuku sem suporte à API necessária. Atualize o Shizuku.");
            return;
        }
        try {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) bindPrivilegedService();
            else if (Shizuku.shouldShowRequestPermissionRationale()) {
                new AlertDialog.Builder(this)
                    .setTitle("Permissão Shizuku")
                    .setMessage("Conceda a permissão do Mate 9 Performance Engine no Shizuku para continuar.")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Solicitar novamente", (d, w) -> Shizuku.requestPermission(REQUEST_SHIZUKU_PERMISSION))
                    .show();
            } else Shizuku.requestPermission(REQUEST_SHIZUKU_PERMISSION);
        } catch (Throwable t) {
            setStatus("Falha ao consultar Shizuku: " + error(t));
        }
    }

    private void openShizukuManagerOrGuide() {
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage(SHIZUKU_MANAGER);
            if (launch != null) {
                startActivity(launch);
                return;
            }
        } catch (Throwable ignored) {}
        new AlertDialog.Builder(this)
            .setTitle("Shizuku necessário")
            .setMessage("Instale o Shizuku pelo canal oficial. No Android 9, o servidor precisa ser iniciado por ADB usando um computador. Após reiniciar o telefone, será necessário iniciar o servidor novamente. Depois volte e autorize o aplicativo.")
            .setNegativeButton("Fechar", null)
            .setPositiveButton("Página oficial", (d, w) -> {
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(SHIZUKU_DOWNLOAD))); }
                catch (Throwable t) { toast("Não foi possível abrir a página oficial."); }
            })
            .show();
    }

    private void bindPrivilegedService() {
        if (privilegedService != null || serviceBinding) {
            refreshBackendStatus();
            return;
        }
        try {
            serviceBinding = true;
            setStatus("Autorizado. Conectando ao serviço ADB/shell...");
            Shizuku.bindUserService(userServiceArgs, privilegedConnection);
        } catch (Throwable t) {
            serviceBinding = false;
            setStatus("Falha ao iniciar backend Shizuku: " + error(t));
        }
    }

    private void refreshBackendStatus() {
        String value;
        if (!Shizuku.pingBinder()) {
            value = "BACKEND INDISPONÍVEL\\nShizuku não foi iniciado. O aplicativo continua no modo Android comum.";
        } else if (Shizuku.isPreV11()) {
            value = "Shizuku encontrado, mas a API do servidor é antiga demais.";
        } else {
            int uid = -1;
            try {
                if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) uid = Shizuku.getUid();
            } catch (Throwable ignored) {}
            if (uid == 0) value = "Shizuku conectado com UID 0 (root).";
            else if (uid == 2000) value = "Shizuku conectado com UID 2000 (ADB/shell). Não equivale a root.";
            else if (uid >= 0) value = "Shizuku conectado com UID " + uid + ".";
            else value = "Servidor Shizuku ativo. Falta autorizar este aplicativo.";
            if (serviceBinding) value += "\\nConectando serviço...";
            if (privilegedService != null) value += "\\nServiço do motor conectado.";
        }
        if (backendStatus != null) backendStatus.setText(value);
        updateActionButtons();
    }

    private void updateActionButtons() {
        boolean ready = privilegedService != null;
        if (scanButton != null) scanButton.setEnabled(ready);
        boolean appSelected = appSpinner != null && appSpinner.getSelectedItem() != null;
        if (optimizeButton != null) optimizeButton.setEnabled(ready && appSelected);
        if (resetButton != null) resetButton.setEnabled(ready && appSelected);
    }

    private void scanHardwareControls() {
        runRemote("Inventariando CPU cpufreq e GPU devfreq (somente leitura)...",
            IOptimizerService::scanCpuGpuControls);
    }

    private void confirmArtAction(boolean reset) {
        AppEntry entry = appSpinner == null ? null : (AppEntry) appSpinner.getSelectedItem();
        if (entry == null) {
            toast("Selecione um aplicativo de usuário.");
            return;
        }
        String title = reset ? "Restaurar compilação padrão?" : "Otimizar aplicativo?";
        String message = reset
            ? "Solicitar ao Package Manager o retorno de " + entry.label + " ao estado pós-instalação. Os dados pessoais serão preservados."
            : "Solicitar compilação " + entry.label + " com speed-profile. Pode consumir CPU, bateria e armazenamento temporário. Os dados pessoais serão preservados.";
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton(reset ? "Restaurar" : "Otimizar", (d, w) -> {
                if (reset) runRemote("Restaurando compilação de " + entry.label + "...",
                    service -> service.resetPackageOptimization(entry.packageName));
                else runRemote("Otimizando " + entry.label + " com ART speed-profile...",
                    service -> service.optimizePackage(entry.packageName));
            })
            .show();
    }

    private void loadUserApps() {
        List<AppEntry> apps = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Intent intent = new Intent(Intent.ACTION_MAIN, null);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        PackageManager pm = getPackageManager();
        try {
            List<ResolveInfo> activities = pm.queryIntentActivities(intent, 0);
            for (ResolveInfo ri : activities) {
                ApplicationInfo info = ri.activityInfo.applicationInfo;
                if (info == null || info.packageName == null || getPackageName().equals(info.packageName)) continue;
                boolean system = (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                boolean updatedSystem = (info.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
                if (system && !updatedSystem) continue;
                if (!seen.add(info.packageName)) continue;
                apps.add(new AppEntry(String.valueOf(pm.getApplicationLabel(info)), info.packageName));
            }
        } catch (Throwable ignored) {}
        Collections.sort(apps, Comparator.comparing(a -> a.label.toLowerCase(java.util.Locale.ROOT)));
        if (appSpinner != null) {
            ArrayAdapter<AppEntry> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, apps);
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            appSpinner.setAdapter(adapter);
            appSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) { updateActionButtons(); }
                @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { updateActionButtons(); }
            });
        }
        updateActionButtons();
    }

    private interface RemoteCall {
        String call(IOptimizerService service) throws Exception;
    }

    private void runRemote(String progress, RemoteCall call) {
        final IOptimizerService target = privilegedService;
        if (target == null) {
            toast("Conecte e autorize o Shizuku primeiro.");
            return;
        }
        setStatus(progress);
        if (output != null) output.setText(progress);
        new Thread(() -> {
            String result;
            try { result = call.call(target); }
            catch (Throwable t) { result = "FALHA NO BACKEND\\n" + error(t); }
            final String finalResult = result == null ? "Backend retornou resultado vazio." : result;
            runOnUiThread(() -> {
                lastOutput = finalResult;
                if (output != null) output.setText(finalResult);
                setStatus("Operação concluída. Revise o resultado.");
            });
        }, "Mate9-Privileged-Operation").start();
    }

    private void runConsolidatedSuite() {
        if (suiteRunning) {
            toast("A bateria técnica já está em execução.");
            return;
        }
        suiteRunning = true;
        reportD = "";
        reportE = "";
        setStatus("Executando bateria técnica avançada...");
        if (output != null) output.setText("Bateria em andamento...");
        new Thread(() -> {
            StringBuilder failures = new StringBuilder();
            try { reportA = Diagnostics.hardwareReport(this); }
            catch (Throwable t) { failures.append("R1-A: ").append(error(t)).append("\\n"); }
            try { reportB = Diagnostics.cpuReport(this); }
            catch (Throwable t) { failures.append("R1-B: ").append(error(t)).append("\\n"); }
            try { reportC = Diagnostics.systemReport(this); }
            catch (Throwable t) { failures.append("R1-C: ").append(error(t)).append("\\n"); }
            try { reportD = EglDiagnostics.run(); }
            catch (Throwable t) { reportD = "R1-D EGL/OpenGL ES — falha: " + error(t); }
            try { reportE = PerformanceDiagnostics.run(this, message -> runOnUiThread(() -> setStatus(message))); }
            catch (Throwable t) { reportE = "R1-E — falha geral: " + error(t); }
            final String failureText = failures.toString();
            runOnUiThread(() -> {
                suiteRunning = false;
                String all = allReports();
                if (!failureText.isEmpty()) all += "\\nFalhas de coleta básica:\\n" + failureText;
                lastOutput = all;
                if (output != null) output.setText(all);
                setStatus("Bateria técnica concluída.");
            });
        }, "Mate9-Consolidated-Suite").start();
    }

    private String allReports() {
        return "MATE 9 PERFORMANCE ENGINE — RELATÓRIO TÉCNICO\\n\\n" +
            (reportA.isEmpty() ? "R1-A: ainda não coletado.\\n" : reportA + "\\n") +
            (reportB.isEmpty() ? "R1-B: ainda não coletado.\\n" : reportB + "\\n") +
            (reportC.isEmpty() ? "R1-C: ainda não coletado.\\n" : reportC + "\\n") +
            (reportD.isEmpty() ? "R1-D: ainda não executado.\\n" : reportD + "\\n") +
            (reportE.isEmpty() ? "R1-E: ainda não executado.\\n" : reportE);
    }

    private void saveOutput() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TITLE, "Mate9-Performance-Engine-relatorio.txt");
        try { startActivityForResult(intent, CREATE_REPORT_REQUEST); }
        catch (Throwable t) { toast("Não foi possível abrir o seletor de arquivos."); }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != CREATE_REPORT_REQUEST || resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        try (OutputStream stream = getContentResolver().openOutputStream(uri);
             OutputStreamWriter writer = new OutputStreamWriter(stream, "UTF-8")) {
            if (stream == null) throw new IllegalStateException("Não foi possível abrir o destino.");
            writer.write(lastOutput);
            writer.flush();
            toast("TXT salvo.");
        } catch (Throwable t) { toast("Falha ao salvar TXT: " + error(t)); }
    }

    private void copy(String value) {
        if (value == null || value.trim().isEmpty()) return;
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Mate 9 Performance Engine", value));
        toast("Texto copiado.");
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

    private TextView section(String value) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(17);
        t.setTypeface(null, Typeface.BOLD);
        t.setPadding(0, dp(14), 0, dp(7));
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
        p.bottomMargin = dp(10);
        return p;
    }

    private Button addButton(LinearLayout root, String label, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(listener);
        root.addView(b, matchWrap());
        return b;
    }

    private void setStatus(String value) {
        if (backendStatus != null) backendStatus.setText(value);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private String error(Throwable t) {
        return t.getClass().getSimpleName() + ": " + (t.getMessage() == null ? "sem detalhe" : t.getMessage());
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private static final class AppEntry {
        final String label;
        final String packageName;
        AppEntry(String label, String packageName) {
            this.label = label;
            this.packageName = packageName;
        }
        @Override public String toString() {
            return label + " (" + packageName + ")";
        }
    }
}
