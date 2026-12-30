# $\color{#00c853}{\text{ကိုယ်တိုင် APK ထုတ်ရန် အမြန်လမ်းညွှန်}}$

ဒီစာရွက်က လက်ရှိ `element-x-android` working tree ထဲက ကုဒ်များ (Burmese ASR နှင့် `!ai` reply translation/speech အပါအဝင်) ပါတဲ့ Android APK ကို ကိုယ်တိုင် build လုပ်ရန် အတိုချုံးလမ်းညွှန်ဖြစ်ပါတယ်။ Build အားလုံးကို Docker container ထဲမှာ run ပါတယ်။

## $\color{red}{\text{1. ကြိုတင်စစ်ဆေးရန်}}$

- Docker ရှိရမည်။
- Builder image `romrobotics/element-x-android_builder:android` ရှိရမည်။
- Repo သည် `~/Desktop/Git/matrix/element-x-android` မှာ ရှိရမည်။
- Disk နေရာ အနည်းဆုံး 15 GB နှင့် RAM 8 GB အထက် ရှိရမည်။
- Gradle build ကို တစ်ချိန်တည်း နှစ်ခု မလုပ်ပါနှင့်။

```bash
cd ~/Desktop/Git/matrix/element-x-android
mkdir -p build/android .docker/dl/gradle-home
docker image inspect romrobotics/element-x-android_builder:android >/dev/null \
  && echo "android builder image OK"
```

Image မရှိသေးပါက [01_how_to_build_docker_image.md](01_how_to_build_docker_image.md) အတိုင်း အရင်ဆောက်ပါ။

```bash
cd ~/Desktop/Git/matrix/element-x-android
./.docker/prepare_dl.sh
./.docker/build_image_android_37.sh
```

## $\color{red}{\text{2. Gplay Debug APK ထုတ်ရန်}}$

အောက်ပါ command က လက်ရှိ repo ကုဒ်ကို build လုပ်ပြီး APK များကို `build/android/` ထဲ ကူးပေးပါတယ်။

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

Build အောင်မြင်ရင် နောက်ဆုံးမှာ `BUILD SUCCESSFUL` နှင့် `Copied ... artifact(s)` ကို မြင်ရပါမယ်။

## $\color{red}{\text{3. Output APK စစ်ဆေးရန်}}$

```bash
cd ~/Desktop/Git/matrix/element-x-android
ls -lh build/android/*.apk
```

အဓိက APK များ:

- `build/android/app-gplay-universal-debug.apk` — device အားလုံးအတွက် အသုံးဝင်သော universal APK
- `build/android/app-gplay-arm64-v8a-debug.apk` — arm64 device များအတွက်
- `build/android/app-gplay-armeabi-v7a-debug.apk` — arm32 device များအတွက်
- `build/android/app-gplay-x86_64-debug.apk` — emulator များအတွက်

Raw Gradle output ကို `app/build/outputs/apk/gplay/debug/` ထဲမှာ ရှာနိုင်ပါတယ်။

## $\color{red}{\text{4. Device ထဲ install ရန်}}$

Android device ကို USB နဲ့ ချိတ်ပြီး USB debugging ဖွင့်ထားရပါမယ်။

```bash
cd ~/Desktop/Git/matrix/element-x-android
adb devices
adb install -r build/android/app-gplay-universal-debug.apk
```

`adb` မရှိရင် host မှာ Android platform-tools ထည့်ထားရပါမယ်။ Device မချိတ်ထားရင် APK ဖိုင်ကို phone ထဲကူးပြီး file manager ကနေ install လုပ်နိုင်ပါတယ်။

## $\color{red}{\text{5. အခြား Variant များ}}$

လိုချင်တဲ့ variant အတွက် `STORE_FLAVOR`, `BUILD_TYPE`, `GRADLE_TASK` ကို ပြောင်းပြီး အထက်ပါ `docker run` command ကို ပြန်သုံးပါ။

| ရည်ရွယ်ချက် | `STORE_FLAVOR` | `BUILD_TYPE` | `GRADLE_TASK` |
| --- | --- | --- | --- |
| Gplay debug APK | `gplay` | `debug` | `:app:assembleGplayDebug` |
| F-Droid debug APK | `fdroid` | `debug` | `:app:assembleFdroidDebug` |
| Gplay release APK | `gplay` | `release` | `:app:assembleGplayRelease` |
| F-Droid release APK | `fdroid` | `release` | `:app:assembleFdroidRelease` |
| Gplay release AAB | `gplay` | `release` | `:app:bundleGplayRelease` |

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

မှတ်ချက် — Release build ကို ဒီ repo မှာ local debug signing config နဲ့ သတ်မှတ်ထားပါတယ်။ Play Store တင်ရန် production signing key ကို သီးခြား ပြင်ဆင်ရပါမယ်။

## $\color{red}{\text{6. Build အမြန်ဆုံးဖြစ်အောင် လုပ်ရန်}}$

- `.docker/dl/gradle-home` ကို mount လုပ်ထားတဲ့အတွက် build နောက်တစ်ခုမှာ dependency cache ပြန်သုံးပါတယ်။
- `:app:assembleGplayDebug` ကို run ပြီးရင် `:app:assembleGplayDebug` ကို ထပ်မလုပ်ဘဲ ကုဒ်ပြောင်းထားတာကိုသာ incremental build လုပ်ပါတယ်။
- Gradle build နှစ်ခုကို တစ်ချိန်တည်း run ရင် `.gradle/noVersion/buildLogic.lock` timeout ဖြစ်နိုင်ပါတယ်။ `docker ps` နဲ့ အရင် container ပြီးမပြီး စစ်ပါ။

## $\color{red}{\text{7. ဖြစ်တတ်သော ပြဿနာများ}}$

| လက္ခဏာ | ဖြေရှင်းနည်း |
| --- | --- |
| `Unable to find image` | Builder image မဆောက်ရသေးပါ — [01_how_to_build_docker_image.md](01_how_to_build_docker_image.md) အတိုင်း ဆောက်ပါ |
| Dependency download timeout / DNS error | `docker run` မှာ `--network host` ပါမပါ စစ်ပါ |
| `buildLogic.lock` timeout | Gradle build တစ်ခုတည်းသာ run ပါ; အရင် container ပြီးအောင်စောင့်ပါ |
| `Process 'command 'git'' finished with non-zero exit value 128` / `generateGplayDebugBuildConfig` property `items` | `element-x-android` ရဲ့ `.git` က parent `matrix` repo ရဲ့ `.git/modules/element-x-android` ကို ညွှန်ထားလို့ container ထဲမှာ git fail ဖြစ်တာပါ။ `docker run` မှာ `-v "$PWD/../.git/modules:/home/mr_robot/Desktop/Git/.git/modules:ro"` ထည့်ပါ (ဒီ doc ထဲက command များမှာ ထည့်ပြီးသားဖြစ်ပါတယ်) |
| `Permission denied` / output root ပိုင်နေခြင်း | `--user "$(id -u):$(id -g)"` ပါမပါ စစ်ပါ; လိုအပ်ရင် `build/` နှင့် `.docker/dl/` ကို chown လုပ်ပါ |
| RAM မလုံလောက် / OOM | Host RAM နှင့် Docker memory ကို 8 GB အထက် ပေးပါ |
| Build error တစ်ခုခု ထွက်နေခြင်း | အရင် `:app:assembleGplayDebug` ကို ပြန် run ပြီး error အပြည့်အစုံကို ကြည့်ပါ; လိုအပ်ရင် `build/` မဖျက်ဘဲ clean build အတွက် `GRADLE_TASK=":app:clean :app:assembleGplayDebug"` ကို သုံးပါ |

References:

- [02_how_to_build_android_apk.md](02_how_to_build_android_apk.md)
- [01_how_to_build_docker_image.md](01_how_to_build_docker_image.md)
- [03_burmese_asr_and_ai_reply.md](03_burmese_asr_and_ai_reply.md)
- [md_lists.md](../md_lists.md)
- [.docker/build_app_android_37.sh](../.docker/build_app_android_37.sh)
- [dependencies.yaml](../dependencies.yaml)
- [build-matrix.yaml](../build-matrix.yaml)
