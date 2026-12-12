package me.lucid.domchat.utils

import me.lucid.domchat.data.ai.RoleplayPromptAssembler
import me.lucid.domchat.data.model.PresetRegexRule
import me.lucid.domchat.ui.components.richtext.RichHtmlDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SillyTavernRegexCodecTest {

    @Test
    fun testParseSingleAndArrayStRegexJsonAndRoundTrip() {
        val singleJson = """
            {
              "id": "rule-1",
              "scriptName": "Vexa Colored Dialogue",
              "findRegex": "/\"([^\"\\\\]*(?:\\\\.[^\"\\\\]*)*)\"/g",
              "replaceString": "<span style=\"color: #ffb7c5;\">\"$1\"</span>",
              "trimStrings": [],
              "placement": [2],
              "disabled": false,
              "markdownOnly": true,
              "promptOnly": false,
              "runOnEdit": false,
              "substituteRegex": 0,
              "minDepth": 0,
              "maxDepth": 5
            }
        """.trimIndent()

        val parsed = SillyTavernRegexCodec.parseSillyTavernRegexes(singleJson, "vexa.json").getOrThrow()
        assertEquals(1, parsed.size)
        val rule = parsed.first()
        assertEquals("Vexa Colored Dialogue", rule.scriptName)
        assertTrue(rule.enabled)
        assertTrue(rule.markdownOnly)
        assertFalse(rule.promptOnly)
        assertEquals(0, rule.minDepth)
        assertEquals(5, rule.maxDepth)

        val rendered = SillyTavernRegexCodec.applyRegexRules(
            text = """She smiled. "Hello there!" Then waved. "Nice day!" """,
            rules = parsed,
            targetPlacement = PresetRegexRule.PLACEMENT_AI_OUTPUT,
            stage = RegexApplyStage.DISPLAY,
            depth = 2,
        )
        assertTrue(rendered.contains("""<span style="color: #ffb7c5;">"Hello there!"</span>"""))
        assertTrue(rendered.contains("""<span style="color: #ffb7c5;">"Nice day!"</span>"""))

        // Depth beyond maxDepth should be skipped
        val skipped = SillyTavernRegexCodec.applyRegexRules(
            text = """"Too old"""",
            rules = parsed,
            targetPlacement = PresetRegexRule.PLACEMENT_AI_OUTPUT,
            stage = RegexApplyStage.DISPLAY,
            depth = 6,
        )
        assertEquals(""""Too old"""", skipped)

        // Export & re-import round-trip
        val exported = SillyTavernRegexCodec.exportSingleRegexJson(rule)
        val reimported = SillyTavernRegexCodec.parseSillyTavernRegexes(exported).getOrThrow().first()
        assertEquals(rule.scriptName, reimported.scriptName)
        assertEquals(rule.findRegex, reimported.findRegex)
        assertEquals(rule.replaceString, reimported.replaceString)
        assertEquals(rule.markdownOnly, reimported.markdownOnly)
        assertEquals(rule.maxDepth, reimported.maxDepth)
    }

    @Test
    fun testJsFlagsTrimStringsMatchMacroAndDollarSafety() {
        val rule = PresetRegexRule(
            scriptName = "Sola Status Dropdown",
            findRegex = """/<status>([\s\S]*?)<\/status>/gis""",
            replaceString = """<details><summary>Status</summary>{{match}}</details>""",
            trimStrings = listOf("<status>", "</status>"),
            placement = listOf(PresetRegexRule.PLACEMENT_AI_OUTPUT),
            markdownOnly = true,
        )

        val input = "Before\n<STATUS>Gold: $500 & HP 100%</STATUS>\nAfter"
        val out = SillyTavernRegexCodec.applyRegexRules(
            text = input,
            rules = listOf(rule),
            targetPlacement = PresetRegexRule.PLACEMENT_AI_OUTPUT,
            stage = RegexApplyStage.DISPLAY,
        )
        assertEquals("Before\n<details><summary>Status</summary>Gold: $500 & HP 100%</details>\nAfter", out)
    }

    @Test
    fun testSubstituteRegexAndNonGlobalFlag() {
        val rawSubst = PresetRegexRule(
            scriptName = "Highlight Char First Only",
            findRegex = """/{{char}}/i""", // no 'g' flag -> replace first only
            replaceString = "**{{match}}**",
            placement = listOf(PresetRegexRule.PLACEMENT_AI_OUTPUT),
            markdownOnly = true,
            substituteRegex = 2,
        )
        val out = SillyTavernRegexCodec.applyRegexRules(
            text = "A.I. greets A.I. again.",
            rules = listOf(rawSubst),
            targetPlacement = PresetRegexRule.PLACEMENT_AI_OUTPUT,
            stage = RegexApplyStage.DISPLAY,
            charName = "A.I.",
        )
        assertEquals("**A.I.** greets A.I. again.", out)
    }

    @Test
    fun testPresetEmbeddedRegexRoundTrip() {
        val presetJson = """
            {
              "name": "Sola V5",
              "temperature": 1.0,
              "prompts": [
                {"identifier": "main", "name": "Main", "role": "system", "content": "Write vividly."}
              ],
              "extensions": {
                "regex_scripts": [
                  {
                    "id": "sola-rx-1",
                    "scriptName": "Strip Think",
                    "findRegex": "/<think>[\\s\\S]*?<\\/think>/gi",
                    "replaceString": "",
                    "placement": [2],
                    "markdownOnly": false,
                    "promptOnly": true
                  }
                ]
              }
            }
        """.trimIndent()

        val imported = SillyTavernPresetCodec.parseSillyTavernPreset(presetJson).getOrThrow().preset
        assertEquals(1, imported.regexes.size)
        assertEquals("Strip Think", imported.regexes.first().scriptName)
        assertTrue(imported.regexes.first().promptOnly)

        val exported = SillyTavernPresetCodec.exportToSillyTavernJson(imported)
        val reimported = SillyTavernPresetCodec.parseSillyTavernPreset(exported).getOrThrow().preset
        assertEquals(1, reimported.regexes.size)
        assertEquals("Strip Think", reimported.regexes.first().scriptName)
    }

    @Test
    fun testRichHtmlDetectorClassificationCssExtractionAndSanitization() {
        // Style-only block
        val styleOnly = "<style>.dialogue { color: #ffb7c5; font-weight: 600; }</style>"
        assertTrue(RichHtmlDetector.isStyleOnlyBlock(styleOnly))
        assertFalse(RichHtmlDetector.isRichStyledHtmlBlock(styleOnly))

        // CSS class extraction
        val classes = RichHtmlDetector.extractCssClassRules(styleOnly)
        assertEquals("#ffb7c5", classes["dialogue"]?.get("color"))
        assertEquals("600", classes["dialogue"]?.get("font-weight"))

        // Plain native details stays native Compose (not WebView)
        val plainDetails = "<details><summary>Thoughts</summary><p>Hello world</p></details>"
        assertFalse(RichHtmlDetector.isRichStyledHtmlBlock(plainDetails))

        // Rich styled HUD / gradient / SVG triggers WebView
        val richCard = """<div style="background: linear-gradient(90deg, #111, #222); border-radius: 12px; padding: 10px;"><details><summary>HUD</summary>HP 100</details></div>"""
        assertTrue(RichHtmlDetector.isRichStyledHtmlBlock(richCard))

        // Sanitizer strips <script>, <iframe>, onerror=, javascript: while preserving <style> & <details>
        val unsafe = """<style>.x{color:red}</style><div onclick="alert(1)"><a href="javascript:evil()">x</a><script>steal()</script><iframe src="http://x"></iframe><details><summary>OK</summary>Safe</details></div>"""
        val clean = RichHtmlDetector.sanitizeRichHtmlForSandbox(unsafe)
        assertFalse(clean.contains("<script", ignoreCase = true))
        assertFalse(clean.contains("<iframe", ignoreCase = true))
        assertFalse(clean.contains("onclick=", ignoreCase = true))
        assertFalse(clean.contains("javascript:", ignoreCase = true))
        assertTrue(clean.contains("<style>.x{color:red}</style>"))
        assertTrue(clean.contains("<details><summary>OK</summary>Safe</details>"))

        // Validation check
        assertNull(SillyTavernRegexCodec.validateFindRegex("/hello\\s+world/gi"))
        assertNotNull(SillyTavernRegexCodec.validateFindRegex("/[unclosed/g"))
    }

    @Test
    fun testJsEmptyNegatedCharClassNormalization() {
        val vexaThinkRule = PresetRegexRule(
            scriptName = "Vexa Strip Think With JS Negated Empty Class",
            findRegex = """/<thought>[^]*?<\/thought>/gi""",
            replaceString = "",
            placement = listOf(PresetRegexRule.PLACEMENT_AI_OUTPUT),
            markdownOnly = true,
        )
        assertNull(SillyTavernRegexCodec.validateFindRegex(vexaThinkRule.findRegex))
        val input = "<thought>line1\nline2</thought>\nVisible reply."
        val out = SillyTavernRegexCodec.applyRegexRules(
            text = input,
            rules = listOf(vexaThinkRule),
            targetPlacement = PresetRegexRule.PLACEMENT_AI_OUTPUT,
            stage = RegexApplyStage.DISPLAY,
        )
        assertEquals("\nVisible reply.", out)
    }

    @Test
    fun testVexaLookbehindQuantifiersAndGlobalVarRandomReplacement() {
        RoleplayPromptAssembler.evaluatePresetMacros(
            text = "{{setglobalvar::frankenSIM.mainTheme::Sola}}",
            ctx = RoleplayPromptAssembler.PresetMacroContext(charName = "Vexa", userName = "Alex"),
        )
        val chekhovRule = PresetRegexRule(
            scriptName = "Chekhov - Clear Fired (depth 0)",
            findRegex = """/<bullet>(?<=<state:chekhov>(?:(?!<\/state:chekhov>)[\s\S])*<fired>(?:(?!<\/fired>)[\s\S])*<bullet>)[^<]*<\/bullet>(?=(?:(?!<\/state:chekhov>)[\s\S])*<\/fired>)/gi""",
            replaceString = "",
            placement = listOf(PresetRegexRule.PLACEMENT_AI_OUTPUT),
            markdownOnly = true,
            minDepth = 0,
            maxDepth = 0,
        )
        assertNull(SillyTavernRegexCodec.validateFindRegex(chekhovRule.findRegex))
        val stateXml = "<state:chekhov><fired><bullet>Old clue</bullet></fired></state:chekhov>"
        assertEquals(
            "<state:chekhov><fired></fired></state:chekhov>",
            SillyTavernRegexCodec.applyRegexRules(
                text = stateXml,
                rules = listOf(chekhovRule),
                targetPlacement = PresetRegexRule.PLACEMENT_AI_OUTPUT,
                stage = RegexApplyStage.DISPLAY,
                depth = 0,
            ),
        )

        val navRule = PresetRegexRule(
            scriptName = "Vexa Theme & Double-Colon Random",
            findRegex = "/<theme\\/>/g",
            replaceString = "theme={{getglobalvar::frankenSIM.mainTheme}}:hex={{random::0::1::a::f}}",
            placement = listOf(PresetRegexRule.PLACEMENT_AI_OUTPUT),
            markdownOnly = true,
        )
        val themed = SillyTavernRegexCodec.applyRegexRules(
            text = "<theme/>",
            rules = listOf(navRule),
            targetPlacement = PresetRegexRule.PLACEMENT_AI_OUTPUT,
            stage = RegexApplyStage.DISPLAY,
        )
        assertTrue(themed.startsWith("theme=Sola:hex="))
        assertTrue(themed.last() in setOf('0', '1', 'a', 'f'))
    }
}
