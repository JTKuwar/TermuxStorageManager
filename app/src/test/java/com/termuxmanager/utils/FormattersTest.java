/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.utils;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class FormattersTest {
    @Test
    public void formatsBytes() {
        assertEquals("0 B", Formatters.formatBytes(0));
        assertEquals("512 B", Formatters.formatBytes(512));
        assertEquals("1.0 KiB", Formatters.formatBytes(1024));
        assertEquals("1.5 MiB", Formatters.formatBytes(1024L * 1024L + 512L * 1024L));
        assertEquals("2.0 GiB", Formatters.formatBytes(2L * 1024L * 1024L * 1024L));
        assertEquals("—", Formatters.formatBytes(-1));
    }

    @Test
    public void formatsPercent() {
        assertEquals("50.0%", Formatters.formatPercent(50, 100));
        assertEquals("<1%", Formatters.formatPercent(1, 1000));
        assertEquals("—", Formatters.formatPercent(1, 0));
    }
}
