package com.mikesuvade.dofas.ui.temperature;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.mikesuvade.dofas.MyApp;
import com.mikesuvade.dofas.R;
import com.mikesuvade.dofas.domain.models.Measurement;
import com.mikesuvade.dofas.domain.models.TemperatureResult;
import com.mikesuvade.dofas.domain.repository.IRepository;
import com.mikesuvade.dofas.ui.common.BaseActivity;
import com.mikesuvade.dofas.ui.saved.SavedMeasurementsActivity;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class TemperatureActivity extends BaseActivity {

    private TemperatureViewModel viewModel;
    private TemperatureResultAdapter adapter;

    private EditText etValue;
    private TextView tvUnit;
    private CheckBox cbLineResistance;
    private EditText etLineResistance;
    private RecyclerView rvResults;

    private String mode; // "MV" или "OHM"
    private EditText etColdJunction;
    private View tilColdJunction;
    private TextView tvColdJunctionUnit;
    private View rootLayout;

    private com.google.android.material.textfield.TextInputLayout tilValue;

    // 🔥 ИНВЕРСИЯ
    private boolean isInverseMode = false;
    private MaterialButton btnInverse;
    private View tilLineResistance;
    private ScrollView mainScrollView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            setContentView(R.layout.activity_temperature);
            fixTopPanelPadding();



            mode = getIntent().getStringExtra("MODE");
            if (mode == null) {
                mode = "OHM";
            }



            TextView tvTitle = findViewById(R.id.tvTitle);
            if (tvTitle != null) {
                if ("MV".equals(mode)) {
                    tvTitle.setText("Термопары");
                } else {
                    tvTitle.setText("Термометры");
                }
            }

            IRepository repository = ((MyApp) getApplication()).getRepository();

            viewModel = new ViewModelProvider(
                    this,
                    new ViewModelProvider.Factory() {
                        @NonNull
                        @Override
                        @SuppressWarnings("unchecked")
                        public <T extends androidx.lifecycle.ViewModel> T create(@NonNull Class<T> modelClass) {
                            return (T) new TemperatureViewModel(repository);
                        }
                    }
            ).get(TemperatureViewModel.class);

            initViews();
            setupRecyclerView();
            setupListeners();
            setupObservers();



        } catch (RuntimeException e) {
            Log.e("TemperatureActivity", "ERROR in onCreate", e);
            if (!isFinishing() && !isDestroyed()) {
                Toast.makeText(this, "Ошибка инициализации экрана", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void initViews() {
        etValue = findViewById(R.id.etValue);
        tvUnit = findViewById(R.id.tvUnit);
        cbLineResistance = findViewById(R.id.cbLineResistance);
        etLineResistance = findViewById(R.id.etLineResistance);
        rvResults = findViewById(R.id.rvResults);
        etColdJunction = findViewById(R.id.etColdJunction);
        tilColdJunction = findViewById(R.id.tilColdJunction);
        tvColdJunctionUnit = findViewById(R.id.tvColdJunctionUnit);
        rootLayout = findViewById(R.id.rootLayout);
        mainScrollView = findViewById(R.id.mainScrollView);
        tilValue = findViewById(R.id.tilValue);

        // 🔥 ИНВЕРСИЯ
        btnInverse = findViewById(R.id.btnInverse);
        tilLineResistance = findViewById(R.id.tilLineResistance);

        if ("MV".equals(mode)) {
            tvUnit.setText("мВ");
            cbLineResistance.setVisibility(View.GONE);
            etLineResistance.setVisibility(View.GONE);
            if (tilLineResistance != null) tilLineResistance.setVisibility(View.GONE);

            tilColdJunction.setVisibility(View.VISIBLE);
            tvColdJunctionUnit.setVisibility(View.VISIBLE);
            etColdJunction.setText("");
        } else {
            tvUnit.setText("Ом");
            cbLineResistance.setVisibility(View.VISIBLE);
            etLineResistance.setVisibility(View.VISIBLE);
            if (tilLineResistance != null) tilLineResistance.setVisibility(View.VISIBLE);

            tilColdJunction.setVisibility(View.GONE);
            tvColdJunctionUnit.setVisibility(View.GONE);
            cbLineResistance.setChecked(true);
            etLineResistance.setEnabled(true);
            etLineResistance.setText("");
        }

        findViewById(R.id.btnHelp).setOnClickListener(v -> showHelpDialog());
        findViewById(R.id.btnSavedMeasurements).setOnClickListener(v -> {
            Intent intent = new Intent(this, SavedMeasurementsActivity.class);
            startActivity(intent);
        });

        // 🔥 Скрываем клавиатуру при скролле основного контента
        mainScrollView.setOnScrollChangeListener((v, scrollX, scrollY, oldScrollX, oldScrollY) -> {
            if (scrollY != oldScrollY) {
                hideKeyboard();
            }
        });

        // 🔥 ИНВЕРСИЯ — слушатель
        btnInverse.setOnClickListener(v -> toggleInverseMode());
    }

    // 🔥 ИНВЕРСИЯ — переключение режима
    private void toggleInverseMode() {
        isInverseMode = !isInverseMode;

        if (isInverseMode) {
            // Вход в инверсию
            tvUnit.setText("°C");
            tilValue.setHint(R.string.hint_inverse);
            etValue.setText("");

            tilColdJunction.setVisibility(View.GONE);
            tvColdJunctionUnit.setVisibility(View.GONE);
            cbLineResistance.setVisibility(View.GONE);
            etLineResistance.setVisibility(View.GONE);
            if (tilLineResistance != null) tilLineResistance.setVisibility(View.GONE);

            viewModel.clearResults();
        }  else {
        // Выход из инверсии
        if ("MV".equals(mode)) {
            tvUnit.setText("мВ");
        } else {
            tvUnit.setText("Ом");
        }

        tilValue.setHint(R.string.hint_value_input);
        etValue.setText("");

        if ("MV".equals(mode)) {
            tilColdJunction.setVisibility(View.VISIBLE);
            tvColdJunctionUnit.setVisibility(View.VISIBLE);
        } else {
            cbLineResistance.setVisibility(View.VISIBLE);
            etLineResistance.setVisibility(View.VISIBLE);
            if (tilLineResistance != null) tilLineResistance.setVisibility(View.VISIBLE);
        }

        viewModel.clearResults();
    }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_UP) {
            View focused = getCurrentFocus();

            if (focused instanceof EditText) {
                android.graphics.Rect outRect = new android.graphics.Rect();
                focused.getGlobalVisibleRect(outRect);

                if (!outRect.contains((int) ev.getRawX(), (int) ev.getRawY())) {
                    focused.clearFocus();
                    hideKeyboard();
                }
            } else {
                hideKeyboard();
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm == null) return;

        View view = getCurrentFocus();
        if (view != null) {
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        } else {
            imm.hideSoftInputFromWindow(
                    getWindow().getDecorView().getWindowToken(), 0);
        }
    }

    private void setupRecyclerView() {
        rvResults.setLayoutManager(new LinearLayoutManager(this));

        rvResults.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    hideKeyboard();
                }
            }
        });

        // 🔥 Скрываем клавиатуру при тапе по карточке результата
        rvResults.addOnItemTouchListener(new RecyclerView.SimpleOnItemTouchListener() {
            @Override
            public boolean onInterceptTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    hideKeyboard();
                }
                return false;
            }
        });

        adapter = new TemperatureResultAdapter();
        adapter.setOnSaveClickListener(this::showSaveDialog);
        rvResults.setAdapter(adapter);
    }

    private void setupListeners() {
        etValue.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                calculate();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        etLineResistance.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                calculate();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        cbLineResistance.setOnCheckedChangeListener((buttonView, isChecked) -> {
            etLineResistance.setEnabled(isChecked);
            calculate();
        });

        etColdJunction.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                calculate();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void setupObservers() {
        viewModel.getResults().observe(this, results -> {
            adapter.setItems(results);
        });
    }

    private void calculate() {
        String valueStr = etValue.getText().toString().trim();

        if (valueStr.isEmpty()) {
            viewModel.clearResults();
            return;
        }

        double value = parseDouble(valueStr);

        if (Double.isNaN(value)) {
            viewModel.clearResults();
            return;
        }

        // 🔥 ИНВЕРСИЯ — обратный расчёт
        if (isInverseMode) {
            viewModel.calculateInverse(value, mode);
            return;
        }

        double coldJunctionTemp = -999;
        double lineResistance = 0;

        if ("MV".equals(mode)) {
            String coldStr = etColdJunction.getText().toString().trim();
            if (!coldStr.isEmpty()) {
                double parsedCold = parseDouble(coldStr);
                if (!Double.isNaN(parsedCold)) {
                    coldJunctionTemp = parsedCold;
                }
            }
        }

        if ("OHM".equals(mode) && cbLineResistance.isChecked()) {
            String lineStr = etLineResistance.getText().toString().trim();
            if (!lineStr.isEmpty()) {
                double parsedLine = parseDouble(lineStr);
                if (!Double.isNaN(parsedLine) && parsedLine >= 0) {
                    lineResistance = parsedLine;
                } else {
                    lineResistance = 0;
                }
            }
        }

        viewModel.calculate(value, mode, coldJunctionTemp, lineResistance);
    }

    private double parseDouble(String value) {
        if (value == null || value.isEmpty()) return Double.NaN;
        value = value.replace(',', '.').trim();
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    // ==========================================
    // 💾 СОХРАНЕНИЕ ЗАМЕРА
    // ==========================================

    private void showSaveDialog(TemperatureResult result) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Сохранить замер");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 32, 48, 32);

        final EditText inputDescription = new EditText(this);
        inputDescription.setHint("Описание (необязательно)");
        inputDescription.setInputType(InputType.TYPE_CLASS_TEXT);
        layout.addView(inputDescription);

        TextView info = new TextView(this);
        String infoText = result.getSensorName() + "   " +
                result.getUserValue() + " " + result.getUnit() + " → " +
                String.format(Locale.getDefault(), "%.2f", result.getTemperature()) + " °C";
        info.setText(infoText);
        info.setPadding(0, 24, 0, 0);
        info.setTextSize(14);
        layout.addView(info);

        builder.setView(layout);

        builder.setPositiveButton("Сохранить", (dialog, which) -> {
            String description = inputDescription.getText().toString().trim();
            if (description.isEmpty()) {
                description = result.getSensorName() + " " + result.getUserValue() + result.getUnit();
            }
            saveMeasurement(result, description);
        });

        builder.setNegativeButton("Отмена", (dialog, which) -> dialog.dismiss());
        builder.show();
    }

    private void saveMeasurement(TemperatureResult result, String description) {
        Measurement measurement = new Measurement();
        measurement.setSensorType(result.getSensorName());
        measurement.setInputValue(result.getUserValue());
        measurement.setValue(result.getUserValue());
        measurement.setUnit(result.getUnit());

        double roundedTemperature = Math.round(result.getTemperature() * 100.0) / 100.0;
        measurement.setTemperature(roundedTemperature);
        measurement.setDescription(description);

        if ("мВ".equals(result.getUnit())) {
            measurement.setColdJunctionMv(result.getColdJunctionMv());
            measurement.setLineResistance(0);
        } else {
            double lineResistance = result.getUserValue() - result.getCorrectedValue();
            measurement.setColdJunctionMv(0);
            measurement.setLineResistance(lineResistance > 0 ? lineResistance : 0);
        }

        String currentDate = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());
        String currentDateTime = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date());

        measurement.setMeasurementDate(currentDate);
        measurement.setCreatedAt(currentDateTime);

        new Thread(() -> {
            try {
                long id = ((MyApp) getApplication()).getRepository().insertUserMeasurement(measurement);
                runOnUiThread(() -> {
                    if (id > 0) {
                        Toast.makeText(this, "Замер сохранён!", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Ошибка сохранения", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (android.database.sqlite.SQLiteException e) {
                Log.e("TemperatureActivity", "SQLite error saving measurement", e);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Ошибка БД при сохранении замера", Toast.LENGTH_LONG).show();
                });
            } catch (RuntimeException e) {
                Log.e("TemperatureActivity", "Runtime error saving measurement", e);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Ошибка сохранения замера", Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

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

    private void showHelpDialog() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(R.string.help_title_temperature)
                .setMessage(R.string.help_text_temperature)
                .setPositiveButton("Закрыть", (dialog, which) -> dialog.dismiss())
                .show();
    }


}