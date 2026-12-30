# $\color{#00c853}{\text{02 Android APK တည်ဆောက်နည်း}}$

ဒီစာရွက်က `romrobotics/element-x-android_builder:android` Docker image ကို သုံးပြီး
Element X Android ရဲ့ APK နှင့် AAB များကို build လုပ်နည်းကို ရှင်းပြပါတယ်။
Android build အားလုံးကို Docker container ထဲမှာ run ပါတယ်။ Repository ကို
`/home/mr_robot/Desktop/Git/element-x-android` သို့ mount လုပ်ပြီး output များကို
`build/android/` ထဲ ကူးထုတ်ပါတယ်။

## $\color{red}{\text{1. ကြိုတင်ပြင်ဆင်ခြင်း}}$

- `romrobotics/element-x-android_builder:android` image ရှိရမည်။
- Repo directory သည် `~/Desktop/Git/element-x-android` ဖြစ်ရမည်။
- Disk နေရာ အနည်းဆုံး 15 GB နှင့် RAM 8 GB အထက် ရှိရမည်။
- Host user သည် uid `1000` (`mr_robot`) ဖြစ်ရမည်။
- အောက်ပါ `docker run` command များတွင် `--network host` ထည့်ထားပါတယ်။
  Gradle က Maven dependency များကို download လုပ်ရန် network လိုအပ်ပြီး host က VPN
  (`outline-tun` စသည်) သုံးနေလျှင် default bridge container မှ DNS မရနိုင်ပါ။

Image ရှိမရှိ စစ်ပြီး output/cache directory များ ဖန်တီးပါ:

```bash
cd ~/Desktop/Git/matrix/element-x-android
mkdir -p build/android .docker/dl/gradle-home
docker image inspect romrobotics/element-x-android_builder:android >/dev/null \
  && echo "android image OK"
```

Image မရှိသေးပါက [01_how_to_build_docker_image.md](01_how_to_build_docker_image.md)
အတိုင်း အရင်ဆောက်ပါ:

```bash
cd ~/Desktop/Git/matrix/element-x-android
chmod +x .docker/prepare_dl.sh .docker/build_image_android_37.sh .docker/build_app_android_37.sh
./.docker/prepare_dl.sh
./.docker/build_image_android_37.sh
```

## $\color{red}{\text{2. Debug APK အမြန်ဆောက်နည်း}}$

```bash
cd ~/Desktop/Git/matrix/element-x-android
STORE_FLAVOR=gplay \
BUILD_TYPE=debug \
GRADLE_TASK=:app:assembleGplayDebug \
WARNINGS_AS_ERRORS=0 \
docker run --rm \
  --network host \
  --user "$(id -u):$(id -g)" \
  -e HOME=/home/mr_robot \
  -e GRADLE_USER_HOME=/home/mr_robot/Desktop/Git/element-x-android/.docker/dl/gradle-home \
  -e STORE_FLAVOR \
  -e BUILD_TYPE \
  -e GRADLE_TASK \
  -e WARNINGS_AS_ERRORS \
  -v "$PWD:/home/mr_robot/Desktop/Git/element-x-android" \
  -v "$PWD/../.git/modules:/home/mr_robot/Desktop/Git/.git/modules:ro" \
  -w /home/mr_robot/Desktop/Git/element-x-android \
  romrobotics/element-x-android_builder:android \
  bash -lc 'bash .docker/build_app_android_37.sh'
```

ထွက်လာမည့် output:

- `build/android/app-gplay-universal-debug.apk`
- `build/android/app-gplay-arm64-v8a-debug.apk` စသည့် ABI အလိုက် APK များ
- Raw Gradle output: `app/build/outputs/apk/gplay/debug/`
- Gradle cache: `.docker/dl/gradle-home/`

## $\color{red}{\text{3. Variant နှင့် Task ရွေးချယ်ခြင်း}}$

`STORE_FLAVOR`, `BUILD_TYPE`, `GRADLE_TASK` ကို ပြောင်းပြီး
`docker run` command ကို ထပ်သုံးနိုင်ပါတယ်။

| ရည်ရွယ်ချက် | `STORE_FLAVOR` | `BUILD_TYPE` | `GRADLE_TASK` | Output |
| --- | --- | --- | --- | --- |
| Gplay debug APK | `gplay` | `debug` | `:app:assembleGplayDebug` | `app/build/outputs/apk/gplay/debug/` |
| F-Droid debug APK | `fdroid` | `debug` | `:app:assembleFdroidDebug` | `app/build/outputs/apk/fdroid/debug/` |
| Gplay release APK | `gplay` | `release` | `:app:assembleGplayRelease` | `app/build/outputs/apk/gplay/release/` |
| F-Droid release APK | `fdroid` | `release` | `:app:assembleFdroidRelease` | `app/build/outputs/apk/fdroid/release/` |
| Gplay release AAB | `gplay` | `release` | `:app:bundleGplayRelease` | `app/build/outputs/bundle/gplayRelease/` |
| Gplay nightly APK | `gplay` | `nightly` | `:app:assembleGplayNightly` | `app/build/outputs/apk/gplay/nightly/` |

ဥပမာ — F-Droid debug APK:

```bash
cd ~/Desktop/Git/matrix/element-x-android
STORE_FLAVOR=fdroid \
BUILD_TYPE=debug \
GRADLE_TASK=:app:assembleFdroidDebug \
WARNINGS_AS_ERRORS=0 \
docker run --rm \
  --network host \
  --user "$(id -u):$(id -g)" \
  -e HOME=/home/mr_robot \
  -e GRADLE_USER_HOME=/home/mr_robot/Desktop/Git/element-x-android/.docker/dl/gradle-home \
  -e STORE_FLAVOR \
  -e BUILD_TYPE \
  -e GRADLE_TASK \
  -e WARNINGS_AS_ERRORS \
  -v "$PWD:/home/mr_robot/Desktop/Git/element-x-android" \
  -v "$PWD/../.git/modules:/home/mr_robot/Desktop/Git/.git/modules:ro" \
  -w /home/mr_robot/Desktop/Git/element-x-android \
  romrobotics/element-x-android_builder:android \
  bash -lc 'bash .docker/build_app_android_37.sh'
```

ဥပမာ — Gplay release APK (CI ကဲ့သို့ warning များကို error အဖြစ် စစ်ခြင်း):

```bash
cd ~/Desktop/Git/matrix/element-x-android
STORE_FLAVOR=gplay \
BUILD_TYPE=release \
GRADLE_TASK=:app:assembleGplayRelease \
WARNINGS_AS_ERRORS=1 \
docker run --rm \
  --network host \
  --user "$(id -u):$(id -g)" \
  -e HOME=/home/mr_robot \
  -e GRADLE_USER_HOME=/home/mr_robot/Desktop/Git/element-x-android/.docker/dl/gradle-home \
  -e STORE_FLAVOR \
  -e BUILD_TYPE \
  -e GRADLE_TASK \
  -e WARNINGS_AS_ERRORS \
  -v "$PWD:/home/mr_robot/Desktop/Git/element-x-android" \
  -v "$PWD/../.git/modules:/home/mr_robot/Desktop/Git/.git/modules:ro" \
  -w /home/mr_robot/Desktop/Git/element-x-android \
  romrobotics/element-x-android_builder:android \
  bash -lc 'bash .docker/build_app_android_37.sh'
```

## $\color{red}{\text{4. Build Script ရဲ့ လုပ်ဆောင်ချက်များ}}$

`.docker/build_app_android_37.sh` က container ထဲမှာ အောက်ပါအတိုင်း လုပ်ပါတယ်:

1. `HOME`, `ANDROID_HOME`, `JAVA_HOME`, `GRADLE_USER_HOME` ကို သတ်မှတ်သည်။
2. `STORE_FLAVOR` နှင့် `BUILD_TYPE` မှ task မပေးထားပါက
   `:app:assemble<Flavor><BuildType>` ကို အလိုအလျောက် တွက်သည်။
3. Image ထဲက Gradle 9.9.4 ကို `--no-daemon --stacktrace --console=plain` ဖြင့် run သည်။
4. `WARNINGS_AS_ERRORS=1` ဆိုပါက `-PallWarningsAsErrors=true` ထည့်သည်။
5. `ELEMENT_ENTERPRISE=true` သို့မဟုတ် `false` ပေးထားပါက
   `-Pelement.enterprise=<value>` ထည့်သည်။
6. ထွက်လာသော APK/AAB များကို `build/android/` ထဲ ကူးထည့်သည်။

`GRADLE_TASK` မှာ task နှစ်ခုထက်ပို ထည့်လိုပါက space ခံပြီး ရေးနိုင်ပါတယ်။
ဥပမာ `GRADLE_TASK=':app:assembleGplayDebug :app:assembleFdroidDebug'`။

## $\color{red}{\text{5. Test နှင့် Code Quality စစ်ဆေးခြင်း}}$

Test များ run လိုပါက အထက်ပါ `docker run` command ထဲမှာ
`GRADLE_TASK` ကို ပြောင်းပါ:

```bash
cd ~/Desktop/Git/matrix/element-x-android
STORE_FLAVOR=gplay \
BUILD_TYPE=debug \
GRADLE_TASK=:app:testGplayDebugUnitTest \
WARNINGS_AS_ERRORS=0 \
docker run --rm \
  --network host \
  --user "$(id -u):$(id -g)" \
  -e HOME=/home/mr_robot \
  -e GRADLE_USER_HOME=/home/mr_robot/Desktop/Git/element-x-android/.docker/dl/gradle-home \
  -e STORE_FLAVOR \
  -e BUILD_TYPE \
  -e GRADLE_TASK \
  -e WARNINGS_AS_ERRORS \
  -v "$PWD:/home/mr_robot/Desktop/Git/element-x-android" \
  -v "$PWD/../.git/modules:/home/mr_robot/Desktop/Git/.git/modules:ro" \
  -w /home/mr_robot/Desktop/Git/element-x-android \
  romrobotics/element-x-android_builder:android \
  bash -lc 'bash .docker/build_app_android_37.sh'
```

Lint/Docs TOC စစ်ရန်လည်း `GRADLE_TASK` ကို `:app:lintGplayDebug`
သို့မဟုတ် `checkDocs` စသည်ဖြင့် ပြောင်းနိုင်ပါတယ်။ `checkDocs` အတွက်
image ထဲမှာ `python3` ပါဝင်ပြီးသားဖြစ်ပါတယ်။

## $\color{red}{\text{6. Output များကို စစ်ဆေးခြင်း}}$

```bash
cd ~/Desktop/Git/matrix/element-x-android
find build/android app/build/outputs -type f \( -name '*.apk' -o -name '*.aab' \) -printf '%p %k KB\n'
file build/android/*.apk
```

Debug APK များတွင် `app-gplay-universal-debug.apk` အပြင် ABI အလိုက်
`armeabi-v7a`, `x86`, `arm64-v8a`, `x86_64` APK များ ပါဝင်ပါတယ်။
`bundleGplayRelease` ကဲ့သို့ bundle task များတွင် ABI split များ ပိတ်ပြီး
AAB တစ်ခုတည်း ထွက်ပါတယ်။

Device တစ်ခုချိတ်ထားပါက host ကနေ install လုပ်နိုင်ပါတယ်:

```bash
cd ~/Desktop/Git/matrix/element-x-android
adb install -r build/android/app-gplay-universal-debug.apk
```

## $\color{red}{\text{7. Release Signing နှင့် Enterprise}}$

- Local `release` build type ကို `app/build.gradle.kts` ထဲမှာ debug signing config နဲ့
  သတ်မှတ်ထားပါတယ်။ Play Store အတွက် production signing key ကို
  CI secrets သို့မဟုတ် local Gradle property များမှ ပေးရပါတယ်။
  Keystore နှင့် password များကို repository ထဲ မထည့်ပါနှင့်။
- Enterprise build လိုပါက `enterprise/` submodule ရှိရမည်။
  `ELEMENT_ENTERPRISE=true` ကို `docker run` command ရဲ့ environment ထဲ ထည့်ပြီး
  `-e ELEMENT_ENTERPRISE` ကိုပါ pass လုပ်ပါ။
- Enterprise submodule ရှိပေမယ့် FOSS build လုပ်ချင်ပါက
  `ELEMENT_ENTERPRISE=false` ပေးပါ။ Enterprise ရဲ့ minSdk က 33,
  FOSS ရဲ့ minSdk က 24 ဖြစ်ပါတယ်။

## $\color{red}{\text{8. Environment Variable များ}}$

Map, crash reporting နှင့် Element Call feature များအတွက် optional variable များ
ထည့်လိုပါက `docker run` ရဲ့ `-e` စာရင်းထဲ ထည့်ပါ:

| Variable | အသုံးပြုမှု |
| --- | --- |
| `ELEMENT_ANDROID_MAPTILER_API_KEY` | MapTiler API key |
| `ELEMENT_ANDROID_MAPTILER_LIGHT_MAP_ID` | MapTiler light map ID |
| `ELEMENT_ANDROID_MAPTILER_DARK_MAP_ID` | MapTiler dark map ID |
| `ELEMENT_ANDROID_SENTRY_DSN` | App Sentry DSN |
| `ELEMENT_SDK_SENTRY_DSN` | SDK Sentry DSN |
| `ELEMENT_CALL_SENTRY_DSN` | Element Call Sentry DSN |
| `ELEMENT_CALL_POSTHOG_API_HOST` | Element Call PostHog host |
| `ELEMENT_CALL_POSTHOG_API_KEY` | Element Call PostHog key |
| `ELEMENT_CALL_RAGESHAKE_URL` | Rageshake URL |

ဒါတွေအားလုံးက optional ဖြစ်ပြီး မထည့်ဘဲ build လုပ်လို့ ရပါတယ်။

## $\color{red}{\text{9. ဖြစ်တတ်သော ပြဿနာများ}}$

| လက္ခဏာ | ဖြေရှင်းနည်း |
| --- | --- |
| `Unable to find image ... locally` | Image မဆောက်ရသေးပါ — [01_how_to_build_docker_image.md](01_how_to_build_docker_image.md) အတိုင်း ဆောက်ပါ |
| `SDK location not found` | Container ရဲ့ `ANDROID_HOME` ကို override မလုပ်ပါနှင့်; image က `/opt/android-sdk` သတ်မှတ်ထားသည် |
| `Unsupported class file major version` | JDK 21 image မဟုတ်တဲ့ image သုံးနေတာ — `:android` tag ကို စစ်ပါ |
| Out of memory / R8 OOM | host RAM နှင့် Docker memory ကို 8 GB အထက် ပေးပါ; release build တွင် ပိုလိုအပ်သည် |
| Dependency download 429 / timeout | Google Maven mirror ကို `settings.gradle.kts` က သုံးထားသည်; ခဏစောင့်ပြီး ပြန် run ပါ |
| `Could not resolve ...` / `Temporary failure in name resolution` | `docker run` command မှာ `--network host` ပါမပါ စစ်ပါ (VPN host အတွက် လိုအပ်သည်) |
| `Timeout waiting to lock build logic queue ... .gradle/noVersion/buildLogic.lock` | `:app:assemble...` build နှစ်ခုကို တစ်ချိန်တည်း run နေခြင်း သို့မဟုတ် အရင် build/container မပြီးသေးခြင်း; `docker ps` နဲ့ စစ်ပြီး အရင် build ကို ပြီးအောင်စောင့်ပါ (သို့မဟုတ် ရပ်ပါ)၊ ပြီးမှ တစ်ခုတည်း ပြန် run ပါ |
| `Failed to install the following SDK components: build-tools;36.0.0` / `The SDK directory is not writable (/opt/android-sdk)` | AGP 9.5.3 က default `build-tools;36.0.0` ကို ရှာနေခြင်း; Image ထဲမှာ build-tools `36.0.0` ပါပြီးသားဖြစ်အောင် `./.docker/build_image_android_37.sh` နဲ့ image ပြန် build ပါ |
| `Process 'command 'git'' finished with non-zero exit value 128` / `Failed to calculate the value of task ':app:generateGplayDebugBuildConfig' property 'items'` | `element-x-android` သည် parent `matrix` repo ရဲ့ git submodule ဖြစ်ပြီး `.git` က `../.git/modules/element-x-android` ကို ညွှန်ထားပါတယ်။ Container ထဲမှာ parent `.git/modules` မမြင်ရင် git command 128 နဲ့ fail ဖြစ်ပါတယ်။ `docker run` command ထဲမှာ `-v "$PWD/../.git/modules:/home/mr_robot/Desktop/Git/.git/modules:ro"` ထည့်ပါ (ဒီ doc ထဲက command များမှာ ထည့်ပြီးသားဖြစ်ပါတယ်) |
| Configuration cache error | Script နောက်မှာ `--no-configuration-cache` ထည့်ပါ၊ လိုအပ်ရင် `-Dorg.gradle.unsafe.isolated-projects=false` ပါ ထည့်ပါ |
| Output ဖိုင်များ root ပိုင်နေတယ် | `--user "$(id -u):$(id -g)"` ထည့်ပါ သို့မဟုတ် `build/` နှင့် `.docker/dl/` ကို chown လုပ်ပါ |
| `Could not resolve org.matrix.rustcomponents:sdk-android` | Network နှင့် Maven repository access ကို စစ်ပါ; `libraries/rustsdk/matrix-rust-sdk.aar` မရှိကြောင်း သေချာပါ |

## $\color{red}{\text{10. Version အချက်အလက်}}$

| အချက် | တန်ဖိုး | ရင်းမြစ် |
| --- | --- | --- |
| App version | `26.12.3` | `plugins/src/main/kotlin/Versions.kt` |
| Compile SDK | `37.1` | `COMPILE_SDK=37`, `COMPILE_SDK_MINOR=1` |
| Target SDK | `37` | `Versions.kt` |
| Min SDK (FOSS / Enterprise) | `24` / `33` | `Versions.kt` |
| JDK | `21` | `Versions.kt`, CI setup-build |
| Gradle | `9.9.4` | `gradle-wrapper.properties` |
| Android Gradle Plugin | `9.5.3` | `gradle/libs.versions.toml` |
| Kotlin | `2.5.0` | `gradle/libs.versions.toml` |
| Compose BOM | `2026.12.00` | `gradle/libs.versions.toml` |
| Matrix Rust SDK | `26.12.17` | `gradle/libs.versions.toml` |
| Build-Tools | `37.0.0` (`Versions.kt`), `36.0.0` (AGP 9.5.3 default) | `Versions.kt`, AGP |
| Docker image | `romrobotics/element-x-android_builder:android` | `.docker/Dockerfile.android` |

References:

- [.docker/Dockerfile.android](../.docker/Dockerfile.android)
- [.docker/build_app_android_37.sh](../.docker/build_app_android_37.sh)
- [.docker/build_image_android_37.sh](../.docker/build_image_android_37.sh)
- [.docker/prepare_dl.sh](../.docker/prepare_dl.sh)
- [01_how_to_build_docker_image.md](01_how_to_build_docker_image.md)
- [app/build.gradle.kts](../app/build.gradle.kts)
- [Versions.kt](../plugins/src/main/kotlin/Versions.kt)
- [libs.versions.toml](../gradle/libs.versions.toml)
- [dependencies.yaml](../dependencies.yaml)
- [build-matrix.yaml](../build-matrix.yaml)
- [Element X Android README](https://github.com/element-hq/element-x-android)
- [Developer onboarding](../docs/_developer_onboarding.md)
- [Installing from GitHub release](../docs/install_from_github_release.md)
- [Android SDK command-line tools](https://developer.android.com/tools)
