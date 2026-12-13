/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.models;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

public final class PackageListResultTest {
    @Test
    public void parsesPackagesAndRemovability() throws Exception {
        JSONObject data = new JSONObject("{"
                + "\"helperVersion\":\"0.2.0\","
                + "\"scannedAt\":1765540000000,"
                + "\"packageCount\":3,"
                + "\"totalInstalledBytes\":4096,"
                + "\"cacheBytes\":512,"
                + "\"packages\":["
                + "{\"name\":\"bash\",\"version\":\"5.3\",\"sizeBytes\":1024,"
                + "\"essential\":true,\"system\":true},"
                + "{\"name\":\"jq\",\"version\":\"1.7\",\"sizeBytes\":1024,"
                + "\"essential\":false,\"system\":true},"
                + "{\"name\":\"curl\",\"version\":\"8.9\",\"sizeBytes\":2048,"
                + "\"essential\":false,\"system\":false}"
                + "]}");

        PackageListResult result = PackageListResult.fromResponseData(data);

        assertTrue(result.isValid());
        assertEquals("0.2.0", result.getHelperVersion());
        assertEquals(3, result.getPackageCount());
        assertEquals(4096L, result.getTotalInstalledBytes());
        assertEquals(512L, result.getCacheBytes());
        assertEquals(3, result.getPackages().size());
        assertTrue(result.getPackages().get(0).isEssential());
        assertFalse(result.getPackages().get(0).isRemovable());
        assertFalse(result.getPackages().get(1).isRemovable());
        assertTrue(result.getPackages().get(2).isRemovable());
    }

    @Test
    public void missingTimestampIsInvalid() throws Exception {
        PackageListResult result = PackageListResult.fromResponseData(
                new JSONObject("{\"packages\":[]}"));

        assertFalse(result.isValid());
        assertTrue(result.getPackages().isEmpty());
    }
}
