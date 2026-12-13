/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.models;

import java.util.Objects;

public final class DirectoryEntry {
    private final String path;
    private final long sizeBytes;
    private final long fileCount;
    private final long directoryCount;
    private final long lastModifiedEpochMillis;

    public DirectoryEntry(String path, long sizeBytes, long fileCount, long directoryCount,
                          long lastModifiedEpochMillis) {
        this.path = Objects.requireNonNull(path, "path");
        this.sizeBytes = Math.max(0L, sizeBytes);
        this.fileCount = Math.max(0L, fileCount);
        this.directoryCount = Math.max(0L, directoryCount);
        this.lastModifiedEpochMillis = Math.max(0L, lastModifiedEpochMillis);
    }

    public String getPath() {
        return path;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public long getFileCount() {
        return fileCount;
    }

    public long getDirectoryCount() {
        return directoryCount;
    }

    public long getLastModifiedEpochMillis() {
        return lastModifiedEpochMillis;
    }
}
