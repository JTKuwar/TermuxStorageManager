/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class PathGuardTest {
    private static final String HOME = "/data/data/com.termux/files/home";
    private static final String PREFIX = "/data/data/com.termux/files/usr";

    @Test
    public void normalizesAbsolutePath() {
        assertEquals("/data/data/com.termux/files/home",
                PathGuard.normalizeAbsolute("/data//data/./com.termux/files/home/"));
    }

    @Test
    public void rejectsTraversalAboveRoot() {
        assertNull(PathGuard.normalizeAbsolute("/data/../../etc/passwd"));
        assertNull(PathGuard.normalizeAbsolute("../home"));
        assertNull(PathGuard.normalizeAbsolute("data/home"));
        assertNull(PathGuard.normalizeAbsolute(""));
        assertNull(PathGuard.normalizeAbsolute(null));
    }

    @Test
    public void rejectsControlCharacters() {
        assertNull(PathGuard.normalizeAbsolute(HOME + "/bad\nname"));
        assertNull(PathGuard.normalizeAbsolute(HOME + "/bad\u0000name"));
    }

    @Test
    public void containmentIsPrefixAware() {
        assertTrue(PathGuard.isWithin(HOME, HOME + "/project"));
        assertTrue(PathGuard.isWithin(HOME, HOME));
        assertFalse(PathGuard.isWithin(HOME, HOME + "-other/project"));
        assertFalse(PathGuard.isWithin(HOME, PREFIX + "/bin"));
        assertFalse(PathGuard.isWithin(HOME, HOME + "/../usr/bin"));
    }

    @Test
    public void protectsDescendantsAndEquals() {
        assertTrue(PathGuard.isProtected(
                Arrays.asList(HOME + "/private_data"), HOME + "/private_data"));
        assertTrue(PathGuard.isProtected(
                Arrays.asList(HOME + "/private_data"), HOME + "/private_data/data"));
        assertFalse(PathGuard.isProtected(
                Arrays.asList(HOME + "/private_data"), HOME + "/private_data2"));
        assertFalse(PathGuard.isProtected(Collections.emptyList(), HOME + "/x"));
    }

    @Test
    public void safeTermuxPathRequiresKnownRoot() {
        assertTrue(PathGuard.isSafeTermuxPath(HOME, PREFIX, HOME + "/a"));
        assertTrue(PathGuard.isSafeTermuxPath(HOME, PREFIX, PREFIX + "/lib/a"));
        assertFalse(PathGuard.isSafeTermuxPath(HOME, PREFIX, "/sdcard/DCIM"));
    }
}
