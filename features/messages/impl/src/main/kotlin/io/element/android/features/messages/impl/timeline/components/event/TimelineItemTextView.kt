/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2023-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.components.event

import android.text.SpannedString
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import io.element.android.compound.theme.ElementTheme
import io.element.android.compound.tokens.generated.CompoundIcons
import io.element.android.features.burmeseasr.api.AIReplyTranslationState
import io.element.android.features.messages.impl.R
import io.element.android.features.messages.impl.timeline.LocalTimelineEventRendererConfig
import io.element.android.features.messages.impl.timeline.model.event.AN_EMOJI_ONLY_TEXT
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemTextBasedContent
import io.element.android.features.messages.impl.timeline.model.event.TimelineItemTextBasedContentPreviewParam
import io.element.android.features.messages.impl.timeline.model.event.aTimelineItemTextContent
import io.element.android.features.messages.impl.utils.containsOnlyEmojis
import io.element.android.libraries.androidutils.text.LinkifyHelper
import io.element.android.libraries.designsystem.preview.ElementPreview
import io.element.android.libraries.designsystem.preview.PreviewsDayNight
import io.element.android.libraries.designsystem.theme.components.HorizontalDivider
import io.element.android.libraries.designsystem.theme.components.Icon
import io.element.android.libraries.designsystem.theme.components.Text
import io.element.android.libraries.designsystem.utils.LocalUiTestMode
import io.element.android.libraries.htmlrenderer.api.DocumentNode
import io.element.android.libraries.htmlrenderer.api.MentionNodeContent
import io.element.android.libraries.htmlrenderer.api.ui.HtmlMessageContent
import io.element.android.libraries.textcomposer.ElementRichTextEditorStyle
import io.element.android.libraries.textcomposer.mentions.LocalMentionSpanUpdater
import io.element.android.libraries.textcomposer.mentions.limitMentionPillWidth
import io.element.android.libraries.ui.common.layout.ContentAvoidingLayout
import io.element.android.libraries.ui.common.layout.ContentAvoidingLayoutData
import io.element.android.wysiwyg.compose.EditorStyledText
import io.element.android.wysiwyg.link.Link

@Composable
fun TimelineItemTextView(
    content: TimelineItemTextBasedContent,
    onLinkClick: (Link) -> Unit,
    onLinkLongClick: (Link) -> Unit,
    modifier: Modifier = Modifier,
    onContentLayoutChange: (ContentAvoidingLayoutData) -> Unit = {},
    isAiReply: Boolean = false,
    aiReplyTranslationState: AIReplyTranslationState = AIReplyTranslationState.Idle,
    isAiSpeaking: Boolean = false,
    onTranslateAiReply: (() -> Unit)? = null,
    onToggleAiReplySpeech: (() -> Unit)? = null,
) {
    // The View <-> Compose interop is not working well with Compose UI tests (it loops indefinitely), so we skip it in the UI test mode.
    if (LocalUiTestMode.current) return

    val isInPreview = LocalInspectionMode.current
    val emojiOnly = remember(content.body, content.formattedBody, isInPreview) {
        content.formattedBody.toString() == content.body &&
            content.body.replace(" ", "").let { body ->
                if (isInPreview) body == AN_EMOJI_ONLY_TEXT else body.containsOnlyEmojis()
            }
    }
    val textStyle = when {
        emojiOnly -> ElementTheme.typography.fontHeadingXlRegular
        else -> ElementTheme.typography.fontBodyLgRegular
    }

    Column(modifier = modifier) {
        CompositionLocalProvider(
            LocalContentColor provides ElementTheme.colors.textPrimary,
            LocalTextStyle provides textStyle,
        ) {
            // When the new timeline event renderer is enabled and the message has a parsed tree, render it
            // natively with Compose. Otherwise fall back to the legacy rich text editor view below.
            val messageTree = content.messageTree
            if (LocalTimelineEventRendererConfig.current.isComposeRendererEnabled && messageTree != null) {
                NewRendererTextView(
                    plainText = content.plainText,
                    messageTree = messageTree,
                    onLinkClick = onLinkClick,
                    onLinkLongClick = onLinkLongClick,
                    modifier = Modifier,
                    onContentLayoutChange = onContentLayoutChange
                )
            } else {
                LegacyRendererTextView(
                    content = content,
                    onLinkClick = onLinkClick,
                    onLinkLongClick = onLinkLongClick,
                    modifier = Modifier,
                    onContentLayoutChange = onContentLayoutChange
                )
            }
        }
        if (isAiReply) {
            AiReplyTranslationSection(
                state = aiReplyTranslationState,
                isSpeaking = isAiSpeaking,
                onTranslate = onTranslateAiReply,
                onToggleSpeech = onToggleAiReplySpeech,
            )
        }
    }
}

@Composable
private fun AiReplyTranslationSection(
    state: AIReplyTranslationState,
    isSpeaking: Boolean,
    onTranslate: (() -> Unit)?,
    onToggleSpeech: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        HorizontalDivider()
        when (state) {
            AIReplyTranslationState.Idle -> {
                if (onTranslate != null) {
                    AiReplyActionButton(
                        icon = CompoundIcons.Translate(),
                        text = stringResource(R.string.screen_burmese_asr_reply_translate_and_read),
                        accessibilityLabel = stringResource(R.string.a11y_burmese_asr_reply_translate),
                        action = onTranslate,
                    )
                }
            }
            AIReplyTranslationState.Loading -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = ElementTheme.colors.iconAccentTertiary,
                    )
                    Text(
                        text = stringResource(R.string.screen_burmese_asr_reply_translating),
                        style = ElementTheme.typography.fontBodySmMedium,
                        color = ElementTheme.colors.textSecondary,
                    )
                }
            }
            is AIReplyTranslationState.Loaded -> {
                Text(
                    text = stringResource(R.string.screen_burmese_asr_reply_title),
                    style = ElementTheme.typography.fontBodyXsMedium,
                    color = ElementTheme.colors.textSecondary,
                )
                Text(
                    text = state.translation,
                    style = ElementTheme.typography.fontBodyMdRegular,
                    color = ElementTheme.colors.textPrimary,
                )
                if (onToggleSpeech != null) {
                    val speechTextRes = if (isSpeaking) {
                        R.string.screen_burmese_asr_reply_stop_reading
                    } else {
                        R.string.screen_burmese_asr_reply_read_aloud
                    }
                    val speechA11yRes = if (isSpeaking) {
                        R.string.a11y_burmese_asr_reply_stop
                    } else {
                        R.string.a11y_burmese_asr_reply_speak
                    }
                    AiReplyActionButton(
                        icon = if (isSpeaking) CompoundIcons.Stop() else CompoundIcons.VolumeOn(),
                        text = stringResource(speechTextRes),
                        accessibilityLabel = stringResource(speechA11yRes),
                        action = onToggleSpeech,
                    )
                }
            }
            is AIReplyTranslationState.Failed -> {
                Text(
                    text = state.message,
                    style = ElementTheme.typography.fontBodySmMedium,
                    color = ElementTheme.colors.textCriticalPrimary,
                )
                if (onTranslate != null) {
                    AiReplyActionButton(
                        icon = CompoundIcons.History(),
                        text = stringResource(R.string.screen_burmese_asr_reply_retry),
                        accessibilityLabel = stringResource(R.string.screen_burmese_asr_reply_retry),
                        action = onTranslate,
                    )
                }
            }
        }
    }
}

@Composable
private fun AiReplyActionButton(
    icon: ImageVector,
    text: String,
    accessibilityLabel: String,
    action: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clickable(role = Role.Button, onClick = action)
            .clearAndSetSemantics {
                contentDescription = accessibilityLabel
                role = Role.Button
                onClick {
                    action()
                    true
                }
            }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ElementTheme.colors.textLinkExternal,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = text,
            style = ElementTheme.typography.fontBodySmMedium,
            color = ElementTheme.colors.textLinkExternal,
        )
    }
}

@Composable
private fun NewRendererTextView(
    plainText: String,
    messageTree: DocumentNode,
    onLinkClick: (Link) -> Unit,
    onLinkLongClick: (Link) -> Unit,
    onContentLayoutChange: (ContentAvoidingLayoutData) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.semantics { contentDescription = plainText }) {
        HtmlMessageContent(
            node = messageTree,
            currentUserId = LocalTimelineEventRendererConfig.current.currentUserId,
            onLinkClick = { url, text -> onLinkClick(Link(url = url, text = text)) },
            onLinkLongClick = { url, text -> onLinkLongClick(Link(url = url, text = text)) },
            onMentionClick = { mention ->
                when (mention) {
                    is MentionNodeContent.Room -> onLinkClick(Link(url = mention.permalinkUrl, text = mention.displayText))
                    is MentionNodeContent.User -> onLinkClick(Link(url = mention.permalinkUrl, text = mention.displayText))
                    is MentionNodeContent.Everyone -> { /* No action for @room mentions */ }
                }
            },
            onContentLayoutChange = { data ->
                onContentLayoutChange(
                    ContentAvoidingLayoutData(
                        contentWidth = data.contentWidth,
                        contentHeight = data.contentHeight,
                        nonOverlappingContentWidth = data.nonOverlappingContentWidth,
                        nonOverlappingContentHeight = data.nonOverlappingContentHeight,
                    )
                )
            },
        )
    }
}

@Composable
private fun LegacyRendererTextView(
    content: TimelineItemTextBasedContent,
    onLinkClick: (Link) -> Unit,
    onLinkLongClick: (Link) -> Unit,
    onContentLayoutChange: (ContentAvoidingLayoutData) -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = getTextWithResolvedMentions(content)
    Box(
        modifier
            .semantics { contentDescription = content.plainText }
            .limitMentionPillWidth(text)
    ) {
        EditorStyledText(
            text = text,
            onLinkClickedListener = onLinkClick,
            onLinkLongClickedListener = onLinkLongClick,
            style = ElementRichTextEditorStyle.textStyle(fontScale = LocalTimelineEventRendererConfig.current.fontScale),
            onTextLayout = ContentAvoidingLayout.measureLegacyLastTextLine(onContentLayoutChange = onContentLayoutChange),
            releaseOnDetach = false,
        )
    }
}

@VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
@Composable
internal fun getTextWithResolvedMentions(content: TimelineItemTextBasedContent): CharSequence {
    val mentionSpanUpdater = LocalMentionSpanUpdater.current
    val bodyWithResolvedMentions = mentionSpanUpdater.rememberMentionSpans(content.formattedBody)
    return SpannedString.valueOf(bodyWithResolvedMentions)
}

@PreviewsDayNight
@Composable
internal fun TimelineItemTextViewPreview(
    @PreviewParameter(TimelineItemTextBasedContentPreviewParam::class) content: TimelineItemTextBasedContent
) = ElementPreview {
    TimelineItemTextView(
        content = content,
        onLinkClick = {},
        onLinkLongClick = {},
    )
}

@Preview
@Composable
internal fun TimelineItemTextViewWithLinkifiedUrlPreview() = ElementPreview {
    val content = aTimelineItemTextContent(
        formattedBody = LinkifyHelper.linkify("The link should end after the first '?' (url: github.com/element-hq/element-x-android/README?)?.")
    )
    TimelineItemTextView(
        content = content,
        onLinkClick = {},
        onLinkLongClick = {},
    )
}

@Preview
@Composable
internal fun TimelineItemTextViewWithLinkifiedUrlAndNestedParenthesisPreview() = ElementPreview {
    val content = aTimelineItemTextContent(
        formattedBody = LinkifyHelper.linkify("The link should end after the '(ME)' ((url: github.com/element-hq/element-x-android/READ(ME)))!")
    )
    TimelineItemTextView(
        content = content,
        onLinkClick = {},
        onLinkLongClick = {},
    )
}
