/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.burmeseasr.impl

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal class OpenAiTranscriptionEngine(
    val provider: CloudProvider,
) {
    init {
        require(provider == CloudProvider.OpenAI || provider == CloudProvider.OpenCode)
    }

    suspend fun transcribe(apiKey: String, audio: ByteArray): String {
        val key = requireKey(apiKey)
        if (audio.isEmpty()) throw BurmeseAsrException.EmptyRecording
        if (audio.size > MAX_AUDIO_BYTES) throw BurmeseAsrException.AudioTooLarge(provider)

        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model", MODEL_ID)
            .addFormDataPart("languages[]", LANGUAGE_CODE)
            .addFormDataPart(
                "file",
                "recording.wav",
                audio.toRequestBody(CloudHttp.audioWavMediaType),
            )
            .build()
        val request = Request.Builder()
            .url(transcriptionEndpoint())
            .header("Authorization", "Bearer $key")
            .post(body)
            .build()
        val json = try {
            CloudHttp.executeJson(request)
        } catch (failure: ProviderRequestFailure) {
            throw BurmeseAsrException.RequestFailed(provider, failure.message)
        } catch (_: java.io.IOException) {
            throw BurmeseAsrException.RequestFailed(provider, "network error")
        }
        val text = json["text"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
        if (text.isBlank()) throw BurmeseAsrException.NoTranscriptInResponse(provider)
        return text
    }

    suspend fun translateToEnglish(apiKey: String, text: String): String =
        translate(apiKey, text, TranslationPrompt.TRANSLATE_TO_ENGLISH)

    suspend fun translateToBurmese(apiKey: String, text: String): String =
        translate(apiKey, text, TranslationPrompt.TRANSLATE_TO_BURMESE)

    suspend fun translateAiReply(apiKey: String, text: String): String =
        translate(apiKey, text, TranslationPrompt.TRANSLATE_AI_REPLY)

    private suspend fun translate(apiKey: String, text: String, systemInstruction: String): String {
        val key = requireKey(apiKey)
        val trimmed = text.trim()
        if (trimmed.isEmpty()) throw BurmeseAsrException.EmptyTranslation

        var lastFailure: ProviderRequestFailure? = null
        for (modelId in translationModels()) {
            val payload = buildJsonObject {
                put("model", modelId)
                put("messages", buildJsonArray {
                    add(buildJsonObject {
                        put("role", "system")
                        put("content", systemInstruction)
                    })
                    add(buildJsonObject {
                        put("role", "user")
                        put("content", trimmed)
                    })
                })
            }
            val request = Request.Builder()
                .url(translationEndpoint())
                .header("Authorization", "Bearer $key")
                .post(payload.toString().toRequestBody(CloudHttp.jsonMediaType))
                .build()
            try {
                val response = CloudHttp.executeJson(request)
                val translated = extractMessageContent(response).trim()
                if (translated.isEmpty()) throw BurmeseAsrException.EmptyTranslation
                return translated
            } catch (failure: ProviderRequestFailure) {
                if (failure.isModelUnavailable) {
                    lastFailure = failure
                    continue
                }
                throw BurmeseAsrException.TranslationFailed(failure.message)
            } catch (_: java.io.IOException) {
                throw BurmeseAsrException.TranslationFailed("network error")
            }
        }
        throw BurmeseAsrException.TranslationFailed(lastFailure?.message ?: "invalid response")
    }

    private fun requireKey(apiKey: String): String {
        val key = apiKey.trim()
        if (key.isEmpty()) throw BurmeseAsrException.ApiKeyMissing(provider)
        return key
    }

    private fun extractMessageContent(json: JsonObject): String {
        val choices = json["choices"] as? JsonArray ?: return ""
        val first = choices.firstOrNull() as? JsonObject ?: return ""
        val message = first["message"] as? JsonObject ?: return ""
        val content = message["content"]
        return when (content) {
            is JsonPrimitive -> content.contentOrNull.orEmpty()
            is JsonArray -> content.mapNotNull { item ->
                (item as? JsonObject)?.get("text")?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
            }.joinToString("\n")
            else -> ""
        }
    }

    private fun transcriptionEndpoint(): String = when (provider) {
        CloudProvider.OpenAI -> "https://api.openai.com/v1/audio/transcriptions"
        CloudProvider.OpenCode -> "https://opencode.ai/inference/openai/v1/audio/transcriptions"
        CloudProvider.Gemini -> error("Unsupported provider")
    }

    private fun translationEndpoint(): String = when (provider) {
        CloudProvider.OpenAI -> "https://api.openai.com/v1/chat/completions"
        CloudProvider.OpenCode -> "https://opencode.ai/inference/openai/v1/chat/completions"
        CloudProvider.Gemini -> error("Unsupported provider")
    }

    private fun translationModels(): List<String> = when (provider) {
        CloudProvider.OpenAI -> listOf("gpt-5.4-mini", "gpt-5.6-luna", "gpt-6-luna")
        CloudProvider.OpenCode -> listOf("glm-5.3-flash", "minimax-m3.1-flash", "deepseek-v4.1-flash")
        CloudProvider.Gemini -> emptyList()
    }

    private companion object {
        const val MODEL_ID = "gpt-transcribe"
        const val LANGUAGE_CODE = "my"
        const val MAX_AUDIO_BYTES = 25 * 1024 * 1024
    }
}
