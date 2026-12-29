/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.burmeseasr.impl

import android.content.Context
import io.element.android.features.burmeseasr.api.R

internal fun Context.burmeseAsrErrorMessage(error: Throwable): String = when (error) {
    is BurmeseAsrException.ApiKeyMissing -> getString(
        R.string.burmese_asr_error_cloud_api_key_missing,
        error.provider.displayName,
    )
    is BurmeseAsrException.RequestFailed -> if (error.detail == "network error") {
        getString(R.string.burmese_asr_error_network, error.provider.displayName)
    } else {
        getString(R.string.burmese_asr_error_cloud_request_failed, error.provider.displayName, error.detail)
    }
    is BurmeseAsrException.AudioTooLarge -> getString(
        R.string.burmese_asr_error_audio_too_large_provider,
        error.provider.displayName,
    )
    is BurmeseAsrException.TranslationFailed -> getString(
        R.string.burmese_asr_error_translation_failed,
        error.detail,
    )
    is BurmeseAsrException.InvalidResponse -> getString(
        R.string.burmese_asr_error_invalid_response,
        error.provider.displayName,
    )
    is BurmeseAsrException.NoTranscriptInResponse -> getString(
        R.string.burmese_asr_error_no_transcript_in_response,
        error.provider.displayName,
    )
    BurmeseAsrException.EmptyRecording -> getString(R.string.burmese_asr_error_empty_recording)
    BurmeseAsrException.NoTranscript -> getString(R.string.burmese_asr_error_no_transcript)
    BurmeseAsrException.EmptyTranslation -> getString(R.string.burmese_asr_error_empty_translation)
    BurmeseAsrException.RecognizerUnavailable -> getString(R.string.burmese_asr_error_recognizer_unavailable)
    BurmeseAsrException.OnDeviceUnsupported -> getString(R.string.burmese_asr_error_on_device_unsupported)
    BurmeseAsrException.SpeechFailed -> getString(R.string.burmese_asr_error_speech_failed)
    BurmeseAsrException.Cancelled -> getString(R.string.burmese_asr_error_cancelled)
    is BurmeseAsrException.Underlying -> error.detail
    else -> error.message ?: getString(R.string.burmese_asr_error_speech_failed)
}

enum class CloudProvider(val displayName: String) {
    Gemini("Gemini"),
    OpenAI("OpenAI"),
    OpenCode("OpenCode"),
}

sealed class BurmeseAsrException(message: String? = null) : Exception(message) {
    data class ApiKeyMissing(val provider: CloudProvider) : BurmeseAsrException()
    data class RequestFailed(val provider: CloudProvider, val detail: String) : BurmeseAsrException(detail)
    data class AudioTooLarge(val provider: CloudProvider) : BurmeseAsrException()
    data class TranslationFailed(val detail: String) : BurmeseAsrException(detail)
    data class InvalidResponse(val provider: CloudProvider) : BurmeseAsrException()
    data class NoTranscriptInResponse(val provider: CloudProvider) : BurmeseAsrException()
    data object EmptyRecording : BurmeseAsrException()
    data object NoTranscript : BurmeseAsrException()
    data object EmptyTranslation : BurmeseAsrException()
    data object RecognizerUnavailable : BurmeseAsrException()
    data object OnDeviceUnsupported : BurmeseAsrException()
    data object SpeechFailed : BurmeseAsrException()
    data object Cancelled : BurmeseAsrException()
    data class Underlying(val detail: String) : BurmeseAsrException(detail)
}

internal class ProviderRequestFailure(
    val statusCode: Int,
    override val message: String,
) : Exception(message) {
    val isModelUnavailable: Boolean
        get() {
            if (statusCode == 404 || statusCode == 410) return true
            val lowercased = message.lowercase()
            val markers = listOf(
                "no longer available",
                "not found",
                "deprecated",
                "update your code",
                "unsupported model",
                "model_not_found",
                "unknown model",
                "not supported",
            )
            return markers.any { lowercased.contains(it) }
        }
}

internal object TranslationPrompt {
    const val TRANSLATE_TO_ENGLISH =
        "You translate Burmese (and mixed Burmese-English) speech transcripts into clear, natural English for a chat message. " +
            "Translate all Burmese text into English. Keep names, technical terms, shell commands, code, URLs, numbers, and punctuation intact. " +
            "Do not answer, summarize, explain, or add commentary. Return only the English translation."

    const val TRANSLATE_TO_BURMESE =
        "You translate English (and mixed English-Burmese) chat replies, including technical explanations and command output, " +
            "into clear, natural Burmese. Translate all English prose into Burmese. " +
            "Keep code blocks, inline code, shell commands, file paths, URLs, numbers, Markdown structure, and technical identifiers unchanged. " +
            "Do not answer, summarize, explain, or add commentary. Return only the Burmese translation."

    const val TRANSLATE_AI_REPLY =
        "You prepare an AI chat reply for a Burmese-speaking user. Do all three tasks:\n" +
            "1. Translate the entire reply into clear, natural Burmese. Translate all English prose into Burmese. " +
            "Keep code blocks, inline code, shell commands, file paths, URLs, numbers, Markdown structure, and technical identifiers unchanged. " +
            "Do not answer, explain, or add commentary in the translation.\n" +
            "2. Write a concise Burmese spoken summary of the reply for text-to-speech, at most 3 short sentences. " +
            "Focus on the main point, result, or next action. Use natural spoken Burmese. " +
            "Do not include code, commands, file paths, URLs, Markdown, or bullet lists.\n" +
            "3. Write the same concise summary in natural spoken English, at most 3 short sentences, for fallback speech. " +
            "Do not include code, commands, file paths, URLs, Markdown, or bullet lists.\n" +
            "Return only the three sections in this exact format with no extra text or code fences:\n" +
            "<translation>\n...\n</translation>\n<summary>\n...\n</summary>\n<english_summary>\n...\n</english_summary>"
}
