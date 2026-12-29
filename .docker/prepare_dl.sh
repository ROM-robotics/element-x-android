#!/usr/bin/env bash
# -----------------------------------------------------------------------------
# Pre-download artifacts used by .docker/Dockerfile.android so that docker
# builds do not download them again on every build.
#
#   ./.docker/prepare_dl.sh
#
# Downloads:
#   .docker/dl/android/commandlinetools-linux-17093898_latest.zip
#   .docker/dl/gradle-dist/gradle-9.9.4-bin.zip
# -----------------------------------------------------------------------------
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
DL_DIR="${SCRIPT_DIR}/dl"
ANDROID_DL_DIR="${DL_DIR}/android"
GRADLE_DL_DIR="${DL_DIR}/gradle-dist"

ANDROID_CMDLINE_TOOLS="${ANDROID_CMDLINE_TOOLS:-17093898}"
GRADLE_VERSION="${GRADLE_VERSION:-9.9.4}"
GRADLE_SHA256="${GRADLE_SHA256:-b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b}"

ANDROID_ZIP="${ANDROID_DL_DIR}/commandlinetools-linux-${ANDROID_CMDLINE_TOOLS}_latest.zip"
ANDROID_URL="https://dl.google.com/android/repository/commandlinetools-linux-${ANDROID_CMDLINE_TOOLS}_latest.zip"
GRADLE_ZIP="${GRADLE_DL_DIR}/gradle-${GRADLE_VERSION}-bin.zip"
GRADLE_URL="https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip"

download() {
    local url="$1"
    local out="$2"
    local tmp="${out}.part"

    mkdir -p "$(dirname -- "${out}")"
    rm -f "${tmp}"

    if command -v curl >/dev/null 2>&1; then
        curl -4 -fL --http1.1 --connect-timeout 20 --max-time 900 \
            --retry 5 --retry-delay 3 --retry-all-errors \
            -o "${tmp}" "${url}"
    elif command -v wget >/dev/null 2>&1; then
        wget -4 -q --tries=5 --timeout=30 -O "${tmp}" "${url}"
    else
        echo "ERROR: curl or wget is required." >&2
        return 1
    fi

    mv -f "${tmp}" "${out}"
}

echo "[1/2] Android command-line tools ${ANDROID_CMDLINE_TOOLS}"
if [[ -s "${ANDROID_ZIP}" ]] && unzip -tq "${ANDROID_ZIP}" >/dev/null 2>&1; then
    echo "      already present: ${ANDROID_ZIP}"
else
    echo "      downloading: ${ANDROID_URL}"
    download "${ANDROID_URL}" "${ANDROID_ZIP}"
    unzip -tq "${ANDROID_ZIP}" >/dev/null
fi

echo "[2/2] Gradle ${GRADLE_VERSION}"
if [[ -s "${GRADLE_ZIP}" ]]; then
    actual_sha="$(sha256sum "${GRADLE_ZIP}" | awk '{print $1}')"
    if [[ "${GRADLE_VERSION}" == "9.9.4" && "${actual_sha}" != "${GRADLE_SHA256}" ]]; then
        echo "      checksum mismatch, re-downloading: ${GRADLE_ZIP}" >&2
        rm -f "${GRADLE_ZIP}"
    fi
fi
if [[ ! -s "${GRADLE_ZIP}" ]]; then
    echo "      downloading: ${GRADLE_URL}"
    download "${GRADLE_URL}" "${GRADLE_ZIP}"
fi
if [[ "${GRADLE_VERSION}" == "9.9.4" ]]; then
    actual_sha="$(sha256sum "${GRADLE_ZIP}" | awk '{print $1}')"
    if [[ "${actual_sha}" != "${GRADLE_SHA256}" ]]; then
        echo "ERROR: Gradle checksum mismatch: ${actual_sha}" >&2
        exit 1
    fi
fi

ls -lh "${ANDROID_ZIP}" "${GRADLE_ZIP}"
echo "Done. Now build the Android image: ./.docker/build_image_android_37.sh"
