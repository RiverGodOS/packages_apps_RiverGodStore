/*
 * RiverGod Store - Страница деталей приложения
 */
package com.rivergod.store;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

public class AppDetailActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_app_detail);

        String name        = getIntent().getStringExtra("name");
        String packageName = getIntent().getStringExtra("package");
        String summary     = getIntent().getStringExtra("summary");
        String description = getIntent().getStringExtra("description");
        String version     = getIntent().getStringExtra("version");
        String repo        = getIntent().getStringExtra("repo");

        TextView tvName    = findViewById(R.id.detail_name);
        TextView tvPkg     = findViewById(R.id.detail_package);
        TextView tvVersion = findViewById(R.id.detail_version);
        TextView tvSummary = findViewById(R.id.detail_summary);
        TextView tvDesc    = findViewById(R.id.detail_description);
        Button   btnInstall= findViewById(R.id.btn_detail_install);
        Button   btnSource = findViewById(R.id.btn_source);

        if (tvName    != null) tvName.setText(name);
        if (tvPkg     != null) tvPkg.setText(packageName);
        if (tvVersion != null) tvVersion.setText("Версия: " + version);
        if (tvSummary != null) tvSummary.setText(summary);
        if (tvDesc    != null) tvDesc.setText(description);

        // Кнопка установки
        if (btnInstall != null) {
            // Проверяем установлено ли
            boolean installed = false;
            try {
                getPackageManager().getPackageInfo(packageName, 0);
                installed = true;
            } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {}

            btnInstall.setText(installed ? "Обновить" : "Установить");
            btnInstall.setOnClickListener(v -> {
                // Запускаем скачивание через StoreActivity
                Intent i = new Intent(this, StoreActivity.class);
                i.putExtra("install_package", packageName);
                startActivity(i);
                finish();
            });
        }

        // Кнопка источника (F-Droid)
        if (btnSource != null) {
            String sourceUrl = "https://f-droid.org/packages/" + packageName;
            btnSource.setOnClickListener(v -> {
                Intent browser = new Intent(Intent.ACTION_VIEW, Uri.parse(sourceUrl));
                startActivity(browser);
            });
        }
    }
}
