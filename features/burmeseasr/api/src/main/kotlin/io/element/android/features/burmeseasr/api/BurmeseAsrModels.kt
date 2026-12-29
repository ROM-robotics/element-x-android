/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.burmeseasr.api

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.permissions.api.PermissionsState

@Immutable
enum class BurmeseAsrModel(
    val storageKey: String,
    val isCloud: Boolean,
    @StringRes val titleRes: Int,
    @StringRes val detailRes: Int,
) {
    AndroidSpeech(
        storageKey = "androidSpeech",
        isCloud = false,
        titleRes = R.string.burmese_asr_model_android_title,
        detailRes = R.string.burmese_asr_model_android_detail,
    ),
    GeminiTranscribe(
        storageKey = "geminiTranscribe",
        isCloud = true,
        titleRes = R.string.burmese_asr_model_gemini_title,
        detailRes = R.string.burmese_asr_model_gemini_detail,
    ),
    OpenAiTranscribe(
        storageKey = "openAiTranscribe",
        isCloud = true,
        titleRes = R.string.burmese_asr_model_openai_title,
        detailRes = R.string.burmese_asr_model_openai_detail,
    ),
    OpenCodeTranscribe(
        storageKey = "openCodeTranscribe",
        isCloud = true,
        titleRes = R.string.burmese_asr_model_opencode_title,
        detailRes = R.string.burmese_asr_model_opencode_detail,
    ),
    ;

    companion object {
        fun fromStorageKey(key: String?): BurmeseAsrModel {
            return entries.firstOrNull { it.storageKey == key } ?: AndroidSpeech
        }
    }
}

sealed interface BurmeseAsrStatus {
    data object Idle : BurmeseAsrStatus
    data object RequestingPermission : BurmeseAsrStatus
    data object Recording : BurmeseAsrStatus
    data object Transcribing : BurmeseAsrStatus
    data object Translating : BurmeseAsrStatus
    data class Preview(val transcript: String) : BurmeseAsrStatus
    data class Error(val message: String) : BurmeseAsrStatus
}

sealed interface BurmeseAsrEvent {
    data class SelectModel(val model: BurmeseAsrModel) : BurmeseAsrEvent
    data class SaveApiKey(val model: BurmeseAsrModel, val key: String) : BurmeseAsrEvent
    data class RemoveApiKey(val model: BurmeseAsrModel) : BurmeseAsrEvent
    data object ToggleRecording : BurmeseAsrEvent
    data object Cancel : BurmeseAsrEvent
    data object Reset : BurmeseAsrEvent
    data object ClearApiKeyMessage : BurmeseAsrEvent
}

@Immutable
data class BurmeseAsrState(
    val selectedModel: BurmeseAsrModel,
    val status: BurmeseAsrStatus,
    val configuredCloudModels: Set<BurmeseAsrModel>,
    val waveformSamples: List<Float>,
    val apiKeyMessage: String?,
    val permissionsState: PermissionsState,
    val eventSink: (BurmeseAsrEvent) -> Unit,
) {
    val isRecording: Boolean get() = status is BurmeseAsrStatus.Recording

    val isBusy: Boolean
        get() = status is BurmeseAsrStatus.RequestingPermission ||
            status is BurmeseAsrStatus.Transcribing ||
            status is BurmeseAsrStatus.Translating

    val canRecord: Boolean
        get() = when {
            isRecording -> true
            isBusy -> false
            selectedModel.isCloud -> selectedModel in configuredCloudModels
            else -> true
        }

    fun hasApiKey(model: BurmeseAsrModel): Boolean = model in configuredCloudModels
}

interface BurmeseAsrPresenter : Presenter<BurmeseAsrState>
