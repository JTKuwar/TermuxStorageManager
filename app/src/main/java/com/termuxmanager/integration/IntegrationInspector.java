/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.integration;

import android.content.Context;

public final class IntegrationInspector {
    private IntegrationInspector() {
    }

    public static IntegrationReport inspect(Context context) {
        SharedStorage storage = new SharedStorage(context);
        TokenStore tokens = new TokenStore(context);

        boolean termuxInstalled = TermuxLauncher.isTermuxInstalled(context);
        boolean folderConfigured = storage.isConfigured();
        boolean granted = TermuxLauncher.isRunCommandPermissionGranted(context);
        boolean taskerInstalled = TermuxLauncher.isTaskerPluginInstalled(context);
        boolean paired = tokens.isPaired();
        String termuxVersion = TermuxLauncher.getTermuxVersion(context);
        String helperVersion = tokens.getHelperVersion();

        if (!termuxInstalled) {
            return report(IntegrationStatus.TERMUX_MISSING, false, folderConfigured, granted,
                    taskerInstalled, paired, termuxVersion, helperVersion,
                    "Termux is not installed");
        }
        if (!folderConfigured) {
            return report(IntegrationStatus.FOLDER_MISSING, true, false, granted,
                    taskerInstalled, paired, termuxVersion, helperVersion,
                    "Select the shared media folder");
        }
        if (!paired) {
            return report(IntegrationStatus.UNPAIRED, true, true, granted,
                    taskerInstalled, false, termuxVersion, helperVersion,
                    "Write the pairing file, then run the setup command in Termux");
        }
        if (!granted && !taskerInstalled) {
            return report(IntegrationStatus.READY_LIMITED, true, true, false,
                    false, true, termuxVersion, helperVersion,
                    "Paired. Grant RUN_COMMAND or process requests manually in Termux");
        }
        return report(IntegrationStatus.READY, true, true, granted, taskerInstalled,
                true, termuxVersion, helperVersion,
                granted ? "Termux RUN_COMMAND is available" : "Using Termux:Tasker");
    }

    private static IntegrationReport report(IntegrationStatus status, boolean termuxInstalled,
                                            boolean folderConfigured, boolean granted,
                                            boolean taskerInstalled, boolean paired,
                                            String termuxVersion, String helperVersion,
                                            String detail) {
        return new IntegrationReport(status, termuxInstalled, folderConfigured, granted,
                taskerInstalled, paired, termuxVersion, helperVersion, detail);
    }
}
