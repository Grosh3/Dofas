package com.mikesuvade.dofas.ui.main.managers;

import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.mikesuvade.dofas.R;
import com.mikesuvade.dofas.domain.models.GateValve;
import com.mikesuvade.dofas.domain.models.ValveItem;
import com.mikesuvade.dofas.domain.models.ValveWorkSession;
import com.mikesuvade.dofas.domain.repository.IRepository;
import com.mikesuvade.dofas.ui.list.ListDetailActivity;
import com.mikesuvade.dofas.utils.AppState;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class SessionManager {

    private static final String TAG = "SessionManager";

    private final IRepository repository;
    private final Button btnNewValve;
    private final MainViewModelCallback viewModelCallback;
    private final SessionListener listener;

    public interface MainViewModelCallback {
        void clearCurrentList();
        int getCurrentListSize();
        List<GateValve> getCurrentList();
        void updateCurrentListSize(int size);
        void addToCurrentList(GateValve valve);
        void removeFromCurrentList(GateValve valve);
        void setRecording(boolean recording);
        boolean isInCurrentList(GateValve valve);
        void saveUserSessionToDb(ValveWorkSession session);
    }

    public interface SessionListener {
        void syncAdapterSelection();
        void syncAdapterSelectionWithIds(List<Integer> currentIds); // 🔥 НОВЫЙ МЕТОД
        void updateButtonState();
        void refreshData();
        void launchListDetailActivity(Intent intent);
        void updateTitle(boolean showTitle);
    }

    public SessionManager(IRepository repository,
                          Button btnNewValve,
                          MainViewModelCallback viewModelCallback,
                          SessionListener listener) {
        this.repository = repository;
        this.btnNewValve = btnNewValve;
        this.viewModelCallback = viewModelCallback;
        this.listener = listener;
    }

    public void restoreLastSession() {

        AppState appState = AppState.getInstance();

        if (!appState.hasActiveSession()) {

            listener.syncAdapterSelection();
            listener.updateButtonState();
            return;
        }

        String sessionId = appState.getLastOpenedSessionId();


        new Thread(() -> {
            try {
                // 🔥 1. Проверяем, есть ли сессия в БД
                ValveWorkSession dbSession = repository.getUserWorkSessionById(sessionId);
                boolean sessionExistsInDb = dbSession != null;


                List<GateValve> loadedValves = new ArrayList<>();
                List<Integer> loadedIds = new ArrayList<>();

                if (sessionExistsInDb) {
                    // Сессия в БД есть — грузим items
                    List<ValveItem> items = repository.getUserSessionItemsBySession(sessionId);


                    for (ValveItem item : items) {
                        GateValve valve = item.getGateValveId() < 0
                                ? repository.getUserGateValveById(item.getGateValveId())
                                : repository.getGateValveById(item.getGateValveId());
                        if (valve == null) {
                            valve = repository.getUserGateValveById(item.getGateValveId());
                        }
                        if (valve != null && valve.getIsDeleted() != 1) {
                            loadedValves.add(valve);
                            loadedIds.add(valve.getId());
                        }
                    }
                }

                // 🔥 2. Если в БД пусто — fallback на unsavedListIds
                if (loadedValves.isEmpty() && appState.hasUnsavedList()) {

                    for (Integer id : appState.getUnsavedListIds()) {
                        GateValve valve = id < 0
                                ? repository.getUserGateValveById(id)
                                : repository.getGateValveById(id);
                        if (valve != null && valve.getIsDeleted() != 1) {
                            loadedValves.add(valve);
                            loadedIds.add(id);
                        }
                    }
                }

                // 🔥 3. Если совсем пусто и сессии в БД нет — сбрасываем AppState
                if (loadedValves.isEmpty() && !sessionExistsInDb && !appState.hasUnsavedList()) {

                    AppState.getInstance().clearSession();
                }

                new Handler(Looper.getMainLooper()).post(() -> {
                    viewModelCallback.clearCurrentList();
                    for (GateValve valve : loadedValves) {
                        viewModelCallback.addToCurrentList(valve);
                    }
                    viewModelCallback.updateCurrentListSize(loadedValves.size());

                    listener.syncAdapterSelectionWithIds(loadedIds);
                    listener.updateButtonState();
                });
            } catch (Exception e) {
                Log.e(TAG, "Error restoring session", e);
            }
        }).start();
    }

    public void openSession() {

        String sessionId = AppState.getInstance().getLastOpenedSessionId();

        if (sessionId != null && !sessionId.isEmpty()) {
            Intent intent = new Intent(btnNewValve.getContext(), ListDetailActivity.class);
            intent.putExtra("session_id", sessionId);
            intent.putExtra("use_user_db", true);
            listener.launchListDetailActivity(intent);
        } else {
            Toast.makeText(btnNewValve.getContext(), "Сессия не найдена", Toast.LENGTH_SHORT).show();
        }
    }

    public void openNewList() {
        List<GateValve> currentList = viewModelCallback.getCurrentList();

        if (currentList == null || currentList.isEmpty()) {
            Toast.makeText(btnNewValve.getContext(), "Список пуст", Toast.LENGTH_SHORT).show();
            return;
        }

        // 🔥 sessionId сначала
        String sessionId = "SESSION_" + System.currentTimeMillis();

        // Потом valveIds
        ArrayList<Integer> valveIds = new ArrayList<>();
        for (GateValve v : currentList) {
            valveIds.add(v.getId());
        }

        ValveWorkSession session = new ValveWorkSession();
        session.setSessionId(sessionId);
        session.setEquipmentDescription("Новый список");
        session.setSaveDate(getCurrentDateTime());
        session.setCreatedAt(getCurrentDateTime());
        session.setIsSynced(0);

        AppState.getInstance().setActiveSession(session);
        AppState.getInstance().setHasUnsavedChanges(true);

        Intent intent = new Intent(btnNewValve.getContext(), ListDetailActivity.class);
        intent.putExtra("is_new_session", true);
        intent.putExtra("session_id", sessionId);
        intent.putExtra("use_user_db", true);
        intent.putIntegerArrayListExtra("valve_ids", valveIds);

        listener.launchListDetailActivity(intent);
    }

    public void showCloseListDialog() {
        // Получаем название активного списка
        String name = AppState.getInstance().getLastOpenedSessionName();
        if (name == null || name.isEmpty()) {
            name = "без названия";
        }

        new AlertDialog.Builder(btnNewValve.getContext())
                .setTitle(btnNewValve.getContext().getString(R.string.dialog_close_list_title, name))
                .setPositiveButton(R.string.dialog_close_list_positive, (dialog, which) -> closeCurrentList())
                .setNegativeButton(R.string.dialog_close_list_negative, (dialog, which) -> dialog.dismiss())
                .show();
    }

    public void closeCurrentList() {
        AppState.getInstance().clearSession();
        AppState.getInstance().clearUnsavedListIds(); // 🔥 ДОБАВИТЬ
        viewModelCallback.clearCurrentList();
        viewModelCallback.setRecording(false);
        listener.updateButtonState();
        listener.syncAdapterSelection();
        Toast.makeText(btnNewValve.getContext(), R.string.toast_list_closed, Toast.LENGTH_SHORT).show();
    }

    public void updateButtonState() {

        AppState appState = AppState.getInstance();

        if (appState.hasActiveSession()) {
            btnNewValve.setVisibility(View.VISIBLE);
            String name = appState.getLastOpenedSessionName();
            int size = viewModelCallback.getCurrentListSize();
            btnNewValve.setText(name + " (" + size + ")");
            btnNewValve.setOnClickListener(v -> openSession());
            listener.updateTitle(false); // ← скрываем заголовок
            return;
        }

        if (viewModelCallback.getCurrentListSize() > 0) {
            btnNewValve.setVisibility(View.VISIBLE);
            int size = viewModelCallback.getCurrentListSize();
            btnNewValve.setText("К СПИСКУ (" + size + ")");
            btnNewValve.setOnClickListener(v -> openNewList());
            listener.updateTitle(false); // ← скрываем заголовок
            return;
        }

        btnNewValve.setVisibility(View.GONE);
        listener.updateTitle(true); // ← показываем заголовок
    }
    public void showClearSelectionDialog() {
        new AlertDialog.Builder(btnNewValve.getContext())
                .setTitle(R.string.dialog_clear_selection_title)
                .setPositiveButton(R.string.dialog_clear_selection_positive, (dialog, which) -> clearSelection())
                .setNegativeButton(R.string.dialog_clear_selection_negative, (dialog, which) -> dialog.dismiss())
                .show();
    }

    public void clearSelection() {
        viewModelCallback.clearCurrentList();
        AppState.getInstance().clearUnsavedListIds();
        viewModelCallback.setRecording(false);
        listener.updateButtonState();
        listener.syncAdapterSelection();
        Toast.makeText(btnNewValve.getContext(), R.string.toast_selection_cleared, Toast.LENGTH_SHORT).show();
    }

    private String getCurrentDateTime() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date());
    }
    public void syncAdapterSelection() {


        // Получаем текущий список из ViewModel
        List<GateValve> currentList = viewModelCallback.getCurrentList();
        if (currentList == null) {
            currentList = new ArrayList<>();
        }

        List<Integer> currentIds = new ArrayList<>();
        for (GateValve v : currentList) {
            currentIds.add(v.getId());
        }



        // Передаем в listener
        listener.syncAdapterSelectionWithIds(currentIds);
    }
    public void restoreUnsavedList() {

        AppState appState = AppState.getInstance();

        List<Integer> ids = new ArrayList<>(appState.getUnsavedListIds());


        if (ids.isEmpty()) {

            listener.syncAdapterSelection();
            listener.updateButtonState();
            return;
        }

        new Thread(() -> {
            try {
                List<GateValve> loadedValves = new ArrayList<>();
                List<Integer> loadedIds = new ArrayList<>();

                for (Integer id : ids) {
                    GateValve valve = id < 0
                            ? repository.getUserGateValveById(id)
                            : repository.getGateValveById(id);
                    if (valve != null && valve.getIsDeleted() != 1) {
                        loadedValves.add(valve);
                        loadedIds.add(id);
                    }
                }



                new Handler(Looper.getMainLooper()).post(() -> {
                    viewModelCallback.clearCurrentList();
                    for (GateValve valve : loadedValves) {
                        viewModelCallback.addToCurrentList(valve);
                    }
                    viewModelCallback.updateCurrentListSize(loadedValves.size());

                    listener.syncAdapterSelectionWithIds(loadedIds);
                    listener.updateButtonState();
                });
            } catch (Exception e) {
                Log.e(TAG, "Error restoring unsaved list", e);
            }
        }).start();
    }


}