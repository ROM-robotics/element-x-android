/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.textcomposer.model

import androidx.annotation.StringRes
import io.element.android.libraries.textcomposer.R

/**
 * Prefix mode for new messages, mirroring Element X iOS: `!ai` or `!cmd`.
 */
enum class ComposerMessageMode(
    val label: String,
    val prefix: String,
    @StringRes val accessibilityLabelRes: Int,
) {
    Ai(
        label = "!ai",
        prefix = "!ai ",
        accessibilityLabelRes = R.string.rich_text_editor_a11y_composer_mode_ai,
    ),
    Command(
        label = "!cmd",
        prefix = "!cmd ",
        accessibilityLabelRes = R.string.rich_text_editor_a11y_composer_mode_command,
    ),
    ;

    val toggled: ComposerMessageMode
        get() = if (this == Ai) Command else Ai
}

/**
 * Applies the selected message mode prefix to new messages and replies, mirroring Element X iOS.
 * Existing prefixes are preserved, and edits/captions are never prefixed.
 */
fun Message.applyComposerMessageModePrefix(
    composerMode: MessageComposerMode,
    messageMode: ComposerMessageMode,
): Message {
    val isComposingNewMessage = composerMode is MessageComposerMode.Normal || composerMode is MessageComposerMode.Reply
    if (!isComposingNewMessage) return this
    val trimmed = markdown.trim()
    val hasPrefix = ComposerMessageMode.entries.any { mode ->
        trimmed == mode.label || trimmed.startsWith(mode.prefix)
    }
    if (hasPrefix) return this
    val prefix = messageMode.prefix
    return copy(
        markdown = prefix + markdown,
        html = html?.let { prefixHtml(it, prefix) },
    )
}

private fun prefixHtml(html: String, prefix: String): String {
    if (!html.startsWith("<p")) return prefix + html
    val tagEnd = html.indexOf('>')
    if (tagEnd == -1) return prefix + html
    return html.substring(0, tagEnd + 1) + prefix + html.substring(tagEnd + 1)
}
