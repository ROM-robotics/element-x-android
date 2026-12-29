/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.burmeseasr.impl

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.element.android.features.burmeseasr.api.BurmeseAsrModel

/**
 * Translates incoming !ai replies into Burmese using whichever cloud provider keys are saved.
 */
@SingleIn(AppScope::class)
@Inject
class BurmeseTranslationService(
    private val keyStore: CloudKeyStore,
) {
    private val geminiEngine = GeminiEngine()
    private val openAiEngine = OpenAiTranscriptionEngine(CloudProvider.OpenAI)
    private val openCodeEngine = OpenAiTranscriptionEngine(CloudProvider.OpenCode)

    fun configuredCloudModels(): List<BurmeseAsrModel> {
        return preferredCloudModels().filter { model ->
            keyStore.load(model).trim().isNotEmpty()
        }
    }

    suspend fun translateToBurmese(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) throw BurmeseAsrException.EmptyTranslation

        val models = configuredCloudModels()
        if (models.isEmpty()) throw BurmeseAsrException.ApiKeyMissing(CloudProvider.Gemini)

        var lastError: Throwable? = null
        for (model in models) {
            val key = keyStore.load(model)
            try {
                return when (model) {
                    BurmeseAsrModel.GeminiTranscribe -> geminiEngine.translateToBurmese(key, trimmed)
                    BurmeseAsrModel.OpenAiTranscribe -> openAiEngine.translateToBurmese(key, trimmed)
                    BurmeseAsrModel.OpenCodeTranscribe -> openCodeEngine.translateToBurmese(key, trimmed)
                    BurmeseAsrModel.AndroidSpeech -> continue
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (throwable: Throwable) {
                lastError = throwable
            }
        }
        throw lastError ?: BurmeseAsrException.ApiKeyMissing(CloudProvider.Gemini)
    }

    internal suspend fun translateAiReply(text: String): AiReplyTranslation {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) throw BurmeseAsrException.EmptyTranslation

        val models = configuredCloudModels()
        if (models.isEmpty()) throw BurmeseAsrException.ApiKeyMissing(CloudProvider.Gemini)

        var lastError: Throwable? = null
        for (model in models) {
            val key = keyStore.load(model)
            try {
                val raw = when (model) {
                    BurmeseAsrModel.GeminiTranscribe -> geminiEngine.translateAiReply(key, trimmed)
                    BurmeseAsrModel.OpenAiTranscribe -> openAiEngine.translateAiReply(key, trimmed)
                    BurmeseAsrModel.OpenCodeTranscribe -> openCodeEngine.translateAiReply(key, trimmed)
                    BurmeseAsrModel.AndroidSpeech -> continue
                }
                return AiReplyTranslationParser.parse(raw, trimmed)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (throwable: Throwable) {
                lastError = throwable
            }
        }
        throw lastError ?: BurmeseAsrException.ApiKeyMissing(CloudProvider.Gemini)
    }

    private fun preferredCloudModels(): List<BurmeseAsrModel> {
        val cloudModels = listOf(
            BurmeseAsrModel.GeminiTranscribe,
            BurmeseAsrModel.OpenAiTranscribe,
            BurmeseAsrModel.OpenCodeTranscribe,
        )
        val selected = keyStore.selectedModel()
        return if (selected.isCloud) listOf(selected) + cloudModels.filter { it != selected } else cloudModels
    }
}
