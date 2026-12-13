/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.integration;

import android.content.Context;
import android.content.res.AssetManager;

import androidx.documentfile.provider.DocumentFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Copies the bundled Termux helper scripts from the APK assets into the shared media folder and
 * writes the pairing file. This lets a user install the helper with a single Termux command,
 * without cloning the repository or installing {@code git}.
 */
public final class HelperInstaller {
    /** Helper files shipped in the APK. Keep in sync with the termux-helper directory. */
    private static final String[] ROOT_SCRIPTS = {
            "termux_manager.sh", "install.sh", "uninstall.sh"
    };
    private static final String[] LIB_SCRIPTS = {
            "common.sh", "scan.sh", "cleanup.sh", "packages.sh"
    };
    private static final String ASSET_MIME = "application/octet-stream";

    public static final class Result {
        private final boolean ok;
        private final String message;

        private Result(boolean ok, String message) {
            this.ok = ok;
            this.message = message;
        }

        public static Result ok(String message) {
            return new Result(true, message);
        }

        public static Result error(String message) {
            return new Result(false, message);
        }

        public boolean isOk() {
            return ok;
        }

        public String getMessage() {
            return message;
        }
    }

    private final Context context;
    private final SharedStorage storage;
    private final PairingManager pairingManager;

    public HelperInstaller(Context context) {
        this.context = context.getApplicationContext();
        this.storage = new SharedStorage(this.context);
        this.pairingManager = new PairingManager(this.context);
    }

    public Result copyAndPair() {
        if (!TermuxLauncher.isTermuxInstalled(context)) {
            return Result.error("Termux is not installed");
        }
        if (!storage.isConfigured()) {
            return Result.error("Select the shared media folder first");
        }
        if (!storage.ensureDirectories()) {
            return Result.error("Cannot create folders in the selected location");
        }
        DocumentFile root = storage.getRoot();
        if (root == null) {
            return Result.error("Shared folder is not writable");
        }
        DocumentFile helperDir = storage.getOrCreateChild(root, HelperPaths.DIR_HELPER);
        if (helperDir == null) {
            return Result.error("Cannot create the helper folder");
        }
        AssetManager assets = context.getAssets();
        for (String name : ROOT_SCRIPTS) {
            if (!copyAsset(assets, name, helperDir, name)) {
                return Result.error("Could not copy " + name);
            }
        }
        DocumentFile libDir = storage.getOrCreateChild(helperDir, "lib");
        if (libDir == null) {
            return Result.error("Cannot create the helper lib folder");
        }
        for (String name : LIB_SCRIPTS) {
            if (!copyAsset(assets, "lib/" + name, libDir, name)) {
                return Result.error("Could not copy lib/" + name);
            }
        }
        PairingManager.Result pair = pairingManager.pair();
        if (!pair.isOk()) {
            return Result.error(pair.getMessage());
        }
        return Result.ok("Helper files copied to the shared folder");
    }

    private boolean copyAsset(AssetManager assets, String assetPath, DocumentFile destDir,
                              String name) {
        byte[] data = readAsset(assets, assetPath);
        if (data == null) {
            return false;
        }
        return storage.writeBytes(destDir, name, ASSET_MIME, data);
    }

    private static byte[] readAsset(AssetManager assets, String path) {
        try (InputStream in = assets.open(path)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return out.toByteArray();
        } catch (IOException e) {
            return null;
        }
    }
}
