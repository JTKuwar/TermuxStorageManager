/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.utils;

import android.content.Context;

import androidx.documentfile.provider.DocumentFile;

import com.termuxmanager.integration.SharedStorage;

import java.io.PrintWriter;
import java.io.StringWriter;

/** Writes crash details to the shared SAF folder so Termux can read them without root. */
public final class Diagnostics {
    public static final String CRASH_FILE = "last_crash.txt";

    private Diagnostics() {
    }

    public static String stackTrace(Throwable throwable) {
        StringWriter writer = new StringWriter();
        throwable.printStackTrace(new PrintWriter(writer));
        return writer.toString();
    }

    public static void record(Context context, String label, Throwable throwable) {
        try {
            SharedStorage storage = new SharedStorage(context);
            if (!storage.isConfigured()) {
                return;
            }
            DocumentFile setup = storage.getSetupDir();
            if (setup == null) {
                return;
            }
            storage.writeText(setup, CRASH_FILE,
                    label + "\n" + stackTrace(throwable));
        } catch (Throwable ignored) {
            // Diagnostics must never hide the original failure.
        }
    }
}
