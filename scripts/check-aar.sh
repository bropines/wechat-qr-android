#!/usr/bin/env bash
# Checks a release AAR: a library for every ABI, 16 KB pages on the 64-bit ones, nothing exported
# but the JNI method, no shared C++ runtime, and the licence notices inside.
#   scripts/check-aar.sh wechat-qr/build/outputs/aar/wechat-qr-release.aar
set -euo pipefail

aar=$(realpath "$1")
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
unzip -q "$aar" -d "$dir"

for abi in armeabi-v7a arm64-v8a x86 x86_64; do
  so="$dir/jni/$abi/libwechatqr.so"
  [[ -f "$so" ]] || { echo "missing: $abi"; exit 1; }
  if [[ "$abi" == arm64-v8a || "$abi" == x86_64 ]]; then
    while read -r align; do
      (( align >= 16384 )) || { echo "$abi: a segment is aligned to $((align)) bytes, not 16 KB"; exit 1; }
    done < <(readelf -lW "$so" | awk '$1 == "LOAD" { print $NF }')
  fi
  if readelf -dW "$so" | grep -q 'libc++_shared'; then echo "$abi: needs libc++_shared.so"; exit 1; fi
  exported=$(readelf --dyn-syms -W "$so" | awk '$5 == "GLOBAL" && $7 != "UND" { print $8 }')
  [[ "$exported" == "Java_io_github_bropines_wechatqr_WeChatQr_nativeDecode" ]] || { echo "$abi exports:"; echo "$exported" | head; exit 1; }
  echo "$abi: $(stat -c %s "$so") bytes"
done
if find "$dir/jni" -name '*.so' ! -name libwechatqr.so | grep .; then echo "unexpected libraries"; exit 1; fi

unzip -l "$dir/classes.jar" | grep -q 'META-INF/io.github.bropines.wechatqr/THIRD_PARTY_NOTICES.txt' || { echo "no licence notices"; exit 1; }
if unzip -l "$dir/classes.jar" | grep -q ' kotlin/'; then echo "Kotlin classes inside"; exit 1; fi
echo "AAR: $(stat -c %s "$aar") bytes, ok"
