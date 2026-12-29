/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.burmeseasr.impl

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.element.android.features.burmeseasr.api.AIReplyTranslationState
import io.element.android.features.burmeseasr.api.BurmeseAiReplyNotice
import io.element.android.features.burmeseasr.api.BurmeseAiReplyService
import io.element.android.features.burmeseasr.api.BurmeseAiReplyState
import io.element.android.features.burmeseasr.api.BurmeseAsrModel
import io.element.android.features.burmeseasr.api.R
import io.element.android.libraries.di.annotations.AppCoroutineScope
import io.element.android.libraries.di.annotations.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Translates incoming `!ai` bot replies into Burmese and reads them aloud.
 * Translation jobs and speech chunks are queued sequentially, mirroring the iOS client.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class DefaultBurmeseAiReplyService(
    @ApplicationContext private val context: Context,
    @AppCoroutineScope private val appCoroutineScope: CoroutineScope,
    private val keyStore: CloudKeyStore,
    private val translationService: BurmeseTranslationService,
) : BurmeseAiReplyService {
    private val speechSynthesizer = GeminiTextToSpeechEngine()

    private val _state = MutableStateFlow(BurmeseAiReplyState())
    override val state: StateFlow<BurmeseAiReplyState> = _state.asStateFlow()

    private val _notices = MutableSharedFlow<BurmeseAiReplyNotice>(extraBufferCapacity = 8)
    override val notices: SharedFlow<BurmeseAiReplyNotice> = _notices.asSharedFlow()

    private data class TranslationWork(
        val itemKey: String,
        val text: String,
        val autoSpeak: Boolean,
    )

    private data class SpeechQueueItem(
        val key: String,
        val text: String,
        val fallbackText: String,
    )

    private val translationQueue = ArrayDeque<TranslationWork>()
    private val speechSummaries = mutableMapOf<String, AiReplyTranslation>()
    private var translationLoopActive = false

    private val speechQueue = ArrayDeque<SpeechQueueItem>()
    private var speechLoopActive = false
    private var activeSpeech: SpeechQueueItem? = null
    private var speechJob: Job? = null
    private var speechGeneration = 0L
    private var mediaPlayer: MediaPlayer? = null
    private var textToSpeech: TextToSpeech? = null

    override fun translate(itemKey: String, text: String, autoSpeak: Boolean) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        val currentState = _state.value.translations[itemKey] ?: AIReplyTranslationState.Idle
        when (currentState) {
            AIReplyTranslationState.Loading -> return
            is AIReplyTranslationState.Loaded -> {
                if (autoSpeak) {
                    val summary = speechSummaryFor(itemKey, currentState.translation, trimmed)
                    speak(
                        text = summary.burmeseSummary,
                        key = itemKey,
                        fallbackText = summary.englishSummary,
                        interruptCurrent = false,
                    )
                }
                return
            }
            AIReplyTranslationState.Idle,
            is AIReplyTranslationState.Failed -> {
                speechSummaries.remove(itemKey)
                updateTranslation(itemKey, AIReplyTranslationState.Loading)
            }
        }

        if (translationQueue.any { it.itemKey == itemKey }) return
        translationQueue.add(
            TranslationWork(
                itemKey = itemKey,
                text = trimmed,
                autoSpeak = autoSpeak,
            )
        )
        processTranslationQueueIfNeeded()
    }

    override fun toggleSpeech(itemKey: String, translation: String, fallbackText: String) {
        if (_state.value.speakingItemKey == itemKey) {
            stopSpeech()
            return
        }
        val summary = speechSummaryFor(itemKey, translation, fallbackText)
        speak(
            text = summary.burmeseSummary,
            key = itemKey,
            fallbackText = summary.englishSummary,
            interruptCurrent = true,
        )
    }

    override fun stopSpeech() {
        speechGeneration += 1
        speechQueue.clear()
        activeSpeech = null
        speechLoopActive = false
        speechJob?.cancel()
        speechJob = null
        stopPlayback()
        updateSpeakingKey(null)
    }

    private fun processTranslationQueueIfNeeded() {
        if (translationLoopActive || translationQueue.isEmpty()) return
        translationLoopActive = true
        appCoroutineScope.launch {
            try {
                while (true) {
                    val work = translationQueue.removeFirstOrNull() ?: break
                    val result = try {
                        val translated = translationService.translateAiReply(work.text)
                        speechSummaries[work.itemKey] = translated
                        AIReplyTranslationState.Loaded(translated.translation)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (throwable: Throwable) {
                        speechSummaries.remove(work.itemKey)
                        Timber.w(throwable, "Failed to translate !ai reply")
                        AIReplyTranslationState.Failed(context.burmeseAsrErrorMessage(throwable))
                    }

                    updateTranslation(work.itemKey, result)
                    if (work.autoSpeak && result is AIReplyTranslationState.Loaded) {
                        val summary = speechSummaryFor(work.itemKey, result.translation, work.text)
                        speak(
                            text = summary.burmeseSummary,
                            key = work.itemKey,
                            fallbackText = summary.englishSummary,
                            interruptCurrent = false,
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                // If the app scope is cancelled there is nothing left to notify.
                throw cancelled
            } finally {
                translationLoopActive = false
            }
        }
    }

    private fun speechSummaryFor(itemKey: String, translation: String, sourceText: String): AiReplyTranslation {
        return speechSummaries[itemKey] ?: AiReplyTranslationParser.fallback(translation, sourceText)
    }

    private fun speak(
        text: String,
        key: String,
        fallbackText: String,
        interruptCurrent: Boolean = false,
    ) {
        val trimmedText = text.trim()
        if (trimmedText.isEmpty()) return

        if (interruptCurrent) {
            stopSpeech()
        }

        speechQueue.removeAll { it.key == key }
        speechQueue.add(
            SpeechQueueItem(
                key = key,
                text = trimmedText,
                fallbackText = fallbackText.trim(),
            )
        )
        startNextSpeechIfNeeded()
    }

    private fun startNextSpeechIfNeeded() {
        if (speechLoopActive || speechQueue.isEmpty()) return
        speechLoopActive = true
        val generation = speechGeneration
        speechJob = appCoroutineScope.launch {
            try {
                while (generation == speechGeneration) {
                    val item = speechQueue.removeFirstOrNull() ?: break
                    activeSpeech = item
                    updateSpeakingKey(item.key)

                    val errorMessageRes = try {
                        speakCloudOrFallback(item)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (throwable: Throwable) {
                        Timber.w(throwable, "Failed to read !ai reply aloud")
                        R.string.burmese_asr_error_speech_failed
                    }

                    if (generation != speechGeneration) break
                    activeSpeech = null
                    updateSpeakingKey(null)
                    if (errorMessageRes != null) {
                        emitNotice(errorMessageRes, isError = true)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                if (generation == speechGeneration) {
                    activeSpeech = null
                    speechLoopActive = false
                    updateSpeakingKey(null)
                }
            }
        }
    }

    private suspend fun speakCloudOrFallback(item: SpeechQueueItem): Int? {
        val geminiKey = keyStore.load(BurmeseAsrModel.GeminiTranscribe).trim()
        if (geminiKey.isNotEmpty()) {
            try {
                val audioData = speechSynthesizer.synthesizeBurmese(item.text, geminiKey)
                playWav(audioData)
                return null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (throwable: Throwable) {
                Timber.w(throwable, "Gemini TTS failed for !ai reply, using device voice")
            }
        }

        if (item.fallbackText.isEmpty()) {
            return R.string.burmese_asr_error_burmese_voice_unavailable
        }

        emitNotice(R.string.burmese_asr_reply_fallback_voice, isError = false)
        return try {
            speakWithAndroidVoice(item.fallbackText)
            null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (throwable: Throwable) {
            Timber.w(throwable, "Android TTS failed for !ai reply")
            R.string.burmese_asr_error_speech_failed
        }
    }

    private suspend fun playWav(data: ByteArray) {
        var file: File? = null
        try {
            file = withContext(Dispatchers.IO) {
                File.createTempFile("burmese_tts_", ".wav", context.cacheDir).apply {
                    writeBytes(data)
                }
            }
            val path = file.absolutePath
            suspendCancellableCoroutine<Unit> { continuation ->
                val player = MediaPlayer()
                mediaPlayer = player
                var completed = false

                fun release(result: Result<Unit>? = null) {
                    if (mediaPlayer === player) mediaPlayer = null
                    ignoreException { player.release() }
                    if (result != null && !completed) {
                        completed = true
                        result.onSuccess {
                            if (continuation.isActive) continuation.resume(Unit)
                        }.onFailure {
                            if (continuation.isActive) continuation.resumeWithException(it)
                        }
                    }
                }

                continuation.invokeOnCancellation {
                    ignoreException { player.stop() }
                    release()
                }

                try {
                    player.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .build()
                    )
                    player.setDataSource(path)
                    player.setOnPreparedListener {
                        if (!continuation.isActive) {
                            release()
                            return@setOnPreparedListener
                        }
                        try {
                            player.start()
                        } catch (throwable: Throwable) {
                            release(Result.failure(throwable))
                        }
                    }
                    player.setOnCompletionListener {
                        release(Result.success(Unit))
                    }
                    player.setOnErrorListener { _, what, extra ->
                        release(Result.failure(IllegalStateException("MediaPlayer error $what/$extra")))
                        true
                    }
                    player.prepareAsync()
                } catch (throwable: Throwable) {
                    release(Result.failure(throwable))
                }
            }
        } finally {
            val fileToDelete = file
            if (fileToDelete != null) {
                withContext(Dispatchers.IO) {
                    ignoreException { fileToDelete.delete() }
                }
            }
        }
    }

    private suspend fun speakWithAndroidVoice(text: String) {
        suspendCancellableCoroutine<Unit> { continuation ->
            var tts: TextToSpeech? = null
            var finished = false
            var pendingInitStatus: Int? = null

            fun release(stop: Boolean) {
                val instance = tts ?: return
                tts = null
                if (textToSpeech === instance) textToSpeech = null
                if (stop) {
                    ignoreException { instance.stop() }
                }
                ignoreException { instance.shutdown() }
            }

            fun complete(result: Result<Unit>) {
                if (finished) return
                finished = true
                release(stop = false)
                if (!continuation.isActive) return
                result.onSuccess {
                    continuation.resume(Unit)
                }.onFailure {
                    continuation.resumeWithException(it)
                }
            }

            val utteranceKey = "burmese_ai_reply_${System.nanoTime()}"

            fun handleInit(status: Int) {
                val instance = tts
                if (finished) {
                    release(stop = true)
                    return
                }
                if (instance == null) {
                    pendingInitStatus = status
                    return
                }
                if (status != TextToSpeech.SUCCESS) {
                    complete(Result.failure(IllegalStateException("TextToSpeech init failed: $status")))
                    return
                }
                val languageResult = instance.setLanguage(Locale.US)
                if (languageResult == TextToSpeech.LANG_MISSING_DATA || languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    complete(Result.failure(IllegalStateException("en-US voice unavailable")))
                    return
                }
                instance.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit

                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == utteranceKey) {
                            complete(Result.success(Unit))
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (utteranceId == utteranceKey) {
                            complete(Result.failure(IllegalStateException("TextToSpeech utterance failed")))
                        }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        if (utteranceId == utteranceKey) {
                            complete(Result.failure(IllegalStateException("TextToSpeech error $errorCode")))
                        }
                    }
                })
                val speakResult = instance.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceKey)
                if (speakResult != TextToSpeech.SUCCESS) {
                    complete(Result.failure(IllegalStateException("TextToSpeech speak failed: $speakResult")))
                }
            }

            val created = TextToSpeech(context) { status ->
                handleInit(status)
            }
            tts = created
            textToSpeech = created
            pendingInitStatus?.let { status ->
                pendingInitStatus = null
                handleInit(status)
            }

            continuation.invokeOnCancellation {
                finished = true
                release(stop = true)
            }
        }
    }

    private fun stopPlayback() {
        val player = mediaPlayer
        mediaPlayer = null
        if (player != null) {
            ignoreException { player.stop() }
            ignoreException { player.release() }
        }
        val currentTts = textToSpeech
        textToSpeech = null
        if (currentTts != null) {
            ignoreException { currentTts.stop() }
            ignoreException { currentTts.shutdown() }
        }
    }

    private fun updateTranslation(itemKey: String, translationState: AIReplyTranslationState) {
        _state.update { current ->
            current.copy(translations = current.translations + (itemKey to translationState))
        }
    }

    private fun updateSpeakingKey(key: String?) {
        _state.update { current ->
            if (current.speakingItemKey == key) current else current.copy(speakingItemKey = key)
        }
    }

    private fun emitNotice(messageRes: Int, isError: Boolean) {
        _notices.tryEmit(BurmeseAiReplyNotice(messageRes = messageRes, isError = isError))
    }
}

private fun ignoreException(block: () -> Unit) {
    try {
        block()
    } catch (_: Throwable) {
        // Best effort cleanup or release.
    }
}
