/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.database;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;

import com.termuxmanager.models.ProtectedPath;

import java.util.ArrayList;
import java.util.List;

public final class ProtectedPathDao {
    private final AppDatabase database;

    public ProtectedPathDao(AppDatabase database) {
        this.database = database;
    }

    public List<ProtectedPath> getAll() {
        List<ProtectedPath> result = new ArrayList<>();
        SQLiteDatabase db = database.getReadableDatabase();
        try (Cursor cursor = db.query("protected_paths",
                new String[]{"_id", "path", "description", "built_in", "created_at"},
                null, null, null, null, "path ASC")) {
            while (cursor.moveToNext()) {
                result.add(new ProtectedPath(
                        cursor.getLong(0),
                        cursor.getString(1),
                        cursor.getString(2),
                        cursor.getInt(3) != 0,
                        cursor.getLong(4)));
            }
        }
        return result;
    }

    public List<String> getPaths() {
        List<String> result = new ArrayList<>();
        SQLiteDatabase db = database.getReadableDatabase();
        try (Cursor cursor = db.query("protected_paths", new String[]{"path"},
                null, null, null, null, "path ASC")) {
            while (cursor.moveToNext()) {
                result.add(cursor.getString(0));
            }
        }
        return result;
    }

    public long insert(String path, String description, boolean builtIn) {
        ContentValues values = new ContentValues();
        values.put("path", path);
        values.put("description", description == null ? "" : description);
        values.put("built_in", builtIn ? 1 : 0);
        values.put("created_at", System.currentTimeMillis());
        try {
            return database.getWritableDatabase().insertWithOnConflict(
                    "protected_paths", null, values, SQLiteDatabase.CONFLICT_IGNORE);
        } catch (SQLiteException e) {
            return -1L;
        }
    }

    public boolean delete(long id) {
        return database.getWritableDatabase().delete(
                "protected_paths", "_id = ?", new String[]{Long.toString(id)}) > 0;
    }

    public int count() {
        SQLiteDatabase db = database.getReadableDatabase();
        try (Cursor cursor = db.rawQuery("SELECT COUNT(*) FROM protected_paths", null)) {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        }
    }
}
