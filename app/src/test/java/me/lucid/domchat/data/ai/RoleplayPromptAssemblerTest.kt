package me.lucid.domchat.data.ai

import me.lucid.ai.core.MessageRole
import me.lucid.ai.ui.UIMessage
import me.lucid.domchat.data.model.Assistant
import me.lucid.domchat.data.model.ChatPreset
import me.lucid.domchat.data.model.PresetBlockPosition
import me.lucid.domchat.data.model.PresetBlockRole
import me.lucid.domchat.data.model.PresetFormattingConfig
import me.lucid.domchat.data.model.PresetPromptBlock
import me.lucid.domchat.data.model.PromptPostProcessingMode
import me.lucid.domchat.data.model.StandardPresetMarkers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoleplayPromptAssemblerTest {

    @Test
    fun testSinglePassNonRecursiveMacroReplacement() {
        // If charName contains "{{user}}", single-pass evaluation must NOT substitute {{user}} inside charName!
        val text = "Hello {{char}}, your companion is {{user}}."
        val charName = "Dragon{{user}}Lord"
        val userName = "Alice"

        val result = RoleplayPromptAssembler.evaluateMacros(
            text = text,
            charName = charName,
            userName = userName
        )

        // Result should be: "Hello Dragon{{user}}Lord, your companion is Alice."
        // Under recursive replacement it would have expanded to "Hello DragonAliceLord..."
        assertEquals("Hello Dragon{{user}}Lord, your companion is Alice.", result)
    }

    @Test
    fun testSillyTavernMacroAliases() {
        val text = "<CHAR> welcomes <USER> with <BOT>."
        val result = RoleplayPromptAssembler.evaluateMacros(
            text = text,
            charName = "Seraphina",
            userName = "Bob"
        )
        assertEquals("Seraphina welcomes Bob with Seraphina.", result)
    }

    @Test
    fun testSingleBraceUserCharAndBotVariants() {
        val text = "{User} meets {user} and {user_name}; {Char}, {char}, {char_name}, {bot}, {{User}}, {{{user}}}."
        val result = RoleplayPromptAssembler.evaluateMacros(
            text = text,
            charName = "Seraphina",
            userName = "Bob"
        )
        assertEquals("Bob meets Bob and Bob; Seraphina, Seraphina, Seraphina, Seraphina, Bob, {Bob}.", result)
    }

    @Test
    fun testRandomMacroEvaluation() {
        val text = "The weather is {{random::sunny,rainy,cloudy}} today."
        val result = RoleplayPromptAssembler.evaluateMacros(
            text = text,
            charName = "Bot",
            userName = "User"
        )
        assertTrue(
            result == "The weather is sunny today." ||
            result == "The weather is rainy today." ||
            result == "The weather is cloudy today."
        )
    }

    @Test
    fun testPresetMessageDepthInjection() {
        val messages = listOf(
            UIMessage.user("Message 1"),
            UIMessage.assistant("Message 2"),
            UIMessage.user("Message 3"),
            UIMessage.assistant("Message 4")
        )

        val injected = RoleplayPromptAssembler.injectPresetMessage(
            messages = messages,
            content = "Keep responses in character.",
            depth = 1,
            role = MessageRole.SYSTEM
        )

        assertEquals(5, injected.size)
        // Injected 1 before the end -> index 3
        assertEquals("Keep responses in character.", injected[3].toContentText())
        assertEquals(MessageRole.SYSTEM, injected[3].role)
        assertEquals("Message 4", injected[4].toContentText())
    }

    @Test
    fun testPresetMacrosCommentsTrimAndVariables() {
        val ctx = RoleplayPromptAssembler.PresetMacroContext(
            charName = "Lyra",
            userName = "Kai",
            personaDescription = "Tall traveler",
            scenario = "Rainy tavern",
        )
        val input = "{{// hidden note}}{{setvar::score::10}}{{addvar::score::5}}Hello {{user}} {{trim}}  \n  , welcome from {{char}}! Score={{getvar::score}} ({{persona}} @ {{scenario}})"
        val out = RoleplayPromptAssembler.evaluatePresetMacros(input, ctx)
        assertEquals("Hello Kai, welcome from Lyra! Score=15 (Tall traveler @ Rainy tavern)", out)
    }

    @Test
    fun testCompilePresetMessagesOrdersRelativeDepthAndPrefill() {
        val preset = ChatPreset(
            name = "Test Stack",
            prompts = listOf(
                PresetPromptBlock(
                    identifier = StandardPresetMarkers.MAIN,
                    name = "Main",
                    role = PresetBlockRole.SYSTEM,
                    content = "Main rules for {{char}}.",
                    enabled = true,
                ),
                PresetPromptBlock(
                    identifier = StandardPresetMarkers.CHAR_DESCRIPTION,
                    name = "Char Desc",
                    marker = true,
                    enabled = true,
                ),
                PresetPromptBlock(
                    identifier = StandardPresetMarkers.CHAT_HISTORY,
                    name = "Chat History",
                    marker = true,
                    enabled = true,
                ),
                PresetPromptBlock(
                    identifier = "depth_b",
                    name = "Depth B",
                    role = PresetBlockRole.SYSTEM,
                    content = "Second at depth 1",
                    enabled = true,
                    injectionPosition = PresetBlockPosition.IN_CHAT_DEPTH,
                    injectionDepth = 1,
                    injectionOrder = 200,
                ),
                PresetPromptBlock(
                    identifier = "depth_a",
                    name = "Depth A",
                    role = PresetBlockRole.SYSTEM,
                    content = "First at depth 1",
                    enabled = true,
                    injectionPosition = PresetBlockPosition.IN_CHAT_DEPTH,
                    injectionDepth = 1,
                    injectionOrder = 100,
                ),
                PresetPromptBlock(
                    identifier = StandardPresetMarkers.JAILBREAK,
                    name = "Post-History",
                    role = PresetBlockRole.SYSTEM,
                    content = "Stay vivid.",
                    enabled = true,
                ),
            ),
            formatting = PresetFormattingConfig(
                assistantPrefill = "*",
                postProcessing = PromptPostProcessingMode.NONE,
            ),
        )

        val compiled = RoleplayPromptAssembler.compilePresetMessages(
            RoleplayPromptAssembler.PresetCompilationInput(
                preset = preset,
                macroContext = RoleplayPromptAssembler.PresetMacroContext(
                    charName = "Lyra",
                    userName = "Kai",
                ),
                charDescriptionBlock = "Lyra is a bard.",
                historyMessages = listOf(
                    UIMessage.user("Hi Lyra"),
                    UIMessage.assistant("Hello Kai!"),
                    UIMessage.user("Play a song."),
                ),
            )
        )

        assertEquals(
            listOf(
                "Main rules for Lyra.",
                "Lyra is a bard.",
                "Hi Lyra",
                "Hello Kai!",
                "First at depth 1",
                "Second at depth 1",
                "Play a song.",
                "Stay vivid.",
                "*",
            ),
            compiled.map { it.toContentText() }
        )
        assertEquals(MessageRole.ASSISTANT, compiled.last().role)
    }

    @Test
    fun testPostProcessingModes() {
        val msgs = listOf(
            UIMessage.system("Sys 1"),
            UIMessage.system("Sys 2"),
            UIMessage.assistant("Greeting"),
            UIMessage.system("Mid-chat injection"),
            UIMessage.user("Hello"),
        )

        val merged = RoleplayPromptAssembler.applyPostProcessing(msgs, PromptPostProcessingMode.MERGE_CONSECUTIVE)
        assertEquals(4, merged.size)
        assertEquals("Sys 1\n\nSys 2", merged[0].toContentText())
        assertEquals(MessageRole.SYSTEM, merged[2].role)

        val semi = RoleplayPromptAssembler.applyPostProcessing(msgs, PromptPostProcessingMode.SEMI_STRICT)
        assertEquals(3, semi.size)
        assertEquals(MessageRole.SYSTEM, semi[0].role)
        assertEquals(MessageRole.ASSISTANT, semi[1].role)
        assertEquals(MessageRole.USER, semi[2].role)
        assertEquals("Mid-chat injection\n\nHello", semi[2].toContentText())

        val strict = RoleplayPromptAssembler.applyPostProcessing(msgs, PromptPostProcessingMode.STRICT)
        assertEquals(4, strict.size)
        assertEquals(MessageRole.SYSTEM, strict[0].role)
        assertEquals(MessageRole.USER, strict[1].role)
        assertEquals("[Start a new chat]", strict[1].toContentText())
        assertEquals(MessageRole.ASSISTANT, strict[2].role)
        assertEquals(MessageRole.USER, strict[3].role)

        val single = RoleplayPromptAssembler.applyPostProcessing(msgs, PromptPostProcessingMode.SINGLE_USER)
        assertEquals(1, single.size)
        assertEquals(MessageRole.USER, single[0].role)
        assertTrue(single[0].toContentText().contains("Sys 1"))
        assertTrue(single[0].toContentText().contains("Hello"))
    }

    @Test
    fun testPresetVariablesPropagateIntoDepthBlocksAndIncDecVars() {
        val preset = ChatPreset(
            name = "Vexa Style Toggle Propagation",
            prompts = listOf(
                PresetPromptBlock(
                    identifier = "cfg",
                    name = "Config",
                    role = PresetBlockRole.SYSTEM,
                    content = "{{setvar::hud_mode::compact}}Header {{incvar::step}} {{incvar::step}} {{decvar::step}}",
                    enabled = true,
                ),
                PresetPromptBlock(
                    identifier = StandardPresetMarkers.CHAT_HISTORY,
                    name = "Chat History",
                    marker = true,
                    systemPrompt = true,
                    enabled = true,
                ),
                PresetPromptBlock(
                    identifier = "depth_check",
                    name = "Depth Reader",
                    role = PresetBlockRole.SYSTEM,
                    content = "HUD={{getvar::hud_mode}}",
                    enabled = true,
                    injectionPosition = PresetBlockPosition.IN_CHAT_DEPTH,
                    injectionDepth = 0,
                ),
            ),
            formatting = PresetFormattingConfig(
                postProcessing = PromptPostProcessingMode.NONE,
            ),
        )

        val compiled = RoleplayPromptAssembler.compilePresetMessages(
            RoleplayPromptAssembler.PresetCompilationInput(
                preset = preset,
                macroContext = RoleplayPromptAssembler.PresetMacroContext(
                    charName = "Vexa",
                    userName = "Alex",
                ),
                historyMessages = listOf(UIMessage.user("Hello")),
            )
        )

        assertEquals(
            listOf("Header 1 2 1", "Hello", "HUD=compact"),
            compiled.map { it.toContentText() },
        )
    }

    @Test
    fun testVexaNestedNoopSetVarRollAndDoubleColonRandom() {
        val ctx = RoleplayPromptAssembler.PresetMacroContext(
            charName = "Vexa",
            userName = "Alex",
        )
        val evaluated = RoleplayPromptAssembler.evaluatePresetMacros(
            text = "{{// Vexa comment}}{{setvar::bondsTemplate::{{noop}}}}{{setvar::userTrack::Watch {{user}}}}{{getvar::bondsTemplate}}|{{getvar::userTrack}}|{{random::0::1::a::f}}|{{roll::1d20}}|{{noop}}",
            ctx = ctx,
        )
        val parts = evaluated.split("|")
        assertEquals(5, parts.size)
        assertEquals("", parts[0])
        assertEquals("Watch Alex", parts[1])
        assertTrue(parts[2] in setOf("0", "1", "a", "f"))
        assertTrue((parts[3].toIntOrNull() ?: 0) in 1..20)
        assertEquals("", parts[4])
    }
}
