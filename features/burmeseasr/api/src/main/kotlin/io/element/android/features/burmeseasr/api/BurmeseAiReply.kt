/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.burmeseasr.api

import androidx.annotation.StringRes
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

sealed interface AIReplyTranslationState {
    data object Idle : AIReplyTranslationState
    data object Loading : AIReplyTranslationState
    data class Loaded(val translation: String) : AIReplyTranslationState
    data class Failed(val message: String) : AIReplyTranslationState
}

data class BurmeseAiReplyState(
    val translations: Map<String, AIReplyTranslationState> = emptyMap(),
    val speakingItemKey: String? = null,
)

data class BurmeseAiReplyNotice(
    @StringRes val messageRes: Int,
    val isError: Boolean,
)

/**
 * Translates incoming `!ai` bot replies into Burmese and queues spoken playback.
 * Implemented in `burmeseasr:impl` so `features/messages/impl` only depends on the api module.
 */
interface BurmeseAiReplyService {
    val state: StateFlow<BurmeseAiReplyState>
    val notices: SharedFlow<BurmeseAiReplyNotice>

    fun translate(itemKey: String, text: String, autoSpeak: Boolean)

    fun toggleSpeech(itemKey: String, translation: String, fallbackText: String)

    fun stopSpeech()
}
