#!/bin/bash
set -euo pipefail
p=$(cd "$(dirname "$0")" && pwd)
apk=$(realpath "$1")
sdk=${ANDROID_BUILD_TOOLS:-$HOME/Android/Sdk/build-tools/36.0.0}
"$sdk/apksigner" verify --print-certs "$apk" > "$p/apk-signature.txt"
"$sdk/aapt2" dump resources "$apk" > "$p/apk-resources.txt"
"$sdk/aapt2" dump badging "$apk" > "$p/apk-badging.txt"
grep -q "package: name='org.smartisan.r1.shellspike'" "$p/apk-badging.txt"
grep -E 'resource 0x[0-9a-f]{8} (bool/config_enableShellMainThread|color/split_divider_background|layout/pip_menu)' "$p/apk-resources.txt"
grep -Eq 'resource 0x7f[0-9a-f]{6} bool/config_enableShellMainThread' "$p/apk-resources.txt"
grep -Eq 'resource 0x7f[0-9a-f]{6} color/split_divider_background' "$p/apk-resources.txt"
sha256sum "$apk"
# Host-compiled R classes may be non-final. Use final linked R.txt when available.
if [[ $# -ge 2 ]]; then
    for spec in "bool config_enableShellMainThread" "color split_divider_background"; do
        read -r typ name <<<"$spec"
        id=$(awk -v t="$typ" -v n="$name" '$1=="int" && $2==t && $3==n {print $4; exit}' "$2")
        [[ "$id" == 0x7f* ]]
        grep -Fq "resource $id $typ/$name" "$p/apk-resources.txt"
    done
fi
