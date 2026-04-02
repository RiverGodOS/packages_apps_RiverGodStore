/*
 * RiverGod OS - RiverGod Store
 * Свой магазин приложений — замена Play Store
 * Поддерживает F-Droid репозитории + собственный репо RiverGod
 */

package com.rivergod.store;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

public class StoreActivity extends Activity {

    // Репозитории по умолчанию
    private static final String[] DEFAULT_REPOS = {
        "https://f-droid.org/repo",
        "https://f-droid.org/archive",
        "https://store.rivergod.os/repo",   // будущий официальный repo
    };

    private LinearLayout mAppList;
    private EditText mSearchBar;
    private ProgressBar mProgress;
    private TextView mStatusText;
    private Handler mHandler = new Handler(Looper.getMainLooper());

    private List<AppEntry> mAllApps = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_store);

        mAppList   = findViewById(R.id.app_list);
        mSearchBar = findViewById(R.id.search_bar);
        mProgress  = findViewById(R.id.progress);
        mStatusText = findViewById(R.id.status_text);

        setupSearch();
        setupTabs();
        loadRepos();
    }

    private void setupTabs() {
        // Табы: Главная | Категории | Обновления | Установленные
        View tabHome     = findViewById(R.id.tab_home);
        View tabUpdates  = findViewById(R.id.tab_updates);
        View tabInstalled = findViewById(R.id.tab_installed);

        if (tabHome != null) tabHome.setOnClickListener(v -> showHome());
        if (tabUpdates != null) tabUpdates.setOnClickListener(v -> showUpdates());
        if (tabInstalled != null) tabInstalled.setOnClickListener(v -> showInstalled());
    }

    private void setupSearch() {
        if (mSearchBar == null) return;
        mSearchBar.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable s) {}
            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                filterApps(s.toString().toLowerCase());
            }
        });
    }

    // ── Загрузка репозиториев ─────────────────────────────────────────────────

    private void loadRepos() {
        mProgress.setVisibility(View.VISIBLE);
        mStatusText.setText("Загрузка репозиториев...");
        mAllApps.clear();

        new Thread(() -> {
            for (String repoUrl : DEFAULT_REPOS) {
                try {
                    runOnUiThread(() -> mStatusText.setText("Загружаю: " + repoUrl));
                    List<AppEntry> apps = fetchRepo(repoUrl);
                    mAllApps.addAll(apps);
                    runOnUiThread(() -> mStatusText.setText("Загружено: " + mAllApps.size() + " приложений"));
                } catch (Exception e) {
                    runOnUiThread(() -> mStatusText.setText("Ошибка репо: " + repoUrl));
                }
            }
            runOnUiThread(() -> {
                mProgress.setVisibility(View.GONE);
                mStatusText.setText("Готово: " + mAllApps.size() + " приложений");
                renderApps(mAllApps);
            });
        }).start();
    }

    private List<AppEntry> fetchRepo(String repoUrl) throws Exception {
        List<AppEntry> result = new ArrayList<>();
        String indexUrl = repoUrl + "/index-v1.json";

        HttpURLConnection conn = (HttpURLConnection) new URL(indexUrl).openConnection();
        conn.setConnectTimeout(10_000);
        conn.setReadTimeout(30_000);
        conn.connect();

        if (conn.getResponseCode() != 200) {
            throw new Exception("HTTP " + conn.getResponseCode());
        }

        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
        }
        conn.disconnect();

        JSONObject root = new JSONObject(sb.toString());
        JSONArray apps = root.optJSONArray("apps");
        if (apps == null) return result;

        for (int i = 0; i < apps.length(); i++) {
            JSONObject app = apps.getJSONObject(i);
            AppEntry entry = new AppEntry();
            entry.packageName  = app.optString("packageName");
            entry.name         = app.optString("name");
            entry.summary      = app.optString("summary");
            entry.description  = app.optString("description");
            entry.categories   = app.optString("categories");
            entry.repoUrl      = repoUrl;

            // Получаем последнюю версию
            JSONArray packages = root.optJSONArray("packages");
            // (упрощённо — берём первый пакет)
            entry.version      = app.optString("suggestedVersionName");
            entry.versionCode  = app.optInt("suggestedVersionCode");

            if (!entry.packageName.isEmpty() && !entry.name.isEmpty()) {
                result.add(entry);
            }
        }
        return result;
    }

    // ── Рендеринг приложений ──────────────────────────────────────────────────

    private void renderApps(List<AppEntry> apps) {
        mAppList.removeAllViews();
        int shown = Math.min(apps.size(), 50); // показываем первые 50
        for (int i = 0; i < shown; i++) {
            addAppCard(apps.get(i));
        }
        if (apps.size() > 50) {
            TextView more = new TextView(this);
            more.setText("... и ещё " + (apps.size() - 50) + " приложений. Используй поиск.");
            more.setTextColor(0xFF8B949E);
            more.setPadding(16, 8, 16, 8);
            mAppList.addView(more);
        }
    }

    private void addAppCard(AppEntry app) {
        View card = getLayoutInflater().inflate(R.layout.store_app_card, mAppList, false);

        TextView name    = card.findViewById(R.id.card_name);
        TextView summary = card.findViewById(R.id.card_summary);
        TextView version = card.findViewById(R.id.card_version);
        TextView pkg     = card.findViewById(R.id.card_package);
        View installBtn  = card.findViewById(R.id.btn_install);
        View detailBtn   = card.findViewById(R.id.btn_detail);

        if (name != null) name.setText(app.name);
        if (summary != null) summary.setText(app.summary);
        if (version != null) version.setText("v" + app.version);
        if (pkg != null) pkg.setText(app.packageName);

        // Проверяем установлено ли
        boolean installed = isInstalled(app.packageName);
        if (installBtn != null) {
            TextView btnText = installBtn.findViewById(R.id.btn_text);
            if (btnText != null) btnText.setText(installed ? "Обновить" : "Установить");
            installBtn.setOnClickListener(v -> downloadAndInstall(app));
        }

        if (detailBtn != null) {
            detailBtn.setOnClickListener(v -> showAppDetail(app));
        }

        mAppList.addView(card);
    }

    private void filterApps(String query) {
        if (query.isEmpty()) {
            renderApps(mAllApps);
            return;
        }
        List<AppEntry> filtered = new ArrayList<>();
        for (AppEntry app : mAllApps) {
            if (app.name.toLowerCase().contains(query)
             || app.packageName.toLowerCase().contains(query)
             || app.summary.toLowerCase().contains(query)) {
                filtered.add(app);
            }
        }
        renderApps(filtered);
        mStatusText.setText("Найдено: " + filtered.size());
    }

    // ── Скачивание и установка ────────────────────────────────────────────────

    private void downloadAndInstall(AppEntry app) {
        mStatusText.setText("Скачиваю: " + app.name + "...");
        mProgress.setVisibility(View.VISIBLE);
        mProgress.setIndeterminate(true);

        new Thread(() -> {
            try {
                // URL APK: repoUrl/packageName_versionCode.apk
                String apkUrl = app.repoUrl + "/" + app.packageName + "_" + app.versionCode + ".apk";
                File apkFile = new File(getCacheDir(), app.packageName + ".apk");

                HttpURLConnection conn = (HttpURLConnection) new URL(apkUrl).openConnection();
                conn.connect();
                int total = conn.getContentLength();

                try (InputStream in = conn.getInputStream();
                     FileOutputStream out = new FileOutputStream(apkFile)) {
                    byte[] buf = new byte[65536];
                    int read, downloaded = 0;
                    while ((read = in.read(buf)) != -1) {
                        out.write(buf, 0, read);
                        downloaded += read;
                        if (total > 0) {
                            final int pct = downloaded * 100 / total;
                            runOnUiThread(() -> {
                                mProgress.setIndeterminate(false);
                                mProgress.setProgress(pct);
                                mStatusText.setText("Скачиваю: " + pct + "%");
                            });
                        }
                    }
                }

                conn.disconnect();

                // Запускаем наш установщик
                runOnUiThread(() -> {
                    mProgress.setVisibility(View.GONE);
                    mStatusText.setText("Запускаю установщик...");

                    Intent intent = new Intent(Intent.ACTION_VIEW);
                    intent.setDataAndType(
                        Uri.fromFile(apkFile),
                        "application/vnd.android.package-archive"
                    );
                    intent.setClass(this, com.rivergod.installer.InstallerActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    mProgress.setVisibility(View.GONE);
                    mStatusText.setText("Ошибка: " + e.getMessage());
                });
            }
        }).start();
    }

    private void showAppDetail(AppEntry app) {
        Intent intent = new Intent(this, AppDetailActivity.class);
        intent.putExtra("package", app.packageName);
        intent.putExtra("name", app.name);
        intent.putExtra("summary", app.summary);
        intent.putExtra("description", app.description);
        intent.putExtra("version", app.version);
        intent.putExtra("repo", app.repoUrl);
        startActivity(intent);
    }

    // ── Вкладки ───────────────────────────────────────────────────────────────

    private void showHome() {
        mSearchBar.setText("");
        renderApps(mAllApps);
    }

    private void showUpdates() {
        mStatusText.setText("Проверка обновлений...");
        // TODO: сравниваем версии установленных с репо
    }

    private void showInstalled() {
        List<AppEntry> installed = new ArrayList<>();
        for (AppEntry app : mAllApps) {
            if (isInstalled(app.packageName)) installed.add(app);
        }
        renderApps(installed);
        mStatusText.setText("Установлено из Store: " + installed.size());
    }

    private boolean isInstalled(String packageName) {
        try {
            getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    // ── Модель ────────────────────────────────────────────────────────────────

    public static class AppEntry {
        public String packageName;
        public String name;
        public String summary;
        public String description;
        public String categories;
        public String version;
        public int versionCode;
        public String repoUrl;
    }
}
