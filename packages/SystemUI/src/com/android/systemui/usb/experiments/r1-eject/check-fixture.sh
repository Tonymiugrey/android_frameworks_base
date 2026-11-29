#!/bin/bash
set -euo pipefail
umask 077
A=$1
O=$(realpath -m "$2")
K=$(cd -- "$(dirname -- "$0")" && pwd)
L="$A/sources/lineage-22.2"
APK="$A/sources/build-state/trident/runs/20261122-r1-stock-ui-pins/restart-headroom/verify/SystemUI.apk"
AAPT="$L/out/host/linux-x86/bin/aapt2"
FRAME="$L/out/target/product/trident/system/framework/framework-res.apk"
FW="$L/out/soong/.intermediates/frameworks/base/framework-minus-apex/android_common/turbine-combined/framework.jar"
mkdir "$O"
test "$(stat -f -c %T "$O")" = ext2/ext3
test "$(sha256sum "$APK" | cut -d' ' -f1)" = 3527253bdd9eeab06870d1a3aa02d2b226551bda185c12abc2b5a57dcb0e2364
cp -a "$K/res" "$O/res"
mkdir "$O/classes" "$O/res/drawable-xxhdpi"
for sprite in sd_button_normal sd_button_pressed; do
 unzip -p "$APK" "res/drawable-xxhdpi-v4/$sprite.png" > "$O/res/drawable-xxhdpi/$sprite.png"
 cmp "$O/res/drawable-xxhdpi/$sprite.png" <(unzip -p "$APK" "res/drawable-xxhdpi-v4/$sprite.png")
done
"$AAPT" compile --dir "$O/res" -o "$O/flat.zip"
"$AAPT" link -I "$FRAME" --manifest "$K/AndroidManifest.xml" --min-sdk-version 27 --target-sdk-version 27 -o "$O/resources-fixture.apk" "$O/flat.zip"
"$AAPT" dump xmltree --file res/layout/r1_usb_eject_action.xml "$O/resources-fixture.apk" | tee "$O/layout.txt"
"$AAPT" dump resources "$O/resources-fixture.apk" > "$O/resources.txt"
grep -F '51.000000dp' "$O/layout.txt" | test "$(wc -l)" -eq 2
grep -m1 -F 'contentDescription' "$O/layout.txt" >/dev/null
grep -m1 -F '弹出' "$O/resources.txt" >/dev/null
grep -m1 -F '"Eject"' "$O/resources.txt" >/dev/null
taskset -c 0,1,4-15 javac -J-Xmx320m --release 11 -cp "$FW" -d "$O/classes" "$K/R1UsbEjectNotification.java"
echo 'PASS original two PNG inputs; compiled non-deployable fixture reproduces 51dp and localized eject accessibility; helper compiles against A15.'

