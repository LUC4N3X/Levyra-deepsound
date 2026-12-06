#!/usr/bin/env bash
set -euo pipefail

ORT_VERSION="${ORT_VERSION:-1.27.1}"
ORT_SOURCE_URL="${ORT_SOURCE_URL:-https://deb.debian.org/debian/pool/main/o/onnxruntime/onnxruntime_${ORT_VERSION}+dfsg.orig.tar.xz}"
ORT_SOURCE_SHA256="${ORT_SOURCE_SHA256:-ff34fc8e0999443cb3d795163d1a2c74b5eceb7bc5c98b182c1447ce5193437c}"
ANDROID_API="${ANDROID_API:-26}"
ABIS="${ABIS:-arm64-v8a armeabi-v7a x86_64 x86}"
HERE="$(cd "$(dirname "$0")" && pwd)"
WORK="${WORK:-$HERE/build}"
NDK="${ANDROID_NDK_HOME:?ANDROID_NDK_HOME is required}"
SDK="${ANDROID_SDK_ROOT:-$WORK/android-sdk-placeholder}"
OUT="${OUT:-$WORK/jniLibs}"
SOURCE="${ORT_SOURCE:-$WORK/onnxruntime}"

mkdir -p "$WORK" "$OUT" "$SDK"
export PYTHONPATH="$WORK/pydeps${PYTHONPATH:+:$PYTHONPATH}"
python3 -c "import flatbuffers" 2>/dev/null || python3 -m pip install --quiet --target "$WORK/pydeps" flatbuffers==25.2.10
if [ ! -f "$SOURCE/VERSION_NUMBER" ]; then
    archive="$WORK/onnxruntime-$ORT_VERSION.tar.xz"
    [ -f "$archive" ] || curl -fsSL -o "$archive" "$ORT_SOURCE_URL"
    echo "$ORT_SOURCE_SHA256  $archive" | sha256sum -c -
    mkdir -p "$SOURCE"
    tar xf "$archive" -C "$SOURCE" --strip-components=1
fi
[ "$(cat "$SOURCE/VERSION_NUMBER")" = "$ORT_VERSION" ] || { echo "onnxruntime source is not $ORT_VERSION"; exit 1; }

for abi in $ABIS; do
    build="$WORK/ort-$abi"
    python3 "$SOURCE/tools/ci_build/build.py" \
        --build_dir "$build" \
        --config MinSizeRel \
        --android \
        --android_abi "$abi" \
        --android_api "$ANDROID_API" \
        --android_sdk_path "$SDK" \
        --android_ndk_path "$NDK" \
        --minimal_build \
        --disable_ml_ops \
        --disable_rtti \
        --include_ops_by_config "$HERE/required_operators_and_types.config" \
        --enable_reduced_operator_type_support \
        --skip_tests --skip_submodule_sync \
        $([ "$(id -u)" = 0 ] && echo --allow_running_as_root) \
        --parallel \
        --update --build \
        --cmake_extra_defines onnxruntime_BUILD_UNIT_TESTS=OFF CMAKE_POLICY_VERSION_MINIMUM=3.5

    jni="$WORK/jni-$abi"
    cmake -S "$HERE/jni" -B "$jni" -G Ninja \
        -DCMAKE_BUILD_TYPE=MinSizeRel \
        -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
        -DANDROID_ABI="$abi" \
        -DANDROID_PLATFORM="android-$ANDROID_API" \
        -DANDROID_STL=c++_static \
        -DORT_ROOT="$build/MinSizeRel" \
        -DORT_SOURCE="$SOURCE"
    cmake --build "$jni"
    mkdir -p "$OUT/$abi"
    "$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip" --strip-unneeded -o "$OUT/$abi/liblevyra_beat.so" "$jni/liblevyra_beat.so"
done

(cd "$OUT" && find . -name '*.so' -exec sha256sum {} \; | sort -k2 > SHA256SUMS && find . -name '*.so' -exec stat -c '%s %n' {} \; | sort -k2)
