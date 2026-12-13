/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.database;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.termuxmanager.models.HistoryEntry;

import java.util.ArrayList;
import java.util.List;

public final class HistoryDao {
    private final AppDatabase database;

    public HistoryDao(AppDatabase database) {
        this.database = database;
    }

    public long insert(String operation, String targetPath, long originalSize,
                       long recoveredSize, boolean approved, boolean success, String error,
                       boolean overrideProtected) {
        ContentValues values = new ContentValues();
        values.put("occurred_at", System.currentTimeMillis());
        values.put("operation", operation);
        values.put("target_path", targetPath == null ? "" : targetPath);
        values.put("original_size", Math.max(0L, originalSize));
        values.put("recovered_size", Math.max(0L, recoveredSize));
        values.put("approved", approved ? 1 : 0);
        values.put("success", success ? 1 : 0);
        values.put("error", error == null ? "" : error);
        values.put("override_protected", overrideProtected ? 1 : 0);
        return database.getWritableDatabase().insert("history", null, values);
    }

    public List<HistoryEntry> getRecent(int limit) {
        List<HistoryEntry> result = new ArrayList<>();
        int safeLimit = Math.max(1, Math.min(limit, 1000));
        SQLiteDatabase db = database.getReadableDatabase();
        try (Cursor cursor = db.query("history",
                new String[]{"_id", "occurred_at", "operation", "target_path",
                        "original_size", "recovered_size", "approved", "success", "error",
                        "override_protected"},
                null, null, null, null, "occurred_at DESC", Integer.toString(safeLimit))) {
            while (cursor.moveToNext()) {
                result.add(new HistoryEntry(
                        cursor.getLong(0),
                        cursor.getLong(1),
                        cursor.getString(2),
                        cursor.getString(3),
                        cursor.getLong(4),
                        cursor.getLong(5),
                        cursor.getInt(6) != 0,
                        cursor.getInt(7) != 0,
                        cursor.getString(8),
                        cursor.getInt(9) != 0));
            }
        }
        return result;
    }

    public long getTotalRecovered() {
        SQLiteDatabase db = database.getReadableDatabase();
        try (Cursor cursor = db.rawQuery(
                "SELECT COALESCE(SUM(recovered_size), 0) FROM history WHERE success = 1",
                null)) {
            return cursor.moveToFirst() ? cursor.getLong(0) : 0L;
        }
    }

    public int getOperationCount() {
        SQLiteDatabase db = database.getReadableDatabase();
        try (Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM history", null)) {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        }
    }
}
