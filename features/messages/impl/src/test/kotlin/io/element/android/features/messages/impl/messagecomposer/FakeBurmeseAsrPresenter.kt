/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.messagecomposer

import androidx.compose.runtime.Composable
import io.element.android.features.burmeseasr.api.BurmeseAsrModel
import io.element.android.features.burmeseasr.api.BurmeseAsrPresenter
import io.element.android.features.burmeseasr.api.BurmeseAsrState
import io.element.android.features.burmeseasr.api.BurmeseAsrStatus
import io.element.android.libraries.permissions.api.aPermissionsState

internal fun fakeBurmeseAsrPresenter(): BurmeseAsrPresenter = object : BurmeseAsrPresenter {
    @Composable
    override fun present(): BurmeseAsrState {
        return BurmeseAsrState(
            selectedModel = BurmeseAsrModel.AndroidSpeech,
            status = BurmeseAsrStatus.Idle,
            configuredCloudModels = emptySet(),
            waveformSamples = emptyList(),
            apiKeyMessage = null,
            permissionsState = aPermissionsState(showDialog = false),
            eventSink = {},
        )
    }
}
