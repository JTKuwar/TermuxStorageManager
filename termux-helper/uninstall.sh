#!/data/data/com.termux/files/usr/bin/bash
# Copyright (C) 2026 Termux Storage Manager contributors
# SPDX-License-Identifier: GPL-3.0-only


set -u
umask 077

export HOME="${HOME:-/data/data/com.termux/files/home}"
TARGET="$HOME/.termux-manager"
SHARED="$HOME/storage/shared/Android/media/com.termuxmanager"

printf 'This removes the helper scripts, pairing token and helper log.\n'
printf 'It does NOT delete user projects, caches, protected data or the shared export folder.\n'
printf 'Continue? [y/N] '
read -r answer
case "$answer" in
    y|Y|yes|YES)
        ;;
    *)
        printf 'Cancelled.\n'
        exit 0
        ;;
esac

rm -f -- "$HOME/.termux/tasker/tsm-handle.sh"
rm -f -- "$TARGET/termux_manager.sh" "$TARGET/lib/common.sh" "$TARGET/lib/scan.sh" \
    "$TARGET/lib/cleanup.sh" "$TARGET/lib/packages.sh" "$TARGET/token" "$TARGET/protected.json" "$TARGET/helper.log"
rmdir -- "$TARGET/lib" 2>/dev/null || true
rmdir -- "$TARGET" 2>/dev/null || true

printf 'Helper removed. Shared mailbox left untouched at %s\n' "$SHARED"
printf 'Because shared storage is shared, remove that folder manually if you no longer need reports.\n'
