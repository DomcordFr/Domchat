package me.lucid.domchat.ui.pages.chat

import androidx.compose.ui.unit.dp
import me.lucid.ai.ui.UIMessage
import me.lucid.ai.ui.UIMessagePart
import me.lucid.domchat.data.datastore.DisplaySetting
import me.lucid.domchat.data.datastore.Settings
import me.lucid.domchat.data.model.Assistant
import me.lucid.domchat.data.model.Conversation
import me.lucid.ai.ui.MessageNode
import me.lucid.domchat.service.ChatPersistenceMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.uuid.Uuid

class ChatPageTest {
    @Test
    fun hasConversationMessagesTreatsAssistantOnlyDraftAsConversation() {
        val conversation = Conversation.ofId(
            id = Uuid.random(),
            messages = listOf(MessageNode.of(UIMessage.assistant("Hey there"))),
        )

        assertTrue(hasConversationMessages(conversation))
    }

    @Test
    fun assistantResponseTurnKeepsSameKeyFromPendingPlaceholderToRealReply() {
        val userNode = MessageNode.of(UIMessage.user("Hello"))
        val userGroup = me.lucid.domchat.ui.components.chat.MessageTurnGroup(
            nodes = listOf(userNode),
            role = me.lucid.ai.core.MessageRole.USER,
        )
        val pendingGroup = me.lucid.domchat.ui.components.chat.MessageTurnGroup(
            nodes = listOf(MessageNode.of(UIMessage.assistant(""))),
            role = me.lucid.ai.core.MessageRole.ASSISTANT,
        )
        val assistantNode = MessageNode.of(UIMessage.assistant("Thinking"))
        val assistantGroup = me.lucid.domchat.ui.components.chat.MessageTurnGroup(
            nodes = listOf(assistantNode),
            role = me.lucid.ai.core.MessageRole.ASSISTANT,
        )

        val pendingKey = chatListTurnKey(
            group = pendingGroup,
            index = 1,
            previousGroup = userGroup,
            isPendingAssistantTurn = true,
        )
        val realReplyKey = chatListTurnKey(
            group = assistantGroup,
            index = 1,
            previousGroup = userGroup,
            isPendingAssistantTurn = false,
        )

        assertEquals("assistant_response:${userNode.id}", pendingKey)
        assertEquals(pendingKey, realReplyKey)
    }

    @Test
    fun presetAssistantMessageKeepsStableInitialTurnKey() {
        val node = MessageNode.of(UIMessage.assistant("Hey there"))
        val group = me.lucid.domchat.ui.components.chat.MessageTurnGroup(
            nodes = listOf(node),
            role = me.lucid.ai.core.MessageRole.ASSISTANT,
        )

        assertEquals(
            "assistant_initial:0",
            chatListTurnKey(
                group = group,
                index = 0,
                previousGroup = null,
                isPendingAssistantTurn = false,
            )
        )
        assertEquals(
            "assistant_initial:0",
            chatListTurnKey(
                group = group,
                index = 0,
                previousGroup = null,
                isPendingAssistantTurn = true,
            )
        )
    }

    @Test
    fun assistantPresetDefinitionAloneDoesNotCountAsVisibleConversationPreset() {
        val preset = UIMessage.assistant("Hey there")
        val assistant = Assistant(presetMessages = listOf(preset))

        assertFalse(
            hasConversationPresetMessages(
                conversation = Conversation.ofId(Uuid.random()),
                assistant = assistant,
            )
        )
        assertTrue(
            hasConversationPresetMessages(
                conversation = Conversation.ofId(
                    id = Uuid.random(),
                    messages = listOf(MessageNode.of(preset)),
                ),
                assistant = assistant,
            )
        )
    }

    @Test
    fun shouldShowNewChatContentOnlyForTrulyEmptyChats() {
        assertTrue(
            shouldShowNewChatContent(
                isTemporaryChat = false,
                hasConversationMessages = false,
                hasAnyPresetMessages = false,
                showNewChatContent = true,
                hasTextInput = false,
                isKeyboardOpen = false,
            )
        )

        assertFalse(
            shouldShowNewChatContent(
                isTemporaryChat = false,
                hasConversationMessages = true,
                hasAnyPresetMessages = false,
                showNewChatContent = true,
                hasTextInput = false,
                isKeyboardOpen = false,
            )
        )
    }

    @Test
    fun chatToolbarPlacementDefaultsToTop() {
        assertEquals(
            "Top",
            chatTopBarPlacement(Settings()).name
        )
    }

    @Test
    fun chatToolbarPlacementUsesBottomWhenEnabled() {
        val settings = Settings(
            displaySetting = DisplaySetting(chatToolbarAtBottom = true)
        )

        assertEquals(
            "Bottom",
            chatTopBarPlacement(settings).name
        )
    }

    @Test
    fun chatListPaddingSwitchesWithToolbarPlacement() {
        val statusBarPadding = 24.dp
        assertEquals(120.dp, chatListTopPadding(chatTopBarPlacement(Settings()), statusBarPadding))
        assertEquals(140.dp, chatListBottomPadding(chatTopBarPlacement(Settings())))

        val bottomPlacement = chatTopBarPlacement(
            Settings(displaySetting = DisplaySetting(chatToolbarAtBottom = true))
        )
        assertEquals(60.dp, chatListTopPadding(bottomPlacement, statusBarPadding))
        assertEquals(204.dp, chatListBottomPadding(bottomPlacement))
    }

    @Test
    fun contextPopupUsesTheSameToolbarClearanceAsTheChatDropdown() {
        val topPlacement = chatTopBarPlacement(Settings())
        assertEquals(64.dp, chatToolbarPopupTopPadding(topPlacement))
        assertEquals(0.dp, chatToolbarPopupBottomPadding(topPlacement))

        val bottomPlacement = chatTopBarPlacement(
            Settings(displaySetting = DisplaySetting(chatToolbarAtBottom = true))
        )
        assertEquals(0.dp, chatToolbarPopupTopPadding(bottomPlacement))
        assertEquals(72.dp, chatToolbarPopupBottomPadding(bottomPlacement))
    }

    @Test
    fun wideChatLayoutRequiresTabletHeight() {
        assertFalse(shouldUseWideChatLayout(windowWidth = 920.dp, windowHeight = 430.dp))
        assertTrue(shouldUseWideChatLayout(windowWidth = 900.dp, windowHeight = 600.dp))
    }

    @Test
    fun buildAssistantSwitchNavigationKeepsDraftOutOfRoute() {
        val navigation = buildAssistantSwitchNavigation(
            persistenceMode = ChatPersistenceMode.TEMPORARY,
        )

        assertEquals(null, navigation.initText)
        assertTrue(navigation.initFiles.isEmpty())
        assertEquals(ChatPersistenceMode.TEMPORARY.routeValue, navigation.persistenceMode)
    }

    @Test
    fun buildAssistantSwitchNavigationDropsNormalPersistenceMode() {
        val navigation = buildAssistantSwitchNavigation(
            persistenceMode = ChatPersistenceMode.NORMAL,
        )

        assertEquals(null, navigation.initText)
        assertTrue(navigation.initFiles.isEmpty())
        assertEquals(null, navigation.persistenceMode)
    }

    @Test
    fun decodeChatRouteTextIgnoresInvalidBase64() {
        assertEquals("", decodeChatRouteText("draft text"))
    }

    @Test
    fun chatSessionDraftStoreMovesDraftWithoutEditingState() {
        ChatSessionDraftStore.clear()
        val fromId = Uuid.random()
        val toId = Uuid.random()
        val editingMessageId = Uuid.random()
        val draft = ChatInputDraft(
            text = "draft text",
            messageContent = listOf(UIMessagePart.Image("file:///tmp/image.png")),
            editingMessage = editingMessageId,
        )

        ChatSessionDraftStore.put(fromId, draft)
        ChatSessionDraftStore.moveDraft(fromId, toId, draft)

        assertEquals(null, ChatSessionDraftStore.get(fromId))
        assertEquals(
            draft.copy(editingMessage = null),
            ChatSessionDraftStore.get(toId)
        )
        ChatSessionDraftStore.clear()
    }

    @Test
    fun characterIntroTurnsDoNotOfferRegenerate() {
        assertFalse(
            shouldOfferMessageRegenerate(
                role = me.lucid.ai.core.MessageRole.ASSISTANT,
                isLastTurn = true,
                previousGroup = null,
            )
        )
        assertTrue(
            shouldOfferMessageRegenerate(
                role = me.lucid.ai.core.MessageRole.ASSISTANT,
                isLastTurn = true,
                previousGroup = me.lucid.domchat.ui.components.chat.MessageTurnGroup(
                    nodes = listOf(MessageNode.of(UIMessage.user("Hi"))),
                    role = me.lucid.ai.core.MessageRole.USER,
                ),
            )
        )
    }

    @Test
    fun characterIntroMessagesAreDetectedBeforeAnyUserTurn() {
        val intro = UIMessage.assistant("Hello there")
        val user = UIMessage.user("Hi")
        val reply = UIMessage.assistant("Welcome")
        assertTrue(isCharacterIntroMessage(listOf(intro, user, reply), intro))
        assertFalse(isCharacterIntroMessage(listOf(intro, user, reply), reply))
    }

    @Test
    fun unreadDotIsNotAddedForTheConversationCurrentlyBeingViewed() {
        val viewing = Uuid.random()
        val other = Uuid.random()
        assertTrue(
            completedGenerationIdsAfterDone(
                currentCompleted = emptySet(),
                finishedConversationId = viewing,
                viewingConversationId = viewing,
            ).isEmpty()
        )
        assertEquals(
            setOf(other),
            completedGenerationIdsAfterDone(
                currentCompleted = emptySet(),
                finishedConversationId = other,
                viewingConversationId = viewing,
            )
        )
    }

    @Test
    fun streamingAutoScrollFollowsUntilTurnAnimationFinishes() {
        assertTrue(
            shouldAutoScrollOnStreamingUpdate(
                loading = false,
                isLastTurnActive = true,
                followStreamingBottom = true,
                isUserInteracting = false,
            )
        )
        assertFalse(
            shouldAutoScrollOnStreamingUpdate(
                loading = false,
                isLastTurnActive = false,
                followStreamingBottom = true,
                isUserInteracting = false,
            )
        )
        assertFalse(
            shouldAutoScrollOnStreamingUpdate(
                loading = true,
                isLastTurnActive = true,
                followStreamingBottom = true,
                isUserInteracting = true,
            )
        )
    }

    @Test
    fun programmaticOrTinyJitterDoesNotDetachStreamingBottomFollow() {
        assertFalse(
            shouldDetachStreamingBottomOnScroll(
                isScrolling = true,
                loading = true,
                isLastTurnActive = true,
                isAutoScrolling = true,
                isUserInteracting = false,
                previousFirstIndex = 2,
                previousFirstOffset = 100,
                currentFirstIndex = 2,
                currentFirstOffset = 40,
            )
        )
        assertFalse(
            shouldDetachStreamingBottomOnScroll(
                isScrolling = true,
                loading = true,
                isLastTurnActive = true,
                isAutoScrolling = false,
                isUserInteracting = false,
                previousFirstIndex = 2,
                previousFirstOffset = 100,
                currentFirstIndex = 2,
                currentFirstOffset = 88,
            )
        )
        assertTrue(
            shouldDetachStreamingBottomOnScroll(
                isScrolling = true,
                loading = false,
                isLastTurnActive = true,
                isAutoScrolling = false,
                isUserInteracting = true,
                previousFirstIndex = 2,
                previousFirstOffset = 100,
                currentFirstIndex = 2,
                currentFirstOffset = 92,
            )
        )
        assertTrue(
            shouldDetachStreamingBottomOnScroll(
                isScrolling = true,
                loading = true,
                isLastTurnActive = true,
                isAutoScrolling = false,
                isUserInteracting = false,
                previousFirstIndex = 2,
                previousFirstOffset = 100,
                currentFirstIndex = 1,
                currentFirstOffset = 500,
            )
        )
    }
}
