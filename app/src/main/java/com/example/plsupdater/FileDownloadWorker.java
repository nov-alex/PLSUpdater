package com.example.plsupdater;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.PowerManager;
import android.provider.MediaStore;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class FileDownloadWorker extends Worker {
    public static final String KEY_FORCE_DOWNLOAD = "force_download";
    public static final String UNIQUE_WORK_NAME = "pls_periodic_download";

    private static final int CONNECTION_TIMEOUT_MS = 5_000;
    private static final int READ_TIMEOUT_MS = 5_000;
    private static final int BUFFER_SIZE = 8 * 1024;

    private final PrefsManager prefs;

    public FileDownloadWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
        prefs = new PrefsManager(context);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        boolean forceDownload = getInputData().getBoolean(KEY_FORCE_DOWNLOAD, false);
        HttpURLConnection connection = null;

        // Если это фоновый запуск и приставка спит — не выполняем
        if (!forceDownload && isDeviceSleeping(context)) {
            // Возвращаем success(), чтобы PeriodicWorkRequest просто ждал следующий интервал по расписанию
            return Result.success();
        }

        try {
            if (!NetworkUtils.isNetworkAvailable(getApplicationContext())) {
                return retry("Нет подключения к сети", forceDownload);
            }

            String playlistUrl = prefs.getPlaylistUrl();
            if (playlistUrl.trim().isEmpty()) {
                return fail("URL плейлиста не задана", forceDownload);
            }

            DownloadTarget target = createTarget(prefs.getSaveRelativePath());
            boolean targetExists = target.exists(getApplicationContext());

            connection = (HttpURLConnection) new URL(playlistUrl).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(CONNECTION_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setInstanceFollowRedirects(true);

            if (!forceDownload && targetExists) {
                setConditionalHeader(connection, "If-None-Match", prefs.getEtag());
                setConditionalHeader(connection, "If-Modified-Since", prefs.getLastModified());
            }

            int responseCode = connection.getResponseCode();

            if (!forceDownload && targetExists && responseCode == HttpURLConnection.HTTP_NOT_MODIFIED) {
                connection.disconnect();
                connection = null;
                markDownloadSuccessful();
                return Result.success();
            }

            if (responseCode != HttpURLConnection.HTTP_OK) {
                return retry("Ошибка HTTP: код " + responseCode, forceDownload);
            }

            String responseEtag = emptyIfNull(connection.getHeaderField("ETag"));
            String responseLastModified = emptyIfNull(connection.getHeaderField("Last-Modified"));
            long responseContentLength = connection.getContentLengthLong();

            if (!forceDownload && targetExists
                    && responseMetadataMatches(responseEtag, responseLastModified, responseContentLength)) {
                connection.disconnect();
                connection = null;
                markDownloadSuccessful();
                return Result.success();
            }

            try (InputStream input = new BufferedInputStream(connection.getInputStream())) {
                target.write(getApplicationContext(), input);
            }

            prefs.setEtag(responseEtag);
            prefs.setLastModified(responseLastModified);
            prefs.setContentLength(responseContentLength);
            markDownloadSuccessful();
            return Result.success();
        } catch (Exception exception) {
            String message = exception.getMessage();
            if (message == null || message.trim().isEmpty()) {
                message = exception.getClass().getSimpleName();
            }
            return retry("Ошибка загрузки: " + message, forceDownload);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private void setConditionalHeader(HttpURLConnection connection, String header, String value) {
        if (value != null && !value.trim().isEmpty()) {
            connection.setRequestProperty(header, value);
        }
    }

    private boolean responseMetadataMatches(String etag, String lastModified, long contentLength) {
        boolean hasAnyHeader = !etag.isEmpty() || !lastModified.isEmpty() || contentLength >= 0;
        if (!hasAnyHeader) {
            return false;
        }
        if (!etag.isEmpty() && !etag.equals(prefs.getEtag())) {
            return false;
        }
        if (!lastModified.isEmpty() && !lastModified.equals(prefs.getLastModified())) {
            return false;
        }
        return contentLength < 0 || contentLength == prefs.getContentLength();
    }

    private void markDownloadSuccessful() {
        String timestamp = new SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault())
                .format(new Date());
        prefs.setLastDownloadTime(timestamp);
        prefs.setLastError("");
    }

    private Result fail(String error, boolean isForceDownload) {
        prefs.setLastError(error);
        // Останавливаем фоновый сервис только если упала сама периодическая задача
        if (!isForceDownload) {
            prefs.setServiceEnabled(false);
            WorkManager.getInstance(getApplicationContext()).cancelUniqueWork(UNIQUE_WORK_NAME);
        }
        return Result.failure();
    }

    private Result retry(String error, boolean isForceDownload) {
        prefs.setLastError(error);
        if (isForceDownload) {
            return Result.failure();
        }
        // Result.retry() для быстрого повтора (через 30 сек и далее по нарастающей)
        // Result.success(), если нужно ждать строго полный интервал пользователя
        return Result.success();
    }

    private static String emptyIfNull(String value) {
        return value == null ? "" : value;
    }

    private boolean isDeviceSleeping(Context context) {
        PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        if (powerManager == null) {
            return false;
        }

        // 1. Проверка глубокого сна (Doze Mode, API 23+)
        boolean isDoze = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            isDoze = powerManager.isDeviceIdleMode();
        }

        // 2. Проверка выключенного экрана / режима ожидания ТВ (API 20+)
        boolean isScreenOff = !powerManager.isInteractive();

        return isDoze || isScreenOff;
    }

    private record DownloadTarget(String relativePath, String displayName) {

        static DownloadTarget fromPreference(String configuredPath) throws IOException {
            String value = configuredPath == null ? "" : configuredPath.trim().replace('\\', '/');
            while (value.startsWith("/")) {
                value = value.substring(1);
            }
            String[] parts = value.split("/");
            StringBuilder subdirectory = new StringBuilder();
            String fileName = getFileName(parts, subdirectory);
            String relative = Environment.DIRECTORY_DOWNLOADS + "/";
            //noinspection SizeReplaceableByIsEmpty    API 24–34
            if (subdirectory.length() > 0) {
                relative += subdirectory + "/";
            }
            return new DownloadTarget(relative, fileName);
        }

        @NonNull
        private static String getFileName(String[] parts, StringBuilder subdirectory) throws IOException {
            String fileName = "";
            for (int i = 0; i < parts.length; i++) {
                String part = parts[i].trim();
                if (part.isEmpty() || ".".equals(part)) {
                    continue;
                }
                if ("..".equals(part)) {
                    throw new IOException("Недопустимый путь сохранения");
                }
                if (i == parts.length - 1) {
                    fileName = part;
                } else {
                    //noinspection SizeReplaceableByIsEmpty  API 24–34
                    if (subdirectory.length() > 0) subdirectory.append('/');
                    subdirectory.append(part);
                }
            }
            if (fileName.isEmpty()) {
                throw new IOException("Не задано имя файла для сохранения");
            }
            return fileName;
        }

        boolean exists(Context context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                return existsWithMediaStore(context);
            }
            return existsLegacy();
        }

        @RequiresApi(Build.VERSION_CODES.Q)
        private boolean existsWithMediaStore(Context context) {
            ContentResolver resolver = context.getContentResolver();
            String[] projection = {MediaStore.MediaColumns._ID};
            String selection = MediaStore.MediaColumns.DISPLAY_NAME + "=? AND "
                    + MediaStore.MediaColumns.RELATIVE_PATH + "=?";
            try (Cursor cursor = resolver.query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    new String[]{displayName, relativePath},
                    null)) {
                return cursor != null && cursor.moveToFirst();
            } catch (Exception ignored) {
                return false;
            }
        }

        private boolean existsLegacy() {
            File target = new File(legacyDirectory(), displayName);
            return target.exists() && target.isFile();
        }

        void write(Context context, InputStream input) throws IOException {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                writeWithMediaStore(context, input);
            } else {
                writeLegacy(input);
            }
        }

        @RequiresApi(Build.VERSION_CODES.Q)
        private void writeWithMediaStore(Context context, InputStream input) throws IOException {
            ContentResolver resolver = context.getContentResolver();
            Uri collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI;
            String selection = MediaStore.MediaColumns.DISPLAY_NAME + "=? AND "
                    + MediaStore.MediaColumns.RELATIVE_PATH + "=?";
            String[] selectionArgs = {displayName, relativePath};
            resolver.delete(collection, selection, selectionArgs);

            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, displayName);
            values.put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream");
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath);

            Uri item = resolver.insert(collection, values);
            if (item == null) {
                throw new IOException("Не удалось создать файл в Download");
            }
            boolean completed = false;
            try {
                OutputStream rawOutput = resolver.openOutputStream(item, "w");
                if (rawOutput == null) {
                    throw new IOException("Не удалось открыть файл для записи");
                }
                try (OutputStream output = new BufferedOutputStream(rawOutput)) {
                    copy(input, output);
                }
                completed = true;
            } finally {
                if (!completed) {
                    resolver.delete(item, null, null);
                }
            }
        }

        private void writeLegacy(InputStream input) throws IOException {
            File directory = legacyDirectory();
            if (!directory.exists() && !directory.mkdirs()) {
                throw new IOException("Не удалось создать папку: " + directory);
            }
            File destination = new File(directory, displayName);
            try (OutputStream output = new BufferedOutputStream(new FileOutputStream(destination, false))) {
                copy(input, output);
            } catch (IOException exception) {
                //noinspection ResultOfMethodCallIgnored
                destination.delete();
                throw exception;
            }
        }

        private File legacyDirectory() {
            File downloads = Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS);
            String base = Environment.DIRECTORY_DOWNLOADS + "/";
            if (relativePath.length() <= base.length()) {
                return downloads;
            }
            String subdirectory = relativePath.substring(base.length(), relativePath.length() - 1);
            return new File(downloads, subdirectory);
        }

        private static void copy(InputStream input, OutputStream output) throws IOException {
            byte[] buffer = new byte[BUFFER_SIZE];
            int count;
            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }
            output.flush();
        }
    }


    private DownloadTarget createTarget(String configuredPath) throws IOException {
        return DownloadTarget.fromPreference(configuredPath);
    }
}
