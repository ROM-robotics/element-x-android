/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.messages.impl.timeline.model

import com.google.common.truth.Truth.assertThat
import io.element.android.features.messages.impl.fixtures.aMessageEvent
import io.element.android.features.messages.impl.timeline.model.event.aTimelineItemTextContent
import io.element.android.libraries.matrix.api.core.UserId
import io.element.android.libraries.matrix.api.timeline.item.event.MessageContent
import io.element.android.libraries.matrix.api.timeline.item.event.NoticeMessageType
import io.element.android.libraries.matrix.api.timeline.item.event.TextMessageType
import io.element.android.libraries.matrix.test.AN_EVENT_ID
import io.element.android.libraries.matrix.test.A_USER_ID
import io.element.android.libraries.matrix.test.A_USER_ID_2
import io.element.android.libraries.matrix.ui.messages.reply.aProfileDetailsReady
import org.junit.Test
import io.element.android.libraries.matrix.ui.messages.reply.InReplyToDetails as ReplyDetails

class TimelineItemAiReplyTest {
    @Test
    fun `incoming bot reply to !ai prompt is an AI reply`() {
        listOf("!ai", "!ai hello", "!ai\nhello", "!ai\thello", "  !ai  ").forEach { prompt ->
            assertThat(anAiReply(prompt).isAIReply).isTrue()
        }
    }

    @Test
    fun `similar prompt is not an AI reply`() {
        assertThat(anAiReply("!ai2 hello").isAIReply).isFalse()
        assertThat(anAiReply("!aihello").isAIReply).isFalse()
        assertThat(anAiReply("hello !ai").isAIReply).isFalse()
    }

    @Test
    fun `own message is not an AI reply`() {
        assertThat(anAiReply("!ai hello", isMine = true).isAIReply).isFalse()
    }

    @Test
    fun `reply from same sender is not an AI reply`() {
        assertThat(anAiReply("!ai hello", replySenderId = A_USER_ID).isAIReply).isFalse()
    }

    @Test
    fun `reply details not ready is not an AI reply`() {
        val event = aMessageEvent(
            isMine = false,
            content = aTimelineItemTextContent(body = "English reply"),
            inReplyTo = ReplyDetails.Loading(AN_EVENT_ID),
        )
        assertThat(event.isAIReply).isFalse()
    }

    @Test
    fun `reply to notice message is not an AI reply`() {
        val event = aMessageEvent(
            isMine = false,
            content = aTimelineItemTextContent(body = "English reply"),
            inReplyTo = replyDetails(
                eventContent = MessageContent(
                    body = "!ai hello",
                    inReplyTo = null,
                    isEdited = false,
                    threadInfo = null,
                    type = NoticeMessageType(body = "!ai hello", formatted = null),
                ),
            ),
        )
        assertThat(event.isAIReply).isFalse()
    }

    private fun anAiReply(
        prompt: String,
        isMine: Boolean = false,
        replySenderId: UserId = A_USER_ID_2,
    ) = aMessageEvent(
        isMine = isMine,
        content = aTimelineItemTextContent(body = "English AI reply"),
        inReplyTo = replyDetails(
            senderId = replySenderId,
            eventContent = MessageContent(
                body = prompt,
                inReplyTo = null,
                isEdited = false,
                threadInfo = null,
                type = TextMessageType(body = prompt, formatted = null),
            ),
        ),
    )

    private fun replyDetails(
        senderId: UserId = A_USER_ID_2,
        eventContent: MessageContent,
    ) = ReplyDetails.Ready(
        eventId = AN_EVENT_ID,
        senderId = senderId,
        senderProfile = aProfileDetailsReady(),
        eventContent = eventContent,
        textContent = eventContent.body,
    )
}
