/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.protectedpaths;

import com.termuxmanager.integration.HelperPaths;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Safety-first defaults. These paths are protected even before the first scan. The helper keeps
 * its own copy and enforces protection independently of the app.
 */
public final class ProtectedDefaults {
    private ProtectedDefaults() {
    }

    public static List<String> suggestedPaths() {
        String home = HelperPaths.TERMUX_HOME;
        return Collections.unmodifiableList(Arrays.asList(
                home + "/.ssh",
                home + "/.gnupg",
                home + "/.config",
                home + "/.git",
                home + "/.termux",
                home + "/.android",
                home + "/.termux-manager",
                home + "/android-sdk",
                home + "/storage"
        ));
    }

    public static String descriptionFor(String path) {
        if (path == null) {
            return "Protected directory";
        }
        if (path.endsWith("/.ssh")) {
            return "SSH keys and credentials";
        }
        if (path.endsWith("/.gnupg")) {
            return "GPG keys and credentials";
        }
        if (path.endsWith("/.config")) {
            return "Application configuration";
        }
        if (path.endsWith("/.git")) {
            return "Git history and repository metadata";
        }
        if (path.endsWith("/.termux")) {
            return "Termux configuration and keys";
        }
        if (path.endsWith("/.android")) {
            return "Android debug and signing data";
        }
        if (path.endsWith("/.termux-manager")) {
            return "Storage Cleaner for Termux helper";
        }
        if (path.endsWith("/android-sdk")) {
            return "Android SDK installation";
        }
        if (path.endsWith("/storage")) {
            return "Shared storage symlink";
        }
        return "User-protected directory";
    }
}
