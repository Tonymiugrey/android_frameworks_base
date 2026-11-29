#!/bin/bash
set -eu -o pipefail
umask 077
w=$(cd -- "$(dirname -- "$0")" && pwd)
root=$HOME/Smartisan-OS-Modern/sources/lineage-22.2
base=$root/device/smartisan/trident/stock-systemui/SmartisanSystemUI.apk
sdk=$HOME/Android/Sdk/build-tools/36.0.0
smali=$root/prebuilts/extract-tools/common/smali
[[ $(stat -f -c %T "$w") != tmpfs ]]
[[ ! -e "$w/primary.dex" && ! -e "$w/candidate.apk" ]]
hash=$(sha256sum "$base"|cut -d' ' -f1)
[[ "$hash" == 3db7816026664f2d37057e2d61cc44d1e182d0d95acdfb784ba8a0bf7b87b0b0 ]]
grep -F 'ActivityInfo getActivityInfo(in ComponentName className, long flags, int userId);' "$root/frameworks/base/core/java/android/content/pm/IPackageManager.aidl"
cp "$base" "$w/before.apk"
unzip -p "$w/before.apk" classes.dex > "$w/primary.dex"
export TMPDIR="$w"
runjava(){ taskset -c 0,1,4-15 java -Xmx750m -Djava.io.tmpdir="$w" "$@"; }
runjava -jar "$smali/baksmali.jar" d --sequential-labels --api 35 -j 3 -o "$w/original" "$w/primary.dex"
cp -a "$w/original" "$w/patched"
python3 -B "$w/port_pm_flags.py" "$w/patched"
runjava -jar "$smali/smali.jar" a --api 35 -j 3 -o "$w/new.dex" "$w/patched"
runjava -jar "$smali/baksmali.jar" d --sequential-labels --api 35 -j 3 -o "$w/verify" "$w/new.dex"
diff -qr "$w/patched" "$w/verify"
python3 -B - "$w" <<'VERIFY'
from pathlib import Path
import sys,re
from zipfile import ZipFile
w=Path(sys.argv[1]); src=w/'original'; dst=w/'verify'
files=lambda p:{f.relative_to(p) for f in p.rglob('*.smali')}
assert files(src)==files(dst)
diff={str(f) for f in files(src) if (src/f).read_bytes()!=(dst/f).read_bytes()}
assert diff=={'com/android/systemui/recents/misc/SystemServicesProxy.smali','com/android/systemui/statusbar/CommandQueue.smali'},diff
old='IPackageManager;->getActivityInfo(Landroid/content/ComponentName;II)'
new=old.replace(';II)', ';JI)')
def refs(p, s):
    return sum((p/f).read_text().count(s) for f in files(p))
assert refs(src, old)==2 and refs(dst,old)==0 and refs(dst,new)==2
print('Primary DEX roundtrip: only the two expected class bodies differ; both exact flags widened; no legacy call left.')
sig=lambda n:n.startswith('META-INF/') and (n.upper().endswith(('.SF','.RSA','.DSA','.EC')) or n.upper()=='META-INF/MANIFEST.MF')
with ZipFile(w/'before.apk') as z, ZipFile(w/'unsigned.apk','x') as out:
    for i in z.infolist():
        if not sig(i.filename):
            out.writestr(i,(w/'new.dex').read_bytes() if i.filename=='classes.dex' else z.read(i.filename))
VERIFY
"$sdk/zipalign" -P 16 4 "$w/unsigned.apk" "$w/aligned.apk"
platform="$root/build/make/target/product/security/platform"
"$sdk/apksigner" sign --key "$platform.pk8" --cert "$platform.x509.pem" --v4-signing-enabled false --out "$w/candidate.apk" "$w/aligned.apk"
"$sdk/zipalign" -c -P 16 4 "$w/candidate.apk"
for apk in before candidate; do
    "$sdk/apksigner" verify --print-certs "$w/$apk.apk" > "$w/$apk-signature.txt"
    grep -F 'certificate SHA-256 digest: c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8' "$w/$apk-signature.txt"
done
python3 -B - "$w" <<'APK'
import sys,hashlib
from pathlib import Path
from zipfile import ZipFile
w=Path(sys.argv[1])
def sig(n): return n.startswith("META-INF/") and (n.upper().endswith(('.SF','.RSA','.DSA','.EC')) or n.upper()=="META-INF/MANIFEST.MF")
with ZipFile(w/'before.apk') as a,ZipFile(w/'candidate.apk') as b:
    assert len(b.namelist())==len(set(b.namelist()))
    assert b.testzip() is None
    names={s for s in a.namelist() if not sig(s)}
    assert names=={s for s in b.namelist() if not sig(s)}
    assert {s for s in names if a.read(s)!=b.read(s)}=={'classes.dex'}
    assert b.read('classes.dex')==(w/'new.dex').read_bytes()
    print('Final ZIP verified: only classes.dex changed; resources, manifest, other four DEX files and OEM assets untouched.')
APK
sha256sum "$w/before.apk" "$w/candidate.apk"
