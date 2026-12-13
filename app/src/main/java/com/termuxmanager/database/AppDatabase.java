/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.database;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public final class AppDatabase extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "termux_manager.db";
    private static final int DATABASE_VERSION = 1;

    private static volatile AppDatabase instance;

    public static AppDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = new AppDatabase(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    private AppDatabase(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
        setWriteAheadLoggingEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE protected_paths ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "path TEXT NOT NULL UNIQUE,"
                + "description TEXT NOT NULL DEFAULT '',"
                + "built_in INTEGER NOT NULL DEFAULT 0,"
                + "created_at INTEGER NOT NULL"
                + ")");
        db.execSQL("CREATE TABLE history ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "occurred_at INTEGER NOT NULL,"
                + "operation TEXT NOT NULL,"
                + "target_path TEXT NOT NULL DEFAULT '',"
                + "original_size INTEGER NOT NULL DEFAULT 0,"
                + "recovered_size INTEGER NOT NULL DEFAULT 0,"
                + "approved INTEGER NOT NULL DEFAULT 0,"
                + "success INTEGER NOT NULL DEFAULT 0,"
                + "error TEXT NOT NULL DEFAULT '',"
                + "override_protected INTEGER NOT NULL DEFAULT 0"
                + ")");
        db.execSQL("CREATE INDEX idx_history_occurred_at ON history(occurred_at DESC)");
        db.execSQL("CREATE TABLE scan_reports ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "created_at INTEGER NOT NULL,"
                + "device_total INTEGER NOT NULL DEFAULT 0,"
                + "device_used INTEGER NOT NULL DEFAULT 0,"
                + "termux_home INTEGER NOT NULL DEFAULT 0,"
                + "termux_prefix INTEGER NOT NULL DEFAULT 0,"
                + "reclaimable INTEGER NOT NULL DEFAULT 0,"
                + "protected_count INTEGER NOT NULL DEFAULT 0,"
                + "raw_json TEXT NOT NULL DEFAULT ''"
                + ")");
        db.execSQL("CREATE INDEX idx_scan_created_at ON scan_reports(created_at DESC)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 1 is the initial schema. Future migrations must preserve user history and
        // protected paths; never drop these tables during an upgrade.
    }
}
