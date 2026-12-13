/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.integration;

import com.termuxmanager.BuildConfig;

import org.json.JSONException;
import org.json.JSONObject;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Wire protocol shared with termux-helper/termux_manager.sh. The helper only accepts the
 * commands listed here and only reads requests written into its inbox by a paired app.
 */
public final class HelperProtocol {
    public static final String PROTOCOL = BuildConfig.HELPER_PROTOCOL_VERSION;

    public static final String COMMAND_PING = "ping";
    public static final String COMMAND_SCAN = "scan";
    public static final String COMMAND_PACKAGE_AUDIT = "package_audit";
    public static final String COMMAND_PACKAGE_LIST = "package_list";
    public static final String COMMAND_PACKAGE_REMOVE = "package_remove";
    public static final String COMMAND_PACKAGE_CLEAN_CACHE = "package_clean_cache";
    public static final String COMMAND_CACHE_AUDIT = "cache_audit";
    public static final String COMMAND_PYTHON_AUDIT = "python_audit";
    public static final String COMMAND_LOG_AUDIT = "log_audit";
    public static final String COMMAND_PROJECT_AUDIT = "project_audit";
    public static final String COMMAND_CLEANUP_PREVIEW = "cleanup_preview";
    public static final String COMMAND_CLEANUP_EXECUTE = "cleanup_execute";
    public static final String COMMAND_VERIFY = "verify";
    public static final String COMMAND_SET_PROTECTED = "set_protected";
    public static final String COMMAND_GET_STATUS = "get_status";

    public static final String FIELD_PROTOCOL = "protocol";
    public static final String FIELD_REQUEST_ID = "requestId";
    public static final String FIELD_COMMAND = "command";
    public static final String FIELD_TOKEN = "token";
    public static final String FIELD_APP_PACKAGE = "appPackage";
    public static final String FIELD_CREATED_AT = "createdAt";
    public static final String FIELD_COMPLETED_AT = "completedAt";
    public static final String FIELD_PARAMS = "params";
    public static final String FIELD_OK = "ok";
    public static final String FIELD_DATA = "data";
    public static final String FIELD_ERROR = "error";

    public static final long MAX_REQUEST_AGE_SECONDS = 300L;
    public static final int MAX_RESPONSE_BYTES = 8 * 1024 * 1024;

    private static final Pattern REQUEST_ID_PATTERN = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");

    private static final Set<String> ALLOWED_COMMANDS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    COMMAND_PING,
                    COMMAND_SCAN,
                    COMMAND_PACKAGE_AUDIT,
                    COMMAND_PACKAGE_LIST,
                    COMMAND_PACKAGE_REMOVE,
                    COMMAND_PACKAGE_CLEAN_CACHE,
                    COMMAND_CACHE_AUDIT,
                    COMMAND_PYTHON_AUDIT,
                    COMMAND_LOG_AUDIT,
                    COMMAND_PROJECT_AUDIT,
                    COMMAND_CLEANUP_PREVIEW,
                    COMMAND_CLEANUP_EXECUTE,
                    COMMAND_VERIFY,
                    COMMAND_SET_PROTECTED,
                    COMMAND_GET_STATUS
            )));

    private HelperProtocol() {
    }

    public static String newRequestId() {
        return UUID.randomUUID().toString().toLowerCase(java.util.Locale.US);
    }

    public static boolean isValidRequestId(String requestId) {
        return requestId != null && REQUEST_ID_PATTERN.matcher(requestId).matches();
    }

    public static boolean isAllowedCommand(String command) {
        return command != null && ALLOWED_COMMANDS.contains(command);
    }

    public static Set<String> allowedCommands() {
        return ALLOWED_COMMANDS;
    }

    public static JSONObject buildRequest(String requestId, String command, String token,
                                          String appPackage, JSONObject params)
            throws JSONException {
        if (!isValidRequestId(requestId)) {
            throw new IllegalArgumentException("Invalid request id");
        }
        if (!isAllowedCommand(command)) {
            throw new IllegalArgumentException("Command not allowed");
        }
        if (token == null || token.isEmpty()) {
            throw new IllegalArgumentException("Missing pairing token");
        }
        JSONObject request = new JSONObject();
        request.put(FIELD_PROTOCOL, PROTOCOL);
        request.put(FIELD_REQUEST_ID, requestId);
        request.put(FIELD_COMMAND, command);
        request.put(FIELD_TOKEN, token);
        request.put(FIELD_APP_PACKAGE, appPackage == null ? "" : appPackage);
        request.put(FIELD_CREATED_AT, Instant.now().toString());
        request.put(FIELD_PARAMS, params == null ? new JSONObject() : params);
        return request;
    }

    public static JSONObject buildPairingRequest(String token, String appPackage)
            throws JSONException {
        if (token == null || token.isEmpty()) {
            throw new IllegalArgumentException("Missing pairing token");
        }
        JSONObject request = new JSONObject();
        request.put(FIELD_PROTOCOL, PROTOCOL);
        request.put(FIELD_TOKEN, token);
        request.put(FIELD_APP_PACKAGE, appPackage == null ? "" : appPackage);
        request.put(FIELD_CREATED_AT, Instant.now().toString());
        return request;
    }

    /**
     * Validates only the response envelope. Returns null when the envelope is valid, including
     * responses that report {@code ok=false}; callers must inspect {@link #FIELD_OK}.
     */
    public static String validateEnvelope(JSONObject response, String expectedRequestId,
                                          String expectedCommand) {
        if (response == null) {
            return "Empty response";
        }
        if (!PROTOCOL.equals(response.optString(FIELD_PROTOCOL, ""))) {
            return "Unsupported protocol version";
        }
        if (!expectedRequestId.equals(response.optString(FIELD_REQUEST_ID, ""))) {
            return "Response request id mismatch";
        }
        if (!expectedCommand.equals(response.optString(FIELD_COMMAND, ""))) {
            return "Response command mismatch";
        }
        if (!response.has(FIELD_OK)) {
            return "Response is missing the ok field";
        }
        if (response.optBoolean(FIELD_OK, false) && !response.has(FIELD_DATA)) {
            return "Response is missing data";
        }
        return null;
    }

    public static String responseError(JSONObject response) {
        if (response == null) {
            return "Empty response";
        }
        if (response.optBoolean(FIELD_OK, false)) {
            return null;
        }
        String error = response.optString(FIELD_ERROR, "");
        return error.isEmpty() ? "Helper reported an unspecified failure" : error;
    }

    public static boolean isValidTimestamp(String isoInstant, long maxAgeSeconds) {
        if (isoInstant == null || isoInstant.isEmpty()) {
            return false;
        }
        try {
            Instant instant = Instant.parse(isoInstant);
            long skew = Math.abs(Instant.now().getEpochSecond() - instant.getEpochSecond());
            return skew <= maxAgeSeconds;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
