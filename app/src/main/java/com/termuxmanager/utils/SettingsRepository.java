/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.utils;

import android.content.Context;
import android.content.SharedPreferences;

public final class SettingsRepository {
    private static final String PREFS = "settings";
    private static final String KEY_WEEKLY_SCAN = "weekly_scan_enabled";
    private static final String KEY_LAST_SCAN_AT = "last_scan_at";
    private static final String KEY_LAST_RECLAIMABLE = "last_reclaimable";
    private static final String KEY_LAST_HOME = "last_home";
    private static final String KEY_LAST_PREFIX = "last_prefix";
    private static final String KEY_LOW_STORAGE_BYTES = "low_storage_threshold";

    public static final long DEFAULT_LOW_STORAGE_BYTES = 2L * 1024L * 1024L * 1024L;

    private final SharedPreferences preferences;

    public SettingsRepository(Context context) {
        this.preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean isWeeklyScanEnabled() {
        return preferences.getBoolean(KEY_WEEKLY_SCAN, false);
    }

    public void setWeeklyScanEnabled(boolean enabled) {
        preferences.edit().putBoolean(KEY_WEEKLY_SCAN, enabled).apply();
    }

    public long getLastScanAt() {
        return preferences.getLong(KEY_LAST_SCAN_AT, 0L);
    }

    public long getLastReclaimable() {
        return preferences.getLong(KEY_LAST_RECLAIMABLE, -1L);
    }

    public long getLastTermuxHome() {
        return preferences.getLong(KEY_LAST_HOME, -1L);
    }

    public long getLastTermuxPrefix() {
        return preferences.getLong(KEY_LAST_PREFIX, -1L);
    }

    public void saveScanSummary(long scannedAt, long reclaimable, long homeBytes,
                                long prefixBytes) {
        preferences.edit()
                .putLong(KEY_LAST_SCAN_AT, scannedAt)
                .putLong(KEY_LAST_RECLAIMABLE, reclaimable)
                .putLong(KEY_LAST_HOME, homeBytes)
                .putLong(KEY_LAST_PREFIX, prefixBytes)
                .apply();
    }

    public void applyCleanup(long recoveredBytes) {
        if (recoveredBytes <= 0L) {
            return;
        }
        long home = getLastTermuxHome();
        long reclaimable = getLastReclaimable();
        preferences.edit()
                .putLong(KEY_LAST_HOME, home < 0L ? home : Math.max(0L, home - recoveredBytes))
                .putLong(KEY_LAST_RECLAIMABLE,
                        reclaimable < 0L ? reclaimable : Math.max(0L, reclaimable - recoveredBytes))
                .apply();
    }

    public long getLowStorageThresholdBytes() {
        return preferences.getLong(KEY_LOW_STORAGE_BYTES, DEFAULT_LOW_STORAGE_BYTES);
    }
}
