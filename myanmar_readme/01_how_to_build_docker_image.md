# $\color{#00c853}{\text{01 Element X Android Docker Image တည်ဆောက်နည်း}}$

ဒီစာရွက်က `romrobotics/element-x-android_builder:android` image ကို ဘယ်လိုတည်ဆောက်ရမလဲ
ရှင်းပြပါတယ်။ Image ထဲမှာ **project source မပါပါ** — JDK 21, Android SDK, Gradle နှင့်
အခြေခံ build tool များသာ ပါပါတယ်။ Source ကို `docker run` အချိန်မှာ
`/home/mr_robot/Desktop/Git/element-x-android` သို့ mount လုပ်ပြီး build လုပ်ပါတယ်။

Image ရဲ့ အဓိက version များကို repository ထဲက `Versions.kt`,
`gradle-wrapper.properties`, `gradle/libs.versions.toml` တို့နှင့် ကိုက်ညီအောင် သတ်မှတ်ထားပါတယ်။

## $\color{red}{\text{1. ဆိုင်ရာဖိုင်များ}}$

| ဖိုင် | ရည်ရွယ်ချက် |
| --- | --- |
| `.docker/Dockerfile.android` | Ubuntu 24.04 အခြေခံ Android builder image recipe |
| `.docker/prepare_dl.sh` | Docker build မတိုင်မီ လိုအပ်သော zip များကို `.docker/dl` ထဲ ကြိုယူသည့် script |
| `.docker/build_image_android_37.sh` | `docker build` လုပ်ပြီး image ထဲက toolchain ကို စစ်ပေးသည့် host script |
| `.docker/build_app_android_37.sh` | Container ထဲမှ APK/AAB build လုပ်သည့် script |
| `.docker/dl/android/` | Android command-line tools zip သိမ်းထားသည့် နေရာ |
| `.docker/dl/gradle-dist/` | Gradle distribution zip သိမ်းထားသည့် နေရာ |
| `.docker/dl/gradle-home/` | App build အတွက် Gradle cache |
| `.docker/.dockerignore` | Docker build context ထဲက cache/non-needed ဖိုင်များ ဖယ်ရန် |
| `dependencies.yaml` | Version နှင့် dependency မှတ်တမ်း |
| `build-matrix.yaml` | Android build target မှတ်တမ်း |
| `myanmar_readme/02_how_to_build_android_apk.md` | Docker run ဖြင့် APK/AAB build လုပ်နည်း |

## $\color{red}{\text{2. Image ထဲမှာ ပါဝင်သော အစိတ်အပိုင်းများ}}$

| အစိတ်အပိုင်း | Version / ရှင်းလင်းချက် |
| --- | --- |
| Base OS | Ubuntu 24.04 (`ubuntu:24.04`) |
| JDK | OpenJDK 21 (`openjdk-21-jdk-headless`) |
| Android command-line tools | `17093898` |
| Android SDK Platform | `android-37.1` |
| Android SDK Build-Tools | `37.0.0` (`Versions.kt`) နှင့် `36.0.0` (AGP 9.5.3 default) |
| Android SDK Platform-Tools | ပါဝင်သည် (`adb`) |
| Gradle | `9.9.4` (`/opt/gradle/gradle-9.9.4/bin/gradle`) |
| Android Gradle Plugin | `9.5.3` (repository က pin လုပ်ထားသည်) |
| Kotlin | `2.5.0` (repository က pin လုပ်ထားသည်) |
| Compose BOM | `2026.12.00` |
| Matrix Rust SDK | Maven `org.matrix.rustcomponents:sdk-android:26.12.17` ကို အသုံးပြုသည် |
| Android NDK | မပါပါ — ပုံမှန် APK build အတွက် မလိုအပ်ပါ |
| Python | `python3` — `checkDocs` / `generateDocsToc` အတွက် |
| User | `mr_robot`, uid `1000`, gid `1000` |
| Workspace | `/home/mr_robot/Desktop/Git/element-x-android` |

### $\color{cyan}{\text{Base Image အဖြစ် romrobotics/android app builder ကို မယူထားခြင်း}}$

Local တွင် ရှိပြီးသား `romrobotics/android_app_builder:ubuntu22.04` image ကို စစ်ဆေးကြည့်ပြီး
အောက်ပါအကြောင်းရင်းများကြောင့် base အဖြစ် **မယူဘဲ** `ubuntu:24.04` ကို base အဖြစ်
အသုံးပြုထားပါတယ်။

| စစ်ဆေးတွေ့ရှိချက် | လိုအပ်ချက်နှင့် မကိုက်ညီမှု |
| --- | --- |
| Image size | `21.6 GB` ရှိပြီး Android Studio, Flutter, emulator, system-images, NDK, sources စသည့် မလိုအပ်သော အစိတ်အပိုင်းများ ပါဝင်သည် |
| JDK | `OpenJDK 25.0.4.1` (Android Studio JBR) သာ ပါသည်; repository က `jvmToolchain` ဖြင့် Java `21` ကို တောင်းဆိုထားသည် |
| Android SDK Platform | `android-37.0` သာ ပါသည်; repository က `compileSdk=37`, `compileSdkMinor=1` ဖြစ်သော `android-37.1` ကို လိုသည် |
| Android Build-Tools | `36.0.0` သာ ပါသည်; repository က `37.0.0` ကို လိုသည် |
| SDK command-line tools | Version `10.0` ဖြစ်ပြီး SDK XML version 4 ကို မဖတ်နိုင်; `android-37.1` နှင့် `build-tools;37.0.0` ကို မမြင်ပါ |
| Build tool | `gcc`, `g++`, `make`, `gradle` မပါပါ |
| Workspace | `/workspace` ဖြစ်ပြီး `/home/mr_robot/Desktop/Git/element-x-android` မရှိပါ |
| အားသာချက် | `mr_robot` uid/gid `1000` နှင့် SDK license များ ပါပြီးသားဖြစ်ခြင်း (သို့သော် အထက်ပါ version မကိုက်ညီမှုများကို ဖြေရှင်းရန် လိုအပ်ဆဲ) |

ထို့ကြောင့် သန့်ရှင်းပြီး version အတိအကျ သတ်မှတ်ထားသော `ubuntu:24.04` base ပေါ်တွင်
OpenJDK 21, Android command-line tools `17093898`, Platform `android-37.1`,
Build-Tools `37.0.0`/`36.0.0` နှင့် Gradle `9.9.4` တို့ကို တည်ဆောက်ထားပါတယ်။

## $\color{red}{\text{3. ကြိုတင်လိုအပ်ချက်များ}}$

- Docker Engine သို့မဟုတ် Docker Desktop ရှိရမည်။ `docker --version` နှင့် စစ်ပါ။
- x86_64 (amd64) host ဖြစ်ရမည်။
- Disk နေရာ အနည်းဆုံး 15–20 GB ရှိရမည် (Android SDK, Gradle cache, build output များအတွက်)။
- RAM အနည်းဆုံး 8 GB ရှိရမည် — `gradle.properties` က `org.gradle.jvmargs=-Xmx8g` သတ်မှတ်ထားသည်။
- Network မှ `dl.google.com`, `services.gradle.org`, `repo1.maven.org`,
  `maven-central.storage-download.googleapis.com`, `dl.google.com/dl/android/maven2/`
  နှင့် `jitpack.io` တို့ကို ရောက်ရမည်။
- Host user ကို uid `1000`, username `mr_robot` အဖြစ် အသုံးပြုပါ။

## $\color{red}{\text{4. Docker build မတိုင်မီ Download ကြိုလုပ်ခြင်း}}$

Docker build တိုင်း artifact များ ထပ်ခါတလဲလဲ download မလုပ်ရအောင်
Gradle distribution နှင့် Android command-line tools ကို `.docker/dl` ထဲ ကြိုယူပါ။

```bash
cd ~/Desktop/Git/element-x-android
chmod +x .docker/prepare_dl.sh .docker/build_image_android_37.sh .docker/build_app_android_37.sh
./.docker/prepare_dl.sh
ls -lh .docker/dl/android .docker/dl/gradle-dist
```

ရလာမည့်ဖိုင်များ:

- `.docker/dl/android/commandlinetools-linux-17093898_latest.zip`
- `.docker/dl/gradle-dist/gradle-9.9.4-bin.zip`
  (sha256: `b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b`)

## $\color{red}{\text{5. အမြန်ဆုံး Image တည်ဆောက်နည်း}}$

```bash
cd ~/Desktop/Git/element-x-android
./.docker/build_image_android_37.sh
```

ထွက်လာမည့် image: **`romrobotics/element-x-android_builder:android`**

Cache မသုံးဘဲ အသစ်ဆောက်လိုပါက:

```bash
cd ~/Desktop/Git/element-x-android
./.docker/build_image_android_37.sh --no-cache --progress=plain
```

Script သည် `docker build` ကို `--network host` ဖြင့် run ပါတယ်။ ဒါကြောင့် host ရဲ့ VPN/DNS
(`outline-tun` စသည်) ကို အသုံးပြုနိုင်ပြီး container bridge DNS မရခြင်းကို ရှောင်နိုင်ပါတယ်။
Bridge network ကို ပြန်သုံးလိုပါက `DOCKER_BUILD_NETWORK=bridge` ပေးပါ။

Script က image ဆောက်ပြီးနောက် user uid `1000` (`mr_robot`), workspace directory,
JDK 21, Gradle 9.9.4, Android platform `android-37.1`, build-tools `37.0.0` နှင့်
`36.0.0` တို့ကို အလိုအလျောက် စစ်ဆေးပေးပါတယ်။

## $\color{red}{\text{6. ကိုယ်တိုင် docker build လုပ်နည်း}}$

```bash
cd ~/Desktop/Git/element-x-android
docker build \
  --network host \
  --file .docker/Dockerfile.android \
  --build-arg USER_UID=1000 \
  --build-arg USER_GID=1000 \
  --build-arg ANDROID_CMDLINE_TOOLS=17093898 \
  --build-arg ANDROID_PLATFORM=android-37.1 \
  --build-arg ANDROID_BUILD_TOOLS=37.0.0 \
  --build-arg ANDROID_BUILD_TOOLS_AGP=36.0.0 \
  --build-arg GRADLE_VERSION=9.9.4 \
  --tag romrobotics/element-x-android_builder:android \
  .docker
```

`Dockerfile.android` က `.docker/dl` ထဲက zip များကို `COPY` လုပ်သောကြောင့်
အရင်ဆုံး `./.docker/prepare_dl.sh` run ထားရပါမယ်။

Script နှင့် တိုက်ရိုက် `docker build` ကွာခြားချက်များ:

| အချက် | Script (`build_image_android_37.sh`) | တိုက်ရိုက် `docker build` |
| --- | --- | --- |
| Network | `--network host` ကို default ထည့်ထားသည် | ကိုယ်တိုင် `--network host` ထည့်ရမည် — မထည့်ပါက VPN host တွင် `Temporary failure resolving 'archive.ubuntu.com'` ဖြစ်မည် |
| Build context | `${SCRIPT_DIR}` (absolute `.docker`) | Command ရဲ့ အဆုံးမှာ `.docker` ဖြစ်ရမည် — `.` (repo root) ဖြစ်ပါက `"/dl/android/...": not found` ဖြင့် fail မည် |
| Local artifacts | မရှိပါက `prepare_dl.sh` ကို အလိုအလျောက် run သည် | `prepare_dl.sh` ကို ကိုယ်တိုင် run ထားရမည် |
| Build args | Version variable များကို pass လုပ်သည် | မပေးပါက Dockerfile ရဲ့ default တန်ဖိုးများ သုံးသည် (တူညီသည်) |
| Verification | Build ပြီးနောက် toolchain ကို အလိုအလျောက် စစ်သည် | မစစ်ပါ — `docker run` ဖြင့် သီးခြားစစ်ရမည် |

အာမခံချင်ရင် script ကို run ပါ သို့မဟုတ် အထက်ပါ command အတိုင်း `--network host`
နှင့် context `.docker` ကို မကျန်စေဘဲ run ပါ။

## $\color{red}{\text{7. စစ်ဆေးခြင်း}}$

```bash
cd ~/Desktop/Git/element-x-android
docker run --rm romrobotics/element-x-android_builder:android \
  bash -lc 'id; java -version; gradle --version | head -20; test -f "$ANDROID_SDK_ROOT/platforms/android-37.1/android.jar" && echo platform-37.1-OK; test -x "$ANDROID_SDK_ROOT/build-tools/37.0.0/aapt2" && echo build-tools-37.0.0-OK; test -x "$ANDROID_SDK_ROOT/build-tools/36.0.0/aapt2" && echo build-tools-36.0.0-OK; test -x "$ANDROID_SDK_ROOT/platform-tools/adb" && echo platform-tools-OK; test -d /home/mr_robot/Desktop/Git/element-x-android && echo workspace-OK'
```

စစ်ဆေးရမည့်အချက်များ:

- `uid=1000(mr_robot)` နှင့် `gid=1000(mr_robot)` ဖြစ်ရမည်။
- `java -version` က OpenJDK 21 ဖြစ်ရမည်။
- `gradle --version` က Gradle 9.9.4 ဖြစ်ရမည်။
- `platform-37.1-OK`, `build-tools-37.0.0-OK`, `build-tools-36.0.0-OK`, `platform-tools-OK` ထွက်ရမည်။
- `/home/mr_robot/Desktop/Git/element-x-android` directory ရှိရမည်။

မှတ်ချက် — cmdline-tools `17093898` ရဲ့ `sdkmanager` က deprecated wrapper ဖြစ်ပြီး
run တိုင်း Android CLI ကို network ကနေ download လုပ်ရန် ကြိုးစားပါတယ်။
`docker run` ကို `--network host` မပါဘဲ run ပါက
`failed to lookup address information: Temporary failure in name resolution`
warning ထွက်နိုင်သည်။ ဒါကြောင့် offline verification အတွက် အထက်ပါ command က
`$ANDROID_SDK_ROOT` ထဲက platform/build-tools/platform-tools ဖိုင်များကို
တိုက်ရိုက် စစ်ဆေးသည့်နည်းကို သုံးထားပါတယ်။ `sdkmanager --list_installed`
လိုချင်ပါက `docker run` command ထဲမှာ `--rm` ပြီးနောက် `--network host` ထည့်ပါ။

## $\color{red}{\text{8. Version ပြောင်းလိုလျှင်}}$

Version များကို environment variable ဖြင့် override လုပ်နိုင်ပါတယ်။

```bash
cd ~/Desktop/Git/element-x-android
ANDROID_PLATFORM=android-37.1 \
ANDROID_BUILD_TOOLS=37.0.0 \
ANDROID_BUILD_TOOLS_AGP=36.0.0 \
ANDROID_CMDLINE_TOOLS=17093898 \
GRADLE_VERSION=9.9.4 \
IMAGE=romrobotics/element-x-android_builder:android \
DOCKER_BUILD_NETWORK=host \
./.docker/build_image_android_37.sh --no-cache
```

Version ပြောင်းပါက `.docker/prepare_dl.sh` ကိုပါ run ပြီး zip အသစ်များ
`.docker/dl` ထဲ ဝင်အောင် လုပ်ရပါမယ်။ Repository ရဲ့ `Versions.kt` နှင့်
`gradle-wrapper.properties` ကို မကိုက်ညီဘဲ image version ချိန်ပါက APK build မအောင်မြင်နိုင်ပါ။

## $\color{red}{\text{9. ဖြစ်တတ်သော ပြဿနာများ}}$

| လက္ခဏာ | ဖြေရှင်းနည်း |
| --- | --- |
| `COPY ... no such file` / `"/dl/android/...": not found` | `./.docker/prepare_dl.sh` ကို အရင် run ပါ; ပြီးလျှင် build context ကို `.` မဟုတ်ဘဲ `.docker` ဖြစ်အောင် စစ်ပါ |
| Download timeout / TLS error | network စစ်ပါ၊ `prepare_dl.sh` ကို ပြန် run ပါ (part file များကို အစားထိုးပေးသည်) |
| `Temporary failure resolving 'archive.ubuntu.com'` / `Package ... has no installation candidate` | Host က VPN (`outline-tun` စသည်) သုံးနေလျှင် Docker bridge container မှ DNS/Internet မရနိုင်ပါ။ Script က `--network host` ကို default သုံးထားသည်; ကိုယ်တိုင် `docker build` လုပ်ရင် `--network host` ထည့်ပါ သို့မဟုတ် `DOCKER_BUILD_NETWORK=host ./.docker/build_image_android_37.sh` ကို run ပါ |
| `sdkmanager` license/download error (build အတွင်း) | Dockerfile က license ကို `yes` ဖြင့် လက်ခံထားသည်; network error ဆိုရင် `--no-cache` ဖြင့် ပြန်ဆောက်ပါ |
| `sdkmanager --list_installed` run ရင် `Downloading Android CLI... Temporary failure in name resolution` | cmdline-tools `17093898` ရဲ့ deprecated `sdkmanager` က Android CLI ကို download လုပ်ရန် ကြိုးစားနေခြင်း; image မှာ SDK ပါပြီးသားဖြစ်၍ `$ANDROID_SDK_ROOT` ဖိုင် paths ကို တိုက်ရိုက်စစ်ပါ သို့မဟုတ် `docker run` မှာ `--network host` ထည့်ပါ |
| Build အတွင်း `The SDK directory is not writable (/opt/android-sdk)` / `Failed to install ... build-tools` | AGP က default build-tools (`36.0.0`) လို/မရှိသဖြင့် install လုပ်ရန် ကြိုးစားနေခြင်း; Image မှာ `build-tools;36.0.0` ပါအောင် `./.docker/build_image_android_37.sh` ဖြင့် image ပြန် build ပါ (SDK ကို root-owned ထားသင့်သည်) |
| `Unsupported class file major version` | JDK 21 မဟုတ်တဲ့ image ကို သုံးနေတာ — `element-x-android_builder:android` tag ကို စစ်ပါ |
| Build မအောင်မြင် / R8 OOM | host RAM နှင့် Docker memory ကို 8 GB အထက် ပေးပါ |
| Docker build context ကြီးခြင်း | `.docker/dl/gradle-home` နှင့် temp ဖိုင်များကို `.dockerignore` က ဖယ်ထားသည်; zip နှစ်ခုကြောင့် ပထမဆုံး context ပိုကြီးနိုင်သည် |
| Permission denied | Container ကို `--user "$(id -u):$(id -g)"` ဖြင့် run ပါ; output directory ကို chown လုပ်ပါ |

## $\color{red}{\text{10. မှတ်ချက်}}$

- ပုံမှန် FOSS APK build အတွက် Android NDK နှင့် Rust toolchain မလိုအပ်ပါ။
  Matrix Rust SDK ကို Maven ကနေ prebuilt AAR အဖြစ် ရယူပါတယ်။
- Local Rust SDK build လုပ်လိုပါက NDK, `cargo-ndk`, Rust Android targets များ
  ထပ်လိုအပ်ပါတယ်။ အသေးစိတ်ကို `docs/_developer_onboarding.md` မှာ ကြည့်ပါ။
- APK/AAB build လုပ်နည်းကို [02_how_to_build_android_apk.md](02_how_to_build_android_apk.md)
  မှာ ဆက်ဖတ်ပါ။

References:

- [.docker/Dockerfile.android](../.docker/Dockerfile.android)
- [.docker/prepare_dl.sh](../.docker/prepare_dl.sh)
- [.docker/build_image_android_37.sh](../.docker/build_image_android_37.sh)
- [.docker/build_app_android_37.sh](../.docker/build_app_android_37.sh)
- [Versions.kt](../plugins/src/main/kotlin/Versions.kt)
- [gradle-wrapper.properties](../gradle/wrapper/gradle-wrapper.properties)
- [libs.versions.toml](../gradle/libs.versions.toml)
- [dependencies.yaml](../dependencies.yaml)
- [build-matrix.yaml](../build-matrix.yaml)
- [Element X Android README](https://github.com/element-hq/element-x-android)
- [Developer onboarding](../docs/_developer_onboarding.md)
- [Android SDK command-line tools](https://developer.android.com/tools)
- [Gradle 9.9.4 distribution](https://services.gradle.org/distributions/gradle-9.9.4-bin.zip)
