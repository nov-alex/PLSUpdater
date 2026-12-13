package com.example.plsupdater;

import android.Manifest;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;

import java.io.File;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public class MainActivity extends AppCompatActivity {
    private static final int REQUEST_WRITE_STORAGE = 1001;
    private static final int MIN_INTERVAL_MINUTES = (int) TimeUnit.MILLISECONDS
            .toMinutes(PeriodicWorkRequest.MIN_PERIODIC_INTERVAL_MILLIS);
    private static final int MAX_INTERVAL_MINUTES = 720;
    private static final int INTERVAL_STEP_MINUTES = 5;
    private static final int COLOR_ERROR = Color.rgb(255, 107, 107);
    private static final int COLOR_ACTIVE = Color.rgb(107, 203, 119);

    private enum PendingAction {NONE, START, SYNC}

    private PrefsManager prefsManager;
    private WorkManager workManager;
    private EditText etUrl;
    private EditText etPath;
    private TextView tvIntervalValue;
    private TextView tvStatus;
    private TextView tvLastSync;
    private Button btnStart;
    private Button btnStop;
    private PendingAction pendingAction = PendingAction.NONE;
    private WorkInfo currentPeriodicInfo = null;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean isManualStatusShowing = false;
    private final SharedPreferences.OnSharedPreferenceChangeListener prefsListener =
            (sharedPreferences, key) -> runOnUiThread(() -> {
                updateLastSync();
                // Обновляем статус фоновой задачи, только если не показывается ручной статус
                if (!isManualStatusShowing) {
                    refreshPeriodicStatusUi();
                }
            });


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefsManager = new PrefsManager(this);
        workManager = WorkManager.getInstance(getApplicationContext());

        etUrl = findViewById(R.id.etUrl);
        etPath = findViewById(R.id.etPath);
        tvIntervalValue = findViewById(R.id.tvIntervalValue);
        tvStatus = findViewById(R.id.tvStatus);
        tvLastSync = findViewById(R.id.tvLastSync);
        btnStart = findViewById(R.id.btnStart);
        btnStop = findViewById(R.id.btnStop);

        etUrl.setText(prefsManager.getPlaylistUrl());
        etPath.setText(prefsManager.getSaveRelativePath());
        int interval = clampInterval(prefsManager.getIntervalMinutes());
        prefsManager.setIntervalMinutes(interval);
        updateIntervalText(interval);
        updateLastSync();

        findViewById(R.id.btnIntervalDown).setOnClickListener(v -> changeInterval(-INTERVAL_STEP_MINUTES));
        findViewById(R.id.btnIntervalUp).setOnClickListener(v -> changeInterval(INTERVAL_STEP_MINUTES));
        btnStart.setOnClickListener(v -> requestAction(PendingAction.START));
        findViewById(R.id.btnSyncNow).setOnClickListener(v -> requestAction(PendingAction.SYNC));
        btnStop.setOnClickListener(v -> stopWork());

        if (prefsManager.isServiceEnabled()) {
            btnStart.setEnabled(false);
            btnStop.setEnabled(true);
            enqueuePeriodicWork(ExistingPeriodicWorkPolicy.KEEP, false);
        } else {
            setInactiveButtons();
            showInactiveStatus();
        }
        observePeriodicWork();

        if (TextUtils.isEmpty(prefsManager.getPlaylistUrl())) {
            etUrl.requestFocus();
        } else {
            findViewById(R.id.btnSyncNow).requestFocus();
        }

        findViewById(R.id.btnBrowseFolder).setOnClickListener(v -> showFolderPickerDialog());
    }

    @Override
    protected void onStart() {
        super.onStart();
        prefsManager.registerChangeListener(prefsListener);
        updateLastSync();
        refreshPeriodicStatusUi();
    }

    @Override
    protected void onStop() {
        super.onStop();
        prefsManager.unregisterChangeListener(prefsListener);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mainHandler.removeCallbacks(resetStatusRunnable);
    }

    private void changeInterval(int delta) {
        int current = clampInterval(prefsManager.getIntervalMinutes());
        int next = Math.max(MIN_INTERVAL_MINUTES,
                Math.min(MAX_INTERVAL_MINUTES, current + delta));
        prefsManager.setIntervalMinutes(next);
        updateIntervalText(next);
        if (prefsManager.isServiceEnabled()) {
            enqueuePeriodicWork(ExistingPeriodicWorkPolicy.UPDATE, false);
        }
    }

    private int clampInterval(int minutes) {
        return Math.max(MIN_INTERVAL_MINUTES, Math.min(MAX_INTERVAL_MINUTES, minutes));
    }

    private void updateIntervalText(int minutes) {
        tvIntervalValue.setText(String.format(Locale.ROOT, "%dч %02dмин",
                minutes / 60, minutes % 60));
    }

    private void requestAction(PendingAction action) {
        if (!validateSettings()) {
            return;
        }
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P
                && ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            pendingAction = action;
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQUEST_WRITE_STORAGE);
            return;
        }
        performAction(action);
    }

    private boolean validateSettings() {
        String url = etUrl.getText().toString().trim();
        String path = etPath.getText().toString().trim();
        String lowerUrl = url.toLowerCase(Locale.ROOT);
        if (!(lowerUrl.startsWith("http://") || lowerUrl.startsWith("https://"))) {
            showError("URL должен начинаться с http:// или https://");
            return false;
        }
        try {
            URI parsed = URI.create(url);
            if (parsed.getHost() == null || parsed.getHost().trim().isEmpty()) {
                showError("Некорректный URL плейлиста");
                return false;
            }
        } catch (IllegalArgumentException exception) {
            showError("Некорректный URL плейлиста");
            return false;
        }
        if (path.isEmpty()) {
            showError("Укажите путь сохранения файла");
            return false;
        }
        return true;
    }

    private void performAction(PendingAction action) {
        cancelManualStatusTimer();
        String url = etUrl.getText().toString().trim();
        String path = etPath.getText().toString().trim();
        if (!url.equals(prefsManager.getPlaylistUrl())
                || !path.equals(prefsManager.getSaveRelativePath())) {
            prefsManager.clearCacheMetadata();
        }
        prefsManager.setPlaylistUrl(url);
        prefsManager.setSaveRelativePath(path);
        prefsManager.setIntervalMinutes(clampInterval(prefsManager.getIntervalMinutes()));

        if (action == PendingAction.START) {
            prefsManager.setServiceEnabled(true);
            prefsManager.setLastError("");
            enqueuePeriodicWork(ExistingPeriodicWorkPolicy.UPDATE, true);
            showStatus("Задача запускается", COLOR_ACTIVE);
        } else if (action == PendingAction.SYNC) {
            if (!NetworkUtils.isNetworkAvailable(this)) {
                isManualStatusShowing = true;
                prefsManager.setLastError("нет подключения к сети");
                showError("Ошибка обновления: нет подключения к сети");
                mainHandler.removeCallbacks(resetStatusRunnable);
                mainHandler.postDelayed(resetStatusRunnable, 3000);
                return;
            }
            OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(FileDownloadWorker.class)
                    .setInputData(new Data.Builder()
                            .putBoolean(FileDownloadWorker.KEY_FORCE_DOWNLOAD, true)
                            .build())
                    .build();
            observeOneTimeWork(request.getId());
            workManager.enqueue(request);
            showStatus("Запущено обновление", COLOR_ACTIVE);
        }
    }

    private void enqueuePeriodicWork(ExistingPeriodicWorkPolicy policy, boolean forceDownload) {
        int interval = clampInterval(prefsManager.getIntervalMinutes());
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
                FileDownloadWorker.class, interval, TimeUnit.MINUTES)
                .setInputData(new Data.Builder()
                        .putBoolean(FileDownloadWorker.KEY_FORCE_DOWNLOAD, forceDownload)
                        .build())
                .setConstraints(networkConstraints())
                .build();
        workManager.enqueueUniquePeriodicWork(
                FileDownloadWorker.UNIQUE_WORK_NAME, policy, request);
    }

    private Constraints networkConstraints() {
        Constraints.Builder builder = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED);
        return builder.build();
    }

    private void stopWork() {
        cancelManualStatusTimer();
        prefsManager.setServiceEnabled(false);
        prefsManager.setLastError("");
        workManager.cancelUniqueWork(FileDownloadWorker.UNIQUE_WORK_NAME);
        btnStart.setEnabled(true);
        btnStop.setEnabled(false);
        showStatus("Задача отменена пользователем", COLOR_ERROR);
    }

    private void observePeriodicWork() {
        LiveData<List<WorkInfo>> liveData =
                workManager.getWorkInfosForUniqueWorkLiveData(FileDownloadWorker.UNIQUE_WORK_NAME);
        liveData.observe(this, workInfos -> {
            if (workInfos != null && !workInfos.isEmpty()) {
                WorkInfo latest = workInfos.get(0);
                for (WorkInfo info : workInfos) {
                    if (info.getState() == WorkInfo.State.RUNNING
                            || info.getState() == WorkInfo.State.ENQUEUED
                            || info.getState() == WorkInfo.State.BLOCKED) {
                        latest = info;
                        break;
                    }
                }
                currentPeriodicInfo = latest;
            } else {
                currentPeriodicInfo = null;
            }
            updateLastSync();
            if (!isManualStatusShowing)
                refreshPeriodicStatusUi();
        });
    }

    private void observeOneTimeWork(UUID id) {
        workManager.getWorkInfoByIdLiveData(id).observe(this, info -> {
            updateLastSync();
            if (info == null) return;

            WorkInfo.State state = info.getState();
            if (state == WorkInfo.State.FAILED) {
                isManualStatusShowing = true;
                String error = prefsManager.getLastError();
                if (!TextUtils.isEmpty(error)) {
                    showError("Задача отменена: " + error);
                } else {
                    showError("Задача отменена: ошибка загрузки");
                }
            } else if (state == WorkInfo.State.SUCCEEDED) {
                isManualStatusShowing = true;
                showStatus("Обновление завершено", COLOR_ACTIVE);
            } else if (state == WorkInfo.State.RUNNING
                    || state == WorkInfo.State.ENQUEUED) {
                cancelManualStatusTimer();
                isManualStatusShowing = true;
                showStatus("Выполняется обновление", COLOR_ACTIVE);
            }

            // Запускаем 3-секундный таймер ТОЛЬКО когда задача окончательно завершилась
            if (state.isFinished()) {
                mainHandler.removeCallbacks(resetStatusRunnable);
                mainHandler.postDelayed(resetStatusRunnable, 3000);
            }
        });
    }

    private void cancelManualStatusTimer() {
        isManualStatusShowing = false;
        mainHandler.removeCallbacks(resetStatusRunnable);
    }

    private final Runnable resetStatusRunnable = () -> {
        isManualStatusShowing = false;
        if (!isFinishing() && !isDestroyed()) {
            refreshPeriodicStatusUi();
        }
    };

    private void updateLastSync() {
        String lastDownload = prefsManager.getLastDownloadTime();
        tvLastSync.setText(TextUtils.isEmpty(lastDownload)
                ? "Последнее обновление: никогда"
                : "Последнее обновление: " + lastDownload);
    }

    private void showInactiveStatus() {
        String error = prefsManager.getLastError();
        if (!TextUtils.isEmpty(error)) {
            showError("Задача отменена: " + error);
        } else {
            showStatus("Статус: не запущено (укажите настройки и нажмите Старт)",
                    Color.rgb(224, 224, 224));
        }
    }

    private void setActiveButtons() {
        if (btnStart.hasFocus()) {
            btnStop.requestFocus();
        }
        btnStart.setEnabled(false);
        btnStop.setEnabled(true);
    }

    private void setInactiveButtons() {
        btnStart.setEnabled(true);
        btnStop.setEnabled(false);
    }

    private void showError(String message) {
        showStatus(message, COLOR_ERROR);
    }

    private void showStatus(String message, int color) {
        tvStatus.setText(message);
        tvStatus.setTextColor(color);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_WRITE_STORAGE) return;
        PendingAction action = pendingAction;
        pendingAction = PendingAction.NONE;
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            if (action != PendingAction.NONE) performAction(action);
        } else {
            prefsManager.setLastError("нет разрешения на запись");
            showError("Задача отменена: нет разрешения на запись");
        }
    }

    private void refreshPeriodicStatusUi() {

        if (currentPeriodicInfo == null || !prefsManager.isServiceEnabled()) {
            setInactiveButtons();
            showInactiveStatus();
            return;
        }

        setActiveButtons();
        String error = prefsManager.getLastError();
        if (currentPeriodicInfo.getState() == WorkInfo.State.RUNNING) {
            showStatus("Выполняется обновление...", COLOR_ACTIVE);
        } else {
            long nextRunMillis = currentPeriodicInfo.getNextScheduleTimeMillis();
            String status = "Задача активна";
            if (currentPeriodicInfo.getState() == WorkInfo.State.ENQUEUED && nextRunMillis > 0 && nextRunMillis != Long.MAX_VALUE) {
                String nextTime = new java.text.SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                        .format(new java.util.Date(nextRunMillis));
                status += " (повтор " + nextTime + ")";
            }
            if (!TextUtils.isEmpty(error)) {
                status += System.lineSeparator() + error;
            }
            showStatus(status, COLOR_ACTIVE);
        }
    }

    private void showFolderPickerDialog() {
        // 1. Извлекаем текущее имя файла из поля etPath (по умолчанию playlist.m3u)
        String currentText = etPath.getText().toString().trim().replace('\\', '/');
        String fileName = "playlist.m3u";
        if (!currentText.isEmpty()) {
            int lastSlash = currentText.lastIndexOf('/');
            String candidate = (lastSlash >= 0) ? currentText.substring(lastSlash + 1) : currentText;
            if (!candidate.trim().isEmpty()) {
                fileName = candidate.trim();
            }
        }
        final String targetFileName = fileName;

        // 2. Собираем список доступных подпапок внутри Download
        java.util.List<String> folders = new java.util.ArrayList<>();
        folders.add("Корень Download (/Download)");

        File downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(
                android.os.Environment.DIRECTORY_DOWNLOADS);
        if (downloadsDir != null && downloadsDir.exists() && downloadsDir.isDirectory()) {
            File[] files = downloadsDir.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isDirectory() && !file.getName().startsWith(".")) {
                        folders.add(file.getName());
                    }
                }
            }
        }
        // Добавляем популярные варианты, если их ещё нет
        if (!folders.contains("Playlist")) folders.add("Playlist");
        if (!folders.contains("IPTV")) folders.add("IPTV");

        String[] items = folders.toArray(new String[0]);

        // 3. Показываем D-pad дружелюбный диалог выбора
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Выберите папку внутри Download")
                .setItems(items, (dialog, which) -> {
                    if (which == 0) {
                        etPath.setText(targetFileName);
                    } else {
                        etPath.setText(items[which] + "/" + targetFileName);
                    }
                })
                .setNeutralButton("Новая папка...", (dialog, which) ->
                        showCreateFolderDialog(targetFileName))
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showCreateFolderDialog(String targetFileName) {
        final EditText input = new EditText(this);
        input.setHint("Например: TV");
        input.setHintTextColor(Color.rgb(136, 136, 136));
        input.setSingleLine(true);

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Имя новой папки")
                .setView(input)
                .setPositiveButton("OK", (dialog, which) -> {
                    String folderName = input.getText().toString().trim()
                            .replace("/", "").replace("\\", "").replace("..", "");
                    if (!folderName.isEmpty()) {
                        etPath.setText(folderName + "/" + targetFileName);
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }


}
