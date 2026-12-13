/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.work;

import android.content.Context;

import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.termuxmanager.utils.SettingsRepository;

import java.util.concurrent.TimeUnit;

public final class MonitoringScheduler {
    private static final String WORK_DAILY = "tsm-daily-monitor";
    private static final String WORK_WEEKLY = "tsm-weekly-reminder";

    private MonitoringScheduler() {
    }

    public static void setEnabled(Context context, boolean enabled) {
        SettingsRepository settings = new SettingsRepository(context);
        settings.setWeeklyScanEnabled(enabled);
        if (enabled) {
            schedule(context);
        } else {
            cancel(context);
        }
    }

    public static void ensureScheduled(Context context) {
        if (new SettingsRepository(context).isWeeklyScanEnabled()) {
            schedule(context);
        }
    }

    private static void schedule(Context context) {
        WorkManager workManager = WorkManager.getInstance(context);

        PeriodicWorkRequest daily = new PeriodicWorkRequest.Builder(
                MonitoringWorker.class, 1, TimeUnit.DAYS)
                .addTag("tsm-monitoring")
                .build();
        workManager.enqueueUniquePeriodicWork(WORK_DAILY,
                ExistingPeriodicWorkPolicy.UPDATE, daily);

        PeriodicWorkRequest weekly = new PeriodicWorkRequest.Builder(
                MonitoringWorker.class, 7, TimeUnit.DAYS)
                .setInputData(MonitoringWorker.weeklyInput())
                .addTag("tsm-monitoring")
                .build();
        workManager.enqueueUniquePeriodicWork(WORK_WEEKLY,
                ExistingPeriodicWorkPolicy.UPDATE, weekly);
    }

    private static void cancel(Context context) {
        WorkManager workManager = WorkManager.getInstance(context);
        workManager.cancelUniqueWork(WORK_DAILY);
        workManager.cancelUniqueWork(WORK_WEEKLY);
    }
}
