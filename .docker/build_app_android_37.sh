#!/usr/bin/env bash
# -----------------------------------------------------------------------------
# Build Element X Android APK/AAB inside the Android builder container.
#
# Run this script INSIDE the container (see
# myanmar_readme/02_how_to_build_android_apk.md for docker run commands).
#
# Environment variables:
#   GRADLE_TASK          Gradle task(s), e.g. ":app:assembleGplayDebug"
#                        (default: ":app:assemble<Store><BuildType>")
#   STORE_FLAVOR         gplay|fdroid                    (default: gplay)
#   BUILD_TYPE           debug|release|nightly           (default: debug)
#   WARNINGS_AS_ERRORS   1 to add -PallWarningsAsErrors=true (default: 0)
#   ELEMENT_ENTERPRISE   true|false (optional, maps to -Pelement.enterprise)
#   GRADLE_USER_HOME     Gradle cache dir (default: .docker/dl/gradle-home)
#
# Outputs:
#   build/android/*.apk, build/android/*.aab (copied after the build)
#   app/build/outputs/apk/... and app/build/outputs/bundle/... (raw Gradle output)
# -----------------------------------------------------------------------------
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd -- "${SCRIPT_DIR}/.." && pwd)"
OUT_DIR="${REPO_ROOT}/build/android"
GRADLE_CACHE_DIR="${REPO_ROOT}/.docker/dl/gradle-home"

export HOME="${HOME:-/home/mr_robot}"
export GRADLE_USER_HOME="${GRADLE_USER_HOME:-${GRADLE_CACHE_DIR}}"
export ANDROID_HOME="${ANDROID_HOME:-/opt/android-sdk}"
export ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-/opt/android-sdk}"
export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}"

STORE_FLAVOR="${STORE_FLAVOR:-gplay}"
BUILD_TYPE="${BUILD_TYPE:-debug}"
WARNINGS_AS_ERRORS="${WARNINGS_AS_ERRORS:-0}"
ELEMENT_ENTERPRISE="${ELEMENT_ENTERPRISE:-}"

STORE_CAP="${STORE_FLAVOR^}"
BUILD_TYPE_CAP="${BUILD_TYPE^}"
DEFAULT_TASK=":app:assemble${STORE_CAP}${BUILD_TYPE_CAP}"
GRADLE_TASK="${GRADLE_TASK:-${DEFAULT_TASK}}"

mkdir -p "${OUT_DIR}" "${GRADLE_USER_HOME}"

GRADLE_ARGS=(--no-daemon --stacktrace --console=plain)
if [[ "${WARNINGS_AS_ERRORS}" == "1" || "${WARNINGS_AS_ERRORS}" == "true" ]]; then
    GRADLE_ARGS+=("-PallWarningsAsErrors=true")
fi
if [[ -n "${ELEMENT_ENTERPRISE}" ]]; then
    GRADLE_ARGS+=("-Pelement.enterprise=${ELEMENT_ENTERPRISE}")
fi

read -r -a TASKS <<< "${GRADLE_TASK}"

echo "[build] repo: ${REPO_ROOT}"
echo "[build] task(s): ${TASKS[*]}"
echo "[build] Gradle cache: ${GRADLE_USER_HOME}"
echo "[build] Java: ${JAVA_HOME}"

cd "${REPO_ROOT}"
gradle "${TASKS[@]}" "${GRADLE_ARGS[@]}" "$@"

copied=0
shopt -s nullglob
for f in "${REPO_ROOT}/app/build/outputs/apk/${STORE_FLAVOR}/${BUILD_TYPE}"/*.apk; do
    cp -v "${f}" "${OUT_DIR}/"
    copied=$((copied + 1))
done
for f in "${REPO_ROOT}/app/build/outputs/bundle/${STORE_FLAVOR}${BUILD_TYPE_CAP}"/*.aab; do
    cp -v "${f}" "${OUT_DIR}/"
    copied=$((copied + 1))
done

if [[ "${copied}" -gt 0 ]]; then
    echo "[done] Copied ${copied} artifact(s) to ${OUT_DIR}"
else
    echo "[done] No APK/AAB copied for task(s): ${TASKS[*]}"
fi
