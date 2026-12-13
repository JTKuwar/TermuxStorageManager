#!/data/data/com.termux/files/usr/bin/bash
# Copyright (C) 2026 Termux Storage Manager contributors
# SPDX-License-Identifier: GPL-3.0-only


set -u
umask 077

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" >/dev/null 2>&1 && pwd)"
# shellcheck source=lib/common.sh
source "$SCRIPT_DIR/lib/common.sh"

main() {
    export PATH="${PREFIX:-/data/data/com.termux/files/usr}/bin:$PATH"
    tsm_ensure_private || {
        printf 'error: cannot create %s\n' "$tsm_private_dir" >&2
        return 1
    }

    local command="${1:-}"
    case "$command" in
        setup)
            shift
            tsm_setup "$@"
            ;;
        handle)
            if [[ $# -ne 2 ]]; then
                printf 'usage: %s handle <request-id>\n' "$0" >&2
                return 2
            fi
            tsm_handle "$2"
            ;;
        process)
            tsm_process
            ;;
        status|doctor)
            tsm_doctor
            ;;
        scan)
            tsm_cmd_scan '{}'
            ;;
        ping)
            tsm_ping_cli
            ;;
        enable-run-command)
            tsm_enable_run_command
            ;;
        version)
            printf '%s\n' "$TSM_VERSION"
            ;;
        help|--help|-h|"")
            tsm_usage
            ;;
        *)
            printf 'error: unknown command: %s\n' "$command" >&2
            tsm_usage
            return 2
            ;;
    esac
}

main "$@"
exit $?
