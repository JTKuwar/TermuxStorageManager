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

/**
 * Parsed response from the helper's {@code scan} command. Only summary values are trusted for
 * storage math; every cleanup path will be revalidated by the helper before deletion.
 */
public final class ScanResult {
    private final String helperVersion;
    private final String homePath;
    private final String prefixPath;
    private final long scannedAtEpochMillis;
    private final long homeBytes;
    private final long prefixBytes;
    private final long reclaimableBytes;
    private final int protectedCount;
    private final List<DirectoryEntry> largestDirectories;
    private final List<CleanupCandidate> candidates;

    private ScanResult(String helperVersion, String homePath, String prefixPath,
                       long scannedAtEpochMillis, long homeBytes, long prefixBytes,
                       long reclaimableBytes, int protectedCount,
                       List<DirectoryEntry> largestDirectories,
                       List<CleanupCandidate> candidates) {
        this.helperVersion = helperVersion == null ? "" : helperVersion;
        this.homePath = homePath == null ? "" : homePath;
        this.prefixPath = prefixPath == null ? "" : prefixPath;
        this.scannedAtEpochMillis = Math.max(0L, scannedAtEpochMillis);
        this.homeBytes = Math.max(0L, homeBytes);
        this.prefixBytes = Math.max(0L, prefixBytes);
        this.reclaimableBytes = Math.max(0L, reclaimableBytes);
        this.protectedCount = Math.max(0, protectedCount);
        this.largestDirectories = largestDirectories == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(largestDirectories);
        this.candidates = candidates == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(candidates);
    }

    public static ScanResult fromResponseData(JSONObject data) {
        if (data == null) {
            data = new JSONObject();
        }
        List<DirectoryEntry> directories = new ArrayList<>();
        JSONArray directoryArray = data.optJSONArray("largestDirectories");
        if (directoryArray != null) {
            for (int i = 0; i < directoryArray.length(); i++) {
                JSONObject item = directoryArray.optJSONObject(i);
                if (item == null) {
                    continue;
                }
                String path = item.optString("path", "");
                if (path.isEmpty()) {
                    continue;
                }
                directories.add(new DirectoryEntry(
                        path,
                        item.optLong("sizeBytes", 0L),
                        item.optLong("fileCount", 0L),
                        item.optLong("directoryCount", 0L),
                        item.optLong("lastModified", 0L)));
            }
        }

        List<CleanupCandidate> parsedCandidates = new ArrayList<>();
        JSONArray candidateArray = data.optJSONArray("candidates");
        if (candidateArray != null) {
            for (int i = 0; i < candidateArray.length(); i++) {
                JSONObject item = candidateArray.optJSONObject(i);
                if (item == null) {
                    continue;
                }
                String path = item.optString("path", "");
                String id = item.optString("id", "");
                if (path.isEmpty() || id.isEmpty()) {
                    continue;
                }
                parsedCandidates.add(new CleanupCandidate(
                        id,
                        item.optString("name", path),
                        path,
                        item.optLong("sizeBytes", 0L),
                        item.optString("reason", ""),
                        item.optString("consequences", ""),
                        item.optString("regeneration", ""),
                        SafetyLevel.fromString(item.optString("safety", "RED")),
                        item.optBoolean("backupRecommended", false),
                        item.optBoolean("protected", true)));
            }
        }

        return new ScanResult(
                data.optString("helperVersion", ""),
                data.optString("homePath", ""),
                data.optString("prefixPath", ""),
                data.optLong("scannedAt", 0L),
                data.optLong("homeBytes", 0L),
                data.optLong("prefixBytes", 0L),
                data.optLong("reclaimableBytes", 0L),
                data.optInt("protectedCount", 0),
                directories,
                parsedCandidates);
    }

    public String getHelperVersion() {
        return helperVersion;
    }

    public String getHomePath() {
        return homePath;
    }

    public String getPrefixPath() {
        return prefixPath;
    }

    public long getScannedAtEpochMillis() {
        return scannedAtEpochMillis;
    }

    public long getHomeBytes() {
        return homeBytes;
    }

    public long getPrefixBytes() {
        return prefixBytes;
    }

    public long getReclaimableBytes() {
        return reclaimableBytes;
    }

    public int getProtectedCount() {
        return protectedCount;
    }

    public List<DirectoryEntry> getLargestDirectories() {
        return largestDirectories;
    }

    public List<CleanupCandidate> getCandidates() {
        return candidates;
    }

    public int getCandidateCount() {
        return candidates.size();
    }

    public long getSelectableBytes() {
        long total = 0L;
        for (CleanupCandidate candidate : candidates) {
            if (candidate.isSelectable()) {
                total += candidate.getSizeBytes();
            }
        }
        return total;
    }

    public boolean isValid() {
        return scannedAtEpochMillis > 0L;
    }
}
