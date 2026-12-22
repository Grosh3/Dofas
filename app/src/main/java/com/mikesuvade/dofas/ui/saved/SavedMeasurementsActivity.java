package com.mikesuvade.dofas.ui.saved;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.mikesuvade.dofas.MyApp;
import com.mikesuvade.dofas.R;
import com.mikesuvade.dofas.domain.models.Measurement;
import com.mikesuvade.dofas.ui.common.BaseActivity;

public class SavedMeasurementsActivity extends BaseActivity {

    private SavedMeasurementsViewModel viewModel;
    private SavedMeasurementsAdapter adapter;
    private TextView tvEmpty;
    private RecyclerView rvMeasurements;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_saved_measurements);

        // 🔥 Системные бары + отступ от статус-бара

        fixTopPanelPadding();
        fixRecyclerViewBottomPadding();
        viewModel = new ViewModelProvider(
                this,
                new ViewModelProvider.Factory() {
                    @NonNull
                    @Override
                    @SuppressWarnings("unchecked")
                    public <T extends androidx.lifecycle.ViewModel> T create(@NonNull Class<T> modelClass) {
                        return (T) new SavedMeasurementsViewModel(
                                ((MyApp) getApplication()).getRepository()
                        );
                    }
                }
        ).get(SavedMeasurementsViewModel.class);

        initViews();
        setupRecyclerView();
        setupObservers();

        viewModel.loadMeasurements();
    }

    private void initViews() {
        rvMeasurements = findViewById(R.id.rvSavedMeasurements);
        tvEmpty = findViewById(R.id.tvEmpty);
    }

    private void setupRecyclerView() {
        rvMeasurements.setLayoutManager(new LinearLayoutManager(this));
        adapter = new SavedMeasurementsAdapter();
        adapter.setListener(new SavedMeasurementsAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(Measurement measurement) {

            }

            @Override
            public void onItemLongClick(Measurement measurement) {
                showItemOptionsDialog(measurement);
            }
        });
        rvMeasurements.setAdapter(adapter);
    }

    private void setupObservers() {
        viewModel.getMeasurements().observe(this, measurements -> {
            if (measurements != null && !measurements.isEmpty()) {
                adapter.setItems(measurements);
                rvMeasurements.setVisibility(View.VISIBLE);
                tvEmpty.setVisibility(View.GONE);
            } else {
                rvMeasurements.setVisibility(View.GONE);
                tvEmpty.setVisibility(View.VISIBLE);
            }
        });
    }



    private void showItemOptionsDialog(Measurement measurement) {
        String[] options = {"Переименовать", "Удалить"};

        new AlertDialog.Builder(this)
                .setTitle(measurement.getDescription() != null ? measurement.getDescription() : "Замер")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        showRenameDialog(measurement);
                    } else {
                        showDeleteDialog(measurement);
                    }
                })
                .show();
    }

    private void showRenameDialog(Measurement measurement) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(R.string.saved_measurements_rename_title);

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(measurement.getDescription() != null ? measurement.getDescription() : "");
        input.setSelection(input.getText().length());
        builder.setView(input);

        builder.setPositiveButton(R.string.saved_measurements_rename_positive, (dialog, which) -> {
            String newDescription = input.getText().toString().trim();
            viewModel.renameMeasurement(measurement.getId(), newDescription);
            Toast.makeText(this, R.string.saved_measurements_renamed, Toast.LENGTH_SHORT).show();
        });

        builder.setNegativeButton(R.string.saved_measurements_rename_negative, (dialog, which) -> dialog.dismiss());
        builder.show();
    }

    private void showDeleteDialog(Measurement measurement) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.saved_measurements_delete_title)
                .setMessage(getString(R.string.saved_measurements_delete_message,
                        measurement.getDescription() != null ? measurement.getDescription() : "Замер"))
                .setPositiveButton("Да", (dialog, which) -> {
                    viewModel.deleteMeasurement(measurement.getId());
                    Toast.makeText(this, R.string.saved_measurements_deleted, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Нет", (dialog, which) -> dialog.dismiss())
                .show();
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


    private void fixRecyclerViewBottomPadding() {
        RecyclerView rv = findViewById(R.id.rvSavedMeasurements);
        if (rv == null) return;

        rv.setClipToPadding(false);

        ViewCompat.setOnApplyWindowInsetsListener(rv, (v, insets) -> {
            int navBarHeight = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;
            int extraPadding = (int) (16 * getResources().getDisplayMetrics().density);

            rv.setPadding(
                    rv.getPaddingLeft(),
                    rv.getPaddingTop(),
                    rv.getPaddingRight(),
                    navBarHeight + extraPadding
            );

            return insets;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        new android.os.Handler().postDelayed(() -> {
            if (!isFinishing() && !isDestroyed()) {
                viewModel.loadMeasurements();
            }
        }, 300);
    }
}