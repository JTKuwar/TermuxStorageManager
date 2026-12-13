/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

import com.termuxmanager.protectedpaths.ProtectedPathRepository;
import com.termuxmanager.work.MonitoringScheduler;
import com.termuxmanager.utils.Diagnostics;
import com.termuxmanager.work.NotificationHelper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class TermuxManagerApp extends Application {
    private final ExecutorService bootstrapExecutor = Executors.newSingleThreadExecutor();

    @Override
    public void onCreate() {
        super.onCreate();
        installCrashRecorder();
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        NotificationHelper.createChannels(this);
        MonitoringScheduler.ensureScheduled(this);
        bootstrapExecutor.execute(() -> {
            try {
                new ProtectedPathRepository(this).seedDefaultsIfEmpty();
            } catch (RuntimeException ignored) {
                // A database failure must not prevent the app from starting.
            }
        });
    }

    private void installCrashRecorder() {
        final Thread.UncaughtExceptionHandler previous =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            Diagnostics.record(this, "uncaught on " + thread.getName(), throwable);
            if (previous != null) {
                previous.uncaughtException(thread, throwable);
            }
        });
    }
}
