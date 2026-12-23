#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
CACHE_DIR="$ROOT_DIR/.cache"
JNILIBS_DIR="$ROOT_DIR/app/src/main/jniLibs/arm64-v8a"
CPP_DIR="$ROOT_DIR/app/src/main/cpp"
ASSETS_DIR="$ROOT_DIR/app/src/main/assets/mihomo"
PROXY="${HTTPS_PROXY:-${HTTP_PROXY:-}}"

MIHOMO_VERSION="v1.19.35"
MIHOMO_ASSET="mihomo-android-arm64-v8-${MIHOMO_VERSION}.gz"
MIHOMO_URL="https://github.com/MetaCubeX/mihomo/releases/download/${MIHOMO_VERSION}/${MIHOMO_ASSET}"

HEV_VERSION="2.21.0"
HEV_ASSET="hev-socks5-tunnel-${HEV_VERSION}.tar.xz"
HEV_URL="https://github.com/heiher/hev-socks5-tunnel/releases/download/${HEV_VERSION}/${HEV_ASSET}"

GEOIP_URL="https://github.com/MetaCubeX/meta-rules-dat/releases/download/latest/geoip.dat"
GEOSITE_URL="https://github.com/MetaCubeX/meta-rules-dat/releases/download/latest/geosite.dat"
COUNTRY_URL="https://github.com/MetaCubeX/meta-rules-dat/releases/download/latest/country.mmdb"

mkdir -p "$CACHE_DIR" "$JNILIBS_DIR" "$CPP_DIR" "$ASSETS_DIR"

curl_dl() {
  local url="$1"
  local out="$2"
  echo "Downloading $url ..."
  if [ -n "$PROXY" ]; then
    curl -fsSL --retry 3 --proxy "$PROXY" -o "$out" "$url"
  else
    curl -fsSL --retry 3 -o "$out" "$url"
  fi
}

# 1. Mihomo core
if [ ! -f "$CACHE_DIR/$MIHOMO_ASSET" ]; then
  curl_dl "$MIHOMO_URL" "$CACHE_DIR/$MIHOMO_ASSET"
fi
gzip -dc "$CACHE_DIR/$MIHOMO_ASSET" > "$JNILIBS_DIR/libmihomo.so"
chmod 755 "$JNILIBS_DIR/libmihomo.so"
echo "Mihomo core ready: $JNILIBS_DIR/libmihomo.so ($(du -h "$JNILIBS_DIR/libmihomo.so" | awk '{print $1}'))"

# 2. hev-socks5-tunnel source
if [ ! -f "$CACHE_DIR/$HEV_ASSET" ]; then
  curl_dl "$HEV_URL" "$CACHE_DIR/$HEV_ASSET"
fi
rm -rf "$CPP_DIR/hev-socks5-tunnel"
mkdir -p "$CPP_DIR/hev-socks5-tunnel"
tar -xf "$CACHE_DIR/$HEV_ASSET" -C "$CPP_DIR/hev-socks5-tunnel" --strip-components=1
echo "hev-socks5-tunnel extracted to $CPP_DIR/hev-socks5-tunnel"

# 3. Build libhev-socks5-tunnel.so and libtunbridge.so with Android NDK
NDK_DIR="${ANDROID_NDK_HOME:-}"
if [ -z "$NDK_DIR" ]; then
  for candidate in \
    "$ANDROID_HOME"/ndk/* \
    "$HOME/Library/Android/sdk/ndk"/* \
    "$HOME/Android/Sdk/ndk"/*; do
    if [ -x "$candidate/ndk-build" ]; then
      NDK_DIR="$candidate"
    fi
  done
fi
if [ -n "$NDK_DIR" ] && [ -x "$NDK_DIR/ndk-build" ]; then
  "$NDK_DIR/ndk-build" \
    NDK_PROJECT_PATH="$CPP_DIR" \
    APP_BUILD_SCRIPT="$CPP_DIR/Android.mk" \
    NDK_APPLICATION_MK="$CPP_DIR/Application.mk" \
    NDK_LIBS_OUT="$ROOT_DIR/app/src/main/jniLibs" \
    NDK_OUT="$CACHE_DIR/ndk-obj" \
    -j4 tunbridge
  cp "$CACHE_DIR/ndk-obj/local/arm64-v8a/libhev-socks5-tunnel.so" "$JNILIBS_DIR/"
  cp "$CACHE_DIR/ndk-obj/local/arm64-v8a/libtunbridge.so" "$JNILIBS_DIR/"
  echo "TUN bridge libs ready in $JNILIBS_DIR"
else
  echo "WARNING: Android NDK not found at $NDK_DIR, skipping native TUN build"
fi

# 4. GeoDB assets (for offline first-run compatibility with GEOSITE / GEOIP rules)
[ -f "$ASSETS_DIR/geoip.dat" ] || curl_dl "$GEOIP_URL" "$ASSETS_DIR/geoip.dat"
[ -f "$ASSETS_DIR/geosite.dat" ] || curl_dl "$GEOSITE_URL" "$ASSETS_DIR/geosite.dat"
[ -f "$ASSETS_DIR/Country.mmdb" ] || curl_dl "$COUNTRY_URL" "$ASSETS_DIR/Country.mmdb"
echo "GeoDB assets ready in $ASSETS_DIR"
