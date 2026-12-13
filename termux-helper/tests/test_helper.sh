#!/data/data/com.termux/files/usr/bin/bash
# Copyright (C) 2026 Termux Storage Manager contributors
# SPDX-License-Identifier: GPL-3.0-only


set -u
set -o pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" >/dev/null 2>&1 && pwd)"
HELPER_DIR="$(cd -- "$SCRIPT_DIR/.." >/dev/null 2>&1 && pwd)"
FAILURES=0
PASSES=0

pass() {
    PASSES=$((PASSES + 1))
    printf 'PASS %s\n' "$1"
}

fail() {
    FAILURES=$((FAILURES + 1))
    printf 'FAIL %s\n' "$1" >&2
}

assert_file() {
    if [[ -f "$1" ]]; then pass "$2"; else fail "$2 (missing $1)"; fi
}

assert_absent() {
    if [[ ! -e "$1" ]]; then pass "$2"; else fail "$2 (still exists $1)"; fi
}

assert_eq() {
    if [[ "$1" == "$2" ]]; then pass "$3"; else fail "$3 (expected [$2] got [$1])"; fi
}

TMP="$(mktemp -d)" || exit 1
cleanup() {
    rm -rf -- "$TMP"
}
trap cleanup EXIT

export HOME="$TMP/home"
export PREFIX="$TMP/prefix"
export TERMUX_VERSION="test-termux"
export TSM_SCAN_MIN_BYTES=1024
mkdir -p -- "$HOME/storage/shared/Android/media/com.termuxmanager/setup" \
    "$HOME/storage/shared/Android/media/com.termuxmanager/inbox" \
    "$HOME/storage/shared/Android/media/com.termuxmanager/outbox" \
    "$HOME/storage/shared/Android/media/com.termuxmanager/state" \
    "$PREFIX/bin" \
    "$HOME/.config"
printf 'keep me\n' >"$HOME/.config/keep.txt"

TOKEN="abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_-"
APP_PACKAGE="com.termuxmanager"
CREATED="$(date -u +%Y-%m-%dT%H:%M:%SZ)"

jq -n \
    --arg protocol "tsm/1" \
    --arg token "$TOKEN" \
    --arg appPackage "$APP_PACKAGE" \
    --arg createdAt "$CREATED" \
    '{protocol:$protocol,token:$token,appPackage:$appPackage,createdAt:$createdAt}' \
    >"$HOME/storage/shared/Android/media/com.termuxmanager/setup/pair.json"

bash "$HELPER_DIR/termux_manager.sh" setup >"$TMP/setup.out" 2>"$TMP/setup.err"
assert_eq "$?" "0" "setup exits successfully"
assert_file "$HOME/.termux-manager/token" "setup writes pairing token"
assert_eq "$(cat "$HOME/.termux-manager/token")" "$TOKEN" "setup stores the exact token"
assert_eq "$(stat -c %a "$HOME/.termux-manager/token")" "600" "token mode is 0600"
assert_absent "$HOME/storage/shared/Android/media/com.termuxmanager/setup/pair.json" \
    "setup removes the shared pairing file"
assert_file "$HOME/storage/shared/Android/media/com.termuxmanager/state/paired.json" \
    "setup writes the pairing acknowledgement"
assert_eq "$(jq -r '.paired' "$HOME/storage/shared/Android/media/com.termuxmanager/state/paired.json")" \
    "true" "acknowledgement reports paired"
assert_file "$HOME/.config/keep.txt" "setup does not touch protected config data"
assert_eq "$(jq -r '.paths | index("'"$HOME"'/.config") != null' "$HOME/.termux-manager/protected.json")" \
    "true" "default protected list includes .config"

INBOX="$HOME/storage/shared/Android/media/com.termuxmanager/inbox"
OUTBOX="$HOME/storage/shared/Android/media/com.termuxmanager/outbox"
ID="11111111-1111-4111-8111-111111111111"
make_request() {
    local id="$1"
    local token="$2"
    local created="$3"
    local command="$4"
    local params="${5:-{\}}"
    jq -n \
        --arg protocol "tsm/1" \
        --arg requestId "$id" \
        --arg command "$command" \
        --arg token "$token" \
        --arg createdAt "$created" \
        --argjson params "$params" \
        '{protocol:$protocol,requestId:$requestId,command:$command,token:$token,
          createdAt:$createdAt,params:$params}' >"$INBOX/$id.json"
}

make_request "$ID" "$TOKEN" "$CREATED" "ping"
bash "$HELPER_DIR/termux_manager.sh" handle "$ID" >"$TMP/handle.out" 2>"$TMP/handle.err"
assert_eq "$?" "0" "ping request is processed"
assert_file "$OUTBOX/$ID.json" "ping writes a response"
assert_eq "$(jq -r '.ok' "$OUTBOX/$ID.json")" "true" "ping response ok"
assert_eq "$(jq -r '.requestId' "$OUTBOX/$ID.json")" "$ID" "ping response request id matches"
assert_eq "$(jq -r '.data.protocol' "$OUTBOX/$ID.json")" "tsm/1" "ping response protocol matches"
assert_eq "$(jq -r '.data.helperVersion' "$OUTBOX/$ID.json")" "0.2.0" "ping response helper version"
assert_absent "$INBOX/$ID.json" "processed request is removed"
rm -f -- "$OUTBOX/$ID.json"

BAD_ID="22222222-2222-4222-8222-222222222222"
make_request "$BAD_ID" "wrong-token-wrong-token-wrong-token" "$CREATED" "ping"
bash "$HELPER_DIR/termux_manager.sh" handle "$BAD_ID" >/dev/null 2>&1
assert_eq "$(jq -r '.ok' "$OUTBOX/$BAD_ID.json")" "false" "wrong token is rejected"
assert_eq "$(jq -r '.error' "$OUTBOX/$BAD_ID.json")" "auth_failed" "wrong token error"
assert_absent "$INBOX/$BAD_ID.json" "rejected request is removed"
rm -f -- "$OUTBOX/$BAD_ID.json"

STALE_ID="33333333-3333-4333-8333-333333333333"
make_request "$STALE_ID" "$TOKEN" "2000-01-01T00:00:00Z" "ping"
bash "$HELPER_DIR/termux_manager.sh" handle "$STALE_ID" >/dev/null 2>&1
assert_eq "$(jq -r '.error' "$OUTBOX/$STALE_ID.json")" "stale_request" "stale request is rejected"
rm -f -- "$OUTBOX/$STALE_ID.json"

UNSUPPORTED_ID="44444444-4444-4444-8444-444444444444"
make_request "$UNSUPPORTED_ID" "$TOKEN" "$CREATED" "verify"
bash "$HELPER_DIR/termux_manager.sh" handle "$UNSUPPORTED_ID" >/dev/null 2>&1
assert_eq "$(jq -r '.ok' "$OUTBOX/$UNSUPPORTED_ID.json")" "false" "unimplemented command fails safely"
assert_eq "$(jq -r '.error' "$OUTBOX/$UNSUPPORTED_ID.json" | cut -d: -f1)" "not_implemented" \
    "unimplemented command reports not_implemented"
rm -f -- "$OUTBOX/$UNSUPPORTED_ID.json"

mkdir -p -- "$TMP/bin"
cat >"$TMP/bin/dpkg-query" <<'FAKE'
#!/data/data/com.termux/files/usr/bin/bash
if [[ $# -ge 3 ]]; then
    pkg="${!#}"
    case "$pkg" in
        bash) printf 'install ok installed\tyes\t1000\n' ;;
        coreutils) printf 'install ok installed\t\t2000\n' ;;
        nano) printf 'install ok installed\tyes\t500\n' ;;
        curl) printf 'install ok installed\t\t2000\n' ;;
        *) exit 1 ;;
    esac
else
    printf 'bash\t5.3\t1000\tyes\tinstall ok installed\n'
    printf 'coreutils\t9.5\t2000\t\tinstall ok installed\n'
    printf 'nano\t7.2\t500\tyes\tinstall ok installed\n'
    printf 'curl\t8.9\t2000\t\tinstall ok installed\n'
fi
FAKE
chmod +x "$TMP/bin/dpkg-query"
AUDIT_ID="bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb"
make_request "$AUDIT_ID" "$TOKEN" "$CREATED" "package_audit"
PATH="$TMP/bin:$PATH" bash "$HELPER_DIR/termux_manager.sh" handle "$AUDIT_ID" \
    >/dev/null 2>&1
assert_eq "$(jq -r '.ok' "$OUTBOX/$AUDIT_ID.json")" "true" "package audit succeeds"
assert_eq "$(jq -r '.data.packageCount' "$OUTBOX/$AUDIT_ID.json")" "4" \
    "package audit counts installed packages"
assert_eq "$(jq -r '.data.totalInstalledBytes' "$OUTBOX/$AUDIT_ID.json")" "5632000" \
    "package audit totals installed size"
assert_eq "$(jq -r '.data.largestPackages[0].name' "$OUTBOX/$AUDIT_ID.json")" "coreutils" \
    "package audit sorts by size"
assert_eq "$(jq -r '.data.largestPackages | length' "$OUTBOX/$AUDIT_ID.json")" "4" \
    "package audit lists largest packages"
rm -f -- "$OUTBOX/$AUDIT_ID.json"

LIST_ID="cccccccc-cccc-4ccc-8ccc-cccccccccccc"
make_request "$LIST_ID" "$TOKEN" "$CREATED" "package_list"
PATH="$TMP/bin:$PATH" bash "$HELPER_DIR/termux_manager.sh" handle "$LIST_ID" \
    >/dev/null 2>&1
assert_eq "$(jq -r '.ok' "$OUTBOX/$LIST_ID.json")" "true" "package list succeeds"
assert_eq "$(jq -r '.data.packageCount' "$OUTBOX/$LIST_ID.json")" "4" \
    "package list counts installed packages"
assert_eq "$(jq -r '.data.packages | length' "$OUTBOX/$LIST_ID.json")" "4" \
    "package list returns every installed package"
assert_eq \
    "$(jq -r '.data.packages[] | select(.name == "bash") | .essential' \
        "$OUTBOX/$LIST_ID.json")" "true" "package list flags essential packages"
assert_eq \
    "$(jq -r '.data.packages[] | select(.name == "bash") | .system' \
        "$OUTBOX/$LIST_ID.json")" "true" "package list flags helper system packages"
assert_eq \
    "$(jq -r '.data.packages[] | select(.name == "coreutils") | .system' \
        "$OUTBOX/$LIST_ID.json")" "true" "package list protects coreutils"
rm -f -- "$OUTBOX/$LIST_ID.json"

REMOVE_NOCONFIRM_ID="dddddddd-dddd-4ddd-8ddd-dddddddddddd"
make_request "$REMOVE_NOCONFIRM_ID" "$TOKEN" "$CREATED" "package_remove" \
    '{"name":"coreutils"}'
PATH="$TMP/bin:$PATH" bash "$HELPER_DIR/termux_manager.sh" handle \
    "$REMOVE_NOCONFIRM_ID" >/dev/null 2>&1
assert_eq "$(jq -r '.error' "$OUTBOX/$REMOVE_NOCONFIRM_ID.json")" \
    "confirmation_required" "package remove requires confirmation"
rm -f -- "$OUTBOX/$REMOVE_NOCONFIRM_ID.json"

REMOVE_SYSTEM_ID="eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee"
make_request "$REMOVE_SYSTEM_ID" "$TOKEN" "$CREATED" "package_remove" \
    '{"confirm":true,"name":"jq"}'
PATH="$TMP/bin:$PATH" bash "$HELPER_DIR/termux_manager.sh" handle \
    "$REMOVE_SYSTEM_ID" >/dev/null 2>&1
assert_eq "$(jq -r '.error' "$OUTBOX/$REMOVE_SYSTEM_ID.json")" \
    "package_protected" "package remove rejects helper system packages"
rm -f -- "$OUTBOX/$REMOVE_SYSTEM_ID.json"

REMOVE_ESSENTIAL_ID="ffffffff-ffff-4fff-8fff-ffffffffffff"
make_request "$REMOVE_ESSENTIAL_ID" "$TOKEN" "$CREATED" "package_remove" \
    '{"confirm":true,"name":"nano"}'
PATH="$TMP/bin:$PATH" bash "$HELPER_DIR/termux_manager.sh" handle \
    "$REMOVE_ESSENTIAL_ID" >/dev/null 2>&1
assert_eq "$(jq -r '.error' "$OUTBOX/$REMOVE_ESSENTIAL_ID.json")" \
    "package_essential" "package remove rejects essential packages"
rm -f -- "$OUTBOX/$REMOVE_ESSENTIAL_ID.json"

APT_LOG="$TMP/apt-calls.log"
cat >"$TMP/bin/apt-get" <<FAKE
#!/data/data/com.termux/files/usr/bin/bash
printf '%s\n' "\$*" >> "$APT_LOG"
FAKE
chmod +x "$TMP/bin/apt-get"
REMOVE_ID="12121212-1212-4121-8121-121212121212"
make_request "$REMOVE_ID" "$TOKEN" "$CREATED" "package_remove" \
    '{"confirm":true,"name":"curl"}'
PATH="$TMP/bin:$PATH" bash "$HELPER_DIR/termux_manager.sh" handle "$REMOVE_ID" \
    >/dev/null 2>&1
assert_eq "$(jq -r '.ok' "$OUTBOX/$REMOVE_ID.json")" "true" "package remove succeeds"
assert_eq "$(jq -r '.data.removed' "$OUTBOX/$REMOVE_ID.json")" "true" \
    "package remove reports removal"
assert_eq "$(jq -r '.data.freedBytes' "$OUTBOX/$REMOVE_ID.json")" "2048000" \
    "package remove reports freed bytes"
assert_eq "$(cat "$APT_LOG")" "remove -y curl" \
    "package remove calls apt-get with the validated name"
rm -f -- "$OUTBOX/$REMOVE_ID.json"

mkdir -p -- "$PREFIX/var/cache/apt/archives/partial"
truncate -s 1M "$PREFIX/var/cache/apt/archives/example.deb"
truncate -s 512K "$PREFIX/var/cache/apt/archives/partial/partial.deb"
CACHE_NOCONFIRM_ID="13131313-1313-4131-8131-131313131313"
make_request "$CACHE_NOCONFIRM_ID" "$TOKEN" "$CREATED" "package_clean_cache"
bash "$HELPER_DIR/termux_manager.sh" handle "$CACHE_NOCONFIRM_ID" >/dev/null 2>&1
assert_eq "$(jq -r '.error' "$OUTBOX/$CACHE_NOCONFIRM_ID.json")" \
    "confirmation_required" "cache clean requires confirmation"
rm -f -- "$OUTBOX/$CACHE_NOCONFIRM_ID.json"

CACHE_ID="14141414-1414-4141-8141-141414141414"
make_request "$CACHE_ID" "$TOKEN" "$CREATED" "package_clean_cache" '{"confirm":true}'
bash "$HELPER_DIR/termux_manager.sh" handle "$CACHE_ID" >/dev/null 2>&1
assert_eq "$(jq -r '.ok' "$OUTBOX/$CACHE_ID.json")" "true" "cache clean succeeds"
assert_eq "$(jq -r '.data.freedBytes > 0' "$OUTBOX/$CACHE_ID.json")" "true" \
    "cache clean reports freed bytes"
assert_absent "$PREFIX/var/cache/apt/archives/example.deb" \
    "cache clean removes downloaded archives"
assert_absent "$PREFIX/var/cache/apt/archives/partial/partial.deb" \
    "cache clean removes partial downloads"
rm -f -- "$OUTBOX/$CACHE_ID.json"

P1="55555555-5555-4555-8555-555555555555"
P2="66666666-6666-4666-8666-666666666666"
make_request "$P1" "$TOKEN" "$CREATED" "ping"
make_request "$P2" "$TOKEN" "$CREATED" "get_status"
bash "$HELPER_DIR/termux_manager.sh" process >"$TMP/process.out" 2>&1
assert_eq "$(jq -r '.ok' "$OUTBOX/$P1.json")" "true" "process handles first pending ping"
assert_eq "$(jq -r '.ok' "$OUTBOX/$P2.json")" "true" "process handles second pending status"
assert_eq "$(jq -r '.data.protectedCount' "$OUTBOX/$P2.json")" "9" "status reports protected count"
assert_absent "$INBOX/$P1.json" "process removes first request"
assert_absent "$INBOX/$P2.json" "process removes second request"

SCAN_ID="77777777-7777-4777-8777-777777777777"
mkdir -p -- "$HOME/.cache" "$HOME/project/node_modules" \
    "$HOME/.config/node_modules"
truncate -s 2M "$HOME/.cache/tsm-cache.bin"
truncate -s 2M "$HOME/project/node_modules/tsm-dep.bin"
truncate -s 2M "$HOME/.config/node_modules/tsm-protected.bin"
make_request "$SCAN_ID" "$TOKEN" "$CREATED" "scan"
bash "$HELPER_DIR/termux_manager.sh" handle "$SCAN_ID" >"$TMP/scan.out" 2>"$TMP/scan.err"
assert_eq "$?" "0" "scan request is processed"
assert_eq "$(jq -r '.ok' "$OUTBOX/$SCAN_ID.json")" "true" "scan response ok"
assert_eq "$(jq -r '.data.helperVersion' "$OUTBOX/$SCAN_ID.json")" "0.2.0" \
    "scan reports helper version"
assert_eq "$(jq -r '.data.candidates | map(.path) | index("'"$HOME"'/.cache") != null' \
    "$OUTBOX/$SCAN_ID.json")" "true" "scan lists the home cache"
assert_eq "$(jq -r '.data.candidates[] | select(.path == "'"$HOME"'/.cache") | .safety' \
    "$OUTBOX/$SCAN_ID.json")" "GREEN" "home cache is GREEN"
assert_eq "$(jq -r '.data.candidates | map(.path) | index("'"$HOME"'/project/node_modules") != null' \
    "$OUTBOX/$SCAN_ID.json")" "true" "scan lists project node_modules"
assert_eq "$(jq -r '.data.candidates[] | select(.path == "'"$HOME"'/project/node_modules") | .safety' \
    "$OUTBOX/$SCAN_ID.json")" "YELLOW" "project node_modules is YELLOW"
assert_eq "$(jq -r '.data.candidates | map(.path) | index("'"$HOME"'/.config/node_modules") == null' \
    "$OUTBOX/$SCAN_ID.json")" "true" "scan excludes protected config artifacts"
assert_eq "$(jq -r '.data.reclaimableBytes >= 4194304' "$OUTBOX/$SCAN_ID.json")" "true" \
    "scan reports reclaimable bytes"
assert_eq "$(jq -r '.data.homeBytes > 0' "$OUTBOX/$SCAN_ID.json")" "true" \
    "scan reports home bytes"
assert_eq "$(jq -r '.data.largestDirectories | length > 0' "$OUTBOX/$SCAN_ID.json")" "true" \
    "scan reports largest directories"
assert_file "$HOME/.cache/tsm-cache.bin" "scan does not delete cache data"
assert_file "$HOME/.config/node_modules/tsm-protected.bin" \
    "scan does not delete protected data"
rm -f -- "$OUTBOX/$SCAN_ID.json"

PREVIEW_ID="88888888-8888-4888-8888-888888888888"
make_request "$PREVIEW_ID" "$TOKEN" "$CREATED" "cleanup_preview" \
    '{"paths":["'"$HOME"'/.cache"]}'
bash "$HELPER_DIR/termux_manager.sh" handle "$PREVIEW_ID" >/dev/null 2>&1
assert_eq "$(jq -r '.ok' "$OUTBOX/$PREVIEW_ID.json")" "true" "cleanup preview accepts scanned cache"
assert_eq "$(jq -r '.data.count' "$OUTBOX/$PREVIEW_ID.json")" "1" "cleanup preview counts paths"
assert_eq "$(jq -r '.data.totalBytes >= 1048576' "$OUTBOX/$PREVIEW_ID.json")" "true" \
    "cleanup preview measures bytes"
assert_file "$HOME/.cache/tsm-cache.bin" "cleanup preview does not delete data"
rm -f -- "$OUTBOX/$PREVIEW_ID.json"

BAD_PREVIEW_ID="99999999-9999-4999-8999-999999999999"
make_request "$BAD_PREVIEW_ID" "$TOKEN" "$CREATED" "cleanup_preview" \
    '{"paths":["'"$HOME"'/.config"]}'
bash "$HELPER_DIR/termux_manager.sh" handle "$BAD_PREVIEW_ID" >/dev/null 2>&1
assert_eq "$(jq -r '.error' "$OUTBOX/$BAD_PREVIEW_ID.json")" "protected" \
    "cleanup preview rejects protected paths"
rm -f -- "$OUTBOX/$BAD_PREVIEW_ID.json"

EXEC_ID="aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"
make_request "$EXEC_ID" "$TOKEN" "$CREATED" "cleanup_execute" \
    '{"confirm":true,"paths":["'"$HOME"'/.cache"]}'
bash "$HELPER_DIR/termux_manager.sh" handle "$EXEC_ID" >/dev/null 2>&1
assert_eq "$(jq -r '.ok' "$OUTBOX/$EXEC_ID.json")" "true" "cleanup execute succeeds"
assert_eq "$(jq -r '.data.deleted | length' "$OUTBOX/$EXEC_ID.json")" "1" \
    "cleanup execute deletes one path"
assert_eq "$(jq -r '.data.recoveredBytes >= 1048576' "$OUTBOX/$EXEC_ID.json")" "true" \
    "cleanup execute reports recovered bytes"
assert_absent "$HOME/.cache" "cleanup execute removes the selected cache"
assert_file "$HOME/.config/keep.txt" "cleanup execute leaves protected data alone"
assert_file "$HOME/storage/shared/Android/media/com.termuxmanager/manifests/$(jq -r '.data.manifest' "$OUTBOX/$EXEC_ID.json")" \
    "cleanup execute writes a manifest"
rm -f -- "$OUTBOX/$EXEC_ID.json"

if jq -e '.paths | index("'"$HOME"'/.ssh") != null' \
    "$HOME/.termux-manager/protected.json" >/dev/null 2>&1; then
    pass "credentials directory is protected by default"
else
    fail "credentials directory missing from protected defaults"
fi

printf '\n%d passed, %d failed\n' "$PASSES" "$FAILURES"
((FAILURES == 0))
