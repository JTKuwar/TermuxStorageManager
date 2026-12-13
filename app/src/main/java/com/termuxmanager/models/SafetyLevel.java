/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.models;

/**
 * Cleanup safety classification. RED items are never deleted automatically and are not
 * selectable for bulk cleanup. The helper re-checks this classification independently.
 */
public enum SafetyLevel {
    GREEN("GREEN", true),
    YELLOW("YELLOW", true),
    RED("RED", false);

    private final String label;
    private final boolean bulkSelectable;

    SafetyLevel(String label, boolean bulkSelectable) {
        this.label = label;
        this.bulkSelectable = bulkSelectable;
    }

    public String getLabel() {
        return label;
    }

    public boolean isBulkSelectable() {
        return bulkSelectable;
    }

    public static SafetyLevel fromString(String value) {
        if (value == null) {
            return RED;
        }
        switch (value.trim().toUpperCase(java.util.Locale.US)) {
            case "GREEN":
                return GREEN;
            case "YELLOW":
                return YELLOW;
            default:
                return RED;
        }
    }
}
