/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.models;

import java.util.Objects;

public final class ProtectedPath {
    private final long id;
    private final String path;
    private final String description;
    private final boolean builtIn;
    private final long createdAtEpochMillis;

    public ProtectedPath(long id, String path, String description, boolean builtIn,
                         long createdAtEpochMillis) {
        this.id = id;
        this.path = Objects.requireNonNull(path, "path");
        this.description = description == null ? "" : description;
        this.builtIn = builtIn;
        this.createdAtEpochMillis = createdAtEpochMillis;
    }

    public long getId() {
        return id;
    }

    public String getPath() {
        return path;
    }

    public String getDescription() {
        return description;
    }

    public boolean isBuiltIn() {
        return builtIn;
    }

    public long getCreatedAtEpochMillis() {
        return createdAtEpochMillis;
    }
}
