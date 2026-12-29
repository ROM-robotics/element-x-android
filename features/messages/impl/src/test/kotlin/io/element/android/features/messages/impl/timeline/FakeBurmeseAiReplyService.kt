/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline

import io.element.android.features.burmeseasr.api.AIReplyTranslationState
import io.element.android.features.burmeseasr.api.BurmeseAiReplyNotice
import io.element.android.features.burmeseasr.api.BurmeseAiReplyService
import io.element.android.features.burmeseasr.api.BurmeseAiReplyState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal class FakeBurmeseAiReplyService : BurmeseAiReplyService {
    data class TranslateCall(val itemKey: String, val text: String, val autoSpeak: Boolean)
    data class ToggleSpeechCall(val itemKey: String, val translation: String, val fallbackText: String)

    private val _state = MutableStateFlow(BurmeseAiReplyState())
    override val state: StateFlow<BurmeseAiReplyState> = _state.asStateFlow()

    private val _notices = MutableSharedFlow<BurmeseAiReplyNotice>(extraBufferCapacity = 8)
    override val notices: SharedFlow<BurmeseAiReplyNotice> = _notices.asSharedFlow()

    val translateCalls = mutableListOf<TranslateCall>()
    val toggleSpeechCalls = mutableListOf<ToggleSpeechCall>()
    var stopSpeechCount = 0

    fun setTranslation(itemKey: String, translationState: AIReplyTranslationState) {
        _state.update { current ->
            current.copy(translations = current.translations + (itemKey to translationState))
        }
    }

    fun setSpeakingItemKey(itemKey: String?) {
        _state.update { current -> current.copy(speakingItemKey = itemKey) }
    }

    fun emitNotice(notice: BurmeseAiReplyNotice) {
        _notices.tryEmit(notice)
    }

    override fun translate(itemKey: String, text: String, autoSpeak: Boolean) {
        translateCalls.add(TranslateCall(itemKey, text, autoSpeak))
    }

    override fun toggleSpeech(itemKey: String, translation: String, fallbackText: String) {
        toggleSpeechCalls.add(ToggleSpeechCall(itemKey, translation, fallbackText))
    }

    override fun stopSpeech() {
        stopSpeechCount += 1
    }
}
