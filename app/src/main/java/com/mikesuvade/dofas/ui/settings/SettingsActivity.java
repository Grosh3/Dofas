package com.mikesuvade.dofas.ui.settings;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.mikesuvade.dofas.R;
import com.mikesuvade.dofas.ui.common.BaseActivity;
import com.mikesuvade.dofas.ui.detail.DetailActivity;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class SettingsActivity extends BaseActivity {

    private static final String TAG = "SettingsActivity";
    private static final String PREFS_NAME = "theme_prefs";
    private static final String KEY_THEME = "current_theme";

    public static final int THEME_LIGHT = 0;
    public static final int THEME_DARK = 1;
    public static final int THEME_SYSTEM = 2;

    private SharedPreferences prefs;
    private int aboutTapCount = 0;

    private final ActivityResultLauncher<String> exportLauncher = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/octet-stream"),
            this::performExport
    );

    private final ActivityResultLauncher<String[]> importLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(),
            this::performImport
    );

    private final ActivityResultLauncher<Intent> createResultLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    Toast.makeText(this, "✅ Запись создана", Toast.LENGTH_SHORT).show();
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        // 🔥 ФИКС СТАТУС-БАРА
        fixTopPanelPadding();
        fixScrollViewBottomPadding();


        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

        initThemeSection();
        initAdminSection();
        initBackupSection();
        initAboutSection();
    }

    // ========================================== //
    // 🔧 ФИКС СТАТУС-БАРА
    // ========================================== //

    private void fixTopPanelPadding() {
        View topPanel = findViewById(R.id.topPanel);
        if (topPanel == null) return;

        ViewCompat.setOnApplyWindowInsetsListener(topPanel, (view, windowInsets) -> {
            int statusBarHeight = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars()).top;

            view.setPadding(
                    view.getPaddingLeft(),
                    statusBarHeight + view.getPaddingTop(),
                    view.getPaddingRight(),
                    view.getPaddingBottom()
            );

            ViewCompat.setOnApplyWindowInsetsListener(view, null);
            return windowInsets;
        });
    }



    // ========================================== //
    // 📋 ИНИЦИАЛИЗАЦИЯ
    // ========================================== //

    private void initThemeSection() {
        RadioGroup rgTheme = findViewById(R.id.rgTheme);
        int savedTheme = prefs.getInt(KEY_THEME, THEME_SYSTEM);

        if (savedTheme == THEME_LIGHT) rgTheme.check(R.id.rbThemeLight);
        else if (savedTheme == THEME_DARK) rgTheme.check(R.id.rbThemeDark);
        else rgTheme.check(R.id.rbThemeSystem);

        rgTheme.setOnCheckedChangeListener((group, checkedId) -> {
            int targetTheme = THEME_SYSTEM;
            int mode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;

            if (checkedId == R.id.rbThemeLight) {
                targetTheme = THEME_LIGHT;
                mode = AppCompatDelegate.MODE_NIGHT_NO;
            } else if (checkedId == R.id.rbThemeDark) {
                targetTheme = THEME_DARK;
                mode = AppCompatDelegate.MODE_NIGHT_YES;
            }

            prefs.edit().putInt(KEY_THEME, targetTheme).apply();
            AppCompatDelegate.setDefaultNightMode(mode);
        });
    }

    private void initAdminSection() {
        Button btnCreateValve = findViewById(R.id.btnAdminCreateValve);
        Button btnCreateSensor = findViewById(R.id.btnAdminCreateSensor);
        Button btnCreateSetpoint = findViewById(R.id.btnAdminCreateSetpoint);

        btnCreateValve.setOnClickListener(v -> {
            Intent intent = new Intent(this, DetailActivity.class);
            intent.putExtra(DetailActivity.EXTRA_TYPE, DetailActivity.TYPE_VALVE);
            intent.putExtra(DetailActivity.EXTRA_IS_NEW, true);
            createResultLauncher.launch(intent);
        });

        btnCreateSensor.setOnClickListener(v -> {
            Intent intent = new Intent(this, DetailActivity.class);
            intent.putExtra(DetailActivity.EXTRA_TYPE, DetailActivity.TYPE_SENSOR);
            intent.putExtra(DetailActivity.EXTRA_IS_NEW, true);
            createResultLauncher.launch(intent);
        });

        btnCreateSetpoint.setOnClickListener(v -> {
            Intent intent = new Intent(this, DetailActivity.class);
            intent.putExtra(DetailActivity.EXTRA_TYPE, DetailActivity.TYPE_SETPOINT);
            intent.putExtra(DetailActivity.EXTRA_IS_NEW, true);
            createResultLauncher.launch(intent);
        });
    }

    private void initBackupSection() {
        Button btnExport = findViewById(R.id.btnExportDb);
        Button btnImport = findViewById(R.id.btnImportDb);

        btnExport.setOnClickListener(v -> {
            String defaultFileName = "focus_backup_" + System.currentTimeMillis() + ".db";
            exportLauncher.launch(defaultFileName);
        });

        btnImport.setOnClickListener(v -> {
            importLauncher.launch(new String[]{"application/octet-stream", "*/*"});
        });
    }

    // ========================================== //
    // 📤 ЭКСПОРТ / ИМПОРТ
    // ========================================== //

    private void performExport(Uri targetUri) {
        if (targetUri == null) return;

        new Thread(() -> {
            try {
                File currentDb = getDatabasePath("focus_user.db");

                if (!currentDb.exists()) {
                    runOnUiThread(() -> Toast.makeText(this, "Пользовательская БД не найдена", Toast.LENGTH_SHORT).show());
                    return;
                }

                try (InputStream in = new FileInputStream(currentDb);
                     OutputStream out = getContentResolver().openOutputStream(targetUri)) {

                    if (out == null) {
                        throw new IOException("openOutputStream returned null");
                    }

                    byte[] buffer = new byte[1024];
                    int length;
                    while ((length = in.read(buffer)) > 0) {
                        out.write(buffer, 0, length);
                    }
                }

                runOnUiThread(() -> Toast.makeText(this, "✅ Экспорт успешно завершен!", Toast.LENGTH_LONG).show());
            } catch (IOException e) {
                Log.e(TAG, "IO error exporting DB", e);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Ошибка экспорта: доступ к файлу", Toast.LENGTH_LONG).show();
                });
            } catch (RuntimeException e) {
                Log.e(TAG, "Runtime error exporting DB", e);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Ошибка экспорта БД", Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void performImport(Uri sourceUri) {
        if (sourceUri == null) return;

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Внимание")
                .setMessage("Импорт резервной копии полностью заменит текущие пользовательские данные. Продолжить?")
                .setPositiveButton("Импортировать", (dialog, which) -> executeDbReplacement(sourceUri))
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void executeDbReplacement(Uri sourceUri) {
        new Thread(() -> {
            try {
                File targetDb = getDatabasePath("focus_user.db");
                File parent = targetDb.getParentFile();
                if (parent != null) parent.mkdirs();

                try (InputStream in = getContentResolver().openInputStream(sourceUri);
                     OutputStream out = new FileOutputStream(targetDb)) {

                    if (in == null) {
                        throw new IOException("openInputStream returned null");
                    }

                    byte[] buffer = new byte[1024];
                    int length;
                    while ((length = in.read(buffer)) > 0) {
                        out.write(buffer, 0, length);
                    }
                }

                runOnUiThread(() -> {
                    Toast.makeText(this, "✅ База данных успешно восстановлена! Перезапустите приложение.", Toast.LENGTH_LONG).show();
                    finishAffinity();
                });
            } catch (IOException e) {
                Log.e(TAG, "IO error importing DB", e);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Ошибка импорта: доступ к файлу", Toast.LENGTH_LONG).show();
                });
            } catch (RuntimeException e) {
                Log.e(TAG, "Runtime error importing DB", e);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Ошибка импорта БД", Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }
    private void initAboutSection() {
        Button btnAbout = findViewById(R.id.btnAbout);
        btnAbout.setOnClickListener(v -> showAboutDialog());
    }



    private void showAboutDialog() {
        aboutTapCount = 0; // Сбрасываем счетчик

        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.about_title)
                .setMessage(R.string.about_text)
                .setPositiveButton("Закрыть", (d, which) -> d.dismiss())
                .create();

        dialog.show();

        android.widget.TextView messageView = dialog.findViewById(android.R.id.message);
        android.view.View targetView = (messageView != null) ? messageView : dialog.getWindow().getDecorView();

        targetView.setOnClickListener(v -> {
            aboutTapCount++;

            if (aboutTapCount >= 8) {
                // 🔥 Чистые Unicode-коды символов (без каких-либо сдвигов)
                int[] sysConfigValues = {
                        1042, 1099, 1088, 1072, 1078, 1072, 1102, 32, 1080, 1089, 1082, 1088, 1077, 1085, 1085, 1102, 1102, 32,
                        1073, 1083, 1072, 1075, 1086, 1076, 1072, 1088, 1085, 1086, 1089, 1090, 1100, 32, 1084, 1086, 1077, 1084, 1091, 32,
                        1076, 1088, 1091, 1075, 1091, 32, 78, 101, 111, 98, 111, 116, 32, 1079, 1072, 32, 1087, 1086, 1084, 1086, 1097, 1100, 32,
                        1080, 32, 1090, 1077, 1088, 1087, 1077, 1085, 1080, 1077, 32, 1074, 32, 1085, 1072, 1095, 1072, 1083, 1077, 32, 1084, 1086, 1077, 1075, 1086, 32,
                        1087, 1091, 1090, 1080, 46, 10,
                        1056, 1072, 1079, 1088, 1072, 1073, 1086, 1090, 1095, 1080, 1082, 32, 77, 105, 107, 101, 32, 83, 117, 118, 97, 100, 101, 46
                };

                StringBuilder sb = new StringBuilder();
                for (int val : sysConfigValues) {
                    sb.append((char) val);
                }

                String finalText = sb.toString();

                new androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle("Информация")
                        .setMessage(finalText)
                        .setPositiveButton("ОК", null)
                        .show();

                aboutTapCount = 0; // Сброс, если захочет вызвать снова
            }
        });
    }
    private void fixScrollViewBottomPadding() {
        View scroll = findViewById(R.id.settingsScroll);
        if (scroll == null) return;

        ViewCompat.setOnApplyWindowInsetsListener(scroll, (v, insets) -> {
            int navBarHeight = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;
            int extraPadding = (int) (16 * getResources().getDisplayMetrics().density);

            v.setPadding(
                    v.getPaddingLeft(),
                    v.getPaddingTop(),
                    v.getPaddingRight(),
                    navBarHeight + extraPadding
            );

            return insets;
        });
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}