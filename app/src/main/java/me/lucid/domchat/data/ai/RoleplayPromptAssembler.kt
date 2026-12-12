package me.lucid.domchat.data.ai

import me.lucid.ai.core.MessageRole
import me.lucid.ai.ui.UIMessage
import me.lucid.ai.ui.UIMessagePart
import me.lucid.domchat.data.model.Assistant
import me.lucid.domchat.data.model.ChatPreset
import me.lucid.domchat.data.model.PresetBlockPosition
import me.lucid.domchat.data.model.PresetBlockRole
import me.lucid.domchat.data.model.PromptPostProcessingMode
import me.lucid.domchat.data.model.StandardPresetMarkers
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/**
 * SillyTavern-grade Roleplay Prompt & Macro Assembler.
 * Handles SillyTavern Chat Completion Presets, depth-based prompt injection,
 * stateful preset variables (`setvar`/`getvar`/`addvar`/`incvar`/`decvar` and global vars),
 * nested-brace macro blocks, `{{noop}}`/`{{roll::NdM}}`/`{{random::...}}`, comment/trim stripping,
 * non-recursive single-pass macro evaluation, and prompt post-processing.
 */
object RoleplayPromptAssembler {

    private val TRIM_MACRO_REGEX = Regex("""[ \t\r\n]*\{\{trim\}\}[ \t\r\n]*""", RegexOption.IGNORE_CASE)
    private val NOOP_MACRO_REGEX = Regex("""\{\{noop\}\}""", RegexOption.IGNORE_CASE)
    private val DICE_ROLL_REGEX = Regex("""^(\d{0,3})d(\d{1,6})([+-]\d{1,6})?$""", RegexOption.IGNORE_CASE)

    private val MACRO_SINGLE_PASS_REGEX = Regex(
        """\{\{(char|char_name|user|user_name|user_pronouns|user_pronoun|pronouns|sub|obj|poss|poss_p|ref|bot|model|time|date|newline|noop|persona|description|personality|scenario|original|lastMessage|lastUserMessage|lastCharMessage|random::[^}]+|roll::[^}]+)\}\}|\{(char|char_name|user|user_name|bot)\}|<(?i:char|user|bot)>""",
        RegexOption.IGNORE_CASE
    )

    private val sharedGlobalVariables = ConcurrentHashMap<String, String>()

    fun globalVariablesSnapshot(): MutableMap<String, String> = HashMap(sharedGlobalVariables)

    fun seedGlobalVariablesFromPreset(preset: ChatPreset?) {
        if (preset == null) return
        val dummyCtx = PresetMacroContext(
            charName = "",
            userName = "",
            variables = globalVariablesSnapshot(),
        )
        preset.prompts.asSequence().filter { it.enabled && !it.marker }.forEach { block ->
            if (block.content.contains("globalvar::", ignoreCase = true)) {
                processVariableMacros(block.content, dummyCtx)
            }
        }
    }

    data class PresetMacroContext(
        val charName: String,
        val userName: String,
        val modelName: String = "",
        val lastMessage: String = "",
        val lastUserMessage: String = "",
        val lastCharMessage: String = "",
        val userPronouns: String = "",
        val personaDescription: String = "",
        val charDescription: String = "",
        val charPersonality: String = "",
        val scenario: String = "",
        val original: String = "",
        val variables: MutableMap<String, String> = mutableMapOf(),
    )

    /**
     * Replaces standard SillyTavern macros across arbitrary prompt text in a single pass.
     * Prevents macro recursion where user input or character name containing macros triggers secondary replacements.
     */
    fun evaluateMacros(
        text: String,
        charName: String,
        userName: String,
        modelName: String = "",
        lastMessage: String = "",
        lastUserMessage: String = "",
        lastCharMessage: String = "",
        userPronouns: String = "",
    ): String {
        return evaluatePresetMacros(
            text = text,
            ctx = PresetMacroContext(
                charName = charName,
                userName = userName,
                modelName = modelName,
                lastMessage = lastMessage,
                lastUserMessage = lastUserMessage,
                lastCharMessage = lastCharMessage,
                userPronouns = userPronouns,
            )
        )
    }

    /**
     * Evaluates SillyTavern preset macros including `{{// comments}}`, `{{setvar}}`/`{{getvar}}`/`{{addvar}}`,
     * `{{trim}}`, `{{newline}}`, `{{persona}}`, `{{description}}`, `{{personality}}`, `{{scenario}}`, and `{{original}}`.
     */
    fun evaluatePresetMacros(
        text: String,
        ctx: PresetMacroContext,
    ): String {
        if (text.isBlank()) return ""

        // 1. Strip ST inline comments {{// ...}} cleanly (including nested braces)
        var working = stripCommentMacros(text)

        // 2. Strip {{noop}} early so nested {{setvar::x::{{noop}}}} stores ""
        if (working.contains("noop", ignoreCase = true)) {
            working = NOOP_MACRO_REGEX.replace(working, "")
        }

        // 3. Process stateful preset variables with brace-counting so nested {{char}}/{{roll::...}} stay intact
        if (working.contains("var::", ignoreCase = true)) {
            working = processVariableMacros(working, ctx)
        }

        val timeStr by lazy { SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date()) }
        val dateStr by lazy { SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(Date()) }

        // 4. Single-pass macro substitution (non-recursive)
        working = MACRO_SINGLE_PASS_REGEX.replace(working) { match ->
            val value = match.value
            val macroKey = when {
                value.startsWith("{{") && value.endsWith("}}") -> value.substring(2, value.length - 2)
                value.startsWith("{") && value.endsWith("}") -> value.substring(1, value.length - 1)
                value.startsWith("<") && value.endsWith(">") -> value.substring(1, value.length - 1)
                else -> value
            }.lowercase(Locale.ROOT)
            when {
                macroKey == "char" || macroKey == "char_name" || macroKey == "bot" -> ctx.charName
                macroKey == "user" || macroKey == "user_name" -> ctx.userName
                macroKey == "user_pronouns" || macroKey == "user_pronoun" || macroKey == "pronouns" -> ctx.userPronouns
                macroKey == "sub" -> pronounParts(ctx.userPronouns).sub
                macroKey == "obj" -> pronounParts(ctx.userPronouns).obj
                macroKey == "poss" -> pronounParts(ctx.userPronouns).poss
                macroKey == "poss_p" -> pronounParts(ctx.userPronouns).possP
                macroKey == "ref" -> pronounParts(ctx.userPronouns).ref
                macroKey == "model" -> ctx.modelName
                macroKey == "time" -> timeStr
                macroKey == "date" -> dateStr
                macroKey == "newline" -> "\n"
                macroKey == "noop" -> ""
                macroKey == "persona" -> ctx.personaDescription
                macroKey == "description" -> ctx.charDescription
                macroKey == "personality" -> ctx.charPersonality
                macroKey == "scenario" -> ctx.scenario
                macroKey == "original" -> ctx.original
                macroKey.startsWith("random::") -> {
                    val rawOptions = value.removePrefix("{{").substringAfter("::").removeSuffix("}}")
                    val options = if (rawOptions.contains("::")) {
                        rawOptions.split("::").map { it.trim() }.filter { it.isNotEmpty() }
                    } else {
                        rawOptions.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    }
                    if (options.isNotEmpty()) options[Random.nextInt(options.size)] else ""
                }
                macroKey.startsWith("roll::") -> {
                    val expr = value.removePrefix("{{").substringAfter("::").removeSuffix("}}").trim()
                    evaluateDiceRoll(expr)
                }
                macroKey == "lastmessage" -> ctx.lastMessage
                macroKey == "lastusermessage" -> ctx.lastUserMessage
                macroKey == "lastcharmessage" -> ctx.lastCharMessage
                else -> match.value
            }
        }

        // 5. Collapse whitespace around {{trim}}
        if (working.contains("{{trim}}", ignoreCase = true)) {
            working = TRIM_MACRO_REGEX.replace(working, "")
        }

        return working
    }

    private fun stripCommentMacros(text: String): String {
        if (!text.contains("{{//")) return text
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            if (text.startsWith("{{//", i)) {
                var depth = 1
                var j = i + 4
                while (j < text.length - 1 && depth > 0) {
                    if (text[j] == '{' && text[j + 1] == '{') {
                        depth++
                        j += 2
                    } else if (text[j] == '}' && text[j + 1] == '}') {
                        depth--
                        j += 2
                    } else {
                        j++
                    }
                }
                i = if (depth == 0) j else text.length
            } else {
                out.append(text[i])
                i++
            }
        }
        return out.toString()
    }

    private fun processVariableMacros(text: String, ctx: PresetMacroContext): String {
        val prefixes = listOf(
            "setglobalvar::", "getglobalvar::", "addglobalvar::",
            "setvar::", "getvar::", "addvar::", "incvar::", "decvar::",
        )
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            if (i + 1 < text.length && text[i] == '{' && text[i + 1] == '{') {
                val matchedPrefix = prefixes.firstOrNull { prefix ->
                    text.regionMatches(i + 2, prefix, 0, prefix.length, ignoreCase = true)
                }
                if (matchedPrefix != null) {
                    var depth = 1
                    var j = i + 2
                    while (j < text.length - 1 && depth > 0) {
                        if (text[j] == '{' && text[j + 1] == '{') {
                            depth++
                            j += 2
                        } else if (text[j] == '}' && text[j + 1] == '}') {
                            depth--
                            j += 2
                        } else {
                            j++
                        }
                    }
                    if (depth == 0) {
                        val inner = text.substring(i + 2, j - 2)
                        val firstSep = inner.indexOf("::")
                        val op = inner.substring(0, firstSep).lowercase(Locale.ROOT)
                        val rest = inner.substring(firstSep + 2)
                        val secondSep = rest.indexOf("::")
                        val key = (if (secondSep >= 0) rest.substring(0, secondSep) else rest).trim()
                        val arg = if (secondSep >= 0) rest.substring(secondSep + 2) else ""
                        val isGlobal = op.contains("global")

                        val replacement = when (op) {
                            "setvar", "setglobalvar" -> {
                                ctx.variables[key] = arg
                                if (isGlobal) sharedGlobalVariables[key] = arg
                                ""
                            }
                            "getvar", "getglobalvar" -> {
                                ctx.variables[key]
                                    ?: (if (isGlobal) sharedGlobalVariables[key] else null)
                                    ?: ""
                            }
                            "addvar", "addglobalvar" -> {
                                val existing = ctx.variables[key]
                                    ?: (if (isGlobal) sharedGlobalVariables[key] else null)
                                    ?: ""
                                val a = existing.toDoubleOrNull()
                                val b = arg.toDoubleOrNull()
                                val updated = if (a != null && b != null) {
                                    val sum = a + b
                                    if (sum % 1.0 == 0.0) sum.toLong().toString() else sum.toString()
                                } else {
                                    existing + arg
                                }
                                ctx.variables[key] = updated
                                if (isGlobal) sharedGlobalVariables[key] = updated
                                ""
                            }
                            "incvar", "decvar" -> {
                                val existing = ctx.variables[key]?.toDoubleOrNull() ?: 0.0
                                val next = if (op == "incvar") existing + 1.0 else existing - 1.0
                                val formatted = if (next % 1.0 == 0.0) next.toLong().toString() else next.toString()
                                ctx.variables[key] = formatted
                                formatted
                            }
                            else -> ""
                        }
                        out.append(replacement)
                        i = j
                        continue
                    }
                }
            }
            out.append(text[i])
            i++
        }
        return out.toString()
    }

    private fun evaluateDiceRoll(expr: String): String {
        val m = DICE_ROLL_REGEX.matchEntire(expr.trim()) ?: return expr
        val count = (m.groupValues[1].toIntOrNull() ?: 1).coerceIn(1, 100)
        val sides = (m.groupValues[2].toIntOrNull() ?: 20).coerceIn(1, 1_000_000)
        val mod = m.groupValues[3].toIntOrNull() ?: 0
        var total = mod
        repeat(count) {
            total += Random.nextInt(1, sides + 1)
        }
        return total.toString()
    }

    data class PresetCompilationInput(
        val preset: ChatPreset,
        val macroContext: PresetMacroContext,
        val worldInfoBefore: String = "",
        val worldInfoAfter: String = "",
        val personaBlock: String = "",
        val charDescriptionBlock: String = "",
        val charPersonalityBlock: String = "",
        val scenarioBlock: String = "",
        val exampleDialogueBlock: String = "",
        val extraSystemPreamble: String = "",
        val extraSystemPostamble: String = "",
        val historyMessages: List<UIMessage>,
        val generationTrigger: String = "normal",
    )

    /**
     * Compiles a full SillyTavern [ChatPreset] stack into an ordered list of [UIMessage]s:
     * - Walks enabled relative prompt blocks and markers in exact `preset.prompts` order
     * - Injects enabled In-Chat @ Depth blocks into `historyMessages` sorted by `injectionOrder`
     * - Appends optional `assistantPrefill`
     * - Applies [PromptPostProcessingMode] safely without breaking tool call/result sequences
     */
    fun compilePresetMessages(input: PresetCompilationInput): List<UIMessage> {
        val preset = input.preset
        val ctx = input.macroContext
        val formatting = preset.formatting

        fun PresetBlockRole.toMessageRole(): MessageRole = when (this) {
            PresetBlockRole.SYSTEM -> MessageRole.SYSTEM
            PresetBlockRole.USER -> MessageRole.USER
            PresetBlockRole.ASSISTANT -> MessageRole.ASSISTANT
        }

        fun formatTemplate(template: String, token: String, payload: String): String {
            if (payload.isBlank()) return ""
            val replaced = when {
                template.contains(token) -> template.replace(token, payload)
                template.contains("{0}") -> template.replace("{0}", payload)
                template.isBlank() -> payload
                else -> "$template\n$payload"
            }
            return evaluatePresetMacros(replaced, ctx).trim()
        }

        val enabledBlocks = preset.prompts.filter { block ->
            block.enabled && (block.injectionTriggers.isEmpty() ||
                block.injectionTriggers.any { it.equals(input.generationTrigger, ignoreCase = true) })
        }

        val depthBlocks = enabledBlocks
            .filter { !it.marker && it.injectionPosition == PresetBlockPosition.IN_CHAT_DEPTH }
            .sortedBy { it.injectionOrder }

        val compiled = mutableListOf<UIMessage>()
        if (input.extraSystemPreamble.isNotBlank()) {
            compiled += UIMessage.system(input.extraSystemPreamble.trim())
        }

        var chatHistoryEmitted = false
        val relativeBlocks = enabledBlocks.filter { it.marker || it.injectionPosition == PresetBlockPosition.RELATIVE }

        relativeBlocks.forEach { block ->
            if (block.marker) {
                when (block.identifier) {
                    StandardPresetMarkers.WORLD_INFO_BEFORE -> {
                        val text = formatTemplate(formatting.wiFormat, "{0}", input.worldInfoBefore)
                        if (text.isNotBlank()) compiled += UIMessage.system(text)
                    }
                    StandardPresetMarkers.WORLD_INFO_AFTER -> {
                        val text = formatTemplate(formatting.wiFormat, "{0}", input.worldInfoAfter)
                        if (text.isNotBlank()) compiled += UIMessage.system(text)
                    }
                    StandardPresetMarkers.PERSONA_DESCRIPTION -> {
                        if (input.personaBlock.isNotBlank()) {
                            compiled += UIMessage.system(input.personaBlock.trim())
                        }
                    }
                    StandardPresetMarkers.CHAR_DESCRIPTION -> {
                        if (input.charDescriptionBlock.isNotBlank()) {
                            compiled += UIMessage.system(input.charDescriptionBlock.trim())
                        }
                    }
                    StandardPresetMarkers.CHAR_PERSONALITY -> {
                        val text = formatTemplate(formatting.personalityFormat, "{{personality}}", input.charPersonalityBlock)
                        if (text.isNotBlank()) compiled += UIMessage.system(text)
                    }
                    StandardPresetMarkers.SCENARIO -> {
                        val text = formatTemplate(formatting.scenarioFormat, "{{scenario}}", input.scenarioBlock)
                        if (text.isNotBlank()) compiled += UIMessage.system(text)
                    }
                    StandardPresetMarkers.DIALOGUE_EXAMPLES -> {
                        if (input.exampleDialogueBlock.isNotBlank()) {
                            compiled += UIMessage.system(input.exampleDialogueBlock.trim())
                        }
                    }
                    StandardPresetMarkers.CHAT_HISTORY -> {
                        if (input.extraSystemPostamble.isNotBlank()) {
                            compiled += UIMessage.system(input.extraSystemPostamble.trim())
                        }
                        // Evaluate depth injections here so variables set in pre-history blocks are live
                        compiled.addAll(
                            injectDepthBlocks(
                                historyMessages = input.historyMessages,
                                depthBlocks = depthBlocks,
                                ctx = ctx,
                            )
                        )
                        chatHistoryEmitted = true
                    }
                }
            } else {
                val evaluated = evaluatePresetMacros(block.content, ctx).trim()
                if (evaluated.isNotBlank()) {
                    compiled += UIMessage(
                        role = block.role.toMessageRole(),
                        parts = listOf(UIMessagePart.Text(evaluated)),
                    )
                }
            }
        }

        if (!chatHistoryEmitted) {
            if (input.extraSystemPostamble.isNotBlank()) {
                compiled += UIMessage.system(input.extraSystemPostamble.trim())
            }
            compiled.addAll(
                injectDepthBlocks(
                    historyMessages = input.historyMessages,
                    depthBlocks = depthBlocks,
                    ctx = ctx,
                )
            )
        }

        // Optional assistant prefill
        val evaluatedPrefill = evaluatePresetMacros(formatting.assistantPrefill, ctx)
        if (evaluatedPrefill.isNotBlank()) {
            compiled += UIMessage(
                role = MessageRole.ASSISTANT,
                parts = listOf(UIMessagePart.Text(evaluatedPrefill)),
            )
        }

        val effectivePostProcessing = if (
            formatting.postProcessing == PromptPostProcessingMode.NONE &&
            formatting.squashSystemMessages
        ) {
            PromptPostProcessingMode.MERGE_CONSECUTIVE
        } else {
            formatting.postProcessing
        }

        return applyPostProcessing(compiled, effectivePostProcessing)
    }

    private fun injectDepthBlocks(
        historyMessages: List<UIMessage>,
        depthBlocks: List<me.lucid.domchat.data.model.PresetPromptBlock>,
        ctx: PresetMacroContext,
    ): List<UIMessage> {
        if (depthBlocks.isEmpty()) return historyMessages
        val result = historyMessages.toMutableList()
        // Evaluate in injectionOrder and insert into history at depth from the end.
        // Group by target depth so higher injectionOrder appears after lower injectionOrder at the same depth.
        val groupedByDepth = depthBlocks.groupBy { it.injectionDepth.coerceAtLeast(0) }
        val sortedDepths = groupedByDepth.keys.sortedDescending()
        for (depth in sortedDepths) {
            val blocksAtDepth = groupedByDepth[depth].orEmpty()
            val messagesToInsert = blocksAtDepth.mapNotNull { block ->
                val text = evaluatePresetMacros(block.content, ctx).trim()
                if (text.isBlank()) {
                    null
                } else {
                    val role = when (block.role) {
                        PresetBlockRole.SYSTEM -> MessageRole.SYSTEM
                        PresetBlockRole.USER -> MessageRole.USER
                        PresetBlockRole.ASSISTANT -> MessageRole.ASSISTANT
                    }
                    UIMessage(role = role, parts = listOf(UIMessagePart.Text(text)))
                }
            }
            if (messagesToInsert.isEmpty()) continue
            var targetIndex = (result.size - depth).coerceIn(0, result.size)
            while (targetIndex > 0 && targetIndex < result.size && result[targetIndex].role == MessageRole.TOOL) {
                targetIndex--
            }
            result.addAll(targetIndex, messagesToInsert)
        }
        return result
    }

    /**
     * Applies SillyTavern Prompt Post-Processing modes without corrupting tool calls/results or media parts.
     */
    fun applyPostProcessing(
        messages: List<UIMessage>,
        mode: PromptPostProcessingMode,
    ): List<UIMessage> {
        if (messages.isEmpty() || mode == PromptPostProcessingMode.NONE) return messages

        fun isPureTextMessage(msg: UIMessage): Boolean =
            msg.parts.isNotEmpty() && msg.parts.all { it is UIMessagePart.Text }

        fun mergeConsecutive(input: List<UIMessage>): List<UIMessage> {
            val merged = mutableListOf<UIMessage>()
            for (msg in input) {
                val prev = merged.lastOrNull()
                if (prev != null && prev.role == msg.role && isPureTextMessage(prev) && isPureTextMessage(msg)) {
                    val prevText = prev.toContentText()
                    val curText = msg.toContentText()
                    val combined = when {
                        prevText.isBlank() -> curText
                        curText.isBlank() -> prevText
                        else -> "$prevText\n\n$curText"
                    }
                    merged[merged.lastIndex] = prev.copy(parts = listOf(UIMessagePart.Text(combined)))
                } else {
                    merged += msg
                }
            }
            return merged
        }

        fun demoteNonLeadingSystem(input: List<UIMessage>): List<UIMessage> {
            var seenNonSystem = false
            return input.map { msg ->
                if (msg.role != MessageRole.SYSTEM) {
                    seenNonSystem = true
                    msg
                } else if (seenNonSystem) {
                    msg.copy(role = MessageRole.USER)
                } else {
                    msg
                }
            }
        }

        return when (mode) {
            PromptPostProcessingMode.NONE -> messages
            PromptPostProcessingMode.MERGE_CONSECUTIVE -> mergeConsecutive(messages)
            PromptPostProcessingMode.SEMI_STRICT -> mergeConsecutive(demoteNonLeadingSystem(messages))
            PromptPostProcessingMode.STRICT -> {
                val semi = mergeConsecutive(demoteNonLeadingSystem(messages)).toMutableList()
                val firstNonSystemIdx = semi.indexOfFirst { it.role != MessageRole.SYSTEM }
                if (firstNonSystemIdx >= 0 && semi[firstNonSystemIdx].role == MessageRole.ASSISTANT) {
                    semi.add(
                        firstNonSystemIdx,
                        UIMessage(
                            role = MessageRole.USER,
                            parts = listOf(UIMessagePart.Text("[Start a new chat]")),
                        )
                    )
                }
                mergeConsecutive(semi)
            }
            PromptPostProcessingMode.SINGLE_USER -> {
                val hasNonText = messages.any { !isPureTextMessage(it) }
                if (hasNonText) {
                    // Preserve tool/image payloads by falling back to strict merge
                    applyPostProcessing(messages, PromptPostProcessingMode.STRICT)
                } else {
                    val flattened = messages.mapNotNull { msg ->
                        val content = msg.toContentText().trim()
                        if (content.isBlank()) null else content
                    }.joinToString("\n\n")
                    if (flattened.isBlank()) emptyList() else listOf(UIMessage.user(flattened))
                }
            }
        }
    }

    /** Parses a slash-separated pronoun string (e.g. "he/him/his/himself") into its five grammatical cases. */
    private fun pronounParts(pronouns: String): PronounParts {
        val parts = pronouns.split("/").map { it.trim() }.filter { it.isNotEmpty() }
        val sub = parts.getOrElse(0) { "" }
        val obj = parts.getOrElse(1) { "" }
        val poss = parts.getOrElse(2) { obj }
        val possP = parts.getOrElse(3) { poss }
        val ref = parts.getOrElse(4) { reflexiveFor(obj) }
        return PronounParts(sub, obj, poss, possP, ref)
    }

    private fun reflexiveFor(obj: String): String {
        return when (obj.lowercase()) {
            "them" -> "themselves"
            else -> if (obj.isNotBlank()) obj + "self" else ""
        }
    }

    private data class PronounParts(
        val sub: String,
        val obj: String,
        val poss: String,
        val possP: String,
        val ref: String,
    )

    /**
     * Injects an Author's Note or directive at depth D from the end of the message list.
     * Depth 0 = injected as the very last message.
     * Depth 3 = injected 3 messages before the final message.
     */
    fun injectAuthorsNote(
        messages: List<UIMessage>,
        authorsNote: String,
        depth: Int = 3,
        role: MessageRole = MessageRole.SYSTEM
    ): List<UIMessage> {
        if (authorsNote.isBlank() || messages.isEmpty()) return messages

        var targetIndex = (messages.size - depth).coerceIn(0, messages.size)
        // Prevent inserting between tool call and tool result
        while (targetIndex > 0 && targetIndex < messages.size && messages[targetIndex].role == MessageRole.TOOL) {
            targetIndex--
        }

        val noteText = if (role == MessageRole.USER) {
            "[Author's Note: ${authorsNote.trim()}]"
        } else {
            authorsNote.trim()
        }

        val noteMsg = UIMessage(
            role = role,
            parts = listOf(UIMessagePart.Text(text = noteText))
        )

        val result = messages.toMutableList()
        result.add(targetIndex, noteMsg)
        return result
    }

    /**
     * Injects an arbitrary directive or preset message at depth D from the end of the message list.
     */
    fun injectPresetMessage(
        messages: List<UIMessage>,
        content: String,
        depth: Int = 0,
        role: MessageRole = MessageRole.SYSTEM
    ): List<UIMessage> {
        if (content.isBlank() || messages.isEmpty()) return messages

        var targetIndex = (messages.size - depth).coerceIn(0, messages.size)
        while (targetIndex > 0 && targetIndex < messages.size && messages[targetIndex].role == MessageRole.TOOL) {
            targetIndex--
        }

        val noteMsg = UIMessage(
            role = role,
            parts = listOf(UIMessagePart.Text(text = content.trim()))
        )

        val result = messages.toMutableList()
        result.add(targetIndex, noteMsg)
        return result
    }

    /**
     * Builds structured roleplay system prompts preserving separated SillyTavern blocks.
     */
    fun assembleSystemPrompt(
        globalPrompt: String?,
        assistant: Assistant,
        userName: String,
        modelName: String = ""
    ): String {
        val builder = StringBuilder()

        // 1. Global Roleplay Directive / Master Jailbreak
        if (!globalPrompt.isNullOrBlank()) {
            builder.append(evaluateMacros(globalPrompt.trim(), assistant.name, userName, modelName))
                .append("\n\n")
        }

        // 2. Character Persona & Core System Prompt
        if (assistant.systemPrompt.isNotBlank()) {
            builder.append(evaluateMacros(assistant.systemPrompt.trim(), assistant.name, userName, modelName))
                .append("\n\n")
        }

        return builder.toString().trim()
    }
}
