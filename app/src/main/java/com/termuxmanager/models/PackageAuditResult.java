/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.models;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Read-only package inventory reported by the Termux helper. */
public final class PackageAuditResult {
    public static final class PackageEntry {
        private final String name;
        private final String version;
        private final long sizeBytes;

        PackageEntry(String name, String version, long sizeBytes) {
            this.name = name == null ? "" : name;
            this.version = version == null ? "" : version;
            this.sizeBytes = Math.max(0L, sizeBytes);
        }

        public String getName() {
            return name;
        }

        public String getVersion() {
            return version;
        }

        public long getSizeBytes() {
            return sizeBytes;
        }
    }

    private final String helperVersion;
    private final long scannedAtEpochMillis;
    private final int packageCount;
    private final long totalInstalledBytes;
    private final long cacheBytes;
    private final List<PackageEntry> largestPackages;

    private PackageAuditResult(String helperVersion, long scannedAtEpochMillis, int packageCount,
                               long totalInstalledBytes, long cacheBytes,
                               List<PackageEntry> largestPackages) {
        this.helperVersion = helperVersion == null ? "" : helperVersion;
        this.scannedAtEpochMillis = Math.max(0L, scannedAtEpochMillis);
        this.packageCount = Math.max(0, packageCount);
        this.totalInstalledBytes = Math.max(0L, totalInstalledBytes);
        this.cacheBytes = Math.max(0L, cacheBytes);
        this.largestPackages = largestPackages == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(largestPackages);
    }

    public static PackageAuditResult fromResponseData(JSONObject data) {
        if (data == null) {
            data = new JSONObject();
        }
        List<PackageEntry> entries = new ArrayList<>();
        JSONArray array = data.optJSONArray("largestPackages");
        if (array != null) {
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item == null) {
                    continue;
                }
                entries.add(new PackageEntry(item.optString("name", ""),
                        item.optString("version", ""), item.optLong("sizeBytes", 0L)));
            }
        }
        return new PackageAuditResult(data.optString("helperVersion", ""),
                data.optLong("scannedAt", 0L), data.optInt("packageCount", 0),
                data.optLong("totalInstalledBytes", 0L), data.optLong("cacheBytes", 0L),
                entries);
    }

    public String getHelperVersion() {
        return helperVersion;
    }

    public long getScannedAtEpochMillis() {
        return scannedAtEpochMillis;
    }

    public int getPackageCount() {
        return packageCount;
    }

    public long getTotalInstalledBytes() {
        return totalInstalledBytes;
    }

    public long getCacheBytes() {
        return cacheBytes;
    }

    public List<PackageEntry> getLargestPackages() {
        return largestPackages;
    }

    public boolean isValid() {
        return scannedAtEpochMillis > 0L;
    }
}
