/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.integration;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.documentfile.provider.DocumentFile;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Sends one structured request to the helper and polls the SAF outbox for the signed-shape
 * response. Nothing is executed by this class directly; the helper enforces validation.
 */
public final class TermuxBridge {
    public interface Callback {
        void onResponse(JSONObject response);

        void onFailure(String message);
    }

    public static final long DEFAULT_TIMEOUT_MS = 25_000L;
    public static final long LONG_TIMEOUT_MS = 180_000L;
    private static final long POLL_INTERVAL_MS = 400L;

    private final Context context;
    private final SharedStorage storage;
    private final TokenStore tokens;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    public TermuxBridge(Context context) {
        this.context = context.getApplicationContext();
        this.storage = new SharedStorage(this.context);
        this.tokens = new TokenStore(this.context);
    }

    public void send(String command, JSONObject params, Callback callback) {
        send(command, params, DEFAULT_TIMEOUT_MS, callback);
    }

    public void send(String command, JSONObject params, long timeoutMs, Callback callback) {
        if (!HelperProtocol.isAllowedCommand(command)) {
            deliverFailure(callback, "Command is not allowed");
            return;
        }
        if (!storage.isConfigured()) {
            deliverFailure(callback, "Select the shared media folder in Settings first");
            return;
        }
        String token = tokens.getToken();
        if (token == null || token.isEmpty()) {
            deliverFailure(callback, "Pair the Termux helper in Settings first");
            return;
        }

        final String requestId = HelperProtocol.newRequestId();
        try {
            executor.execute(() -> executeRequest(requestId, command, params, token, timeoutMs,
                    callback));
        } catch (RejectedExecutionException e) {
            deliverFailure(callback, "Bridge is shut down");
        }
    }

    private void executeRequest(String requestId, String command, JSONObject params,
                                String token, long timeoutMs, Callback callback) {
        if (cancelled.get()) {
            deliverFailure(callback, "Cancelled");
            return;
        }
        DocumentFile inbox = storage.getInbox();
        DocumentFile outbox = storage.getOutbox();
        if (inbox == null || outbox == null) {
            deliverFailure(callback, "Shared folder is not writable");
            return;
        }

        final String fileName = requestId + ".json";
        final JSONObject request;
        try {
            request = HelperProtocol.buildRequest(requestId, command, token,
                    context.getPackageName(), params);
        } catch (JSONException | RuntimeException e) {
            deliverFailure(callback, "Could not build request");
            return;
        }

        if (!storage.writeText(inbox, fileName, request.toString())) {
            deliverFailure(callback, "Could not write the request file");
            return;
        }

        TermuxLauncher.Result launch = TermuxLauncher.launchHelper(context, requestId);
        if (!launch.isOk()) {
            deliverFailure(callback, launch.getError());
            return;
        }

        long deadline = System.currentTimeMillis() + Math.max(1000L, timeoutMs);
        String lastProblem = null;
        while (System.currentTimeMillis() < deadline) {
            if (cancelled.get()) {
                deliverFailure(callback, "Cancelled");
                return;
            }
            DocumentFile currentOutbox = storage.getOutbox();
            String raw = storage.readText(currentOutbox, fileName);
            if (raw != null) {
                try {
                    JSONObject response = new JSONObject(raw);
                    String envelopeError = HelperProtocol.validateEnvelope(response, requestId,
                            command);
                    if (envelopeError == null) {
                        storage.delete(currentOutbox, fileName);
                        if (response.optBoolean(HelperProtocol.FIELD_OK, false)
                                && (HelperProtocol.COMMAND_PING.equals(command)
                                || HelperProtocol.COMMAND_GET_STATUS.equals(command))) {
                            HelperInfo info = HelperInfo.fromResponseData(
                                    response.optJSONObject(HelperProtocol.FIELD_DATA));
                            tokens.markPaired(info.getHelperVersion());
                        }
                        final JSONObject finalResponse = response;
                        mainHandler.post(() -> callback.onResponse(finalResponse));
                        return;
                    }
                    lastProblem = envelopeError;
                } catch (JSONException e) {
                    lastProblem = "Response JSON is incomplete or invalid";
                }
            }
            try {
                Thread.sleep(POLL_INTERVAL_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                deliverFailure(callback, "Interrupted");
                return;
            }
        }

        if (lastProblem != null) {
            deliverFailure(callback, "Invalid helper response: " + lastProblem);
        } else {
            deliverFailure(callback,
                    "Timed out waiting for the helper. If RUN_COMMAND is disabled, run "
                            + "~/.termux-manager/termux_manager.sh process in Termux.");
        }
    }

    public void cancel() {
        cancelled.set(true);
    }

    public void shutdown() {
        cancel();
        executor.shutdownNow();
    }

    private void deliverFailure(Callback callback, String message) {
        if (callback == null) {
            return;
        }
        mainHandler.post(() -> callback.onFailure(message == null ? "Unknown error" : message));
    }
}
