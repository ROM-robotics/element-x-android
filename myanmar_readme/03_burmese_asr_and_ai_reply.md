# $\color{#00c853}{\text{Element X Android Burmese ASR နှင့် AI reply}}$

ဒီစာရွက်စာတမ်းက `element-x-android` မှာ ထည့်ထားတဲ့ Burmese ASR composer integration နဲ့ `!ai` bot reply ကို ဗမာဘာသာပြန်ပြီး အသံဖတ်တဲ့ feature ကို ရှင်းပြထားပါတယ်။ iOS fork ရဲ့ workflow ကို Android ပေါ်မှာ တူညီအောင် port လုပ်ထားပါတယ်။

## $\color{red}{\text{Composer Burmese ASR}}$

- Composer ရဲ့ mic button ကနေ Burmese Voice Input sheet ကို ဖွင့်ပါတယ်။ Transcript ကို composer ထဲထည့်ပြီး အလိုအလျောက် Send မလုပ်ပါ။
- Model ၄ မျိုးရှိပါတယ်။
  - `AndroidSpeech`: `SpeechRecognizer` ကို `en-US` နဲ့ သုံးပါတယ်။ API 33+ မှာ on-device recognizer ရှိရင် on-device ကို သုံးပြီး မရှိရင် standard recognizer ကို `EXTRA_PREFER_OFFLINE` နဲ့ သုံးပါတယ်။ ဗမာစကားအတွက် cloud model လိုအပ်ပါတယ်။
  - `GeminiTranscribe`: Gemini Interactions API နဲ့ ဗမာအသံကို transcribe လုပ်ပြီး English ကို translate လုပ်ပါတယ်။
  - `OpenAiTranscribe`: OpenAI `gpt-transcribe` ကို သုံးပြီး English ကို translate လုပ်ပါတယ်။
  - `OpenCodeTranscribe`: OpenCode inference endpoint ကို သုံးပါတယ်။
- Cloud model တွေက 16 kHz mono PCM16 WAV ကို `AudioRecord` နဲ့ recording လုပ်ပြီး အသံဖိုင် size limit နဲ့ provider fallback ကို စစ်ပါတယ်။
- API key တွေကို Android Keystore AES/GCM နဲ့ encrypt လုပ်ပြီး `CloudKeyStore` မှာ သိမ်းပါတယ်။ Key ကို log မရေးပါ။
- Gemini/OpenAI/OpenCode ရွေးထားရင် API key controls အောက်မှာ `Get a ... API key` link ပြပြီး browser နဲ့ သက်ဆိုင်ရာ key page ကို ဖွင့်ပါတယ်။
- Transcript ကို `TranscriptPostProcessor` နဲ့ whitespace ရှင်းပြီး Burmese punctuation ရှေ့က space ကို ဖယ်ပါတယ်။

## $\color{red}{\text{AI reply translation နှင့် speech}}$

- `TimelineItem.Event.isAIReply` က အောက်ပါအားလုံး မှန်မှ `true` ဖြစ်ပါတယ်။
  - ကိုယ့်စာ မဟုတ်ခြင်း (`!isMine`)
  - `inReplyTo` က `InReplyToDetails.Ready` ဖြစ်ခြင်း
  - reply ပေးထားတဲ့ ပုဂ္ဂိုလ်နဲ့ စာပို့သူ မတူခြင်း
  - reply ရဲ့ `eventContent` က `MessageContent` ဖြစ်ပြီး `type` က `TextMessageType` ဖြစ်ခြင်း
  - reply body ကို trim လုပ်ပြီးနောက် `!ai` သို့မဟုတ် `!ai ` / `!ai\n` / `!ai\t` နဲ့ စခြင်း
- Timeline စ load လုပ်တဲ့အခါ ရှိပြီးသား `!ai` reply တွေကို မသိမသာ မှတ်ထားပြီး အလိုအလျောက် translate မလုပ်ပါ။ Timeline ဖွင့်ပြီး နောက်ပိုင်း အသစ်ရောက်လာတဲ့ `!ai` reply ကိုသာ auto translate + auto speak လုပ်ပါတယ်။ အလိုအလျောက်ခွင့်ပြုတဲ့ cutoff က timeline စတင်ချိန်ထက် ၂ စက္ကန့်နောက်ကျတဲ့ အချိန်ဖြစ်ပါတယ်။
- Translation queue က အစဉ်လိုက် တစ်ခုချင်း လုပ်ပါတယ်။ Same item ကို ထပ်မံ enqueue မလုပ်ပါ။ `Loading`, `Loaded`, `Failed` state တွေကို item key နဲ့ service မှာ cache လုပ်ထားပြီး timeline rebuild ရင်လည်း ပြန်ရနိုင်ပါတယ်။
- Translation provider က သိမ်းထားတဲ့ cloud key တွေကို အစဉ်လိုက် စမ်းပါတယ်။ Key မရှိရင် သို့မဟုတ် fail ရင် item အောက်မှာ error နဲ့ `Retry translation` ကို ပြပါတယ်။
- Translation request တစ်ခုတည်းနဲ့ full Burmese translation နဲ့ TTS အတွက် concise ဗမာ/English summary တို့ကို tag format နဲ့ ထုတ်ပြီး `AiReplyTranslationParser` က ခွဲပါတယ်။ Tag မပါရင် first paragraph extractive summary ကို speech အတွက်သုံးပါတယ်။
- `Loaded` ဖြစ်ရင် divider အောက်မှာ `Burmese translation` ခေါင်းစဉ်၊ ဗမာဘာသာပြန်စာသား၊ `Read aloud` / `Stop reading` button ကို ပြပါတယ်။ Chat မှာ full translation ကို ပြထားပြီး `Read aloud` က summary ကိုသာ ဖတ်ပါတယ်။
- Gemini TTS ကို `gemini-3.8-flash-tts` နဲ့ `Kore` voice သုံးပါတယ်။ Gemini key မရှိရင် သို့မဟုတ် TTS/playback fail ရင် Android `TextToSpeech` `en-US` voice နဲ့ English summary ကို ဖတ်ပြီး fallback notice ပြပါတယ်။ Fallback text မရှိရင် voice unavailable error ပြပါတယ်။
- Speech queue က item key တစ်ခုတည်းကို queue ထဲမှာ တစ်ကြိမ်သာ ထားပြီး chunk တွေကို အစဉ်လိုက် ဖတ်ပါတယ်။ `Stop reading` ကို နှိပ်ရင် queue နဲ့ playback ကို ရပ်ပါတယ်။
- စာပို့သူနဲ့ စာသားကို UI bubble ထဲမှာ ထည့်ထားပြီး `features:messages/impl` က `features:burmeseasr:api` ကို သာ dependency ယူထားပါတယ်။ Service implementation က `features:burmeseasr:impl` မှာ ရှိပါတယ်။

## $\color{cyan}{\text{ဖိုင်တည်နေရာများ}}$

- `features/burmeseasr/api/src/main/kotlin/io/element/android/features/burmeseasr/api/BurmeseAsrModels.kt`: ASR state, model, event နဲ့ presenter interface
- `features/burmeseasr/api/src/main/kotlin/io/element/android/features/burmeseasr/api/BurmeseAsrSheet.kt`: Voice Input bottom sheet UI
- `features/burmeseasr/api/src/main/kotlin/io/element/android/features/burmeseasr/api/BurmeseAiReply.kt`: translation state, notice နဲ့ service interface
- `features/burmeseasr/impl/src/main/kotlin/io/element/android/features/burmeseasr/impl/DefaultBurmeseAsrPresenter.kt`: recording, cloud key, model flow
- `features/burmeseasr/impl/src/main/kotlin/io/element/android/features/burmeseasr/impl/DefaultBurmeseAiReplyService.kt`: translation queue, Gemini TTS, Android TTS fallback, speech queue
- `features/burmeseasr/impl/src/main/kotlin/io/element/android/features/burmeseasr/impl/BurmeseTranslationService.kt`: provider fallback translation နှင့် speech summary request
- `features/burmeseasr/impl/src/main/kotlin/io/element/android/features/burmeseasr/impl/AiReplyTranslationParser.kt`: tagged translation/summary parsing နှင့် extractive summary fallback
- `features/messages/impl/src/main/kotlin/io/element/android/features/messages/impl/timeline/model/TimelineItem.kt`: `isAIReply` detection
- `features/messages/impl/src/main/kotlin/io/element/android/features/messages/impl/timeline/TimelinePresenter.kt`: auto translation scheduling နဲ့ event handling
- `features/messages/impl/src/main/kotlin/io/element/android/features/messages/impl/timeline/components/event/TimelineItemTextView.kt`: `!ai` reply section UI

## $\color{cyan}{\text{Build နှင့် စမ်းသပ်ခြင်း}}$

Docker builder image ကို အသုံးပြုပြီး compile/test လုပ်ပါ။ Gradle build ကို တစ်ချိန်တည်း နှစ်ခု မလုပ်ပါနဲ့။

```bash
cd ~/Desktop/Git/matrix/element-x-android
docker run --rm --network host --user "$(id -u):$(id -g)" \
  -e HOME=/home/mr_robot \
  -e GRADLE_USER_HOME=/home/mr_robot/Desktop/Git/element-x-android/.docker/dl/gradle-home \
  -e GRADLE_TASK=":features:burmeseasr:impl:testDebugUnitTest :features:messages:impl:compileDebugKotlin :features:messages:impl:compileDebugUnitTestKotlin :app:compileGplayDebugKotlin" \
  -v /home/mr_robot/Desktop/Git/matrix/element-x-android:/home/mr_robot/Desktop/Git/element-x-android \
  -v /home/mr_robot/Desktop/Git/matrix/.git/modules:/home/mr_robot/Desktop/Git/.git/modules:ro \
  -w /home/mr_robot/Desktop/Git/element-x-android \
  romrobotics/element-x-android_builder:android \
  bash -lc 'bash .docker/build_app_android_37.sh'
```

Messages timeline test ကို သီးသန့် run လုပ်ရန်:

```bash
cd ~/Desktop/Git/matrix/element-x-android
docker run --rm --network host --user "$(id -u):$(id -g)" \
  -e HOME=/home/mr_robot \
  -e GRADLE_USER_HOME=/home/mr_robot/Desktop/Git/element-x-android/.docker/dl/gradle-home \
  -e GRADLE_TASK=":features:messages:impl:testDebugUnitTest --tests io.element.android.features.messages.impl.timeline.model.TimelineItemAiReplyTest --tests io.element.android.features.messages.impl.timeline.TimelinePresenterTest" \
  -v /home/mr_robot/Desktop/Git/matrix/element-x-android:/home/mr_robot/Desktop/Git/element-x-android \
  -v /home/mr_robot/Desktop/Git/matrix/.git/modules:/home/mr_robot/Desktop/Git/.git/modules:ro \
  -w /home/mr_robot/Desktop/Git/element-x-android \
  romrobotics/element-x-android_builder:android \
  bash -lc 'bash .docker/build_app_android_37.sh'
```

APK build လုပ်ရန်:

```bash
cd ~/Desktop/Git/matrix/element-x-android
docker run --rm --network host --user "$(id -u):$(id -g)" \
  -e HOME=/home/mr_robot \
  -e GRADLE_USER_HOME=/home/mr_robot/Desktop/Git/element-x-android/.docker/dl/gradle-home \
  -e STORE_FLAVOR=gplay \
  -e BUILD_TYPE=debug \
  -v /home/mr_robot/Desktop/Git/matrix/element-x-android:/home/mr_robot/Desktop/Git/element-x-android \
  -v /home/mr_robot/Desktop/Git/matrix/.git/modules:/home/mr_robot/Desktop/Git/.git/modules:ro \
  -w /home/mr_robot/Desktop/Git/element-x-android \
  romrobotics/element-x-android_builder:android \
  bash -lc 'bash .docker/build_app_android_37.sh'
```

Output APK များကို `build/android/` မှာ ရှိပါတယ်။

## $\color{orange}{\text{စမ်းသပ်ရန် လိုအပ်သေးသည့်အချက်များ}}$

- Physical Android device သို့မဟုတ် emulator ပေါ်မှာ `SpeechRecognizer` on-device/offline English ASR ကို စမ်းသပ်ရန် လိုပါသေးတယ်။
- Live cloud API key နဲ့ Gemini/OpenAI/OpenCode transcription, translation နဲ့ TTS playback ကို စမ်းသပ်ရန် လိုပါသေးတယ်။
- Live `!ai` bot reply နဲ့ auto translate, auto speak, manual retry, stop reading flow ကို စမ်းသပ်ရန် လိုပါသေးတယ်။
- Linux host ပေါ်မှာ Docker compile နဲ့ unit test များသာ စစ်ဆေးနိုင်ခဲ့ပါတယ်။ Device/audio playback ကို မစမ်းသပ်ရသေးပါ။

References:
- [md_lists.md](../md_lists.md)
- [dependencies.yaml](../dependencies.yaml)
- [build-matrix.yaml](../build-matrix.yaml)
- [iOS ASR model/flow စာရွက်](../../apple/03_asr_models_and_flow.md)
- [BurmeseAiReply.kt](../features/burmeseasr/api/src/main/kotlin/io/element/android/features/burmeseasr/api/BurmeseAiReply.kt)
- [DefaultBurmeseAiReplyService.kt](../features/burmeseasr/impl/src/main/kotlin/io/element/android/features/burmeseasr/impl/DefaultBurmeseAiReplyService.kt)
- [TimelinePresenter.kt](../features/messages/impl/src/main/kotlin/io/element/android/features/messages/impl/timeline/TimelinePresenter.kt)
- [TimelineItemTextView.kt](../features/messages/impl/src/main/kotlin/io/element/android/features/messages/impl/timeline/components/event/TimelineItemTextView.kt)
