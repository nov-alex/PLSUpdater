package com.example.plsupdater;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Centralized access to application preferences.
 */
public final class PrefsManager {
    private static final String PREFS_NAME = "pls_prefs";

    private static final String KEY_PLAYLIST_URL = "playlist_url";
    private static final String KEY_SAVE_RELATIVE_PATH = "save_relative_path";
    private static final String KEY_INTERVAL_MINUTES = "interval_minutes";
    private static final String KEY_IS_SERVICE_ENABLED = "is_service_enabled";
    private static final String KEY_ETAG = "etag";
    private static final String KEY_LAST_MODIFIED = "last_modified";
    private static final String KEY_CONTENT_LENGTH = "content_length";
    private static final String KEY_LAST_DOWNLOAD_TIME = "last_download_time";
    private static final String KEY_LAST_ERROR = "last_error";

    private final SharedPreferences preferences;

    public PrefsManager(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public String getPlaylistUrl() {
        return preferences.getString(KEY_PLAYLIST_URL, "");
    }

    public void setPlaylistUrl(String value) {
        preferences.edit().putString(KEY_PLAYLIST_URL, value).apply();
    }

    public String getSaveRelativePath() {
        return preferences.getString(KEY_SAVE_RELATIVE_PATH, "playlist.m3u");
    }

    public void setSaveRelativePath(String value) {
        preferences.edit().putString(KEY_SAVE_RELATIVE_PATH, value).apply();
    }

    public int getIntervalMinutes() {
        return preferences.getInt(KEY_INTERVAL_MINUTES, 15);
    }

    public void setIntervalMinutes(int value) {
        preferences.edit().putInt(KEY_INTERVAL_MINUTES, value).apply();
    }

    public boolean isServiceEnabled() {
        return preferences.getBoolean(KEY_IS_SERVICE_ENABLED, false);
    }

    public void setServiceEnabled(boolean value) {
        preferences.edit().putBoolean(KEY_IS_SERVICE_ENABLED, value).apply();
    }

    public String getEtag() {
        return preferences.getString(KEY_ETAG, "");
    }

    public void setEtag(String value) {
        preferences.edit().putString(KEY_ETAG, value).apply();
    }

    public String getLastModified() {
        return preferences.getString(KEY_LAST_MODIFIED, "");
    }

    public void setLastModified(String value) {
        preferences.edit().putString(KEY_LAST_MODIFIED, value).apply();
    }

    public long getContentLength() {
        return preferences.getLong(KEY_CONTENT_LENGTH, -1L);
    }

    public void setContentLength(long value) {
        preferences.edit().putLong(KEY_CONTENT_LENGTH, value).apply();
    }

    public String getLastDownloadTime() {
        return preferences.getString(KEY_LAST_DOWNLOAD_TIME, "");
    }

    public void setLastDownloadTime(String value) {
        preferences.edit().putString(KEY_LAST_DOWNLOAD_TIME, value).apply();
    }

    public String getLastError() {
        return preferences.getString(KEY_LAST_ERROR, "");
    }

    public void setLastError(String value) {
        preferences.edit().putString(KEY_LAST_ERROR, value).apply();
    }

    /**
     * Clears HTTP cache metadata without changing user configuration or download history.
     */
    public void clearCacheMetadata() {
        preferences.edit()
                .putString(KEY_ETAG, "")
                .putString(KEY_LAST_MODIFIED, "")
                .putLong(KEY_CONTENT_LENGTH, -1L)
                .putString(KEY_LAST_ERROR, "")
                .apply();
    }

    public void registerChangeListener(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        preferences.registerOnSharedPreferenceChangeListener(listener);
    }

    public void unregisterChangeListener(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        preferences.unregisterOnSharedPreferenceChangeListener(listener);
    }

}
