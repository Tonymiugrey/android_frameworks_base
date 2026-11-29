#!/bin/bash
set -euo pipefail
p=$(cd "$(dirname "$0")" && pwd)
cd "$1"
S=out/soong/.intermediates/frameworks/base
F=$S/framework-minus-apex/android_common/turbine-combined/framework.jar
W=$S/libs/WindowManager/Shell
D=out/soong/.intermediates/external
J=$D/dagger2/dagger2/android_common/turbine/dagger2.jar
JSI=$D/jsr330/jsr330/android_common/turbine/jsr330.jar
PROC=$D/dagger2/dagger2-compiler/linux_glibc_common/combined/dagger2-compiler.jar
mkdir -p "$p"/{classes,generated}
taskset -c 0,1,4-15 javac --release 11 -processor dagger.internal.codegen.ComponentProcessor -processorpath "$PROC" -cp "$F:$W/WindowManager-Shell/android_common/turbine-combined/WindowManager-Shell.jar:$W/shared/WindowManager-Shell-shared/android_common/turbine-combined/WindowManager-Shell-shared.jar:$J:$JSI" -d "$p/classes" -s "$p/generated" "$p/"{Root,Host}.java
