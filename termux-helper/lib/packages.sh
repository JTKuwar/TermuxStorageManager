#!/data/data/com.termux/files/usr/bin/bash
# Copyright (C) 2026 Termux Storage Manager contributors
# SPDX-License-Identifier: GPL-3.0-only


# Packages the helper itself relies on. Removing these would break response
# generation, request processing or the Termux base system.
TSM_SYSTEM_PACKAGES="bash coreutils findutils grep sed gawk jq dpkg apt termux-tools termux-exec libandroid-support libc++ openssl"

tsm_package_valid_name() {
    [[ "$1" =~ ^[a-z0-9][a-z0-9+.-]{0,127}$ ]]
}

tsm_package_is_system() {
    [[ " $TSM_SYSTEM_PACKAGES " == *" $1 "* ]]
}

tsm_package_cache_dir() {
    printf '%s' "$tsm_prefix/var/cache/apt/archives"
}

tsm_package_cache_bytes() {
    local dir bytes
    dir="$(tsm_package_cache_dir)"
    bytes="$(du -sb -- "$dir" 2>/dev/null | awk 'NR == 1 { print $1 }')"
    [[ "$bytes" =~ ^[0-9]+$ ]] || bytes=0
    printf '%s' "$bytes"
}

tsm_cmd_package_audit() {
    local params="$1"
    : "$params"
    command -v dpkg-query >/dev/null 2>&1 || {
        TSM_ERROR="dpkg_unavailable"
        return 1
    }

    local tmp
    tmp="$(mktemp "$tsm_private_dir/.packages.XXXXXX")" || {
        TSM_ERROR="package_audit_unavailable"
        return 1
    }
    if ! dpkg-query -W -f='${Package}\t${Version}\t${Installed-Size}\n' \
        >"$tmp" 2>/dev/null; then
        rm -f -- "$tmp"
        TSM_ERROR="dpkg_query_failed"
        return 1
    fi

    local package_count total_bytes cache_bytes largest scanned_at_ms payload
    package_count="$(awk -F'\t' 'NF >= 1 && $1 != "" { count++ } END { print count + 0 }' \
        "$tmp")"
    total_bytes="$(awk -F'\t' 'NF >= 3 { sum += ($3 + 0) } END { printf "%.0f", sum * 1024 }' \
        "$tmp")"
    [[ "$total_bytes" =~ ^[0-9]+$ ]] || total_bytes=0

    cache_bytes="$(tsm_package_cache_bytes)"

    largest="$(awk -F'\t' 'NF >= 3 && $1 != "" {
            printf "%s\t%s\t%.0f\n", $1, $2, ($3 + 0) * 1024
        }' "$tmp" | LC_ALL=C sort -t $'\t' -k3,3nr | head -n 20 \
        | jq -Rsc 'split("\n") | map(select(length > 0))
            | map(split("\t") | {name: .[0], version: .[1], sizeBytes: (.[2] | tonumber)})')"
    [[ -n "$largest" ]] || largest='[]'
    rm -f -- "$tmp"

    scanned_at_ms="$(($(date -u +%s) * 1000))"
    payload="$(jq -n \
        --arg helperVersion "$TSM_VERSION" \
        --argjson scannedAt "$scanned_at_ms" \
        --argjson packageCount "$package_count" \
        --argjson totalInstalledBytes "$total_bytes" \
        --argjson cacheBytes "$cache_bytes" \
        --argjson largestPackages "$largest" \
        '{helperVersion:$helperVersion,scannedAt:$scannedAt,
          packageCount:$packageCount,totalInstalledBytes:$totalInstalledBytes,
          cacheBytes:$cacheBytes,largestPackages:$largestPackages}')" || {
        TSM_ERROR="package_audit_failed"
        return 1
    }
    printf '%s' "$payload"
}

tsm_cmd_package_list() {
    local params="$1"
    : "$params"
    command -v dpkg-query >/dev/null 2>&1 || {
        TSM_ERROR="dpkg_unavailable"
        return 1
    }

    local tmp
    tmp="$(mktemp "$tsm_private_dir/.packagelist.XXXXXX")" || {
        TSM_ERROR="package_list_unavailable"
        return 1
    }
    if ! dpkg-query -W \
        -f='${Package}\t${Version}\t${Installed-Size}\t${Essential}\t${Status}\n' \
        >"$tmp" 2>/dev/null; then
        rm -f -- "$tmp"
        TSM_ERROR="dpkg_query_failed"
        return 1
    fi

    local packages package_count total_bytes cache_bytes scanned_at_ms payload
    packages="$(awk -F'\t' -v deny="$TSM_SYSTEM_PACKAGES" '
        $1 != "" && $5 ~ / installed$/ {
            syspkg = (index(" " deny " ", " " $1 " ") > 0) ? "1" : "0"
            essential = ($4 == "yes") ? "1" : "0"
            printf "%s\t%s\t%.0f\t%s\t%s\n", $1, $2, ($3 + 0) * 1024, essential, syspkg
        }' "$tmp" | LC_ALL=C sort -t $'\t' -k1,1 \
        | jq -Rsc 'split("\n") | map(select(length > 0))
            | map(split("\t") | {name: .[0], version: .[1],
                sizeBytes: (.[2] | tonumber),
                essential: (.[3] == "1"), system: (.[4] == "1")})')"
    rm -f -- "$tmp"
    [[ -n "$packages" ]] || packages='[]'

    package_count="$(jq 'length' <<<"$packages")" || package_count=0
    total_bytes="$(jq '[.[].sizeBytes] | add // 0' <<<"$packages")" || total_bytes=0
    cache_bytes="$(tsm_package_cache_bytes)"
    scanned_at_ms="$(($(date -u +%s) * 1000))"

    payload="$(jq -n \
        --arg helperVersion "$TSM_VERSION" \
        --argjson scannedAt "$scanned_at_ms" \
        --argjson packageCount "$package_count" \
        --argjson totalInstalledBytes "$total_bytes" \
        --argjson cacheBytes "$cache_bytes" \
        --argjson packages "$packages" \
        '{helperVersion:$helperVersion,scannedAt:$scannedAt,
          packageCount:$packageCount,totalInstalledBytes:$totalInstalledBytes,
          cacheBytes:$cacheBytes,packages:$packages}')" || {
        TSM_ERROR="package_list_failed"
        return 1
    }
    printf '%s' "$payload"
}

tsm_cmd_package_remove() {
    local params="$1"
    if [[ "$(jq -r '.confirm // false' <<<"$params" 2>/dev/null)" != "true" ]]; then
        TSM_ERROR="confirmation_required"
        return 1
    fi
    local name
    name="$(jq -r '.name // empty' <<<"$params" 2>/dev/null)"
    if ! tsm_package_valid_name "$name"; then
        TSM_ERROR="invalid_package_name"
        return 1
    fi
    if tsm_package_is_system "$name"; then
        TSM_ERROR="package_protected"
        return 1
    fi
    command -v dpkg-query >/dev/null 2>&1 || {
        TSM_ERROR="dpkg_unavailable"
        return 1
    }
    command -v apt-get >/dev/null 2>&1 || {
        TSM_ERROR="apt_unavailable"
        return 1
    }

    local row status essential size rest
    if ! row="$(dpkg-query -W \
        -f='${Status}\t${Essential}\t${Installed-Size}\n' "$name" 2>/dev/null)"; then
        TSM_ERROR="package_not_installed"
        return 1
    fi
    status="${row%%$'\t'*}"
    rest="${row#*$'\t'}"
    essential="${rest%%$'\t'*}"
    size="${rest#*$'\t'}"
    if [[ "$status" != *" installed" ]]; then
        TSM_ERROR="package_not_installed"
        return 1
    fi
    if [[ "$essential" == "yes" ]]; then
        TSM_ERROR="package_essential"
        return 1
    fi
    [[ "$size" =~ ^[0-9]+$ ]] || size=0

    local out
    out="$(mktemp "$tsm_private_dir/.apt.XXXXXX")" || {
        TSM_ERROR="package_remove_unavailable"
        return 1
    }
    if ! DEBIAN_FRONTEND=noninteractive apt-get remove -y "$name" >"$out" 2>&1; then
        tsm_log "package_remove failed: $name: $(tail -n 5 -- "$out" 2>/dev/null | tr '\n' ' ')"
        rm -f -- "$out"
        TSM_ERROR="package_remove_failed"
        return 1
    fi
    rm -f -- "$out"
    tsm_log "package_removed name=$name size=$((size * 1024))"

    jq -n \
        --arg name "$name" \
        --argjson freedBytes "$((size * 1024))" \
        '{name:$name,removed:true,freedBytes:$freedBytes}'
}

tsm_cmd_package_clean_cache() {
    local params="$1"
    if [[ "$(jq -r '.confirm // false' <<<"$params" 2>/dev/null)" != "true" ]]; then
        TSM_ERROR="confirmation_required"
        return 1
    fi
    local dir before after freed
    dir="$(tsm_package_cache_dir)"
    if [[ ! -d "$dir" ]]; then
        TSM_ERROR="cache_unavailable"
        return 1
    fi
    before="$(tsm_package_cache_bytes)"
    find "$dir" -mindepth 1 -maxdepth 1 -type f -name '*.deb' -delete 2>/dev/null || true
    if [[ -d "$dir/partial" ]]; then
        find "$dir/partial" -mindepth 1 -delete 2>/dev/null || true
    fi
    after="$(tsm_package_cache_bytes)"
    freed=$((before - after))
    ((freed < 0)) && freed=0
    tsm_log "package_cache_cleaned freed=$freed"

    jq -n \
        --argjson freedBytes "$freed" \
        --argjson cacheBytes "$after" \
        '{freedBytes:$freedBytes,cacheBytes:$cacheBytes}'
}
