/*
 * Copyright (C) 2026 Termux Storage Manager contributors
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.termuxmanager.utils;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;

/**
 * Lexical path validation used by the Android layer. The Termux helper performs the
 * authoritative filesystem-level check (realpath + symlink inspection) before any deletion.
 */
public final class PathGuard {
    private PathGuard() {
    }

    /**
     * Normalizes an absolute POSIX path. Returns {@code null} when the input is not a safe
     * absolute path, contains control characters, or would escape the filesystem root.
     */
    public static String normalizeAbsolute(String input) {
        if (input == null || input.isEmpty()) {
            return null;
        }
        if (!input.startsWith("/")) {
            return null;
        }
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c < 0x20 || c == 0x7F) {
                return null;
            }
        }

        String[] raw = input.split("/+", -1);
        Deque<String> parts = new ArrayDeque<>();
        for (String part : raw) {
            if (part.isEmpty() || ".".equals(part)) {
                continue;
            }
            if ("..".equals(part)) {
                if (parts.isEmpty()) {
                    return null;
                }
                parts.removeLast();
                continue;
            }
            parts.addLast(part);
        }

        if (parts.isEmpty()) {
            return "/";
        }
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            builder.append('/').append(part);
        }
        return builder.toString();
    }

    public static boolean isWithin(String root, String path) {
        String normalizedRoot = normalizeAbsolute(root);
        String normalizedPath = normalizeAbsolute(path);
        if (normalizedRoot == null || normalizedPath == null) {
            return false;
        }
        if (normalizedPath.equals(normalizedRoot)) {
            return true;
        }
        if ("/".equals(normalizedRoot)) {
            return normalizedPath.startsWith("/");
        }
        return normalizedPath.startsWith(normalizedRoot + "/");
    }

    public static boolean isWithinAny(Collection<String> roots, String path) {
        if (roots == null || roots.isEmpty()) {
            return false;
        }
        for (String root : roots) {
            if (isWithin(root, path)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns true when {@code path} equals or is a descendant of any protected path.
     */
    public static boolean isProtected(Collection<String> protectedPaths, String path) {
        if (protectedPaths == null || protectedPaths.isEmpty()) {
            return false;
        }
        String normalized = normalizeAbsolute(path);
        if (normalized == null) {
            return true;
        }
        for (String protectedPath : protectedPaths) {
            if (isWithin(protectedPath, normalized)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isSafeTermuxPath(String homeRoot, String prefixRoot, String path) {
        return isWithin(homeRoot, path) || isWithin(prefixRoot, path);
    }
}
