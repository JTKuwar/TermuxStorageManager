/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.models;

import java.util.Objects;

public final class HistoryEntry {
    private final long id;
    private final long occurredAtEpochMillis;
    private final String operation;
    private final String targetPath;
    private final long originalSizeBytes;
    private final long recoveredSizeBytes;
    private final boolean approved;
    private final boolean success;
    private final String error;
    private final boolean overrideProtected;

    public HistoryEntry(long id, long occurredAtEpochMillis, String operation, String targetPath,
                        long originalSizeBytes, long recoveredSizeBytes, boolean approved,
                        boolean success, String error, boolean overrideProtected) {
        this.id = id;
        this.occurredAtEpochMillis = occurredAtEpochMillis;
        this.operation = Objects.requireNonNull(operation, "operation");
        this.targetPath = targetPath == null ? "" : targetPath;
        this.originalSizeBytes = Math.max(0L, originalSizeBytes);
        this.recoveredSizeBytes = Math.max(0L, recoveredSizeBytes);
        this.approved = approved;
        this.success = success;
        this.error = error == null ? "" : error;
        this.overrideProtected = overrideProtected;
    }

    public long getId() {
        return id;
    }

    public long getOccurredAtEpochMillis() {
        return occurredAtEpochMillis;
    }

    public String getOperation() {
        return operation;
    }

    public String getTargetPath() {
        return targetPath;
    }

    public long getOriginalSizeBytes() {
        return originalSizeBytes;
    }

    public long getRecoveredSizeBytes() {
        return recoveredSizeBytes;
    }

    public boolean isApproved() {
        return approved;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getError() {
        return error;
    }

    public boolean isOverrideProtected() {
        return overrideProtected;
    }
}
