/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.burmeseasr.api

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.libraries.designsystem.theme.components.Button
import io.element.android.libraries.designsystem.theme.components.ButtonSize
import io.element.android.libraries.designsystem.theme.components.CircularProgressIndicator
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.IconButton
import io.element.android.libraries.designsystem.theme.components.ModalBottomSheet
import io.element.android.libraries.designsystem.theme.components.OutlinedButton
import io.element.android.libraries.designsystem.theme.components.RadioButton
import io.element.android.libraries.designsystem.theme.components.SecureTextField
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.permissions.api.PermissionsView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BurmeseAsrSheet(
    state: BurmeseAsrState,
    onInsertTranscript: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(state.status) {
        val status = state.status
        if (status is BurmeseAsrStatus.Preview && status.transcript.isNotBlank()) {
            onInsertTranscript(status.transcript)
            onDismiss()
        }
    }

    ModalBottomSheet(
        modifier = modifier,
        onDismissRequest = onDismiss,
        scrollable = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.burmese_asr_title),
                    style = ElementTheme.typography.fontHeadingSmMedium,
                    color = ElementTheme.colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = CompoundIcons.Close(),
                        contentDescription = stringResource(R.string.burmese_asr_close),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ModelSection(state)
                RecorderSection(state)
                StatusSection(state)
            }
        }
    }

    PermissionsView(
        state = state.permissionsState,
        content = stringResource(R.string.burmese_asr_permission_rationale),
    )
}

@Composable
private fun ModelSection(state: BurmeseAsrState) {
    val contentColor = ElementTheme.colors.textPrimary
    val secondaryColor = ElementTheme.colors.textSecondary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ElementTheme.colors.bgSubtleSecondary, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.burmese_asr_model_section).uppercase(),
            style = ElementTheme.typography.fontBodyXsMedium,
            color = secondaryColor,
        )
        BurmeseAsrModel.entries.forEach { model ->
            val selected = state.selectedModel == model
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !state.isRecording && !state.isBusy) {
                        state.eventSink(BurmeseAsrEvent.SelectModel(model))
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = selected,
                    enabled = !state.isRecording && !state.isBusy,
                    onClick = { state.eventSink(BurmeseAsrEvent.SelectModel(model)) },
                )
                Text(
                    text = stringResource(model.titleRes),
                    style = ElementTheme.typography.fontBodyMdMedium,
                    color = contentColor,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
        Text(
            text = stringResource(state.selectedModel.detailRes),
            style = ElementTheme.typography.fontBodySmRegular,
            color = secondaryColor,
        )
        if (state.selectedModel.isCloud) {
            CloudKeyControls(state, state.selectedModel)
        } else {
            Text(
                text = stringResource(R.string.burmese_asr_android_info),
                style = ElementTheme.typography.fontBodyXsRegular,
                color = secondaryColor,
            )
        }
    }
}

@Composable
private fun CloudKeyControls(
    state: BurmeseAsrState,
    model: BurmeseAsrModel,
) {
    val hasKey = state.hasApiKey(model)
    val enabled = !state.isBusy && !state.isRecording
    val uriHandler = LocalUriHandler.current
    val apiKeyState = rememberTextFieldState(initialText = "")
    LaunchedEffect(hasKey) {
        if (hasKey) {
            apiKeyState.clearText()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(keySectionRes(model)),
            style = ElementTheme.typography.fontBodyXsMedium,
            color = ElementTheme.colors.textSecondary,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val tint = if (hasKey) ElementTheme.colors.iconSuccessPrimary else ElementTheme.colors.iconSecondary
            Icon(
                imageVector = if (hasKey) CompoundIcons.CheckCircle() else CompoundIcons.Key(),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(if (hasKey) R.string.burmese_asr_key_saved else R.string.burmese_asr_key_missing),
                style = ElementTheme.typography.fontBodySmMedium,
                color = ElementTheme.colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            if (hasKey) {
                OutlinedButton(
                    text = stringResource(R.string.burmese_asr_key_remove),
                    onClick = { state.eventSink(BurmeseAsrEvent.RemoveApiKey(model)) },
                    enabled = enabled,
                    size = ButtonSize.Small,
                )
            }
        }
        SecureTextField(
            state = apiKeyState,
            modifier = Modifier.fillMaxWidth(),
            placeholder = stringResource(keyPlaceholderRes(model)),
            enabled = enabled,
        )
        Button(
            text = stringResource(R.string.burmese_asr_key_save),
            onClick = {
                val key = apiKeyState.text.toString()
                if (key.isNotBlank()) {
                    state.eventSink(BurmeseAsrEvent.SaveApiKey(model, key))
                }
            },
            enabled = enabled,
            size = ButtonSize.Medium,
        )
        state.apiKeyMessage?.let { message ->
            Text(
                text = message,
                style = ElementTheme.typography.fontBodyXsRegular,
                color = ElementTheme.colors.textSecondary,
            )
        }
        val linkLabelRes = keyGetLinkRes(model)
        val linkUrl = keyUrl(model)
        if (linkLabelRes != null && linkUrl != null) {
            Text(
                text = stringResource(linkLabelRes),
                style = ElementTheme.typography.fontBodySmMedium,
                color = ElementTheme.colors.textLinkExternal,
                modifier = Modifier
                    .clickable { uriHandler.openUri(linkUrl) }
                    .padding(vertical = 2.dp),
            )
        }
        Text(
            text = stringResource(keyHintRes(model)),
            style = ElementTheme.typography.fontBodyXsRegular,
            color = ElementTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun RecorderSection(state: BurmeseAsrState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                text = stringResource(if (state.isRecording) R.string.burmese_asr_stop else R.string.burmese_asr_record),
                onClick = { state.eventSink(BurmeseAsrEvent.ToggleRecording) },
                enabled = state.canRecord,
                size = ButtonSize.Medium,
            )
            if (state.isRecording || state.status is BurmeseAsrStatus.RequestingPermission) {
                Waveform(
                    samples = if (state.isRecording) state.waveformSamples else emptyList(),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                )
            }
        }
        if (state.isBusy) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp))
                Text(
                    text = transcribingMessage(state),
                    style = ElementTheme.typography.fontBodyXsRegular,
                    color = ElementTheme.colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun StatusSection(state: BurmeseAsrState) {
    val (color, text) = when (val status = state.status) {
        BurmeseAsrStatus.Idle -> {
            val missingKey = state.selectedModel.isCloud && !state.hasApiKey(state.selectedModel)
            val textRes = if (missingKey) R.string.burmese_asr_status_api_key_missing else R.string.burmese_asr_status_ready
            ElementTheme.colors.iconSecondary to stringResource(textRes)
        }
        BurmeseAsrStatus.RequestingPermission ->
            ElementTheme.colors.iconAccentTertiary to stringResource(R.string.burmese_asr_status_requesting_permission)
        BurmeseAsrStatus.Recording ->
            ElementTheme.colors.iconCriticalPrimary to stringResource(R.string.burmese_asr_status_recording)
        BurmeseAsrStatus.Transcribing,
        BurmeseAsrStatus.Translating ->
            ElementTheme.colors.iconAccentTertiary to transcribingMessage(state)
        is BurmeseAsrStatus.Preview ->
            ElementTheme.colors.iconSuccessPrimary to stringResource(R.string.burmese_asr_status_transcript_ready)
        is BurmeseAsrStatus.Error ->
            ElementTheme.colors.iconCriticalPrimary to status.message
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ElementTheme.colors.bgSubtleSecondary, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Spacer(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(9.dp)
                .background(color, CircleShape),
        )
        Text(
            text = text,
            style = ElementTheme.typography.fontBodySmRegular,
            color = ElementTheme.colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun transcribingMessage(state: BurmeseAsrState): String {
    if (state.status is BurmeseAsrStatus.Translating) {
        return stringResource(R.string.burmese_asr_status_translating)
    }
    val res = when (state.selectedModel) {
        BurmeseAsrModel.AndroidSpeech -> R.string.burmese_asr_status_transcribing_android
        BurmeseAsrModel.GeminiTranscribe -> R.string.burmese_asr_status_transcribing_gemini
        BurmeseAsrModel.OpenAiTranscribe -> R.string.burmese_asr_status_transcribing_openai
        BurmeseAsrModel.OpenCodeTranscribe -> R.string.burmese_asr_status_transcribing_opencode
    }
    return stringResource(res)
}

@Composable
private fun Waveform(
    samples: List<Float>,
    modifier: Modifier = Modifier,
    color: Color = ElementTheme.colors.iconAccentTertiary,
) {
    val barCount = 36
    Canvas(modifier = modifier) {
        val count = barCount
        val step = size.width / count
        val centerY = size.height / 2f
        for (i in 0 until count) {
            val sample = samples.getOrNull(i % maxOf(samples.size, 1)) ?: 0.1f
            val amplitude = (size.height / 2f) * (0.15f + 0.85f * sample.coerceIn(0f, 1f))
            val x = step * i + step / 2f
            drawLine(
                color = color,
                start = Offset(x, centerY - amplitude),
                end = Offset(x, centerY + amplitude),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun keySectionRes(model: BurmeseAsrModel): Int = when (model) {
    BurmeseAsrModel.GeminiTranscribe -> R.string.burmese_asr_key_section_gemini
    BurmeseAsrModel.OpenAiTranscribe -> R.string.burmese_asr_key_section_openai
    BurmeseAsrModel.OpenCodeTranscribe -> R.string.burmese_asr_key_section_opencode
    BurmeseAsrModel.AndroidSpeech -> R.string.burmese_asr_key_missing
}

private fun keyPlaceholderRes(model: BurmeseAsrModel): Int = when (model) {
    BurmeseAsrModel.GeminiTranscribe -> R.string.burmese_asr_key_placeholder_gemini
    BurmeseAsrModel.OpenAiTranscribe -> R.string.burmese_asr_key_placeholder_openai
    BurmeseAsrModel.OpenCodeTranscribe -> R.string.burmese_asr_key_placeholder_opencode
    BurmeseAsrModel.AndroidSpeech -> R.string.burmese_asr_key_placeholder_gemini
}

private fun keyHintRes(model: BurmeseAsrModel): Int = when (model) {
    BurmeseAsrModel.GeminiTranscribe -> R.string.burmese_asr_key_hint_gemini
    BurmeseAsrModel.OpenAiTranscribe -> R.string.burmese_asr_key_hint_openai
    BurmeseAsrModel.OpenCodeTranscribe -> R.string.burmese_asr_key_hint_opencode
    BurmeseAsrModel.AndroidSpeech -> R.string.burmese_asr_key_hint_gemini
}

private fun keyGetLinkRes(model: BurmeseAsrModel): Int? = when (model) {
    BurmeseAsrModel.GeminiTranscribe -> R.string.burmese_asr_key_get_gemini
    BurmeseAsrModel.OpenAiTranscribe -> R.string.burmese_asr_key_get_openai
    BurmeseAsrModel.OpenCodeTranscribe -> R.string.burmese_asr_key_get_opencode
    BurmeseAsrModel.AndroidSpeech -> null
}

private fun keyUrl(model: BurmeseAsrModel): String? = when (model) {
    BurmeseAsrModel.GeminiTranscribe -> "https://aistudio.google.com/apikey"
    BurmeseAsrModel.OpenAiTranscribe -> "https://platform.openai.com/api-keys"
    BurmeseAsrModel.OpenCodeTranscribe -> "https://opencode.ai/console"
    BurmeseAsrModel.AndroidSpeech -> null
}
