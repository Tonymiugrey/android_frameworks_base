#!/bin/bash
set -euo pipefail
umask 077
A=$1
O=$(realpath -m "$2")
K=$(cd -- "$(dirname -- "$0")" && pwd)
L="$A/sources/lineage-22.2"
S="$L/prebuilts/extract-tools/common/smali"
PRE="$A/tmp/r1-systemui-first-window-astra/step-power-location/single-a"
BASE="$A/tmp/r1-pm-startup-astra-20261122/pins-final/verify"
FW="$L/out/soong/.intermediates/frameworks/base/framework-minus-apex/android_common/turbine-combined/framework.jar"
D8="$HOME/Android/Sdk/build-tools/36.0.0/lib/d8.jar"
test "$(sha256sum "$PRE/systemui-first-window-step2.dex" | cut -d' ' -f1)" = 598add3055b3c9ab29f748d02d23c3da98d36deaf28cad49b5ff8776efed6f9f
mkdir "$O"
test "$(stat -f -c %T "$O")" = ext2/ext3
bash "$K/check-fixture.sh" "$A" "$O/resource-check"
python3 -B "$K/test-host.py" "$O/host-check"
cp -a "$PRE/overlay" "$O/overlay"
files=('com/android/systemui/usb/StorageNotification.smali'
       'com/android/systemui/statusbar/notification/NotificationInflater.smali')
(cd "$BASE"; cp --parents "${files[@]}" "$O/overlay")
python3 -B "$K/port.py" "$O/overlay"
mkdir "$O/helper"
runjava(){ taskset -c 0,1,4-15 java -Xmx384m -Djava.io.tmpdir="$O" "$@"; }
runjava -cp "$D8" com.android.tools.r8.D8 --min-api 35 --lib "$FW" --output "$O/helper" \
   "$O/resource-check/classes/com/android/systemui/r1/R1UsbEjectNotification.class"
runjava -jar "$S/baksmali.jar" d --sequential-labels --api 35 -j 1 -o "$O/helper-smali" "$O/helper/classes.dex"
cp "$O/helper-smali/com/android/systemui/r1/R1UsbEjectNotification.smali" "$O/overlay/com/android/systemui/r1/"
runjava -jar "$S/smali.jar" a --api 35 -j 1 -o "$O/systemui-first-window-usb-seams.dex" "$O/overlay"
runjava -jar "$S/baksmali.jar" d --sequential-labels --api 35 -j 1 -o "$O/decoded" "$O/systemui-first-window-usb-seams.dex"
python3 -B "$K/verify.py" "$A" "$O"
sha256sum "$O/systemui-first-window-usb-seams.dex" "$O/resource-check/resources-fixture.apk"

