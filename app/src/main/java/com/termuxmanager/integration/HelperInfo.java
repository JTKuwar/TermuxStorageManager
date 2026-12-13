/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.integration;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class HelperInfo {
    private final String helperVersion;
    private final String termuxVersion;
    private final String homePath;
    private final String prefixPath;
    private final boolean paired;
    private final List<String> availableCommands;

    private HelperInfo(String helperVersion, String termuxVersion, String homePath,
                       String prefixPath, boolean paired, List<String> availableCommands) {
        this.helperVersion = helperVersion;
        this.termuxVersion = termuxVersion;
        this.homePath = homePath;
        this.prefixPath = prefixPath;
        this.paired = paired;
        this.availableCommands = availableCommands;
    }

    public static HelperInfo fromResponseData(JSONObject data) {
        if (data == null) {
            data = new JSONObject();
        }
        List<String> commands = new ArrayList<>();
        JSONArray array = data.optJSONArray("availableCommands");
        if (array != null) {
            for (int i = 0; i < array.length(); i++) {
                String value = array.optString(i, "");
                if (!value.isEmpty()) {
                    commands.add(value);
                }
            }
        }
        return new HelperInfo(
                data.optString("helperVersion", ""),
                data.optString("termuxVersion", ""),
                data.optString("homePath", ""),
                data.optString("prefixPath", ""),
                data.optBoolean("paired", false),
                Collections.unmodifiableList(commands));
    }

    public String getHelperVersion() {
        return helperVersion;
    }

    public String getTermuxVersion() {
        return termuxVersion;
    }

    public String getHomePath() {
        return homePath;
    }

    public String getPrefixPath() {
        return prefixPath;
    }

    public boolean isPaired() {
        return paired;
    }

    public List<String> getAvailableCommands() {
        return availableCommands;
    }
}
