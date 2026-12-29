#!/usr/bin/env bash
# -----------------------------------------------------------------------------
# Build romrobotics/element-x-android_builder:android from Dockerfile.android.
#
#   ./.docker/build_image_android_37.sh
#   ./.docker/build_image_android_37.sh --no-cache --progress=plain
#   IMAGE=myrepo/mybuilder:android ./.docker/build_image_android_37.sh
#
# Required local artifacts are prepared automatically by .docker/prepare_dl.sh.
# -----------------------------------------------------------------------------
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"

IMAGE="${IMAGE:-romrobotics/element-x-android_builder:android}"
USER_UID="${USER_UID:-1000}"
USER_GID="${USER_GID:-1000}"
ANDROID_CMDLINE_TOOLS="${ANDROID_CMDLINE_TOOLS:-17093898}"
ANDROID_PLATFORM="${ANDROID_PLATFORM:-android-37.1}"
ANDROID_BUILD_TOOLS="${ANDROID_BUILD_TOOLS:-37.0.0}"
ANDROID_BUILD_TOOLS_AGP="${ANDROID_BUILD_TOOLS_AGP:-36.0.0}"
GRADLE_VERSION="${GRADLE_VERSION:-9.9.4}"
# Use the host network namespace by default so apt/DNS works even when the host
# uses a VPN tunnel (e.g. outline-tun) that Docker bridge containers cannot reach.
# Set DOCKER_BUILD_NETWORK=bridge to opt out.
DOCKER_BUILD_NETWORK="${DOCKER_BUILD_NETWORK:-host}"

ANDROID_ZIP="${SCRIPT_DIR}/dl/android/commandlinetools-linux-${ANDROID_CMDLINE_TOOLS}_latest.zip"
GRADLE_ZIP="${SCRIPT_DIR}/dl/gradle-dist/gradle-${GRADLE_VERSION}-bin.zip"

if [[ ! -s "${ANDROID_ZIP}" || ! -s "${GRADLE_ZIP}" ]]; then
    echo "[prep] Missing local artifacts; running .docker/prepare_dl.sh"
    bash "${SCRIPT_DIR}/prepare_dl.sh"
fi

COMMON_ARGS=(
    --network "${DOCKER_BUILD_NETWORK}"
    --file "${SCRIPT_DIR}/Dockerfile.android"
    --build-arg "USER_UID=${USER_UID}"
    --build-arg "USER_GID=${USER_GID}"
    --build-arg "ANDROID_CMDLINE_TOOLS=${ANDROID_CMDLINE_TOOLS}"
    --build-arg "ANDROID_PLATFORM=${ANDROID_PLATFORM}"
    --build-arg "ANDROID_BUILD_TOOLS=${ANDROID_BUILD_TOOLS}"
    --build-arg "ANDROID_BUILD_TOOLS_AGP=${ANDROID_BUILD_TOOLS_AGP}"
    --build-arg "GRADLE_VERSION=${GRADLE_VERSION}"
    --tag "${IMAGE}"
)

echo "[1/2] Building Android builder image: ${IMAGE}"
echo "      JDK 21 | SDK ${ANDROID_PLATFORM} | build-tools ${ANDROID_BUILD_TOOLS} + ${ANDROID_BUILD_TOOLS_AGP} (AGP) | Gradle ${GRADLE_VERSION}"
echo "      Docker build network: ${DOCKER_BUILD_NETWORK}"

docker build "${COMMON_ARGS[@]}" "$@" "${SCRIPT_DIR}"

echo "[2/2] Verifying toolchain inside the new image..."
docker run --rm -e ANDROID_BUILD_TOOLS_AGP="${ANDROID_BUILD_TOOLS_AGP}" "${IMAGE}" bash -lc '
    set -e
    echo "--- user ---"
    test "$(id -u)" = "1000" && test "$(id -un)" = "mr_robot" && echo "mr_robot uid 1000: OK"
    echo "--- workspace ---"
    test -d /home/mr_robot/Desktop/Git/element-x-android && echo "Desktop/Git workspace: OK"
    echo "--- java ---"
    java -version 2>&1 | head -n 1
    java -version 2>&1 | grep -q "21\." || { echo "JDK 21 required" >&2; exit 1; }
    echo "--- gradle ---"
    gradle --version | grep -F "Gradle ${GRADLE_VERSION}" >/dev/null && echo "Gradle ${GRADLE_VERSION}: OK"
    echo "--- Android SDK ---"
    test -f "${ANDROID_SDK_ROOT}/platforms/${ANDROID_PLATFORM}/android.jar" || { echo "platform ${ANDROID_PLATFORM}: MISSING" >&2; exit 1; }
    echo "platform ${ANDROID_PLATFORM}: OK"
    test -x "${ANDROID_SDK_ROOT}/build-tools/${ANDROID_BUILD_TOOLS}/aapt2" || { echo "build-tools ${ANDROID_BUILD_TOOLS} aapt2: NOT EXECUTABLE" >&2; exit 1; }
    echo "build-tools ${ANDROID_BUILD_TOOLS}: OK"
    test -x "${ANDROID_SDK_ROOT}/build-tools/${ANDROID_BUILD_TOOLS_AGP}/aapt2" || { echo "build-tools ${ANDROID_BUILD_TOOLS_AGP} (AGP default) aapt2: NOT EXECUTABLE" >&2; exit 1; }
    echo "build-tools ${ANDROID_BUILD_TOOLS_AGP} (AGP default): OK"
    test -x "${ANDROID_SDK_ROOT}/platform-tools/adb" || { echo "platform-tools adb: NOT EXECUTABLE" >&2; exit 1; }
    echo "platform-tools: OK"
    echo "--- python ---"
    python3 --version
'
echo "Done. Image ready: ${IMAGE}"
