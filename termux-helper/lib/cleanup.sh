#!/data/data/com.termux/files/usr/bin/bash
# Copyright (C) 2026 Termux Storage Manager contributors
# SPDX-License-Identifier: GPL-3.0-only


TSM_MAX_CLEANUP_PATHS="${TSM_MAX_CLEANUP_PATHS:-100}"
TSM_CLEANUP_ERROR=""
TSM_CLEANUP_RESOLVED=""

tsm_manifest_file() {
    printf '%s' "$tsm_private_dir/last_scan.json"
}

tsm_manifest_candidate() {
    local path="$1"
    local manifest
    manifest="$(tsm_manifest_file)"
    [[ -f "$manifest" ]] || return 1
    jq -c --arg p "$path" \
        '.candidates[]? | select(.path == $p)' "$manifest" 2>/dev/null | head -n 1
}

tsm_cleanup_resolve() {
    local raw="$1"
    local norm real
    TSM_CLEANUP_ERROR=""
    norm="$(tsm_normalize_abs "$raw")" || {
        TSM_CLEANUP_ERROR="invalid_path"
        return 1
    }
    if [[ "$norm" == "$tsm_home" || "$norm" == "$tsm_prefix" || "$norm" == "/" ]]; then
        TSM_CLEANUP_ERROR="protected_root"
        return 1
    fi
    if ! tsm_within "$tsm_home" "$norm" && ! tsm_within "$tsm_prefix" "$norm"; then
        TSM_CLEANUP_ERROR="outside_termux"
        return 1
    fi
    tsm_is_protected "$norm" && {
        TSM_CLEANUP_ERROR="protected"
        return 1
    }
    [[ -e "$norm" ]] || {
        TSM_CLEANUP_ERROR="missing"
        return 1
    }
    [[ -L "$norm" ]] && {
        TSM_CLEANUP_ERROR="symlink_rejected"
        return 1
    }
    real="$(realpath -e -- "$norm" 2>/dev/null)" || {
        TSM_CLEANUP_ERROR="cannot_resolve"
        return 1
    }
    [[ "$real" == "$norm" ]] || {
        TSM_CLEANUP_ERROR="symlink_rejected"
        return 1
    }
    TSM_CLEANUP_RESOLVED="$norm"
}

tsm_cleanup_validate() {
    local raw="$1"
    local norm candidate safety protected
    TSM_CLEANUP_ERROR=""
    tsm_cleanup_resolve "$raw" || return 1
    norm="$TSM_CLEANUP_RESOLVED"
    candidate="$(tsm_manifest_candidate "$norm")"
    if [[ -z "$candidate" ]]; then
        TSM_CLEANUP_ERROR="not_in_scan"
        return 1
    fi
    safety="$(jq -r '.safety // "RED"' <<<"$candidate")"
    protected="$(jq -r '.protected // false' <<<"$candidate")"
    if [[ "$protected" == "true" ]]; then
        TSM_CLEANUP_ERROR="protected"
        return 1
    fi
    if [[ "$safety" == "RED" ]]; then
        TSM_CLEANUP_ERROR="not_selectable"
        return 1
    fi
    TSM_CLEANUP_RESOLVED="$norm"
}

tsm_cleanup_params_paths() {
    local params="$1"
    jq -r '.paths[]? | select(type == "string")' <<<"$params" 2>/dev/null
}

tsm_cleanup_preview() {
    local params="$1"
    local paths count=0 raw norm candidate size files dirs mtime safety
    local items='[]'
    paths="$(tsm_cleanup_params_paths "$params")" || {
        TSM_ERROR="invalid_params"
        return 1
    }
    if [[ -z "$paths" ]]; then
        TSM_ERROR="no_paths"
        return 1
    fi
    while IFS= read -r raw; do
        [[ -z "$raw" ]] && continue
        count=$((count + 1))
        if ((count > TSM_MAX_CLEANUP_PATHS)); then
            TSM_ERROR="too_many_paths"
            return 1
        fi
        if ! tsm_cleanup_validate "$raw"; then
            TSM_ERROR="$TSM_CLEANUP_ERROR"
            return 1
        fi
        norm="$TSM_CLEANUP_RESOLVED"
        candidate="$(tsm_manifest_candidate "$norm")"
        if ! IFS=$'\t' read -r size files dirs mtime < <(tsm_scan_path_stats "$norm"); then
            TSM_ERROR="cannot_measure"
            return 1
        fi
        safety="$(jq -r '.safety' <<<"$candidate")"
        items="$(jq \
            --arg path "$norm" \
            --argjson sizeBytes "${size:-0}" \
            --arg safety "$safety" \
            --arg name "$(basename -- "$norm")" \
            '. + [{path:$path,name:$name,sizeBytes:$sizeBytes,safety:$safety}]' \
            <<<"$items")" || {
            TSM_ERROR="cannot_serialize_preview"
            return 1
        }
    done <<<"$paths"

    local total
    total="$(jq '[.[].sizeBytes] | add // 0' <<<"$items")"
    jq -n \
        --argjson items "$items" \
        --argjson totalBytes "$total" \
        --argjson count "$count" \
        --arg scannedAt "$(jq -r '.scannedAt // 0' "$(tsm_manifest_file)")" \
        '{items:$items,totalBytes:$totalBytes,count:$count,scanTimestamp:$scannedAt,
          destructive:false}'
}

tsm_cleanup_execute() {
    local params="$1"
    local raw norm candidate size deleted='[]' failed='[]'
    local recovered=0 count=0
    if [[ "$(jq -r '.confirm // false' <<<"$params" 2>/dev/null)" != "true" ]]; then
        TSM_ERROR="confirmation_required"
        return 1
    fi
    local paths
    paths="$(tsm_cleanup_params_paths "$params")" || {
        TSM_ERROR="invalid_params"
        return 1
    }
    if [[ -z "$paths" ]]; then
        TSM_ERROR="no_paths"
        return 1
    fi
    while IFS= read -r raw; do
        [[ -z "$raw" ]] && continue
        count=$((count + 1))
        if ((count > TSM_MAX_CLEANUP_PATHS)); then
            TSM_ERROR="too_many_paths"
            return 1
        fi
        if ! tsm_cleanup_validate "$raw"; then
            failed="$(jq --arg path "$raw" --arg error "$TSM_CLEANUP_ERROR" \
                '. + [{path:$path,error:$error}]' <<<"$failed")"
            continue
        fi
        norm="$TSM_CLEANUP_RESOLVED"
        candidate="$(tsm_manifest_candidate "$norm")"
        if ! IFS=$'\t' read -r size _ _ _ < <(tsm_scan_path_stats "$norm"); then
            failed="$(jq --arg path "$norm" --arg error "cannot_measure" \
                '. + [{path:$path,error:$error}]' <<<"$failed")"
            continue
        fi
        if ! rm -rf -- "$norm"; then
            failed="$(jq --arg path "$norm" --arg error "delete_failed" \
                '. + [{path:$path,error:$error}]' <<<"$failed")"
            continue
        fi
        if [[ -e "$norm" ]]; then
            failed="$(jq --arg path "$norm" --arg error "still_exists" \
                '. + [{path:$path,error:$error}]' <<<"$failed")"
            continue
        fi
        deleted="$(jq \
            --arg path "$norm" \
            --argjson sizeBytes "${size:-0}" \
            --arg safety "$(jq -r '.safety' <<<"$candidate")" \
            '. + [{path:$path,sizeBytes:$sizeBytes,safety:$safety}]' \
            <<<"$deleted")"
        recovered=$((recovered + ${size:-0}))
        tsm_log "deleted path=$norm size=$size"
    done <<<"$paths"

    local manifest_name manifest_path report
    manifest_name="cleanup-$(date -u +%Y%m%dT%H%M%SZ).json"
    manifest_path="$tsm_manifests_dir/$manifest_name"
    report="$(jq -n \
        --arg helperVersion "$TSM_VERSION" \
        --arg completedAt "$(tsm_now_iso)" \
        --argjson deleted "$deleted" \
        --argjson failed "$failed" \
        --argjson recoveredBytes "$recovered" \
        '{helperVersion:$helperVersion,completedAt:$completedAt,deleted:$deleted,
          failed:$failed,recoveredBytes:$recoveredBytes}')" || {
        TSM_ERROR="cannot_serialize_cleanup"
        return 1
    }
    tsm_write_atomic "$manifest_path" "$report" || true
    jq -n \
        --argjson deleted "$deleted" \
        --argjson failed "$failed" \
        --argjson recoveredBytes "$recovered" \
        --arg manifest "$manifest_name" \
        '{deleted:$deleted,failed:$failed,recoveredBytes:$recoveredBytes,
          manifest:$manifest}'
}

tsm_cmd_cleanup_preview() {
    tsm_cleanup_preview "$1"
}

tsm_cmd_cleanup_execute() {
    tsm_cleanup_execute "$1"
}
