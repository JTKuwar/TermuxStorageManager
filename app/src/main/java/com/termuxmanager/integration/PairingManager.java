/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.integration;

import android.content.Context;

import androidx.documentfile.provider.DocumentFile;

import org.json.JSONObject;

public final class PairingManager {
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
    private final TokenStore tokens;

    public PairingManager(Context context) {
        this.context = context.getApplicationContext();
        this.storage = new SharedStorage(this.context);
        this.tokens = new TokenStore(this.context);
    }

    public Result pair() {
        if (!TermuxLauncher.isTermuxInstalled(context)) {
            return Result.error("Termux is not installed");
        }
        if (!storage.isConfigured()) {
            return Result.error("Select the shared media folder first");
        }
        if (!storage.ensureDirectories()) {
            return Result.error("Cannot create folders in the selected location");
        }
        DocumentFile setupDir = storage.getSetupDir();
        DocumentFile stateDir = storage.getStateDir();
        if (setupDir == null || stateDir == null) {
            return Result.error("Shared folder is not writable");
        }
        String token = tokens.getOrCreateToken();
        try {
            JSONObject pairing = HelperProtocol.buildPairingRequest(token,
                    context.getPackageName());
            if (!storage.writeText(setupDir, "pair.json", pairing.toString())) {
                return Result.error("Could not write the pairing file");
            }
        } catch (RuntimeException | org.json.JSONException e) {
            return Result.error("Could not build the pairing request");
        }
        storage.delete(stateDir, "paired.json");
        return Result.ok("Pairing file written. Run the setup command in Termux.");
    }

    /**
     * Reads the helper acknowledgement and marks the app paired when it is valid.
     */
    public Result checkAcknowledgement() {
        if (!storage.isConfigured()) {
            return Result.error("Shared folder is not selected");
        }
        DocumentFile stateDir = storage.getStateDir();
        String raw = storage.readText(stateDir, "paired.json");
        if (raw == null) {
            return Result.error("No pairing acknowledgement yet");
        }
        try {
            JSONObject ack = new JSONObject(raw);
            if (!HelperProtocol.PROTOCOL.equals(ack.optString("protocol", ""))) {
                return Result.error("Pairing acknowledgement uses an unsupported protocol");
            }
            if (!ack.optBoolean("paired", false)) {
                return Result.error(ack.optString("error", "Helper did not confirm pairing"));
            }
            String helperVersion = ack.optString("helperVersion", "");
            tokens.markPaired(helperVersion);
            return Result.ok("Helper paired");
        } catch (org.json.JSONException e) {
            return Result.error("Pairing acknowledgement is not valid JSON");
        }
    }

    public void clear() {
        tokens.clear();
        if (storage.isConfigured()) {
            DocumentFile stateDir = storage.getStateDir();
            storage.delete(stateDir, "paired.json");
            DocumentFile setupDir = storage.getSetupDir();
            storage.delete(setupDir, "pair.json");
        }
    }
}
