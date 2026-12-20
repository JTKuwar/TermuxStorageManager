#!/data/data/com.termux/files/usr/bin/bash
# Copyright (C) 2026 Termux Storage Manager contributors
# SPDX-License-Identifier: GPL-3.0-only


TSM_VERSION="0.2.0"
TSM_PROTOCOL="tsm/1"
TSM_MAX_REQUEST_AGE="${TSM_MAX_REQUEST_AGE:-300}"

tsm_home="${HOME:-/data/data/com.termux/files/home}"
tsm_prefix="${PREFIX:-/data/data/com.termux/files/usr}"
tsm_private_dir="$tsm_home/.termux-manager"
tsm_shared_base="$tsm_home/storage/shared/Android/media"
tsm_shared_dir_default="$tsm_shared_base/com.termuxmanager"
tsm_shared_dir_nested="$tsm_shared_base/com.termux/com.termuxmanager"
tsm_shared_dir="$tsm_shared_dir_default"
if [[ -f "$tsm_shared_dir_default/setup/pair.json" ]]; then
    tsm_shared_dir="$tsm_shared_dir_default"
elif [[ -f "$tsm_shared_dir_nested/setup/pair.json" || -d "$tsm_shared_dir_nested" ]]; then
    tsm_shared_dir="$tsm_shared_dir_nested"
fi
tsm_inbox="$tsm_shared_dir/inbox"
tsm_outbox="$tsm_shared_dir/outbox"
tsm_setup_dir="$tsm_shared_dir/setup"
tsm_state_dir="$tsm_shared_dir/state"
tsm_exports_dir="$tsm_shared_dir/exports"
tsm_backups_dir="$tsm_shared_dir/backups"
tsm_manifests_dir="$tsm_shared_dir/manifests"
tsm_token_file="$tsm_private_dir/token"
tsm_protected_file="$tsm_private_dir/protected.json"
tsm_log_file="$tsm_private_dir/helper.log"
tsm_lock_dir="$tsm_private_dir/lock"

TSM_ERROR=""
TSM_LIB_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" >/dev/null 2>&1 && pwd)"
# shellcheck source=scan.sh
source "$TSM_LIB_DIR/scan.sh"
# shellcheck source=cleanup.sh
source "$TSM_LIB_DIR/cleanup.sh"
# shellcheck source=packages.sh
source "$TSM_LIB_DIR/packages.sh"

tsm_usage() {
    cat <<'EOF'
Storage Cleaner for Termux helper

Usage:
  termux_manager.sh setup [--enable-run-command]
  termux_manager.sh handle <request-id>
  termux_manager.sh process
  termux_manager.sh status
  termux_manager.sh scan
  termux_manager.sh ping
  termux_manager.sh enable-run-command
  termux_manager.sh version

The app only sends fixed commands. This helper never evaluates untrusted shell text.
EOF
}

tsm_now_iso() {
    date -u +%Y-%m-%dT%H:%M:%SZ
}

tsm_log() {
    mkdir -p -- "$tsm_private_dir" 2>/dev/null || true
    printf '%s %s\n' "$(tsm_now_iso)" "$*" >>"$tsm_log_file" 2>/dev/null || true
}

tsm_die() {
    printf 'error: %s\n' "$*" >&2
    return 1
}

tsm_require_cmd() {
    command -v "$1" >/dev/null 2>&1 || tsm_die "required command not found: $1"
}

tsm_ensure_private() {
    mkdir -p -- "$tsm_private_dir" || return 1
    chmod 700 -- "$tsm_private_dir" 2>/dev/null || true
    return 0
}

tsm_storage_ready() {
    [[ -e "$tsm_home/storage/shared" ]]
}

tsm_ensure_shared() {
    tsm_storage_ready || {
        printf 'Run termux-setup-storage first so the helper can reach shared storage.\n' >&2
        return 1
    }
    mkdir -p -- "$tsm_inbox" "$tsm_outbox" "$tsm_setup_dir" "$tsm_state_dir" \
        "$tsm_exports_dir" "$tsm_backups_dir" "$tsm_manifests_dir" || return 1
    return 0
}

tsm_write_atomic() {
    local target="$1"
    local content="$2"
    local dir tmp
    dir="$(dirname -- "$target")" || return 1
    mkdir -p -- "$dir" || return 1
    tmp="$dir/.tsm-tmp.$$.$RANDOM"
    if ! (umask 077; printf '%s' "$content" >"$tmp"); then
        rm -f -- "$tmp" 2>/dev/null || true
        return 1
    fi
    if ! mv -f -- "$tmp" "$target"; then
        rm -f -- "$tmp" 2>/dev/null || true
        return 1
    fi
    return 0
}

tsm_normalize_abs() {
    local input="$1"
    [[ -n "$input" && "$input" == /* ]] || return 1
    if printf '%s' "$input" | LC_ALL=C grep -q '[[:cntrl:]]'; then
        return 1
    fi
    local -a parts=()
    local -a stack=()
    local part out=""
    IFS='/' read -r -a parts <<<"${input#/}"
    for part in "${parts[@]}"; do
        [[ -z "$part" || "$part" == "." ]] && continue
        if [[ "$part" == ".." ]]; then
            ((${#stack[@]} > 0)) || return 1
            unset 'stack[${#stack[@]}-1]'
        else
            stack+=("$part")
        fi
    done
    if ((${#stack[@]} == 0)); then
        printf '/'
        return 0
    fi
    for part in "${stack[@]}"; do
        out+="/$part"
    done
    printf '%s' "$out"
}

tsm_within() {
    local root path root_norm path_norm
    root_norm="$(tsm_normalize_abs "$1")" || return 1
    path_norm="$(tsm_normalize_abs "$2")" || return 1
    if [[ "$path_norm" == "$root_norm" ]]; then
        return 0
    fi
    if [[ "$root_norm" == "/" ]]; then
        return 0
    fi
    [[ "$path_norm" == "$root_norm"/* ]]
}

tsm_token_get() {
    [[ -f "$tsm_token_file" ]] || return 1
    cat -- "$tsm_token_file"
}

tsm_token_present() {
    [[ -s "$tsm_token_file" ]]
}

tsm_secure_compare() {
    local a="$1"
    local b="$2"
    [[ -n "$a" && "$a" == "$b" ]]
}

tsm_valid_request_id() {
    [[ "$1" =~ ^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$ ]]
}

tsm_valid_token() {
    [[ "$1" =~ ^[A-Za-z0-9_-]{20,128}$ ]]
}

tsm_allowed_command() {
    case "$1" in
        ping|scan|package_audit|package_list|package_remove|package_clean_cache|\
        cache_audit|python_audit|log_audit|project_audit|\
        cleanup_preview|cleanup_execute|verify|set_protected|get_status)
            return 0
            ;;
        *)
            return 1
            ;;
    esac
}

tsm_command_requires_lock() {
    case "$1" in
        cleanup_execute|package_remove|package_clean_cache|set_protected)
            return 0
            ;;
        *)
            return 1
            ;;
    esac
}

tsm_recent_iso() {
    local iso="$1"
    local max_age="${2:-$TSM_MAX_REQUEST_AGE}"
    local then_s now_s diff
    then_s="$(date -u -d "$iso" +%s 2>/dev/null)" || return 1
    now_s="$(date -u +%s)" || return 1
    diff=$((now_s - then_s))
    ((diff < 0)) && diff=$((-diff))
    ((diff <= max_age))
}

tsm_termux_version() {
    if [[ -n "${TERMUX_VERSION:-}" ]]; then
        printf '%s' "$TERMUX_VERSION"
        return 0
    fi
    if command -v termux-info >/dev/null 2>&1; then
        termux-info 2>/dev/null | sed -n 's/^TERMUX_VERSION=//p' | head -n 1
    fi
}

tsm_allow_external_apps_enabled() {
    local props="$tsm_home/.termux/termux.properties"
    [[ -f "$props" ]] || return 1
    grep -Eq '^[[:space:]]*allow-external-apps[[:space:]]*=[[:space:]]*true[[:space:]]*$' \
        "$props"
}

tsm_enable_run_command() {
    local props="$tsm_home/.termux/termux.properties"
    local backup
    mkdir -p -- "$(dirname -- "$props")" || return 1
    if tsm_allow_external_apps_enabled; then
        printf 'allow-external-apps is already enabled.\n'
        return 0
    fi
    if [[ -f "$props" ]]; then
        backup="$props.tsm-backup.$(date -u +%Y%m%d%H%M%S)"
        cp -p -- "$props" "$backup" || return 1
        printf 'Backup: %s\n' "$backup"
    fi
    printf '\n# Added by Storage Cleaner for Termux setup\nallow-external-apps = true\n' \
        >>"$props" || return 1
    if command -v termux-reload-settings >/dev/null 2>&1; then
        termux-reload-settings >/dev/null 2>&1 || true
    fi
    printf 'allow-external-apps enabled. Restart Termux if the setting is not applied.\n'
}

tsm_init_protected() {
    tsm_ensure_private || return 1
    [[ -f "$tsm_protected_file" ]] && return 0
    local -a defaults=(
        "$tsm_home/.ssh"
        "$tsm_home/.gnupg"
        "$tsm_home/.config"
        "$tsm_home/.git"
        "$tsm_home/.termux"
        "$tsm_home/.android"
        "$tsm_home/.termux-manager"
        "$tsm_home/android-sdk"
        "$tsm_home/storage"
    )
    local json
    json="$(printf '%s\n' "${defaults[@]}" | jq -R . | jq -s '{version: 1, paths: .}')" \
        || return 1
    (umask 077; printf '%s' "$json" >"$tsm_protected_file") || return 1
    chmod 600 -- "$tsm_protected_file" 2>/dev/null || true
    return 0
}

tsm_is_protected() {
    local path_norm path_entry
    path_norm="$(tsm_normalize_abs "$1")" || return 1
    [[ -f "$tsm_protected_file" ]] || return 1
    while IFS= read -r path_entry; do
        [[ -z "$path_entry" ]] && continue
        if tsm_within "$path_entry" "$path_norm"; then
            return 0
        fi
    done < <(jq -r '.paths[]?' "$tsm_protected_file" 2>/dev/null)
    return 1
}

tsm_lock_stale() {
    local pid_file="$tsm_lock_dir/pid"
    local owner
    if [[ -f "$pid_file" ]]; then
        owner="$(cat -- "$pid_file" 2>/dev/null)"
        if [[ "$owner" =~ ^[0-9]+$ ]] && kill -0 "$owner" 2>/dev/null; then
            return 1
        fi
        return 0
    fi
    [[ -n "$(find "$tsm_lock_dir" -maxdepth 0 -mmin +10 2>/dev/null)" ]]
}

tsm_lock() {
    local tries=0
    tsm_ensure_private || return 1
    while ! mkdir -- "$tsm_lock_dir" 2>/dev/null; do
        if tsm_lock_stale; then
            tsm_log "removing stale lock"
            rm -rf -- "$tsm_lock_dir" 2>/dev/null || true
            continue
        fi
        tries=$((tries + 1))
        if ((tries > 1700)); then
            tsm_log "lock timeout"
            return 1
        fi
        sleep 0.1
    done
    printf '%s\n' "$$" >"$tsm_lock_dir/pid" 2>/dev/null || true
    trap 'rm -rf -- "$tsm_lock_dir" 2>/dev/null || true' EXIT INT TERM
    return 0
}

tsm_unlock() {
    rm -rf -- "$tsm_lock_dir" 2>/dev/null || true
    trap - EXIT INT TERM
}

tsm_write_status() {
    local last_id="$1"
    local last_command="$2"
    local ok="$3"
    local error="$4"
    local json
    json="$(jq -n \
        --arg protocol "$TSM_PROTOCOL" \
        --arg helperVersion "$TSM_VERSION" \
        --arg lastRequestId "$last_id" \
        --arg lastCommand "$last_command" \
        --arg updatedAt "$(tsm_now_iso)" \
        --arg error "$error" \
        --argjson ok "$ok" \
        '{protocol:$protocol,helperVersion:$helperVersion,lastRequestId:$lastRequestId,
          lastCommand:$lastCommand,updatedAt:$updatedAt,ok:$ok,error:$error}')" || return 1
    tsm_write_atomic "$tsm_state_dir/status.json" "$json"
}

tsm_write_response_ok() {
    local id="$1"
    local command="$2"
    local data="$3"
    if ! jq -e . >/dev/null 2>&1 <<<"$data"; then
        tsm_write_response_error "$id" "$command" "invalid_helper_data"
        return 1
    fi
    local json
    json="$(jq -n \
        --arg protocol "$TSM_PROTOCOL" \
        --arg requestId "$id" \
        --arg command "$command" \
        --arg completedAt "$(tsm_now_iso)" \
        --argjson data "$data" \
        '{protocol:$protocol,requestId:$requestId,command:$command,ok:true,
          completedAt:$completedAt,data:$data}')" || return 1
    tsm_write_atomic "$tsm_outbox/$id.json" "$json" || return 1
    tsm_write_status "$id" "$command" true "" || true
    return 0
}

tsm_write_response_error() {
    local id="$1"
    local command="$2"
    local message="$3"
    local json
    json="$(jq -n \
        --arg protocol "$TSM_PROTOCOL" \
        --arg requestId "$id" \
        --arg command "$command" \
        --arg completedAt "$(tsm_now_iso)" \
        --arg error "$message" \
        '{protocol:$protocol,requestId:$requestId,command:$command,ok:false,
          completedAt:$completedAt,error:$error}')" || return 1
    tsm_write_atomic "$tsm_outbox/$id.json" "$json" || return 1
    tsm_write_status "$id" "$command" false "$message" || true
    return 0
}

tsm_available_commands_json() {
    jq -n '["ping","get_status","scan","cleanup_preview","cleanup_execute",
        "package_audit","package_list","package_remove","package_clean_cache"]'
}

tsm_cmd_ping() {
    local params="$1"
    : "$params"
    local paired=false
    tsm_token_present && paired=true
    local available
    available="$(tsm_available_commands_json)" || {
        TSM_ERROR="cannot_serialize_commands"
        return 1
    }
    jq -n \
        --arg helperVersion "$TSM_VERSION" \
        --arg protocol "$TSM_PROTOCOL" \
        --arg termuxVersion "$(tsm_termux_version)" \
        --arg homePath "$tsm_home" \
        --arg prefixPath "$tsm_prefix" \
        --arg sharedDir "$tsm_shared_dir" \
        --arg serverTime "$(tsm_now_iso)" \
        --argjson paired "$paired" \
        --argjson availableCommands "$available" \
        '{helperVersion:$helperVersion,protocol:$protocol,termuxVersion:$termuxVersion,
          homePath:$homePath,prefixPath:$prefixPath,sharedDir:$sharedDir,
          serverTime:$serverTime,paired:$paired,availableCommands:$availableCommands}'
}

tsm_cmd_get_status() {
    local params="$1"
    : "$params"
    local protected_count=0
    if [[ -f "$tsm_protected_file" ]]; then
        protected_count="$(jq -r '.paths | length' "$tsm_protected_file" 2>/dev/null)"
        [[ -n "$protected_count" ]] || protected_count=0
    fi
    local df_line free_bytes=0 total_bytes=0 used_bytes=0
    df_line="$(df -Pk -- "$tsm_home" 2>/dev/null | awk 'NR==2 {print $2" "$3" "$4}')"
    if [[ -n "$df_line" ]]; then
        total_bytes=$(( $(awk '{print $1}' <<<"$df_line") * 1024 ))
        used_bytes=$(( $(awk '{print $2}' <<<"$df_line") * 1024 ))
        free_bytes=$(( $(awk '{print $3}' <<<"$df_line") * 1024 ))
    fi
    local tools='[]'
    local tool
    for tool in jq find du df dpkg apt python node cargo cpan git; do
        if command -v "$tool" >/dev/null 2>&1; then
            tools="$(jq --arg t "$tool" '. + [$t]' <<<"$tools")"
        fi
    done
    local allow_external=false
    tsm_allow_external_apps_enabled && allow_external=true
    local paired=false
    tsm_token_present && paired=true
    jq -n \
        --arg helperVersion "$TSM_VERSION" \
        --arg termuxVersion "$(tsm_termux_version)" \
        --arg homePath "$tsm_home" \
        --arg prefixPath "$tsm_prefix" \
        --arg sharedDir "$tsm_shared_dir" \
        --arg serverTime "$(tsm_now_iso)" \
        --argjson paired "$paired" \
        --argjson tokenPresent "$paired" \
        --argjson protectedCount "$protected_count" \
        --argjson totalBytes "$total_bytes" \
        --argjson usedBytes "$used_bytes" \
        --argjson freeBytes "$free_bytes" \
        --argjson allowExternalApps "$allow_external" \
        --argjson tools "$tools" \
        '{helperVersion:$helperVersion,termuxVersion:$termuxVersion,homePath:$homePath,
          prefixPath:$prefixPath,sharedDir:$sharedDir,serverTime:$serverTime,paired:$paired,
          tokenPresent:$tokenPresent,protectedCount:$protectedCount,totalBytes:$totalBytes,
          usedBytes:$usedBytes,freeBytes:$freeBytes,allowExternalApps:$allowExternalApps,
          tools:$tools}'
}

tsm_dispatch() {
    local command="$1"
    local params="$2"
    TSM_ERROR=""
    case "$command" in
        ping)
            tsm_cmd_ping "$params"
            ;;
        get_status)
            tsm_cmd_get_status "$params"
            ;;
        scan)
            tsm_cmd_scan "$params"
            ;;
        cleanup_preview)
            tsm_cmd_cleanup_preview "$params"
            ;;
        cleanup_execute)
            tsm_cmd_cleanup_execute "$params"
            ;;
        package_audit)
            tsm_cmd_package_audit "$params"
            ;;
        package_list)
            tsm_cmd_package_list "$params"
            ;;
        package_remove)
            tsm_cmd_package_remove "$params"
            ;;
        package_clean_cache)
            tsm_cmd_package_clean_cache "$params"
            ;;
        cache_audit|python_audit|log_audit|project_audit|\
        verify|set_protected)
            TSM_ERROR="not_implemented: $command is added in a later build phase"
            return 1
            ;;
        *)
            TSM_ERROR="unknown_command"
            return 1
            ;;
    esac
}

tsm_handle_locked() {
    local id="$1"
    [[ -n "$id" ]] || return 1
    tsm_valid_request_id "$id" || {
        tsm_log "rejected invalid request id"
        return 1
    }
    local file="$tsm_inbox/$id.json"
    [[ -f "$file" ]] || {
        tsm_log "request not found: $id"
        return 1
    }
    local raw protocol request_id command token created params data
    raw="$(cat -- "$file" 2>/dev/null)" || return 1
    if ! jq -e . >/dev/null 2>&1 <<<"$raw"; then
        tsm_write_response_error "$id" "" "invalid_json" || true
        rm -f -- "$file"
        tsm_log "rejected invalid json: $id"
        return 1
    fi
    protocol="$(jq -r '.protocol // empty' <<<"$raw")"
    request_id="$(jq -r '.requestId // empty' <<<"$raw")"
    command="$(jq -r '.command // empty' <<<"$raw")"
    token="$(jq -r '.token // empty' <<<"$raw")"
    created="$(jq -r '.createdAt // empty' <<<"$raw")"
    params="$(jq -c '.params // {}' <<<"$raw")"

    if [[ "$protocol" != "$TSM_PROTOCOL" || "$request_id" != "$id" ]]; then
        tsm_write_response_error "$id" "$command" "invalid_envelope" || true
        rm -f -- "$file"
        tsm_log "rejected envelope: $id"
        return 1
    fi
    if ! tsm_valid_request_id "$request_id"; then
        tsm_write_response_error "$id" "$command" "invalid_request_id" || true
        rm -f -- "$file"
        return 1
    fi
    if ! tsm_allowed_command "$command"; then
        tsm_write_response_error "$id" "$command" "command_not_allowed" || true
        rm -f -- "$file"
        tsm_log "rejected command: $command"
        return 1
    fi
    if ! tsm_token_present; then
        tsm_write_response_error "$id" "$command" "helper_not_paired" || true
        rm -f -- "$file"
        tsm_log "rejected unpaired request: $id"
        return 1
    fi
    if ! tsm_secure_compare "$token" "$(tsm_token_get)"; then
        tsm_write_response_error "$id" "$command" "auth_failed" || true
        rm -f -- "$file"
        tsm_log "rejected auth: $id command=$command"
        return 1
    fi
    if ! tsm_recent_iso "$created"; then
        tsm_write_response_error "$id" "$command" "stale_request" || true
        rm -f -- "$file"
        tsm_log "rejected stale request: $id"
        return 1
    fi

    local outfile="$tsm_private_dir/.dispatch.$$.$RANDOM"
    if tsm_dispatch "$command" "$params" >"$outfile"; then
        data="$(cat -- "$outfile" 2>/dev/null)"
        rm -f -- "$outfile"
        if tsm_write_response_ok "$id" "$command" "$data"; then
            rm -f -- "$file"
            tsm_log "ok: $id command=$command"
            return 0
        fi
        tsm_log "failed to write response: $id"
        return 1
    fi
    local message="${TSM_ERROR:-command_failed}"
    rm -f -- "$outfile"
    tsm_write_response_error "$id" "$command" "$message" || true
    rm -f -- "$file"
    tsm_log "error: $id command=$command error=$message"
    return 1
}

tsm_handle() {
    local id="$1"
    local command="" lock_held=0
    tsm_ensure_shared || return 1
    command="$(jq -r '.command // empty' "$tsm_inbox/$id.json" 2>/dev/null)"
    if tsm_command_requires_lock "$command"; then
        tsm_lock || return 1
        lock_held=1
    fi
    tsm_handle_locked "$id"
    local result=$?
    ((lock_held == 1)) && tsm_unlock
    return $result
}

tsm_process() {
    tsm_ensure_shared || return 1
    local count=0 id command lock_held
    while IFS= read -r id; do
        [[ -z "$id" ]] && continue
        tsm_valid_request_id "$id" || continue
        command="$(jq -r '.command // empty' "$tsm_inbox/$id.json" 2>/dev/null)"
        lock_held=0
        if tsm_command_requires_lock "$command"; then
            tsm_lock || continue
            lock_held=1
        fi
        tsm_handle_locked "$id" || true
        ((lock_held == 1)) && tsm_unlock
        count=$((count + 1))
        ((count >= 50)) && break
    done < <(find "$tsm_inbox" -maxdepth 1 -type f -name '*.json' \
        -printf '%T@ %f\n' 2>/dev/null | sort -n | awk '{print $2}' | sed 's/\.json$//')
    printf 'Processed %d pending request(s).\n' "$count"
    return 0
}

tsm_setup() {
    local enable_run_command=0
    local arg
    for arg in "$@"; do
        case "$arg" in
            --enable-run-command)
                enable_run_command=1
                ;;
            *)
                tsm_die "unknown setup option: $arg"
                return 1
                ;;
        esac
    done
    [[ "${TSM_ENABLE_RUN_COMMAND:-0}" == "1" ]] && enable_run_command=1

    tsm_ensure_private || return 1
    tsm_ensure_shared || return 1
    local pair="$tsm_setup_dir/pair.json"
    if [[ ! -f "$pair" ]]; then
        tsm_die "pairing file not found. Choose the shared folder and press Pair Helper in the app first."
        return 1
    fi
    local raw protocol token app_package created
    raw="$(cat -- "$pair" 2>/dev/null)" || return 1
    if ! jq -e . >/dev/null 2>&1 <<<"$raw"; then
        tsm_die "pairing file is not valid JSON"
        return 1
    fi
    protocol="$(jq -r '.protocol // empty' <<<"$raw")"
    token="$(jq -r '.token // empty' <<<"$raw")"
    app_package="$(jq -r '.appPackage // empty' <<<"$raw")"
    created="$(jq -r '.createdAt // empty' <<<"$raw")"

    if [[ "$protocol" != "$TSM_PROTOCOL" ]]; then
        tsm_die "unsupported pairing protocol"
        return 1
    fi
    if ! tsm_valid_token "$token"; then
        tsm_die "pairing token has an invalid format"
        return 1
    fi
    if [[ ! "$app_package" =~ ^[A-Za-z][A-Za-z0-9_.]*$ ]]; then
        tsm_die "pairing app package is invalid"
        return 1
    fi
    if ! tsm_recent_iso "$created" 900; then
        tsm_die "pairing file is stale; pair again in the app"
        return 1
    fi

    if ! (umask 077; printf '%s' "$token" >"$tsm_token_file.tsm-tmp.$$"); then
        tsm_die "cannot write pairing token"
        return 1
    fi
    chmod 600 -- "$tsm_token_file.tsm-tmp.$$" 2>/dev/null || true
    mv -f -- "$tsm_token_file.tsm-tmp.$$" "$tsm_token_file" || return 1
    rm -f -- "$pair"

    tsm_init_protected || return 1
    tsm_install_tasker_shim || true

    local ack
    ack="$(jq -n \
        --arg protocol "$TSM_PROTOCOL" \
        --arg helperVersion "$TSM_VERSION" \
        --arg appPackage "$app_package" \
        --arg pairedAt "$(tsm_now_iso)" \
        '{protocol:$protocol,paired:true,helperVersion:$helperVersion,
          appPackage:$appPackage,pairedAt:$pairedAt}')" || return 1
    tsm_write_atomic "$tsm_state_dir/paired.json" "$ack" || return 1
    tsm_write_status "" "" true "" || true
    tsm_log "paired with $app_package"

    printf 'Paired with %s using protocol %s.\n' "$app_package" "$TSM_PROTOCOL"
    printf 'Token stored at %s with mode 0600.\n' "$tsm_token_file"
    printf 'Protected paths initialised at %s.\n' "$tsm_protected_file"

    if ((enable_run_command == 1)); then
        tsm_enable_run_command || true
    else
        printf '\nTo let the app start the helper automatically, run:\n'
        printf '  bash %s/termux_manager.sh enable-run-command\n' "$tsm_private_dir"
        printf 'Then grant the RUN_COMMAND permission in the app.\n'
    fi
    return 0
}

tsm_install_tasker_shim() {
    local dir="$tsm_home/.termux/tasker"
    local script="$dir/tsm-handle.sh"
    mkdir -p -- "$dir" || return 1
    cat >"$script" <<EOF
#!/data/data/com.termux/files/usr/bin/bash
exec "\$HOME/.termux-manager/termux_manager.sh" process
EOF
    chmod 700 -- "$script" 2>/dev/null || true
    return 0
}

tsm_ping_cli() {
    local paired=false
    tsm_token_present && paired=true
    local protected_count=0
    [[ -f "$tsm_protected_file" ]] && \
        protected_count="$(jq -r '.paths | length' "$tsm_protected_file" 2>/dev/null)"
    jq -n \
        --arg helperVersion "$TSM_VERSION" \
        --arg protocol "$TSM_PROTOCOL" \
        --arg termuxVersion "$(tsm_termux_version)" \
        --arg homePath "$tsm_home" \
        --arg prefixPath "$tsm_prefix" \
        --arg sharedDir "$tsm_shared_dir" \
        --argjson paired "$paired" \
        --argjson protectedCount "${protected_count:-0}" \
        '{helperVersion:$helperVersion,protocol:$protocol,termuxVersion:$termuxVersion,
          homePath:$homePath,prefixPath:$prefixPath,sharedDir:$sharedDir,paired:$paired,
          protectedCount:$protectedCount}'
}

tsm_doctor() {
    printf 'Storage Cleaner for Termux helper %s\n' "$TSM_VERSION"
    printf 'Protocol: %s\n' "$TSM_PROTOCOL"
    printf 'HOME: %s\n' "$tsm_home"
    printf 'PREFIX: %s\n' "$tsm_prefix"
    printf 'Private dir: %s\n' "$tsm_private_dir"
    printf 'Shared dir: %s\n' "$tsm_shared_dir"
    if tsm_storage_ready; then
        printf 'Shared storage: available\n'
    else
        printf 'Shared storage: MISSING (run termux-setup-storage)\n'
    fi
    if [[ -d "$tsm_inbox" && -d "$tsm_outbox" ]]; then
        printf 'Mailbox: ready\n'
    else
        printf 'Mailbox: not initialised (run setup)\n'
    fi
    if tsm_token_present; then
        printf 'Pairing: configured\n'
    else
        printf 'Pairing: not configured\n'
    fi
    if [[ -f "$tsm_protected_file" ]]; then
        printf 'Protected paths: %s\n' \
            "$(jq -r '.paths | length' "$tsm_protected_file" 2>/dev/null || echo 0)"
    else
        printf 'Protected paths: not initialised\n'
    fi
    if tsm_allow_external_apps_enabled; then
        printf 'allow-external-apps: enabled\n'
    else
        printf 'allow-external-apps: disabled (RUN_COMMAND will not work)\n'
    fi
    local tool missing=0
    for tool in jq find du df awk sed grep date; do
        if command -v "$tool" >/dev/null 2>&1; then
            printf 'tool %-8s ok\n' "$tool"
        else
            printf 'tool %-8s MISSING\n' "$tool"
            missing=1
        fi
    done
    if ((missing == 0)); then
        printf 'Core tools: ok\n'
    else
        printf 'Core tools: missing dependencies (pkg install jq coreutils findutils)\n'
    fi
    return 0
}
