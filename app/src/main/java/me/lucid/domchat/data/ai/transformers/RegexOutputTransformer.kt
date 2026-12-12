package me.lucid.domchat.data.ai.transformers

import me.lucid.ai.core.MessageRole
import me.lucid.ai.ui.UIMessage
import me.lucid.ai.ui.UIMessagePart
import me.lucid.domchat.data.datastore.SettingsStore
import me.lucid.domchat.data.datastore.getActivePersona
import me.lucid.domchat.data.datastore.getActiveRegexRules
import me.lucid.domchat.data.model.AssistantAffectScope
import me.lucid.domchat.data.model.PresetRegexRule
import me.lucid.domchat.data.model.replaceRegexes
import me.lucid.domchat.utils.RegexApplyStage
import me.lucid.domchat.utils.SillyTavernRegexCodec
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

object RegexOutputTransformer : OutputMessageTransformer, KoinComponent {
    override suspend fun visualTransform(
        ctx: TransformerContext,
        messages: List<UIMessage>,
    ): List<UIMessage> {
        val assistant = ctx.assistant
        val displaySetting = runCatching { get<SettingsStore>().settingsFlow.value.displaySetting }.getOrNull()
        val globalAndPresetRules = displaySetting?.getActiveRegexRules(ctx.conversationActiveChatPresetId).orEmpty()
        if (assistant.regexes.isEmpty() && globalAndPresetRules.isEmpty()) return messages
        val userName = displaySetting?.getActivePersona()?.name.orEmpty()
        val charName = assistant.effectiveChatName
        val lastIdx = messages.lastIndex
        return messages.mapIndexed { msgIndex, message ->
            val depth = (lastIdx - msgIndex).coerceAtLeast(0)
            val scope = when (message.role) {
                MessageRole.ASSISTANT -> AssistantAffectScope.ASSISTANT
                else -> return@mapIndexed message // Skip non-assistant messages
            }
            message.copy(
                parts = message.parts.map { part ->
                    when (part) {
                        is UIMessagePart.Text -> {
                            val afterAssistant = part.text.replaceRegexes(
                                assistant = assistant,
                                scope = scope,
                                visual = false,
                                userNickname = userName,
                            )
                            val finalText = SillyTavernRegexCodec.applyRegexRules(
                                text = afterAssistant,
                                rules = globalAndPresetRules,
                                targetPlacement = PresetRegexRule.PLACEMENT_AI_OUTPUT,
                                stage = RegexApplyStage.PERSIST,
                                depth = depth,
                                charName = charName,
                                userName = userName,
                            )
                            part.copy(text = finalText)
                        }

                        is UIMessagePart.Reasoning -> {
                            val afterAssistant = part.reasoning.replaceRegexes(
                                assistant = assistant,
                                scope = scope,
                                visual = false,
                                userNickname = userName,
                            )
                            val finalReasoning = SillyTavernRegexCodec.applyRegexRules(
                                text = afterAssistant,
                                rules = globalAndPresetRules,
                                targetPlacement = PresetRegexRule.PLACEMENT_REASONING,
                                stage = RegexApplyStage.PERSIST,
                                depth = depth,
                                charName = charName,
                                userName = userName,
                            )
                            part.copy(reasoning = finalReasoning)
                        }

                        else -> part
                    }
                }
            )
        }
    }
}
