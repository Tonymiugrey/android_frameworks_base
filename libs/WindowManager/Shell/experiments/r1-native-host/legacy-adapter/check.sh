#!/bin/bash
set -euo pipefail
d=$(cd "$(dirname "$0")" && pwd)
p=$(dirname "$d")
cd "$1"
[[ $(stat -f -c %T "$p") != tmpfs ]]
s=out/soong/.intermediates/frameworks/base
w=$s/libs/WindowManager/Shell
t=out/soong/.intermediates/external
f=$s/framework-minus-apex/android_common/turbine-combined/framework.jar
mkdir -p "$d"/{classes,generated}
export TMPDIR="$p/disk-tmp"
taskset -c 0-1,4-15 javac --release 11 -processor dagger.internal.codegen.ComponentProcessor \
  -processorpath "$t/dagger2/dagger2-compiler/linux_glibc_common/combined/dagger2-compiler.jar" \
  -cp "$p/full-diagnostic/all-res/r-classes:$f:$w/WindowManager-Shell/android_common/turbine-combined/WindowManager-Shell.jar:$w/shared/WindowManager-Shell-shared/android_common/turbine-combined/WindowManager-Shell-shared.jar:$t/dagger2/dagger2/android_common/turbine/dagger2.jar:$t/jsr330/jsr330/android_common/turbine/jsr330.jar" \
  -d "$d/classes" -s "$d/generated" "$p/Root.java" "$p/Host.java" "$d/"{LegacyShell,ShellProcessContext}.java
javap -c -p -classpath "$d/classes" org.smartisan.r1.shellspike.LegacyShell > "$d/legacy-bytecode.txt"
javap -c -p -classpath "$d/classes" org.smartisan.r1.shellspike.ShellProcessContext > "$d/context-bytecode.txt"
grep -q 'DaggerRoot.factory' "$d/legacy-bytecode.txt"
grep -q 'Host.attach' "$d/legacy-bytecode.txt"
grep -q 'getResourcePackageName' "$d/legacy-bytecode.txt"
grep -q 'cloneInContext' "$d/context-bytecode.txt"
grep -q 'Context.createWindowContext' "$d/context-bytecode.txt"
grep -q 'Context.createContextAsUser' "$d/context-bytecode.txt"
test -s "$d/generated/org/smartisan/r1/shellspike/DaggerRoot.java"
echo 'TYPECHECK PASS: real Dagger graph, owner/resource adapter and lifecycle entrypoints'
