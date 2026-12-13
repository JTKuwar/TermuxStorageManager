/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.integration;

public final class IntegrationReport {
    private final IntegrationStatus status;
    private final boolean termuxInstalled;
    private final boolean folderConfigured;
    private final boolean runCommandGranted;
    private final boolean taskerInstalled;
    private final boolean paired;
    private final String termuxVersion;
    private final String helperVersion;
    private final String detail;

    public IntegrationReport(IntegrationStatus status, boolean termuxInstalled,
                             boolean folderConfigured, boolean runCommandGranted,
                             boolean taskerInstalled, boolean paired, String termuxVersion,
                             String helperVersion, String detail) {
        this.status = status;
        this.termuxInstalled = termuxInstalled;
        this.folderConfigured = folderConfigured;
        this.runCommandGranted = runCommandGranted;
        this.taskerInstalled = taskerInstalled;
        this.paired = paired;
        this.termuxVersion = termuxVersion == null ? "" : termuxVersion;
        this.helperVersion = helperVersion == null ? "" : helperVersion;
        this.detail = detail == null ? "" : detail;
    }

    public IntegrationStatus getStatus() {
        return status;
    }

    public boolean isTermuxInstalled() {
        return termuxInstalled;
    }

    public boolean isFolderConfigured() {
        return folderConfigured;
    }

    public boolean isRunCommandGranted() {
        return runCommandGranted;
    }

    public boolean isTaskerInstalled() {
        return taskerInstalled;
    }

    public boolean isPaired() {
        return paired;
    }

    public String getTermuxVersion() {
        return termuxVersion;
    }

    public String getHelperVersion() {
        return helperVersion;
    }

    public String getDetail() {
        return detail;
    }

    public boolean isReady() {
        return status == IntegrationStatus.READY || status == IntegrationStatus.READY_LIMITED;
    }
}
