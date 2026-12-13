/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.integration;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import androidx.documentfile.provider.DocumentFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * SAF-backed access to the shared media folder used by the Termux helper.
 *
 * <p>Termux cannot write into this app's private external files directory on Android 11+, so both
 * sides use {@code /sdcard/Android/media/com.termuxmanager}. The user grants one persisted SAF
 * tree permission; the app never requests broad storage access.</p>
 */
public final class SharedStorage {
    private static final String PREFS = "shared_storage";
    private static final String KEY_TREE_URI = "tree_uri";
    private static final int MAX_TEXT_BYTES = 8 * 1024 * 1024;

    private final Context context;
    private final SharedPreferences preferences;

    public SharedStorage(Context context) {
        this.context = context.getApplicationContext();
        this.preferences = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean isConfigured() {
        return getTreeUri() != null;
    }

    public Uri getTreeUri() {
        String value = preferences.getString(KEY_TREE_URI, null);
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return Uri.parse(value);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public void setTreeUri(Uri uri) {
        preferences.edit().putString(KEY_TREE_URI, uri == null ? null : uri.toString()).apply();
    }

    public void clear() {
        preferences.edit().remove(KEY_TREE_URI).apply();
    }

    public String getRootDisplayName() {
        DocumentFile root = getRoot();
        return root == null ? "" : String.valueOf(root.getName());
    }

    /**
     * Returns the {@code com.termuxmanager} directory, creating it when the user selected its
     * parent (for example {@code Android/media}).
     */
    public DocumentFile getRoot() {
        Uri treeUri = getTreeUri();
        if (treeUri == null) {
            return null;
        }
        DocumentFile picked;
        try {
            picked = DocumentFile.fromTreeUri(context, treeUri);
        } catch (RuntimeException e) {
            return null;
        }
        if (picked == null || !picked.isDirectory() || !picked.canRead()) {
            return null;
        }
        String name = picked.getName();
        if (HelperPaths.SHARED_MEDIA_DIR_NAME.equals(name)) {
            return picked;
        }
        return getOrCreateChild(picked, HelperPaths.SHARED_MEDIA_DIR_NAME);
    }

    public boolean ensureDirectories() {
        DocumentFile root = getRoot();
        if (root == null) {
            return false;
        }
        for (String name : HelperPaths.SHARED_SUBDIRS) {
            if (getOrCreateChild(root, name) == null) {
                return false;
            }
        }
        return true;
    }

    public DocumentFile getOrCreateSubdir(String name) {
        DocumentFile root = getRoot();
        if (root == null) {
            return null;
        }
        return getOrCreateChild(root, name);
    }

    public DocumentFile getInbox() {
        return getOrCreateSubdir(HelperPaths.DIR_INBOX);
    }

    public DocumentFile getOutbox() {
        return getOrCreateSubdir(HelperPaths.DIR_OUTBOX);
    }

    public DocumentFile getSetupDir() {
        return getOrCreateSubdir(HelperPaths.DIR_SETUP);
    }

    public DocumentFile getStateDir() {
        return getOrCreateSubdir(HelperPaths.DIR_STATE);
    }

    public DocumentFile findFile(DocumentFile dir, String name) {
        if (dir == null || name == null) {
            return null;
        }
        try {
            return dir.findFile(name);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public DocumentFile getOrCreateChild(DocumentFile parent, String name) {
        if (parent == null || name == null || name.isEmpty()) {
            return null;
        }
        DocumentFile existing = findFile(parent, name);
        if (existing != null) {
            return existing.isDirectory() ? existing : null;
        }
        try {
            return parent.createDirectory(name);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public boolean writeText(DocumentFile dir, String name, String content) {
        if (content == null) {
            return false;
        }
        return writeBytes(dir, name, content.getBytes(StandardCharsets.UTF_8));
    }

    public boolean writeBytes(DocumentFile dir, String name, byte[] content) {
        return writeBytes(dir, name, "application/json", content);
    }

    public boolean writeBytes(DocumentFile dir, String name, String mimeType, byte[] content) {
        if (dir == null || name == null || content == null) {
            return false;
        }
        String mime = mimeType == null || mimeType.isEmpty()
                ? "application/octet-stream" : mimeType;
        String tempName = name.endsWith(".json") ? name + ".tmp.json" : name + ".tmp";
        boolean wroteTemp = writeDirect(dir, tempName, mime, content);
        if (!wroteTemp) {
            return writeDirect(dir, name, mime, content);
        }
        DocumentFile temp = findFile(dir, tempName);
        DocumentFile existing = findFile(dir, name);
        if (temp == null) {
            return writeDirect(dir, name, mime, content);
        }
        if (existing != null) {
            existing.delete();
        }
        try {
            if (temp.renameTo(name)) {
                return true;
            }
        } catch (RuntimeException ignored) {
            // Fall back to a direct write below.
        }
        temp.delete();
        return writeDirect(dir, name, mime, content);
    }

    private boolean writeDirect(DocumentFile dir, String name, String mimeType, byte[] content) {
        ContentResolver resolver = context.getContentResolver();
        DocumentFile file = findFile(dir, name);
        try {
            if (file == null) {
                file = dir.createFile(mimeType, name);
            }
            if (file == null) {
                return false;
            }
            OutputStream stream;
            try {
                stream = resolver.openOutputStream(file.getUri(), "wt");
            } catch (RuntimeException e) {
                stream = resolver.openOutputStream(file.getUri(), "w");
            }
            if (stream == null) {
                return false;
            }
            try (OutputStream out = stream) {
                out.write(content);
                out.flush();
            }
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    public String readText(DocumentFile dir, String name) {
        byte[] bytes = readBytes(dir, name);
        if (bytes == null) {
            return null;
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    public byte[] readBytes(DocumentFile dir, String name) {
        DocumentFile file = findFile(dir, name);
        if (file == null || !file.isFile()) {
            return null;
        }
        ContentResolver resolver = context.getContentResolver();
        try (InputStream in = resolver.openInputStream(file.getUri())) {
            if (in == null) {
                return null;
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > MAX_TEXT_BYTES) {
                    return null;
                }
                out.write(buffer, 0, read);
            }
            return out.toByteArray();
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    public boolean delete(DocumentFile dir, String name) {
        DocumentFile file = findFile(dir, name);
        if (file == null) {
            return true;
        }
        try {
            return file.delete();
        } catch (RuntimeException e) {
            return false;
        }
    }
}
