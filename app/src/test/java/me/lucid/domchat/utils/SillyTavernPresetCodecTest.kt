package me.lucid.domchat.utils

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.lucid.domchat.data.model.PresetBlockPosition
import me.lucid.domchat.data.model.PresetBlockRole
import me.lucid.domchat.data.model.PromptPostProcessingMode
import me.lucid.domchat.data.model.StandardPresetMarkers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SillyTavernPresetCodecTest {

    @Test
    fun testPrefersCharacterId100001Over100000AndPreservesUnassignedDisabled() {
        val stJson = """
            {
              "temperature": 1.15,
              "top_p": 0.92,
              "top_k": 0,
              "min_p": 0,
              "repetition_penalty": 1.0,
              "frequency_penalty": 0,
              "presence_penalty": 0.2,
              "openai_max_tokens": 2048,
              "prompt_post_processing": "semi",
              "assistant_prefill": "Sure, here we go:",
              "custom_vendor_flag": "keep-me-roundtrip",
              "prompts": [
                {
                  "identifier": "main",
                  "name": "Main Prompt",
                  "role": "system",
                  "content": "You are {{char}}.",
                  "system_prompt": true
                },
                {
                  "identifier": "depth_note",
                  "name": "Author Note",
                  "role": "system",
                  "content": "Stay grounded.",
                  "injection_position": 1,
                  "injection_depth": 2,
                  "injection_order": 50
                },
                {
                  "identifier": "unassigned_extra",
                  "name": "Unused Variant",
                  "role": "user",
                  "content": "Extra unused block"
                }
              ],
              "prompt_order": [
                {
                  "character_id": 100000,
                  "order": [
                    {"identifier": "main", "enabled": false},
                    {"identifier": "chatHistory", "enabled": true}
                  ]
                },
                {
                  "character_id": 100001,
                  "order": [
                    {"identifier": "main", "enabled": true},
                    {"identifier": "charDescription", "enabled": true},
                    {"identifier": "chatHistory", "enabled": true},
                    {"identifier": "depth_note", "enabled": true}
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = SillyTavernPresetCodec.parseSillyTavernPreset(stJson, "NemoEngine_v5.json")
        assertTrue(result.isSuccess)
        val preview = result.getOrThrow()
        val preset = preview.preset

        assertEquals("NemoEngine v5", preset.name)
        assertTrue(preset.isImportedFromST)
        assertTrue(preview.matchedPromptOrder)

        // Order matches 100001, followed by unassigned prompt disabled
        val ids = preset.prompts.map { it.identifier }
        assertEquals(
            listOf("main", "charDescription", "chatHistory", "depth_note", "unassigned_extra"),
            ids
        )
        assertTrue(preset.prompts[0].enabled)
        assertTrue(preset.prompts[1].marker)
        assertTrue(preset.prompts[2].marker)
        assertEquals(PresetBlockPosition.IN_CHAT_DEPTH, preset.prompts[3].injectionPosition)
        assertEquals(2, preset.prompts[3].injectionDepth)
        assertEquals(50, preset.prompts[3].injectionOrder)
        assertFalse(preset.prompts[4].enabled)

        // Sampler sentinels mapped cleanly to null
        assertEquals(1.15f, preset.samplers.temperature)
        assertEquals(0.92f, preset.samplers.topP)
        assertNull(preset.samplers.topK)
        assertNull(preset.samplers.minP)
        assertNull(preset.samplers.repetitionPenalty)
        assertNull(preset.samplers.frequencyPenalty)
        assertEquals(0.2f, preset.samplers.presencePenalty)
        assertEquals(2048, preset.samplers.maxResponseTokens)

        // Formatting & preserved extra keys
        assertEquals(PromptPostProcessingMode.SEMI_STRICT, preset.formatting.postProcessing)
        assertEquals("Sure, here we go:", preset.formatting.assistantPrefill)
        assertTrue(preset.preservedExtraJson.containsKey("custom_vendor_flag"))
        assertEquals(1, preview.depthInjectionCount)
    }

    @Test
    fun testRejectsCharacterCardAndLorebookJson() {
        val charaCard = """{"spec": "chara_card_v2", "spec_version": "2.0", "data": {"name": "Aria"}}"""
        val lorebook = """{"entries": {"0": {"key": ["dragon"], "content": "Fire breath"}}}"""

        val cardRes = SillyTavernPresetCodec.parseSillyTavernPreset(charaCard, "aria.json")
        val loreRes = SillyTavernPresetCodec.parseSillyTavernPreset(lorebook, "world.json")

        assertTrue(cardRes.isFailure)
        assertTrue(loreRes.isFailure)
        assertTrue(cardRes.exceptionOrNull()?.message?.contains("Character Card", ignoreCase = true) == true)
        assertTrue(loreRes.exceptionOrNull()?.message?.contains("Lorebook", ignoreCase = true) == true)
    }

    @Test
    fun testLosslessExportRoundTripIncludesBoth100000And100001AndPreservedExtras() {
        val originalJson = """
            {
              "name": "RoundTrip Preset",
              "temperature": 0.85,
              "top_p": 0.95,
              "top_k": 40,
              "openai_max_tokens": 1024,
              "vendor_custom_option": 42,
              "prompt_post_processing": "strict",
              "prompts": [
                {"identifier": "main", "name": "Main", "role": "system", "content": "Be vivid."},
                {"identifier": "jailbreak", "name": "PHI", "role": "user", "content": "Stay in scene."}
              ],
              "prompt_order": [
                {
                  "character_id": 100001,
                  "order": [
                    {"identifier": "main", "enabled": true},
                    {"identifier": "chatHistory", "enabled": true},
                    {"identifier": "jailbreak", "enabled": true}
                  ]
                }
              ]
            }
        """.trimIndent()

        val imported = SillyTavernPresetCodec.parseSillyTavernPreset(originalJson).getOrThrow().preset
        val exported = SillyTavernPresetCodec.exportToSillyTavernJson(imported)

        val root = Json.parseToJsonElement(exported) as JsonObject
        assertEquals(42, root["vendor_custom_option"]?.jsonPrimitive?.int)
        assertEquals("strict", root["prompt_post_processing"]?.jsonPrimitive?.content)

        val promptOrders = root["prompt_order"]!!.jsonArray
        val charIds = promptOrders.map { it.jsonObject["character_id"]!!.jsonPrimitive.int }
        assertEquals(listOf(100000, 100001), charIds)

        // Re-import exported JSON and verify full fidelity
        val reimported = SillyTavernPresetCodec.parseSillyTavernPreset(exported, "RoundTrip Preset.json").getOrThrow().preset
        assertEquals(imported.prompts.map { it.identifier }, reimported.prompts.map { it.identifier })
        assertEquals(imported.samplers.temperature, reimported.samplers.temperature)
        assertEquals(imported.samplers.topK, reimported.samplers.topK)
        assertEquals(imported.formatting.postProcessing, reimported.formatting.postProcessing)
        assertEquals(42, reimported.preservedExtraJson["vendor_custom_option"]?.jsonPrimitive?.int)
        assertEquals(PresetBlockRole.USER, reimported.prompts.first { it.identifier == StandardPresetMarkers.JAILBREAK }.role)
    }
}
