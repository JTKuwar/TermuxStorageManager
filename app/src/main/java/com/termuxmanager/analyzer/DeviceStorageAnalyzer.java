/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.analyzer;

import android.os.Environment;
import android.os.StatFs;

import com.termuxmanager.models.StorageSnapshot;

import java.io.File;

public final class DeviceStorageAnalyzer {
    private DeviceStorageAnalyzer() {
    }

    public static StorageSnapshot read() {
        File dataDirectory = Environment.getDataDirectory();
        if (dataDirectory == null) {
            return StorageSnapshot.deviceOnly(0L, 0L, 0L);
        }
        try {
            StatFs stat = new StatFs(dataDirectory.getAbsolutePath());
            long total = stat.getTotalBytes();
            long available = stat.getAvailableBytes();
            long used = Math.max(0L, total - available);
            return StorageSnapshot.deviceOnly(total, used, available);
        } catch (RuntimeException e) {
            return StorageSnapshot.deviceOnly(0L, 0L, 0L);
        }
    }

    public static long availableBytes() {
        return read().getDeviceAvailableBytes();
    }
}
