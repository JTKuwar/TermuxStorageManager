#!/data/data/com.termux/files/usr/bin/bash
# Copyright (C) 2026 Termux Storage Manager contributors
# SPDX-License-Identifier: GPL-3.0-only


TSM_SCAN_MIN_BYTES="${TSM_SCAN_MIN_BYTES:-1048576}"
TSM_SCAN_TMP=""
TSM_SCAN_LARGEST_TMP=""

tsm_scan_cleanup() {
    [[ -n "$TSM_SCAN_TMP" ]] && rm -f -- "$TSM_SCAN_TMP"
    [[ -n "$TSM_SCAN_LARGEST_TMP" ]] && rm -f -- "$TSM_SCAN_LARGEST_TMP"
    TSM_SCAN_TMP=""
    TSM_SCAN_LARGEST_TMP=""
}

tsm_scan_begin() {
    tsm_ensure_private || return 1
    TSM_SCAN_TMP="$(mktemp "$tsm_private_dir/.scan.XXXXXX")" || return 1
    TSM_SCAN_LARGEST_TMP="$(mktemp "$tsm_private_dir/.scan-largest.XXXXXX")" || return 1
    : >"$TSM_SCAN_TMP" || return 1
    : >"$TSM_SCAN_LARGEST_TMP" || return 1
    return 0
}

tsm_scan_path_stats() {
    local path="$1"
    local size files dirs mtime_ms
    size="$(du -sb -- "$path" 2>/dev/null | awk 'NR==1 {print $1}')"
    [[ -n "$size" ]] || size=0
    files="$(find "$path" -type f 2>/dev/null | wc -l | awk '{print $1}')"
    dirs="$(find "$path" -type d 2>/dev/null | wc -l | awk '{print $1}')"
    mtime_ms="$(find "$path" -type f -printf '%T@\n' 2>/dev/null \
        | awk 'BEGIN{m=0} {if ($1+0>m) m=$1+0} END{printf "%.0f", m*1000}')"
    [[ -n "$mtime_ms" ]] || mtime_ms=0
    printf '%s\t%s\t%s\t%s\n' "$size" "$files" "$dirs" "$mtime_ms"
}

tsm_scan_add() {
    local path="$1"
    local name="$2"
    local reason="$3"
    local consequences="$4"
    local regeneration="$5"
    local safety="$6"
    local backup="$7"
    local norm stats size files dirs mtime_ms protected=false

    norm="$(tsm_normalize_abs "$path")" || return 0
    [[ -e "$norm" ]] || return 0
    tsm_is_protected "$norm" && return 0

    stats="$(tsm_scan_path_stats "$norm")" || return 0
    IFS=$'\t' read -r size files dirs mtime_ms <<<"$stats"
    [[ "$size" =~ ^[0-9]+$ ]] || size=0
    ((size >= TSM_SCAN_MIN_BYTES)) || return 0

    jq -nc \
        --arg id "$(printf '%s' "$norm" | sha256sum | cut -c1-16)" \
        --arg name "$name" \
        --arg path "$norm" \
        --argjson sizeBytes "$size" \
        --argjson fileCount "${files:-0}" \
        --argjson directoryCount "${dirs:-0}" \
        --argjson lastModified "$mtime_ms" \
        --arg reason "$reason" \
        --arg consequences "$consequences" \
        --arg regeneration "$regeneration" \
        --arg safety "$safety" \
        --argjson backupRecommended "$backup" \
        --argjson protected "$protected" \
        '{id:$id,name:$name,path:$path,sizeBytes:$sizeBytes,fileCount:$fileCount,
          directoryCount:$directoryCount,lastModified:$lastModified,reason:$reason,
          consequences:$consequences,regeneration:$regeneration,safety:$safety,
          backupRecommended:$backupRecommended,protected:$protected}' >>"$TSM_SCAN_TMP" \
        || return 1
}

tsm_scan_add_largest() {
    local path="$1"
    local norm size
    norm="$(tsm_normalize_abs "$path")" || return 0
    [[ -d "$norm" ]] || return 0
    size="$(du -sb -- "$norm" 2>/dev/null | awk 'NR==1 {print $1}')"
    [[ "$size" =~ ^[0-9]+$ ]] || size=0
    ((size > 0)) || return 0
    jq -nc \
        --arg path "$norm" \
        --argjson sizeBytes "$size" \
        '{path:$path,sizeBytes:$sizeBytes}' >>"$TSM_SCAN_LARGEST_TMP" \
        || return 1
}

tsm_scan_standard_caches() {
    tsm_scan_add "$tsm_home/.cache" "Termux home cache" \
        "Application caches under the Termux home directory." \
        "Applications rebuild caches on next use; the first launch may be slower." \
        "Automatic" "GREEN" false || return 1
    tsm_scan_add "$tsm_home/.npm/_cacache" "npm cache" \
        "Downloaded npm package metadata and tarballs." \
        "npm re-downloads packages when needed; offline installs may fail until then." \
        "npm cache rebuild" "GREEN" false || return 1
    tsm_scan_add "$tsm_home/.yarn/cache" "Yarn cache" \
        "Downloaded Yarn package archives." \
        "Yarn re-downloads packages on the next install." \
        "yarn install" "GREEN" false || return 1
    tsm_scan_add "$tsm_home/.cargo/registry/cache" "Cargo crate cache" \
        "Downloaded Rust crate archives." \
        "Cargo re-downloads crates when building again." \
        "cargo fetch" "GREEN" false || return 1
    tsm_scan_add "$tsm_home/.gradle/caches" "Gradle cache" \
        "Downloaded Gradle dependencies and build caches." \
        "Gradle re-downloads dependencies; the next build will be slower." \
        "Gradle build" "YELLOW" false || return 1
    tsm_scan_add "$tsm_home/.m2/repository" "Maven repository" \
        "Downloaded Maven artifacts used by Java builds." \
        "Maven re-downloads artifacts when online; offline builds may fail." \
        "mvn dependency:resolve" "YELLOW" false || return 1
    tsm_scan_add "$tsm_prefix/var/cache/apt/archives" "APT package cache" \
        "Downloaded .deb files kept by APT." \
        "Packages are re-downloaded if they must be reinstalled." \
        "apt update / apt install" "GREEN" false || return 1
    tsm_scan_add "$tsm_prefix/var/lib/apt/lists" "APT index cache" \
        "Downloaded APT package indexes." \
        "APT recreates the indexes on the next update." \
        "apt update" "GREEN" false || return 1
    tsm_scan_add "$tsm_home/.termux-manager/helper.log" "Helper log" \
        "Diagnostic log written by the Termux helper." \
        "Only diagnostic history is lost; app data is not affected." \
        "Automatic" "GREEN" false || return 1
}

tsm_scan_project_artifacts() {
    local path matched=0
    while IFS= read -r -d '' path; do
        matched=1
        case "$(basename -- "$path")" in
            __pycache__|.pytest_cache)
                tsm_scan_add "$path" "$(basename -- "$path")" \
                    "Generated Python bytecode or test cache." \
                    "Python recreates these files on demand." \
                    "Automatic" "GREEN" false || return 1
                ;;
            node_modules)
                tsm_scan_add "$path" "node_modules" \
                    "Installed JavaScript dependencies for a project." \
                    "The project will not run until npm/yarn/pnpm install is run again." \
                    "npm install / yarn install" "YELLOW" true || return 1
                ;;
            .venv|venv)
                tsm_scan_add "$path" "Python virtual environment" \
                    "Project-local Python environment." \
                    "The environment and installed packages are removed; recreate it and reinstall requirements." \
                    "python -m venv + pip install -r requirements.txt" "YELLOW" true || return 1
                ;;
            target)
                tsm_scan_add "$path" "Rust target directory" \
                    "Compiled Rust build output." \
                    "The next cargo build recompiles from source and may take a long time." \
                    "cargo build" "YELLOW" false || return 1
                ;;
            build|dist|out)
                tsm_scan_add "$path" "Build output" \
                    "Generated build artifacts for a project." \
                    "Generated output is removed and must be rebuilt; source files are untouched." \
                    "Rebuild the project" "YELLOW" false || return 1
                ;;
        esac
    done < <(find "$tsm_home" -mindepth 1 -maxdepth 4 \
        \( -path "$tsm_home/storage" -o -path "$tsm_home/.termux-manager" \
            -o -path "$tsm_home/android-sdk" \) -prune -o \
        -type d \( -name __pycache__ -o -name .pytest_cache -o -name node_modules \
            -o -name .venv -o -name venv -o -name target -o -name build \
            -o -name dist -o -name out \) -prune -print0 2>/dev/null)
    return 0
}

tsm_scan_largest_directories() {
    local path
    while IFS= read -r -d '' path; do
        tsm_scan_add_largest "$path" || true
    done < <(find "$tsm_home" -mindepth 1 -maxdepth 1 -type d -print0 2>/dev/null)
    jq -s 'sort_by(.sizeBytes) | reverse | .[0:10]' "$TSM_SCAN_LARGEST_TMP" 2>/dev/null \
        || printf '[]'
}

tsm_cmd_scan() {
    local params="$1"
    : "$params"
    tsm_scan_begin || {
        TSM_ERROR="scan_unavailable"
        return 1
    }
    tsm_init_protected || true

    tsm_scan_standard_caches || {
        TSM_ERROR="cache_scan_failed"
        tsm_scan_cleanup
        return 1
    }
    tsm_scan_project_artifacts || {
        TSM_ERROR="project_scan_failed"
        tsm_scan_cleanup
        return 1
    }

    local candidates reclaimable largest home_bytes prefix_bytes protected_count
    candidates="$(jq -s 'sort_by(.sizeBytes) | reverse' "$TSM_SCAN_TMP" 2>/dev/null)" \
        || candidates='[]'
    reclaimable="$(jq -s '[.[] | select(.safety == "GREEN" or .safety == "YELLOW")
        | .sizeBytes] | add // 0' "$TSM_SCAN_TMP" 2>/dev/null)" || reclaimable=0
    largest="$(tsm_scan_largest_directories)"
    home_bytes="$(du -sb -- "$tsm_home" 2>/dev/null | awk 'NR==1 {print $1}')"
    prefix_bytes="$(du -sb -- "$tsm_prefix" 2>/dev/null | awk 'NR==1 {print $1}')"
    [[ "$home_bytes" =~ ^[0-9]+$ ]] || home_bytes=0
    [[ "$prefix_bytes" =~ ^[0-9]+$ ]] || prefix_bytes=0
    protected_count=0
    [[ -f "$tsm_protected_file" ]] && \
        protected_count="$(jq -r '.paths | length' "$tsm_protected_file" 2>/dev/null)"
    [[ "$protected_count" =~ ^[0-9]+$ ]] || protected_count=0

    local scanned_at_ms
    scanned_at_ms="$(($(date -u +%s) * 1000))"

    local result payload
    payload="$(jq -n \
        --arg helperVersion "$TSM_VERSION" \
        --arg homePath "$tsm_home" \
        --arg prefixPath "$tsm_prefix" \
        --argjson scannedAt "$scanned_at_ms" \
        --argjson homeBytes "$home_bytes" \
        --argjson prefixBytes "$prefix_bytes" \
        --argjson reclaimableBytes "$reclaimable" \
        --argjson protectedCount "$protected_count" \
        --argjson candidates "$candidates" \
        --argjson largestDirectories "$largest" \
        '{helperVersion:$helperVersion,homePath:$homePath,prefixPath:$prefixPath,
          scannedAt:$scannedAt,homeBytes:$homeBytes,prefixBytes:$prefixBytes,
          reclaimableBytes:$reclaimableBytes,protectedCount:$protectedCount,
          candidates:$candidates,largestDirectories:$largestDirectories}')"
    result=$?
    if ((result == 0)); then
        tsm_write_atomic "$tsm_private_dir/last_scan.json" "$payload" || result=1
        chmod 600 -- "$tsm_private_dir/last_scan.json" 2>/dev/null || true
        printf '%s' "$payload"
    fi
    tsm_scan_cleanup
    return $result
}
