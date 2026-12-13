/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.integration;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.security.SecureRandom;

/**
 * Stores the pairing token in app-private preferences. The token is never written to logs or
 * exported. The helper keeps the matching token in ~/.termux-manager/token with mode 0600.
 */
public final class TokenStore {
    private static final String PREFS = "helper_auth";
    private static final String KEY_TOKEN = "pairing_token";
    private static final String KEY_PAIRED = "paired";
    private static final String KEY_PAIRED_AT = "paired_at";
    private static final String KEY_HELPER_VERSION = "helper_version";

    private final SharedPreferences preferences;

    public TokenStore(Context context) {
        this.preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public synchronized String getOrCreateToken() {
        String existing = preferences.getString(KEY_TOKEN, null);
        if (existing != null && !existing.isEmpty()) {
            return existing;
        }
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        String token = Base64.encodeToString(bytes,
                Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
        preferences.edit().putString(KEY_TOKEN, token).apply();
        return token;
    }

    public String getToken() {
        return preferences.getString(KEY_TOKEN, null);
    }

    public boolean hasToken() {
        String token = getToken();
        return token != null && !token.isEmpty();
    }

    public boolean isPaired() {
        return preferences.getBoolean(KEY_PAIRED, false) && hasToken();
    }

    public void markPaired(String helperVersion) {
        preferences.edit()
                .putBoolean(KEY_PAIRED, true)
                .putLong(KEY_PAIRED_AT, System.currentTimeMillis())
                .putString(KEY_HELPER_VERSION, helperVersion == null ? "" : helperVersion)
                .apply();
    }

    public long getPairedAt() {
        return preferences.getLong(KEY_PAIRED_AT, 0L);
    }

    public String getHelperVersion() {
        return preferences.getString(KEY_HELPER_VERSION, "");
    }

    public void clear() {
        preferences.edit().clear().apply();
    }
}
