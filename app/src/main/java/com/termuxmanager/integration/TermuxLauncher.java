/*
 * Copyright (C) 2026 Storage Cleaner for Termux contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.integration;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import androidx.core.content.ContextCompat;

/**
 * Launches the installed helper through Termux's supported RUN_COMMAND service. Only fixed
 * arguments are sent; the app never forwards user text as a shell command.
 */
public final class TermuxLauncher {
    public static final class Result {
        private final boolean ok;
        private final String method;
        private final String error;

        private Result(boolean ok, String method, String error) {
            this.ok = ok;
            this.method = method;
            this.error = error;
        }

        public static Result ok(String method) {
            return new Result(true, method, "");
        }

        public static Result error(String message) {
            return new Result(false, "", message);
        }

        public boolean isOk() {
            return ok;
        }

        public String getMethod() {
            return method;
        }

        public String getError() {
            return error;
        }
    }

    private TermuxLauncher() {
    }

    public static boolean isPackageInstalled(Context context, String packageName) {
        try {
            context.getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static boolean isTermuxInstalled(Context context) {
        return isPackageInstalled(context, HelperPaths.TERMUX_PACKAGE);
    }

    public static boolean isTaskerPluginInstalled(Context context) {
        return isPackageInstalled(context, HelperPaths.TERMUX_TASKER_PACKAGE);
    }

    public static boolean isRunCommandPermissionGranted(Context context) {
        try {
            return ContextCompat.checkSelfPermission(context,
                    HelperPaths.PERMISSION_RUN_COMMAND) == PackageManager.PERMISSION_GRANTED;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static String getTermuxVersion(Context context) {
        try {
            return context.getPackageManager()
                    .getPackageInfo(HelperPaths.TERMUX_PACKAGE, 0).versionName;
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return "";
        }
    }

    public static Result launchHelper(Context context, String requestId) {
        if (!isTermuxInstalled(context)) {
            return Result.error("Termux is not installed");
        }
        if (isRunCommandPermissionGranted(context)) {
            Result runCommand = launchRunCommand(context, requestId);
            if (runCommand.isOk()) {
                return runCommand;
            }
            if (isTaskerPluginInstalled(context)) {
                Result tasker = launchTasker(context);
                if (tasker.isOk()) {
                    return tasker;
                }
            }
            return runCommand;
        }
        if (isTaskerPluginInstalled(context)) {
            Result tasker = launchTasker(context);
            if (tasker.isOk()) {
                return tasker;
            }
            return tasker;
        }
        return Result.error(
                "Termux RUN_COMMAND permission is not granted. Enable allow-external-apps in "
                        + "Termux and grant the permission, or process requests manually.");
    }

    /**
     * Installs the bundled helper by running its install script from the shared media folder.
     * Only used when the user taps the one-tap install button and has granted RUN_COMMAND.
     */
    public static Result launchInstall(Context context) {
        if (!isTermuxInstalled(context)) {
            return Result.error("Termux is not installed");
        }
        if (!isRunCommandPermissionGranted(context)) {
            return Result.error("RUN_COMMAND permission is not granted");
        }
        try {
            Intent intent = new Intent();
            intent.setClassName(HelperPaths.TERMUX_PACKAGE, HelperPaths.RUN_COMMAND_SERVICE);
            intent.setAction(HelperPaths.RUN_COMMAND_ACTION);
            intent.putExtra(HelperPaths.EXTRA_RUN_COMMAND_PATH, HelperPaths.TERMUX_BASH);
            intent.putExtra(HelperPaths.EXTRA_RUN_COMMAND_ARGUMENTS, new String[]{
                    HelperPaths.HELPER_SHARED_INSTALL_PATH, "--setup", "--enable-run-command"});
            intent.putExtra(HelperPaths.EXTRA_RUN_COMMAND_WORKDIR, HelperPaths.TERMUX_HOME);
            intent.putExtra(HelperPaths.EXTRA_RUN_COMMAND_BACKGROUND, true);
            intent.putExtra(HelperPaths.EXTRA_RUN_COMMAND_SESSION_ACTION, "3");
            intent.putExtra(HelperPaths.EXTRA_RUN_COMMAND_LABEL, "Storage Cleaner for Termux");
            intent.putExtra(HelperPaths.EXTRA_RUN_COMMAND_DESCRIPTION,
                    "Install the Storage Cleaner for Termux helper");
            context.startService(intent);
            return Result.ok("run_command");
        } catch (RuntimeException e) {
            return Result.error("Could not start Termux RUN_COMMAND: " + safeMessage(e));
        }
    }

    private static Result launchRunCommand(Context context, String requestId) {
        try {
            Intent intent = new Intent();
            intent.setClassName(HelperPaths.TERMUX_PACKAGE, HelperPaths.RUN_COMMAND_SERVICE);
            intent.setAction(HelperPaths.RUN_COMMAND_ACTION);
            intent.putExtra(HelperPaths.EXTRA_RUN_COMMAND_PATH, HelperPaths.TERMUX_BASH);
            intent.putExtra(HelperPaths.EXTRA_RUN_COMMAND_ARGUMENTS,
                    new String[]{HelperPaths.HELPER_INSTALL_PATH, "handle", requestId});
            intent.putExtra(HelperPaths.EXTRA_RUN_COMMAND_WORKDIR, HelperPaths.TERMUX_HOME);
            intent.putExtra(HelperPaths.EXTRA_RUN_COMMAND_BACKGROUND, true);
            intent.putExtra(HelperPaths.EXTRA_RUN_COMMAND_SESSION_ACTION, "3");
            intent.putExtra(HelperPaths.EXTRA_RUN_COMMAND_LABEL, "Storage Cleaner for Termux");
            intent.putExtra(HelperPaths.EXTRA_RUN_COMMAND_DESCRIPTION,
                    "Process one Storage Cleaner for Termux request");
            context.startService(intent);
            return Result.ok("run_command");
        } catch (RuntimeException e) {
            return Result.error("Could not start Termux RUN_COMMAND: " + safeMessage(e));
        }
    }

    /**
     * Best-effort Termux:Tasker fallback. The installer adds ~/.termux/tasker/tsm-handle.sh,
     * which processes the next pending request. RUN_COMMAND remains the primary mechanism.
     */
    private static Result launchTasker(Context context) {
        try {
            Intent intent = new Intent(HelperPaths.ACTION_TASK);
            intent.setPackage(HelperPaths.TERMUX_TASKER_PACKAGE);
            intent.putExtra(HelperPaths.EXTRA_TASK_EXECUTABLE,
                    HelperPaths.TASKER_HELPER_INSTALL_PATH);
            intent.putExtra(HelperPaths.EXTRA_TASK_WORKDIR, HelperPaths.TERMUX_HOME);
            intent.putExtra(HelperPaths.EXTRA_TASK_STDIN, "");
            context.sendBroadcast(intent);
            return Result.ok("termux_tasker");
        } catch (RuntimeException e) {
            return Result.error("Could not start Termux:Tasker: " + safeMessage(e));
        }
    }

    public static boolean openTermux(Context context) {
        Intent intent = context.getPackageManager()
                .getLaunchIntentForPackage(HelperPaths.TERMUX_PACKAGE);
        if (intent == null) {
            return false;
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(intent);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String safeMessage(Throwable throwable) {
        String message = throwable.getMessage();
        return message == null || message.isEmpty()
                ? throwable.getClass().getSimpleName()
                : message;
    }
}
