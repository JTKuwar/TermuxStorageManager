/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.models;

import android.content.Context;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Stores the last scan payload in app-private storage so cleanup screens can show the exact
 * candidates reported by the helper. The helper keeps its own manifest for final validation.
 */
public final class ScanStore {
    private static final String FILE_NAME = "last_scan.json";
    private static final int MAX_BYTES = 8 * 1024 * 1024;

    private final File file;

    public ScanStore(Context context) {
        this.file = new File(context.getApplicationContext().getFilesDir(), FILE_NAME);
    }

    public void save(JSONObject data) {
        if (data == null) {
            return;
        }
        File temp = new File(file.getParentFile(), FILE_NAME + ".tmp");
        try (OutputStream out = new FileOutputStream(temp)) {
            out.write(data.toString().getBytes(StandardCharsets.UTF_8));
            out.flush();
        } catch (Exception e) {
            temp.delete();
            return;
        }
        if (!temp.renameTo(file)) {
            file.delete();
            temp.renameTo(file);
        }
    }

    public JSONObject load() {
        if (!file.isFile()) {
            return null;
        }
        try (InputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[8192];
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            int total = 0;
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > MAX_BYTES) {
                    return null;
                }
                out.write(buffer, 0, read);
            }
            return new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
        } catch (Exception e) {
            return null;
        }
    }

    public void clear() {
        file.delete();
        new File(file.getParentFile(), FILE_NAME + ".tmp").delete();
    }
}
