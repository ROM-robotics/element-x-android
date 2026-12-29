/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.burmeseasr.impl

import android.Manifest
import android.content.Context
import android.speech.SpeechRecognizer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.element.android.features.burmeseasr.api.BurmeseAsrEvent
import io.element.android.features.burmeseasr.api.BurmeseAsrModel
import io.element.android.features.burmeseasr.api.BurmeseAsrPresenter
import io.element.android.features.burmeseasr.api.BurmeseAsrState
import io.element.android.features.burmeseasr.api.BurmeseAsrStatus
import io.element.android.features.burmeseasr.api.R
import io.element.android.libraries.di.annotations.ApplicationContext
import io.element.android.libraries.permissions.api.PermissionsEvent
import io.element.android.libraries.permissions.api.PermissionsPresenter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class DefaultBurmeseAsrPresenter(
    @ApplicationContext private val context: Context,
    private val keyStore: CloudKeyStore,
    permissionsPresenterFactory: PermissionsPresenter.Factory,
) : BurmeseAsrPresenter {
    private val permissionsPresenter = permissionsPresenterFactory.create(Manifest.permission.RECORD_AUDIO)
    private val recorder = BurmeseAudioRecorder(context)
    private val speechEngine = AndroidSpeechEngine(context)
    private val geminiEngine = GeminiEngine()
    private val openAiEngine = OpenAiTranscriptionEngine(CloudProvider.OpenAI)
    private val openCodeEngine = OpenAiTranscriptionEngine(CloudProvider.OpenCode)

    @Composable
    override fun present(): BurmeseAsrState {
        val coroutineScope = rememberCoroutineScope()
        val permissionState = permissionsPresenter.present()

        var selectedModel by remember { mutableStateOf(keyStore.selectedModel()) }
        var configuredModels by remember { mutableStateOf(keyStore.configuredModels()) }
        var status by remember { mutableStateOf<BurmeseAsrStatus>(BurmeseAsrStatus.Idle) }
        var waveformSamples by remember { mutableStateOf<List<Float>>(emptyList()) }
        var apiKeyMessage by remember { mutableStateOf<String?>(null) }
        var pendingStart by remember { mutableStateOf(false) }
        var activeJob by remember { mutableStateOf<Job?>(null) }

        fun string(resId: Int, vararg args: Any): String = context.getString(resId, *args)

        fun providerFor(model: BurmeseAsrModel): CloudProvider = when (model) {
            BurmeseAsrModel.GeminiTranscribe -> CloudProvider.Gemini
            BurmeseAsrModel.OpenAiTranscribe -> CloudProvider.OpenAI
            BurmeseAsrModel.OpenCodeTranscribe -> CloudProvider.OpenCode
            BurmeseAsrModel.AndroidSpeech -> CloudProvider.Gemini
        }

        fun errorMessage(error: Throwable): String = context.burmeseAsrErrorMessage(error)

        fun speechErrorMessage(code: Int): String = when (code) {
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                string(R.string.burmese_asr_error_microphone_permission_denied)
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                string(R.string.burmese_asr_error_no_transcript)
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
            SpeechRecognizer.ERROR_SERVER,
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED ->
                string(R.string.burmese_asr_error_network, "Android Speech")
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                string(R.string.burmese_asr_error_language_unavailable)
            else -> string(R.string.burmese_asr_error_speech_failed)
        }

        fun cancelWork() {
            val job = activeJob
            activeJob = null
            recorder.stopCapture()
            speechEngine.release()
            coroutineScope.launch {
                job?.cancel()
                job?.join()
                recorder.deleteFile()
                waveformSamples = emptyList()
                pendingStart = false
                status = BurmeseAsrStatus.Idle
            }
        }

        fun startRecording() {
            val model = selectedModel
            waveformSamples = emptyList()
            if (model == BurmeseAsrModel.AndroidSpeech) {
                status = BurmeseAsrStatus.Recording
                val started = speechEngine.start(
                    localeTag = "en-US",
                    onPartial = {},
                    onLevel = { level ->
                        coroutineScope.launch {
                            waveformSamples = (waveformSamples + level).takeLast(WAVEFORM_BAR_COUNT)
                        }
                    },
                    onResult = { transcript ->
                        speechEngine.release()
                        waveformSamples = emptyList()
                        val cleaned = TranscriptPostProcessor.clean(transcript)
                        status = if (cleaned.isBlank()) {
                            BurmeseAsrStatus.Error(string(R.string.burmese_asr_error_no_transcript))
                        } else {
                            BurmeseAsrStatus.Preview(cleaned)
                        }
                    },
                    onError = { code ->
                        speechEngine.release()
                        waveformSamples = emptyList()
                        status = BurmeseAsrStatus.Error(speechErrorMessage(code))
                    },
                )
                if (!started) {
                    waveformSamples = emptyList()
                    status = BurmeseAsrStatus.Error(string(R.string.burmese_asr_error_recognizer_unavailable))
                }
                return
            }

            val apiKey = keyStore.load(model)
            if (apiKey.isBlank()) {
                status = BurmeseAsrStatus.Error(
                    string(R.string.burmese_asr_error_cloud_api_key_missing, providerFor(model).displayName)
                )
                return
            }
            try {
                recorder.start()
                status = BurmeseAsrStatus.Recording
                activeJob = coroutineScope.launch {
                    recorder.captureLoop { level ->
                        coroutineScope.launch {
                            waveformSamples = (waveformSamples + level).takeLast(WAVEFORM_BAR_COUNT)
                        }
                    }
                }
            } catch (throwable: Throwable) {
                Timber.e(throwable, "Unable to start Burmese ASR recording")
                recorder.deleteFile()
                waveformSamples = emptyList()
                val message = if (throwable is BurmeseAsrException) {
                    errorMessage(throwable)
                } else {
                    string(R.string.burmese_asr_error_recording_start_failed)
                }
                status = BurmeseAsrStatus.Error(message)
            }
        }

        suspend fun transcribeAndTranslate(file: File, model: BurmeseAsrModel) {
            status = BurmeseAsrStatus.Transcribing
            waveformSamples = emptyList()
            val apiKey = keyStore.load(model)
            try {
                val audio = withContext(Dispatchers.IO) { file.readBytes() }
                if (audio.isEmpty()) throw BurmeseAsrException.EmptyRecording
                val transcriptRaw = when (model) {
                    BurmeseAsrModel.GeminiTranscribe -> geminiEngine.transcribe(apiKey, audio)
                    BurmeseAsrModel.OpenAiTranscribe -> openAiEngine.transcribe(apiKey, audio)
                    BurmeseAsrModel.OpenCodeTranscribe -> openCodeEngine.transcribe(apiKey, audio)
                    BurmeseAsrModel.AndroidSpeech -> throw BurmeseAsrException.RecognizerUnavailable
                }
                val transcript = TranscriptPostProcessor.clean(transcriptRaw)
                if (transcript.isBlank()) throw BurmeseAsrException.NoTranscript

                status = BurmeseAsrStatus.Translating
                val translatedRaw = when (model) {
                    BurmeseAsrModel.GeminiTranscribe -> geminiEngine.translateToEnglish(apiKey, transcript)
                    BurmeseAsrModel.OpenAiTranscribe -> openAiEngine.translateToEnglish(apiKey, transcript)
                    BurmeseAsrModel.OpenCodeTranscribe -> openCodeEngine.translateToEnglish(apiKey, transcript)
                    BurmeseAsrModel.AndroidSpeech -> transcript
                }
                val translated = TranscriptPostProcessor.clean(translatedRaw)
                if (translated.isBlank()) throw BurmeseAsrException.EmptyTranslation
                status = BurmeseAsrStatus.Preview(translated)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (throwable: Throwable) {
                Timber.e(throwable, "Burmese ASR transcription failed")
                status = BurmeseAsrStatus.Error(errorMessage(throwable))
            } finally {
                file.delete()
                waveformSamples = emptyList()
            }
        }

        fun stopRecording() {
            if (selectedModel == BurmeseAsrModel.AndroidSpeech) {
                status = BurmeseAsrStatus.Transcribing
                speechEngine.stopListening()
                return
            }
            val model = selectedModel
            val captureJob = activeJob
            activeJob = coroutineScope.launch {
                recorder.stopCapture()
                captureJob?.join()
                val file = recorder.currentFile()
                if (file == null || file.length() <= WAV_HEADER_SIZE) {
                    recorder.deleteFile()
                    waveformSamples = emptyList()
                    status = BurmeseAsrStatus.Error(string(R.string.burmese_asr_error_empty_recording))
                    return@launch
                }
                transcribeAndTranslate(file, model)
            }
        }

        LaunchedEffect(permissionState.permissionGranted, permissionState.showDialog, pendingStart) {
            if (!pendingStart) return@LaunchedEffect
            when {
                permissionState.permissionGranted -> {
                    pendingStart = false
                    startRecording()
                }
                !permissionState.showDialog && permissionState.permissionAlreadyAsked -> {
                    pendingStart = false
                    status = BurmeseAsrStatus.Error(
                        string(R.string.burmese_asr_error_microphone_permission_denied)
                    )
                }
            }
        }

        DisposableEffect(Unit) {
            onDispose {
                activeJob?.cancel()
                activeJob = null
                recorder.stopCapture()
                speechEngine.release()
                recorder.deleteFile()
            }
        }

        fun handleEvent(event: BurmeseAsrEvent) {
            when (event) {
                is BurmeseAsrEvent.SelectModel -> {
                    if (status is BurmeseAsrStatus.Recording ||
                        status is BurmeseAsrStatus.Transcribing ||
                        status is BurmeseAsrStatus.Translating ||
                        status is BurmeseAsrStatus.RequestingPermission
                    ) {
                        return
                    }
                    selectedModel = event.model
                    keyStore.saveSelectedModel(event.model)
                    apiKeyMessage = null
                    status = BurmeseAsrStatus.Idle
                }
                is BurmeseAsrEvent.SaveApiKey -> {
                    val saved = keyStore.save(event.model, event.key)
                    configuredModels = keyStore.configuredModels()
                    val messageRes = if (saved) {
                        R.string.burmese_asr_key_saved_message
                    } else {
                        R.string.burmese_asr_key_save_failed
                    }
                    apiKeyMessage = string(messageRes)
                }
                is BurmeseAsrEvent.RemoveApiKey -> {
                    keyStore.delete(event.model)
                    configuredModels = keyStore.configuredModels()
                    apiKeyMessage = null
                }
                BurmeseAsrEvent.ToggleRecording -> {
                    when {
                        status is BurmeseAsrStatus.Recording -> stopRecording()
                        status is BurmeseAsrStatus.RequestingPermission ||
                            status is BurmeseAsrStatus.Transcribing ||
                            status is BurmeseAsrStatus.Translating -> Unit
                        selectedModel == BurmeseAsrModel.AndroidSpeech ||
                            selectedModel in configuredModels -> {
                            if (!permissionState.permissionGranted) {
                                pendingStart = true
                                status = BurmeseAsrStatus.RequestingPermission
                                permissionState.eventSink(PermissionsEvent.RequestPermissions)
                            } else {
                                if (status is BurmeseAsrStatus.Preview || status is BurmeseAsrStatus.Error) {
                                    status = BurmeseAsrStatus.Idle
                                }
                                startRecording()
                            }
                        }
                        else -> {
                            apiKeyMessage = string(
                                R.string.burmese_asr_error_cloud_api_key_missing,
                                providerFor(selectedModel).displayName,
                            )
                        }
                    }
                }
                BurmeseAsrEvent.Cancel,
                BurmeseAsrEvent.Reset -> cancelWork()
                BurmeseAsrEvent.ClearApiKeyMessage -> apiKeyMessage = null
            }
        }

        return BurmeseAsrState(
            selectedModel = selectedModel,
            status = status,
            configuredCloudModels = configuredModels,
            waveformSamples = waveformSamples,
            apiKeyMessage = apiKeyMessage,
            permissionsState = permissionState,
            eventSink = ::handleEvent,
        )
    }

    private companion object {
        const val WAVEFORM_BAR_COUNT = 36
        const val WAV_HEADER_SIZE = 44L
    }
}
