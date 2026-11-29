#!/bin/bash
set -euo pipefail
p=$(cd "$(dirname "$0")" && pwd)
a=$(realpath "$1")
o=$(realpath -m "$2")
mkdir "$o"; cd "$a"
sdk=${ANDROID_BUILD_TOOLS:-$HOME/Android/Sdk/build-tools/36.0.0}
base=device/smartisan/trident/stock-systemui/SmartisanSystemUI.apk
[[ $(stat -f -c %T "$o") != tmpfs ]]
[[ $(sha256sum "$base"|cut -d' ' -f1) == 3db7816026664f2d37057e2d61cc44d1e182d0d95acdfb784ba8a0bf7b87b0b0 ]]
"$sdk/apksigner" verify --print-certs "$base" >"$o/baseline-certificate.txt"
grep -q c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8 "$o/baseline-certificate.txt"
export TMPDIR="$o"
cpu=(taskset -c 0-1,4-15)
f=out/soong/.intermediates/frameworks/base/framework-minus-apex/android_common/turbine-combined/framework.jar
"${cpu[@]}" java -Xmx768m -Djava.io.tmpdir="$o" -jar ../references/tools/apktool-3.0.3/apktool_3.0.3.jar d --no-res -o "$o/input" "$base"
python3 "$p/dispatch_patch.py" "$o/input/smali"
"${cpu[@]}" java -Xmx850m -Djava.io.tmpdir="$o" -jar prebuilts/extract-tools/common/smali/smali.jar a --api 35 -j 3 -o "$o/native-startup-classes.dex" "$o/input/smali"
mkdir "$o/bootstrap" "$o/bootstrap-dex"
"${cpu[@]}" javac --release 11 -cp "$f" -d "$o/bootstrap" "$p/TrustedShellBootstrap.java"
JAVA_TOOL_OPTIONS="-Xmx700m -Djava.io.tmpdir=$o" "${cpu[@]}" "$sdk/d8" --min-api 35 --output "$o/bootstrap-dex" $(find "$o/bootstrap" -name '*.class')
sha256sum "$o/native-startup-classes.dex" "$o/bootstrap-dex/classes.dex"
