/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.work;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Data;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.termuxmanager.analyzer.DeviceStorageAnalyzer;
import com.termuxmanager.utils.SettingsRepository;

/**
 * Background monitoring never deletes files and never invokes apt/pip/npm. It only reads the
 * device's free-space figure and posts reminders. Termux access stays user-initiated because
 * Android may block background service starts.
 */
public final class MonitoringWorker extends Worker {
    private static final String KEY_WEEKLY = "weekly";

    public MonitoringWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    static Data weeklyInput() {
        return new Data.Builder().putBoolean(KEY_WEEKLY, true).build();
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        SettingsRepository settings = new SettingsRepository(context);
        if (!settings.isWeeklyScanEnabled()) {
            return Result.success();
        }

        long available = DeviceStorageAnalyzer.availableBytes();
        if (available > 0L && available < settings.getLowStorageThresholdBytes()) {
            NotificationHelper.notifyLowStorage(context, available);
        }
        if (getInputData().getBoolean(KEY_WEEKLY, false)) {
            NotificationHelper.notifyScanReminder(context);
        }
        return Result.success();
    }
}
