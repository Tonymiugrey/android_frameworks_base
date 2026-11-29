#!/bin/bash
set -euo pipefail
p=$(cd "$(dirname "$0")" && pwd)
cd "$1"
d=$(realpath -m "$2")
mkdir "$d"; mkdir -p "$p/disk-tmp" "$d/r-classes"
export TMPDIR="$p/disk-tmp"
cpu=(taskset -c 0-1,4-15)
a=out/host/linux-x86/bin/aapt2
i=out/soong/.intermediates
w=$i/frameworks/base/libs/WindowManager/Shell/WindowManager-Shell/android_common
x=$i/prebuilts/sdk/current/androidx/m2repository/androidx
"${cpu[@]}" "$a" link --manifest "$p/AndroidManifest.xml" --min-sdk-version 35 --target-sdk-version 35 \
  --no-static-lib-packages --extra-packages com.android.wm.shell \
  -I "$i/frameworks/base/core/res/framework-res/android_common/package-res.apk" \
  -R "$x"/appcompat/appcompat-resources/*/androidx.appcompat_appcompat-resources/android_common/package-res.apk \
  -R "$x"/appcompat/appcompat/*/androidx.appcompat_appcompat/android_common/package-res.apk \
  -R "$x"/constraintlayout/constraintlayout/*/androidx-constraintlayout_constraintlayout/android_common/package-res.apk \
  -R "$w/package-res.apk" --auto-add-overlay --java "$d/java" --output-text-symbols "$d/R.txt" -o "$d/shell-linked.apk"
"${cpu[@]}" javac --release 11 -d "$d/r-classes" "$d/java/com/android/wm/shell/R.java"
"$a" dump resources "$d/shell-linked.apk" >"$d/resources.txt"
javap -p -constants -cp "$d/r-classes" 'com.android.wm.shell.R$bool' 'com.android.wm.shell.R$color' 'com.android.wm.shell.R$layout' >"$d/linked-r-fields.txt"
javap -p -c -cp "$w/javac/WindowManager-Shell.jar" com.android.wm.shell.dagger.WMShellConcurrencyModule >"$d/wmshell-bytecode.txt"
grep -q 'getstatic .*R[$]bool.config_enableShellMainThread' "$d/wmshell-bytecode.txt"
for s in "bool config_enableShellMainThread" "color split_divider_background" "layout pip_menu"; do
  read -r t n <<<"$s"
  id=$(awk -v t="$t" -v n="$n" '$1=="int" && $2==t && $3==n {print $4;exit}' "$d/R.txt")
  [[ "$id" == 0x7f* ]]
  grep -Fq "resource $id $t/$n" "$d/resources.txt"
  grep -Fq "int $n = $((id));" "$d/linked-r-fields.txt"
  echo "$t/$n = $id"
done
sha256sum "$d/shell-linked.apk"
