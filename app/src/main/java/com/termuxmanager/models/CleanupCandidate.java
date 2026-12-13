/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.models;

import java.util.Objects;

public final class CleanupCandidate {
    private final String id;
    private final String name;
    private final String path;
    private final long sizeBytes;
    private final String reason;
    private final String consequences;
    private final String regeneration;
    private final SafetyLevel safetyLevel;
    private final boolean backupRecommended;
    private final boolean protectedPath;

    public CleanupCandidate(String id, String name, String path, long sizeBytes, String reason,
                            String consequences, String regeneration, SafetyLevel safetyLevel,
                            boolean backupRecommended, boolean protectedPath) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.path = Objects.requireNonNull(path, "path");
        this.sizeBytes = Math.max(0L, sizeBytes);
        this.reason = reason == null ? "" : reason;
        this.consequences = consequences == null ? "" : consequences;
        this.regeneration = regeneration == null ? "" : regeneration;
        this.safetyLevel = safetyLevel == null ? SafetyLevel.RED : safetyLevel;
        this.backupRecommended = backupRecommended;
        this.protectedPath = protectedPath;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getPath() {
        return path;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public String getReason() {
        return reason;
    }

    public String getConsequences() {
        return consequences;
    }

    public String getRegeneration() {
        return regeneration;
    }

    public SafetyLevel getSafetyLevel() {
        return safetyLevel;
    }

    public boolean isBackupRecommended() {
        return backupRecommended;
    }

    public boolean isProtectedPath() {
        return protectedPath;
    }

    public boolean isSelectable() {
        return !protectedPath && safetyLevel.isBulkSelectable();
    }
}
