/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.integration;

public enum IntegrationStatus {
    TERMUX_MISSING,
    FOLDER_MISSING,
    UNPAIRED,
    READY,
    READY_LIMITED,
    ERROR
}
