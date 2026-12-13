#!/data/data/com.termux/files/usr/bin/bash
# Copyright (C) 2026 Termux Storage Manager contributors
# SPDX-License-Identifier: GPL-3.0-only


set -u
umask 077

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" >/dev/null 2>&1 && pwd)"
export HOME="${HOME:-/data/data/com.termux/files/home}"
TARGET="$HOME/.termux-manager"

ENABLE_RUN_COMMAND=0
SETUP=0
for arg in "$@"; do
    case "$arg" in
        --enable-run-command)
            ENABLE_RUN_COMMAND=1
            ;;
        --setup)
            SETUP=1
            ;;
        *)
            printf 'error: unknown option: %s\n' "$arg" >&2
            exit 2
            ;;
    esac
done

if ! command -v jq >/dev/null 2>&1; then
    printf 'jq is required. Attempting to install it with pkg...\n'
    if command -v pkg >/dev/null 2>&1; then
        pkg install -y jq || true
    fi
    if ! command -v jq >/dev/null 2>&1; then
        printf 'error: jq is required. Install it with: pkg install jq\n' >&2
        exit 1
    fi
fi

mkdir -p -- "$TARGET/lib" || exit 1

install -m 700 -- "$SCRIPT_DIR/termux_manager.sh" "$TARGET/termux_manager.sh" || exit 1
install -m 600 -- "$SCRIPT_DIR/lib/common.sh" "$TARGET/lib/common.sh" || exit 1
install -m 600 -- "$SCRIPT_DIR/lib/scan.sh" "$TARGET/lib/scan.sh" || exit 1
install -m 600 -- "$SCRIPT_DIR/lib/cleanup.sh" "$TARGET/lib/cleanup.sh" || exit 1
install -m 600 -- "$SCRIPT_DIR/lib/packages.sh" "$TARGET/lib/packages.sh" || exit 1

mkdir -p -- "$TARGET/lib" || exit 1
chmod 700 -- "$TARGET" "$TARGET/lib" 2>/dev/null || true

mkdir -p -- "$HOME/.termux/tasker" || true
cat >"$HOME/.termux/tasker/tsm-handle.sh" <<'EOF'
#!/data/data/com.termux/files/usr/bin/bash
exec "$HOME/.termux-manager/termux_manager.sh" process
EOF
chmod 700 -- "$HOME/.termux/tasker/tsm-handle.sh" 2>/dev/null || true

if [[ -e "$HOME/storage/shared" ]]; then
    SHARED_BASE="$HOME/storage/shared/Android/media"
    if [[ -d "$SHARED_BASE/com.termux/com.termuxmanager" ]]; then
        SHARED_ROOT="$SHARED_BASE/com.termux/com.termuxmanager"
    else
        SHARED_ROOT="$SHARED_BASE/com.termuxmanager"
    fi
    mkdir -p -- \
        "$SHARED_ROOT/inbox" \
        "$SHARED_ROOT/outbox" \
        "$SHARED_ROOT/setup" \
        "$SHARED_ROOT/state" \
        "$SHARED_ROOT/exports" \
        "$SHARED_ROOT/backups" \
        "$SHARED_ROOT/manifests" || true
fi

printf 'Installed helper to %s\n' "$TARGET"

if [[ -e "$HOME/storage/shared" ]]; then
    printf 'Shared mailbox is available.\n'
else
    printf 'Run termux-setup-storage, then run the installer again (or run setup).\n'
fi

if ((SETUP == 1)); then
    if [[ ! -e "$HOME/storage/shared" ]]; then
        printf 'error: run termux-setup-storage first, then run this installer again.\n' >&2
        exit 1
    fi
    if ((ENABLE_RUN_COMMAND == 1)); then
        bash "$TARGET/termux_manager.sh" setup --enable-run-command || exit 1
    else
        bash "$TARGET/termux_manager.sh" setup || exit 1
    fi
    printf '\nSetup complete. Return to the app and tap "Test".\n'
    printf 'Helper status: bash %s/termux_manager.sh status\n' "$TARGET"
    exit 0
fi

printf '\nNext steps:\n'
printf '1. In the app, choose the shared folder and press "Pair helper".\n'
printf '2. In Termux, run: bash %s/termux_manager.sh setup\n' "$TARGET"

if ((ENABLE_RUN_COMMAND == 1)); then
    # shellcheck source=lib/common.sh
    source "$TARGET/lib/common.sh"
    tsm_enable_run_command || true
else
    printf '\nTo enable app-initiated scans, run:\n'
    printf '  bash %s/termux_manager.sh enable-run-command\n' "$TARGET"
fi

printf '\nHelper status: bash %s/termux_manager.sh status\n' "$TARGET"
