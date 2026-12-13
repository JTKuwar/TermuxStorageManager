/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.protectedpaths;

import android.content.Context;

import com.termuxmanager.database.AppDatabase;
import com.termuxmanager.database.ProtectedPathDao;
import com.termuxmanager.integration.HelperPaths;
import com.termuxmanager.models.ProtectedPath;
import com.termuxmanager.utils.PathGuard;

import java.util.List;

public final class ProtectedPathRepository {
    public enum AddResult {
        ADDED,
        ALREADY_EXISTS,
        INVALID_PATH,
        OUTSIDE_TERMUX,
        ERROR
    }

    private final ProtectedPathDao dao;

    public ProtectedPathRepository(Context context) {
        this.dao = new ProtectedPathDao(AppDatabase.getInstance(context));
    }

    public List<ProtectedPath> getAll() {
        return dao.getAll();
    }

    public List<String> getPaths() {
        return dao.getPaths();
    }

    public int count() {
        return dao.count();
    }

    public AddResult add(String rawPath, String description, boolean builtIn) {
        String normalized = PathGuard.normalizeAbsolute(rawPath);
        if (normalized == null) {
            return AddResult.INVALID_PATH;
        }
        if (!PathGuard.isSafeTermuxPath(HelperPaths.TERMUX_HOME, HelperPaths.TERMUX_PREFIX,
                normalized)) {
            return AddResult.OUTSIDE_TERMUX;
        }
        String home = PathGuard.normalizeAbsolute(HelperPaths.TERMUX_HOME);
        String prefix = PathGuard.normalizeAbsolute(HelperPaths.TERMUX_PREFIX);
        if (normalized.equals(home) || normalized.equals(prefix)) {
            return AddResult.INVALID_PATH;
        }
        if (dao.getPaths().contains(normalized)) {
            return AddResult.ALREADY_EXISTS;
        }
        long id = dao.insert(normalized,
                description == null || description.isEmpty()
                        ? ProtectedDefaults.descriptionFor(normalized)
                        : description,
                builtIn);
        return id > 0L ? AddResult.ADDED : AddResult.ERROR;
    }

    public boolean remove(long id) {
        return dao.delete(id);
    }

    public boolean isProtected(String path) {
        return PathGuard.isProtected(dao.getPaths(), path);
    }

    public void seedDefaultsIfEmpty() {
        if (dao.count() > 0) {
            return;
        }
        for (String path : ProtectedDefaults.suggestedPaths()) {
            add(path, ProtectedDefaults.descriptionFor(path), true);
        }
    }
}
