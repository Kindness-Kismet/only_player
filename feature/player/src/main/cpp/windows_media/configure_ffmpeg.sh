#!/usr/bin/env bash
set -euo pipefail

mode=$1
ndk_bin=$2
shift 2

if [[ -f $ndk_bin/clang.exe ]]; then
    export PATH="/usr/bin:$PATH"
    export PATH="$(cygpath -u "$ndk_bin"):$PATH"
    export TMPDIR="$(pwd -W)/ffbuild/tmp"
    mkdir -p "$TMPDIR"
    suffix=.exe
    make_shell=bash.exe
else
    export PATH="$ndk_bin:$PATH"
    suffix=
    make_shell=$BASH
fi

if [[ $mode == build ]]; then
    exec "$1" "SHELL=$make_shell" install
fi

abi=$1
api=$2
prefix=$3
case "$abi" in
    arm64-v8a) arch=aarch64; target=aarch64-linux-android ;;
    x86_64) arch=x86_64; target=x86_64-linux-android ;;
    *) printf 'Unsupported Windows Media decoder ABI: %s\n' "$abi" >&2; exit 1 ;;
esac
cc="clang${suffix} --target=${target}${api}"

# 关闭宿主查表工具，配置探测使用同一套 NDK 编译器。
exec ./configure \
    --prefix="$prefix" \
    --arch="$arch" --target-os=android --enable-cross-compile \
    --cc="$cc" --host-cc="$cc" \
    --ar="llvm-ar$suffix" --ranlib="llvm-ranlib$suffix" --nm="llvm-nm$suffix" --strip="llvm-strip$suffix" \
    --disable-everything --disable-autodetect --disable-programs --disable-doc --disable-network \
    --disable-avdevice --disable-avfilter --disable-asm --disable-debug --disable-hardcoded-tables \
    --enable-pic --enable-decoder=wmv3,wmav2 --enable-demuxer=matroska
