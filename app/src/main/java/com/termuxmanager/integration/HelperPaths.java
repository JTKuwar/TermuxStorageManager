/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.integration;

import com.termuxmanager.BuildConfig;

public final class HelperPaths {
    public static final String TERMUX_PACKAGE = "com.termux";
    public static final String TERMUX_TASKER_PACKAGE = "com.termux.tasker";

    public static final String RUN_COMMAND_SERVICE = "com.termux.app.RunCommandService";
    public static final String RUN_COMMAND_ACTION = "com.termux.RUN_COMMAND";
    public static final String ACTION_TASK = "com.termux.tasker.ACTION_TASK";

    public static final String EXTRA_RUN_COMMAND_PATH = "com.termux.RUN_COMMAND_PATH";
    public static final String EXTRA_RUN_COMMAND_ARGUMENTS = "com.termux.RUN_COMMAND_ARGUMENTS";
    public static final String EXTRA_RUN_COMMAND_WORKDIR = "com.termux.RUN_COMMAND_WORKDIR";
    public static final String EXTRA_RUN_COMMAND_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND";
    public static final String EXTRA_RUN_COMMAND_SESSION_ACTION =
            "com.termux.RUN_COMMAND_SESSION_ACTION";
    public static final String EXTRA_RUN_COMMAND_LABEL = "com.termux.RUN_COMMAND_COMMAND_LABEL";
    public static final String EXTRA_RUN_COMMAND_DESCRIPTION =
            "com.termux.RUN_COMMAND_COMMAND_DESCRIPTION";

    public static final String EXTRA_TASK_EXECUTABLE = "com.termux.tasker.EXTRA_TASK_EXECUTABLE";
    public static final String EXTRA_TASK_WORKDIR = "com.termux.tasker.EXTRA_TASK_WORKDIR";
    public static final String EXTRA_TASK_STDIN = "com.termux.tasker.EXTRA_TASK_STDIN";

    public static final String PERMISSION_RUN_COMMAND = "com.termux.permission.RUN_COMMAND";

    public static final String TERMUX_HOME = "/data/data/com.termux/files/home";
    public static final String TERMUX_PREFIX = "/data/data/com.termux/files/usr";
    public static final String TERMUX_BASH = "/data/data/com.termux/files/usr/bin/bash";

    public static final String HELPER_INSTALL_PATH = BuildConfig.HELPER_INSTALL_PATH;
    public static final String TASKER_HELPER_INSTALL_PATH =
            TERMUX_HOME + "/.termux/tasker/tsm-handle.sh";

    /**
     * Shared, user-selected media directory. Termux writes here through
     * ~/storage/shared/Android/media/com.termuxmanager; the app accesses the same folder via SAF.
     * The literal name is intentionally stable across debug and release builds so the helper
     * setup instructions never change. Do not install debug and release builds at the same time.
     */
    public static final String SHARED_MEDIA_DIR_NAME = "com.termuxmanager";
    public static final String SHARED_MEDIA_PATH =
            TERMUX_HOME + "/storage/shared/Android/media/" + SHARED_MEDIA_DIR_NAME;

    public static final String DIR_INBOX = "inbox";
    public static final String DIR_OUTBOX = "outbox";
    public static final String DIR_SETUP = "setup";
    public static final String DIR_STATE = "state";
    public static final String DIR_EXPORTS = "exports";
    public static final String DIR_BACKUPS = "backups";
    public static final String DIR_MANIFESTS = "manifests";
    public static final String DIR_HELPER = "helper";

    public static final String[] SHARED_SUBDIRS = {
            DIR_INBOX, DIR_OUTBOX, DIR_SETUP, DIR_STATE, DIR_EXPORTS, DIR_BACKUPS, DIR_MANIFESTS
    };

    /**
     * Absolute Termux-side path of the bundled install script after the app extracts the helper
     * into the shared media folder. The command runs through the Termux shell, so the
     * {@code ~/storage/shared} symlink and the absolute HOME path resolve to the same file.
     */
    public static final String SHARED_HELPER_DIR = SHARED_MEDIA_PATH + "/" + DIR_HELPER;
    public static final String HELPER_SHARED_INSTALL_PATH = SHARED_HELPER_DIR + "/install.sh";

    /**
     * Single copy-paste command that installs, pairs, and enables RUN_COMMAND in one pass.
     */
    public static final String EASY_INSTALL_COMMAND =
            "bash " + HELPER_SHARED_INSTALL_PATH + " --setup --enable-run-command";

    private HelperPaths() {
    }
}
