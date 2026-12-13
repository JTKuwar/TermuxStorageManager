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

public final class ScanResultTest {
    @Test
    public void parsesSummaryAndCandidates() throws Exception {
        JSONObject data = new JSONObject("{"
                + "\"helperVersion\":\"0.1.0\","
                + "\"homePath\":\"/data/data/com.termux/files/home\","
                + "\"prefixPath\":\"/data/data/com.termux/files/usr\","
                + "\"scannedAt\":1765540000000,"
                + "\"homeBytes\":1024,"
                + "\"prefixBytes\":2048,"
                + "\"reclaimableBytes\":768,"
                + "\"protectedCount\":3,"
                + "\"largestDirectories\":[{\"path\":\"/home/project\",\"sizeBytes\":900,"
                + "\"fileCount\":2,\"directoryCount\":1,\"lastModified\":1700000000000}],"
                + "\"candidates\":["
                + "{\"id\":\"a\",\"name\":\"cache\",\"path\":\"/home/.cache\",\"sizeBytes\":512,"
                + "\"reason\":\"cache\",\"consequences\":\"slower\",\"regeneration\":\"auto\","
                + "\"safety\":\"GREEN\",\"backupRecommended\":false,\"protected\":false},"
                + "{\"id\":\"b\",\"name\":\"npm\",\"path\":\"/home/node_modules\",\"sizeBytes\":256,"
                + "\"reason\":\"deps\",\"consequences\":\"reinstall\",\"regeneration\":\"npm\","
                + "\"safety\":\"YELLOW\",\"backupRecommended\":true,\"protected\":false},"
                + "{\"id\":\"c\",\"name\":\"data\",\"path\":\"/home/private\",\"sizeBytes\":128,"
                + "\"reason\":\"data\",\"consequences\":\"lost\",\"regeneration\":\"none\","
                + "\"safety\":\"RED\",\"backupRecommended\":true,\"protected\":true}"
                + "]"
                + "}");

        ScanResult result = ScanResult.fromResponseData(data);

        assertTrue(result.isValid());
        assertEquals(1024L, result.getHomeBytes());
        assertEquals(2048L, result.getPrefixBytes());
        assertEquals(768L, result.getReclaimableBytes());
        assertEquals(3, result.getProtectedCount());
        assertEquals(1, result.getLargestDirectories().size());
        assertEquals(3, result.getCandidateCount());
        assertEquals(768L, result.getSelectableBytes());
        assertTrue(result.getCandidates().get(0).isSelectable());
        assertTrue(result.getCandidates().get(1).isSelectable());
        assertFalse(result.getCandidates().get(2).isSelectable());
    }

    @Test
    public void defaultsMissingSafetyToRedAndMissingTimestampIsInvalid() throws Exception {
        JSONObject data = new JSONObject("{\"candidates\":[{\"id\":\"a\",\"name\":\"x\","
                + "\"path\":\"/x\",\"sizeBytes\":10}]}");

        ScanResult result = ScanResult.fromResponseData(data);

        assertFalse(result.isValid());
        assertEquals(SafetyLevel.RED, result.getCandidates().get(0).getSafetyLevel());
        assertFalse(result.getCandidates().get(0).isSelectable());
        assertEquals(0L, result.getSelectableBytes());
    }
}
