/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.models;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class StorageSnapshot {
    public static final String CATEGORY_HOME = "home";
    public static final String CATEGORY_PREFIX = "prefix";
    public static final String CATEGORY_CACHE = "cache";
    public static final String CATEGORY_OTHER = "other";

    private final long deviceTotalBytes;
    private final long deviceUsedBytes;
    private final long deviceAvailableBytes;
    private final long termuxHomeBytes;
    private final long termuxPrefixBytes;
    private final long reclaimableBytes;
    private final long recoveredBytes;
    private final int protectedDirectoryCount;
    private final long scannedAtEpochMillis;
    private final List<DirectoryEntry> largestDirectories;
    private final Map<String, Long> categories;

    public StorageSnapshot(long deviceTotalBytes,
                           long deviceUsedBytes,
                           long deviceAvailableBytes,
                           long termuxHomeBytes,
                           long termuxPrefixBytes,
                           long reclaimableBytes,
                           long recoveredBytes,
                           int protectedDirectoryCount,
                           long scannedAtEpochMillis,
                           List<DirectoryEntry> largestDirectories,
                           Map<String, Long> categories) {
        this.deviceTotalBytes = Math.max(0L, deviceTotalBytes);
        this.deviceUsedBytes = Math.max(0L, deviceUsedBytes);
        this.deviceAvailableBytes = Math.max(0L, deviceAvailableBytes);
        this.termuxHomeBytes = Math.max(0L, termuxHomeBytes);
        this.termuxPrefixBytes = Math.max(0L, termuxPrefixBytes);
        this.reclaimableBytes = Math.max(0L, reclaimableBytes);
        this.recoveredBytes = Math.max(0L, recoveredBytes);
        this.protectedDirectoryCount = Math.max(0, protectedDirectoryCount);
        this.scannedAtEpochMillis = Math.max(0L, scannedAtEpochMillis);
        this.largestDirectories = largestDirectories == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(largestDirectories);
        this.categories = categories == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(categories));
    }

    public static StorageSnapshot deviceOnly(long total, long used, long available) {
        return new StorageSnapshot(total, used, available, 0L, 0L, 0L, 0L, 0, 0L,
                Collections.emptyList(), Collections.emptyMap());
    }

    public long getDeviceTotalBytes() {
        return deviceTotalBytes;
    }

    public long getDeviceUsedBytes() {
        return deviceUsedBytes;
    }

    public long getDeviceAvailableBytes() {
        return deviceAvailableBytes;
    }

    public long getTermuxHomeBytes() {
        return termuxHomeBytes;
    }

    public long getTermuxPrefixBytes() {
        return termuxPrefixBytes;
    }

    public long getReclaimableBytes() {
        return reclaimableBytes;
    }

    public long getRecoveredBytes() {
        return recoveredBytes;
    }

    public int getProtectedDirectoryCount() {
        return protectedDirectoryCount;
    }

    public long getScannedAtEpochMillis() {
        return scannedAtEpochMillis;
    }

    public List<DirectoryEntry> getLargestDirectories() {
        return largestDirectories;
    }

    public Map<String, Long> getCategories() {
        return categories;
    }

    public boolean hasTermuxData() {
        return scannedAtEpochMillis > 0L;
    }
}
