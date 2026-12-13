/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.utils;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class Formatters {
    private static final String[] UNITS = {"B", "KiB", "MiB", "GiB", "TiB", "PiB"};
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US);

    private Formatters() {
    }

    public static String formatBytes(long bytes) {
        if (bytes < 0L) {
            return "—";
        }
        if (bytes < 1024L) {
            return bytes + " B";
        }
        double value = bytes;
        int unit = 0;
        while (value >= 1024.0 && unit < UNITS.length - 1) {
            value /= 1024.0;
            unit++;
        }
        return String.format(Locale.US, "%.1f %s", value, UNITS[unit]);
    }

    public static String formatPercent(long used, long total) {
        if (total <= 0L) {
            return "—";
        }
        double percent = (used * 100.0) / total;
        if (percent < 1.0 && used > 0L) {
            return "<1%";
        }
        return String.format(Locale.US, "%.1f%%", percent);
    }

    public static String formatDateTime(long epochMillis) {
        if (epochMillis <= 0L) {
            return "—";
        }
        try {
            return DATE_TIME.format(
                    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()));
        } catch (RuntimeException e) {
            return "—";
        }
    }

    public static String formatIsoInstant(long epochMillis) {
        if (epochMillis <= 0L) {
            return "";
        }
        return Instant.ofEpochMilli(epochMillis).toString();
    }

    public static String formatCount(long value) {
        return String.format(Locale.US, "%,d", value);
    }
}
