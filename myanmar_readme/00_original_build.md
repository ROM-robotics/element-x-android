# Element X Android ကို Build လုပ်နည်း (မြန်မာလို လမ်းညွှန်)

ဒီစာတမ်းက **Element X Android** ပရောဂျက်ကို ကိုယ်ပိုင်စက်ပေါ်မှာ build လုပ်ဖို့ လိုအပ်တဲ့ အချက်အလက်တွေကို မြန်မာလို ရှင်းပြထားပါတယ်။

---

## ၁။ ပရောဂျက်အကြောင်း အကျဉ်း

- Element X Android ဟာ Matrix အတွက် မျိုးဆက်သစ် Android client ဖြစ်ပြီး UI ကို **Jetpack Compose**၊ navigation ကို **Appyx**၊ DI ကို **Metro**၊ reactive state ကို **Molecule** တို့နဲ့ ရေးထားပါတယ်။
- Matrix ဆက်သွယ်မှု၊ encryption နဲ့ local storage တွေကို **Matrix Rust SDK** ကနေ ကိုင်တွယ်ပါတယ်။
- ဒါဟာ multi-module Gradle ပရောဂျက်ဖြစ်ပြီး အဓိက module တွေက `app`, `features`, `libraries`, `services` စတာတွေ ဖြစ်ပါတယ်။
- Build tool အနေနဲ့ **Gradle Wrapper 9.9.4** နဲ့ **Android Gradle Plugin 9.5.3** ကို သုံးထားပါတယ်။

---

## ၂။ လိုအပ်တဲ့ ပြင်ဆင်မှုများ (Prerequisites)

### မဖြစ်မနေ လိုအပ်တာများ

| အချက် | လိုအပ်ချက် |
| --- | --- |
| JDK | **JDK 21** (Temurin 21 ကို CI မှာ သုံးပါတယ်) |
| Android SDK | Compile SDK **37** (minor 1) နဲ့ Build Tools **37.0.0** |
| Android Studio | နောက်ဆုံးပေါ် version (သို့) command line ကနေ Gradle သုံးလို့ရ |
| Git | Repository clone လုပ်ဖို့ |
| RAM | အနည်းဆုံး 8 GB (Gradle heap ကို `gradle.properties` မှာ `-Xmx8g` သတ်မှတ်ထားတယ်) |

### မလိုအပ်တာများ

- **Rust toolchain / NDK** ကို မဖြစ်မနေ မလိုပါဘူး။ ပုံမှန် build အတွက် Matrix Rust SDK ရဲ့ prebuilt `sdk-android` AAR ကို Maven ကနေ အလိုအလျောက် ဆွဲယူပါတယ်။
- **Python 3** က app build အတွက် မလိုပါဘူး။ ဒါပေမယ့် `checkDocs` / `generateDocsToc` နဲ့ အခြား helper script တွေအတွက် လိုပါတယ်။
- **Enterprise submodule** က private ဖြစ်ပြီး မဖြစ်မနေ မလိုပါဘူး။ Submodule မရှိရင် ပုံမှန် FOSS build ကို အလိုအလျောက် build လုပ်ပါတယ်။

### JDK 21 သတ်မှတ်ခြင်း

```bash
export JAVA_HOME=/path/to/jdk-21
export PATH="$JAVA_HOME/bin:$PATH"
java -version   # 21 ဖြစ်ရမည်
```

Android Studio သုံးရင် **File | Settings | Build, Execution, Deployment | Build Tools | Gradle | Gradle JDK** မှာ JDK 21 ကို ရွေးပါ။

### Android SDK သတ်မှတ်ခြင်း

- `ANDROID_HOME` environment variable ကို သတ်မှတ်ပါ။ ဥပမာ -

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
```

- ဒါမှမဟုတ် ပရောဂျက် root မှာ `local.properties` ဖိုင်ဖန်တီးပြီး -

```properties
sdk.dir=/home/your-user/Android/Sdk
```

- Android Studio ရဲ့ **SDK Manager > SDK Tools** မှာ **Android SDK Platform 37**၊ **Android SDK Build-Tools 37.0.0** နဲ့ **Android SDK Platform-Tools** တို့ကို ထည့်သွင်းထားဖို့ လိုပါတယ်။

---

## ၃။ ပရောဂျက်ကို Clone လုပ်ခြင်း

```bash
git clone https://github.com/element-hq/element-x-android.git
cd element-x-android
```

Enterprise submodule ကို သိမ်းလိုပြီး access ရှိရင် -

```bash
git submodule update --init --recursive
```

> မှတ်ချက် - `enterprise/` ထဲမှာ submodule project တွေ ရှိမနေရင် build က FOSS အဖြစ် အလိုအလျောက် သတ်မှတ်ပါတယ်။

---

## ၄။ Android Studio နဲ့ Build လုပ်ခြင်း

1. Android Studio ကိုဖွင့်ပြီး ပရောဂျက် root folder ကို **Open** လုပ်ပါ။
2. Gradle sync ပြီးဆုံးတဲ့အထိ စောင့်ပါ (ပထမအကြိမ်မှာ dependencies ဆွဲယူတာကြောင့် ကြာနိုင်ပါတယ်)။
3. အပေါ်ဘက် run configuration မှာ **`app`** ကို ရွေးပါ (sample app တွေလည်း ပါလို့ `app` ကို သေချာရွေးပါ)။
4. Build Variant ကို **Build Variants** panel ကနေ ရွေးပါ - ဥပမာ `gplayDebug` သို့မဟုတ် `fdroidDebug`။
5. Device/Emulator ရွေးပြီး **Run** (▶) ကို နှိပ်ပါ။

Command line ကနေ build လုပ်လိုရင်လည်း အောက်ပါအတိုင်း လုပ်နိုင်ပါတယ်။

---

## ၅။ Command Line နဲ့ Build လုပ်ခြင်း

Gradle wrapper ကို အသုံးပြုပါ (Gradle ကို သီးခြား install လုပ်ထားဖို့ မလိုပါဘူး၊ wrapper က လိုအပ်တဲ့ version ကို အလိုအလျောက် download လုပ်ပါတယ်)။

### Debug APK

```bash
# Google Play flavor
./gradlew :app:assembleGplayDebug

# F-Droid flavor
./gradlew :app:assembleFdroidDebug
```

### Release APK နှင့် AAB

```bash
./gradlew :app:assembleGplayRelease
./gradlew :app:bundleGplayRelease
```

### Nightly build

```bash
./gradlew :app:assembleGplayNightly
```

### Device ပေါ် တိုက်ရိုက် install လုပ်ခြင်း

```bash
./gradlew :app:installGplayDebug
```

သို့မဟုတ် APK ကို adb နဲ့ -

```bash
adb install -r app/build/outputs/apk/gplay/debug/app-gplay-universal-debug.apk
```

---

## ၆။ Build Variant များ ရှင်းလင်းချက်

- **Flavor (store dimension)**
  - `gplay` - Google Play အတွက် (default flavor)
  - `fdroid` - F-Droid အတွက်
- **Build Type**
  - `debug` - ဖွံ့ဖြိုးရေးအတွက်၊ application ID အဆုံးမှာ `.debug` တပ်ပြီး debug keystore နဲ့ လက်မှတ်ထိုးပါတယ်။
  - `release` - R8 optimization ဖွင့်ထားပြီး production အတွက်။
  - `nightly` - release ကို အခြေခံပြီး application ID အဆုံးမှာ `.nightly` တပ်ထားတဲ့ nightly build။
- **Enterprise build**
  - `-Pelement.enterprise=true` နဲ့ ဖွင့်နိုင်ပြီး enterprise submodule လိုအပ်ပါတယ်။
  - Enterprise ရဲ့ minSdk က 33 ဖြစ်ပြီး FOSS ရဲ့ minSdk က 24 ဖြစ်ပါတယ်။
  - Submodule ရှိပေမယ့် FOSS ကို တမင်လုပ်ချင်ရင် `-Pelement.enterprise=false` ကို သုံးပါ။

---

## ၇။ Build Output ဖိုင်များ တည်နေရာ

| Output | တည်နေရာ |
| --- | --- |
| Debug APK (universal) | `app/build/outputs/apk/gplay/debug/app-gplay-universal-debug.apk` |
| Debug APK (ABI အလိုက်) | `app/build/outputs/apk/gplay/debug/app-gplay-<abi>-debug.apk` |
| Release APK | `app/build/outputs/apk/gplay/release/` |
| Release AAB | `app/build/outputs/bundle/gplayRelease/app-gplay-release.aab` |
| Nightly APK | `app/build/outputs/apk/gplay/nightly/app-gplay-universal-nightly.apk` |

Debug build အတွက် ABI ၄ မျိုး (`armeabi-v7a`, `x86`, `arm64-v8a`, `x86_64`) နဲ့ universal APK ထွက်ပါတယ်။ AAB build လုပ်တဲ့အခါမှာတော့ ABI split တွေပိတ်ပြီး single bundle ပဲ ထွက်ပါတယ်။

---

## ၈။ စမ်းသပ်ခြင်းနှင့် Code Quality စစ်ဆေးခြင်း

```bash
# Unit tests
./gradlew test

# ကုဒ်အရည်အသွေး စစ်ဆေးမှု အားလုံး
./tools/quality/check.sh

# Lint
./gradlew lint

# Detekt (type resolution ပါ အပြည့်အဝ)
./gradlew detektFull --continue

# ktlint
./gradlew ktlintCheck --continue
./gradlew ktlintFormat          # အလိုအလျောက် format လုပ်ရန်

# Documentation TOC စစ်ဆေး/ပြင်ဆင်ရန် (Python 3 လိုအပ်)
./gradlew checkDocs
./gradlew generateDocsToc
```

CI မှာ warning တွေကို error အဖြစ် သတ်မှတ်ထားတာကြောင့် တူညီတဲ့ ပုံစံဖြင့် စစ်ချင်ရင် `-PallWarningsAsErrors=true` ထည့်ပါ။

```bash
./gradlew :app:assembleGplayDebug -PallWarningsAsErrors=true --stacktrace
```

---

## ၉။ Environment Variable များ (မဖြစ်မနေ မလိုအပ်)

Map (MapTiler)၊ Sentry နဲ့ Element Call တို့အတွက် API key တွေကို CI မှာ environment variable အနေနဲ့ ပေးပါတယ်။

```bash
ELEMENT_ANDROID_MAPTILER_API_KEY
ELEMENT_ANDROID_MAPTILER_LIGHT_MAP_ID
ELEMENT_ANDROID_MAPTILER_DARK_MAP_ID
ELEMENT_ANDROID_SENTRY_DSN
ELEMENT_SDK_SENTRY_DSN
ELEMENT_CALL_SENTRY_DSN
ELEMENT_CALL_POSTHOG_API_HOST
ELEMENT_CALL_POSTHOG_API_KEY
ELEMENT_CALL_RAGESHAKE_URL
```

ဒါတွေအားလုံးဟာ ရွေးချယ်နိုင်တဲ့အရာတွေဖြစ်ပြီး မထည့်ဘဲ build လုပ်လို့ ရပါတယ်။ ဒါပေမယ့် map နဲ့ crash reporting စတဲ့ feature တွေမှာ လိုအပ်နိုင်ပါတယ်။ ရိုးရိုး local build အတွက် မလိုပါဘူး။

---

## ၁၀။ Matrix Rust SDK ကို Local က နေ Build လုပ်လိုရင် (Optional)

Rust SDK ကို ပြင်ဆင်စမ်းသပ်ချင်ရင် local မှာ build လုပ်နိုင်ပါတယ်။ ဒီအတွက် အောက်ပါတွေ ထပ်လိုပါတယ် -

1. Android Studio **SDK Manager > SDK Tools** ကနေ **NDK (Side by side)** ထည့်ပါ။
2. `cargo-ndk` install လုပ်ပါ -

```bash
cargo install cargo-ndk
```

3. Android Rust target များ ထည့်ပါ -

```bash
rustup target add aarch64-linux-android x86_64-linux-android
```

4. လိုအပ်ရင် `ANDROID_HOME` နဲ့ `ANDROID_NDK_HOME` ကို သတ်မှတ်ပါ။

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
export ANDROID_NDK_HOME="$HOME/Android/Sdk/ndk/<version>"
```

5. Build script ကို run ပါ -

```bash
./tools/sdk/build-rust-sdk --help
./tools/sdk/build-rust-sdk
```

ဒါက `matrix-rust-components-kotlin` ကိုပါ build လုပ်ပေးပြီး `./libraries/rustsdk/matrix-rust-sdk.aar` ကို ထုတ်ပေးပါတယ်။ ထို AAR ဖိုင်ကို Element X Android build က အလိုအလျောက် သုံးပါတယ်။ ပြန်ပြီး Maven က version ကို သုံးချင်ရင် ထို AAR ဖိုင်ကို ဖျက်လိုက်ရုံပါပဲ။

---

## ၁၁။ ပြဿနာ ဖြေရှင်းနည်း (Troubleshooting)

| ပြဿနာ | ဖြေရှင်းနည်း |
| --- | --- |
| `Unsupported class file major version` | JDK 21 ကို သုံးနေကြောင်း သေချာပါ။ `JAVA_HOME` နဲ့ Android Studio Gradle JDK ကို စစ်ပါ။ |
| `SDK location not found` | `ANDROID_HOME` သို့မဟုတ် `local.properties` ထဲက `sdk.dir` ကို သတ်မှတ်ပါ။ |
| Out of memory / R8 မအောင်မြင်ခြင်း | `gradle.properties` ထဲက `org.gradle.jvmargs=-Xmx8g` ကို စစ်ပါ၊ လိုအပ်ရင် RAM ပိုပေးပါ။ |
| Code generation မမှန်ခြင်း / cache ပြဿနာ | `./gradlew ... --no-build-cache` ကို စမ်းပါ။ |
| Configuration cache ပြဿနာ | `--no-configuration-cache` ကို သုံးပါ။ Isolated projects ကြောင့်ဆိုရင် `-Dorg.gradle.unsafe.isolated-projects=false` ကိုပါ ထည့်ပါ။ |
| Dependency download HTTP 429 | Maven Central က rate limit ဖြစ်နိုင်ပါတယ်။ ခဏစောင့်ပြီး ပြန် run ပါ။ CI လို retry လုပ်ချင်ရင် `~/.gradle/gradle.properties` မှာ retry setting ထည့်နိုင်ပါတယ်။ |
| Build ကြာလွန်းခြင်း | ပထမဆုံး build မှာ dependencies download လုပ်ရတာကြောင့် ကြာတာဖြစ်ပါတယ်။ နောက်ပိုင်း build တွေက cache ကြောင့် ပိုမြန်ပါတယ်။ |

---

## ၁၂။ အမြန်ဆုံး စတင်ရန် (Quick Start)

```bash
# 1. Clone
git clone https://github.com/element-hq/element-x-android.git
cd element-x-android

# 2. JDK 21 နဲ့ Android SDK ကို သတ်မှတ်
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME="$HOME/Android/Sdk"

# 3. Debug APK build
./gradlew :app:assembleGplayDebug

# 4. Output ကို စစ်ပါ
ls app/build/outputs/apk/gplay/debug/
```

ဒါဆိုရင် Element X Android ကို build လုပ်ဖို့ အဆင်သင့် ဖြစ်ပါပြီ။
