package me.lucid.domchat.utils

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import me.lucid.domchat.data.ai.RoleplayPromptAssembler
import me.lucid.domchat.data.model.PresetRegexRule
import java.util.UUID

enum class RegexApplyStage {
    /** Permanent transform applied on message creation/edit (`!markdownOnly && !promptOnly`). */
    PERSIST,
    /** Visual-only display transform (`markdownOnly == true`). */
    DISPLAY,
    /** Outgoing prompt-only transform sent to LLM (`promptOnly == true`). */
    PROMPT,
}

data class ParsedJsRegex(
    val regex: Regex,
    val isGlobal: Boolean,
)

/**
 * Full SillyTavern Regex extension codec and execution engine.
 *
 * Supports:
 * - Single regex script JSON, JSON array of regex scripts, and `extensions.regex_scripts` wrappers
 * - JavaScript `/pattern/flags` syntax (`g`, `i`, `m`, `s`, `u`) as well as raw JVM regexes
 * - `trimStrings`, `{{match}}`, `$1`..`$9` / `$&` capture groups, and `substituteRegex` (0/1/2)
 * - `placement` filtering (User Input, AI Output, World Info, Reasoning)
 * - `markdownOnly` (display only), `promptOnly` (prompt only), and `minDepth` / `maxDepth`
 */
object SillyTavernRegexCodec {

    private val codecJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val regexCacheLock = Any()
    private val compiledRegexCache = object : LinkedHashMap<String, ParsedJsRegex?>(160, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ParsedJsRegex?>?): Boolean = size > 160
    }
    private val INVALID_MARKER = ParsedJsRegex(Regex("\u0000\u0000\u0000"), false)

    private val CAPTURE_REF_REGEX = Regex("""\$(\d+|&|\$)""")

    fun parseSillyTavernRegexes(
        rawJson: String,
        fileName: String? = null,
    ): Result<List<PresetRegexRule>> = runCatching {
        val elem = codecJson.parseToJsonElement(rawJson)
        val rawObjects = extractRawRegexObjects(elem)
        if (rawObjects.isEmpty()) {
            error("No SillyTavern regex scripts found in JSON.")
        }
        val fallbackBaseName = fileName
            ?.substringAfterLast('/')
            ?.substringBeforeLast('.')
            ?.replace('_', ' ')
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        rawObjects.mapIndexed { idx, obj ->
            parseRegexObject(obj, fallbackName = fallbackBaseName?.let {
                if (rawObjects.size == 1) it else "$it #${idx + 1}"
            } ?: "Regex Script #${idx + 1}")
        }
    }

    fun extractEmbeddedRegexes(root: JsonObject): List<PresetRegexRule> {
        val fromExtensions = (root["extensions"] as? JsonObject)?.get("regex_scripts") as? JsonArray
        val fromRoot = root["regex_scripts"] as? JsonArray
        val arr = fromExtensions ?: fromRoot ?: return emptyList()
        return arr.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            runCatching { parseRegexObject(obj, fallbackName = "Preset Regex #${idx + 1}") }.getOrNull()
        }
    }

    fun toJsonObject(rule: PresetRegexRule): JsonObject = buildJsonObject {
        put("id", rule.id)
        put("scriptName", rule.scriptName)
        put("findRegex", rule.findRegex)
        put("replaceString", rule.replaceString)
        put("trimStrings", buildJsonArray {
            rule.trimStrings.forEach { add(JsonPrimitive(it)) }
        })
        put("placement", buildJsonArray {
            rule.placement.forEach { add(JsonPrimitive(it)) }
        })
        put("disabled", !rule.enabled)
        put("markdownOnly", rule.markdownOnly)
        put("promptOnly", rule.promptOnly)
        put("runOnEdit", rule.runOnEdit)
        put("substituteRegex", rule.substituteRegex)
        if (rule.minDepth != null) put("minDepth", rule.minDepth) else put("minDepth", JsonNull)
        if (rule.maxDepth != null) put("maxDepth", rule.maxDepth) else put("maxDepth", JsonNull)
    }

    fun exportSingleRegexJson(rule: PresetRegexRule): String =
        codecJson.encodeToString(JsonObject.serializer(), toJsonObject(rule))

    fun exportRegexArrayJson(rules: List<PresetRegexRule>): String {
        val arr = buildJsonArray {
            rules.forEach { add(toJsonObject(it)) }
        }
        return codecJson.encodeToString(JsonArray.serializer(), arr)
    }

    /**
     * Parses a SillyTavern JS-style `/pattern/flags` string or raw JVM regex string.
     */
    fun parseFindRegex(rawPattern: String): ParsedJsRegex? {
        if (rawPattern.isBlank()) return null
        synchronized(regexCacheLock) {
            if (compiledRegexCache.containsKey(rawPattern)) {
                val cached = compiledRegexCache[rawPattern]
                return if (cached === INVALID_MARKER) null else cached
            }
        }
        val parsed = compileFindRegexUncached(rawPattern)
        synchronized(regexCacheLock) {
            compiledRegexCache[rawPattern] = parsed ?: INVALID_MARKER
        }
        return parsed
    }

    fun validateFindRegex(rawPattern: String): String? {
        if (rawPattern.isBlank()) return null
        return runCatching {
            val (pattern, options, _) = splitJsRegexLiteral(rawPattern)
            Regex(pattern, options)
        }.exceptionOrNull()?.message?.lineSequence()?.firstOrNull()
    }

    fun clearCache() {
        synchronized(regexCacheLock) {
            compiledRegexCache.clear()
        }
    }

    /**
     * Applies a single find/replace rule supporting JS `/pattern/flags`, `trimStrings`,
     * `{{match}}`, and `$1`..`$9`/`$&` capture references.
     */
    fun applySingleRule(
        text: String,
        findRegex: String,
        replaceString: String,
        trimStrings: List<String> = emptyList(),
        substituteRegex: Int = 0,
        charName: String = "",
        userName: String = "",
    ): String {
        if (text.isEmpty() || findRegex.isBlank()) return text
        val effectiveFind = substituteMacrosInPattern(
            pattern = findRegex,
            substituteMode = substituteRegex,
            charName = charName,
            userName = userName,
        )
        val parsed = parseFindRegex(effectiveFind) ?: return text
        val effectiveReplace = if (replaceString.contains("{{") && (charName.isNotEmpty() || userName.isNotEmpty())) {
            // Preserve {{match}} while substituting {{char}} / {{user}} macros in replaceString
            RoleplayPromptAssembler.evaluateMacros(
                text = replaceString,
                charName = charName,
                userName = userName,
            )
        } else {
            replaceString
        }

        val transform: (MatchResult) -> CharSequence = { match ->
            var matchedText = match.value
            if (trimStrings.isNotEmpty()) {
                for (trim in trimStrings) {
                    if (trim.isNotEmpty()) {
                        matchedText = matchedText.replace(trim, "", ignoreCase = true)
                    }
                }
            }
            expandReplacementTemplate(
                template = effectiveReplace,
                match = match,
                trimmedMatch = matchedText,
            )
        }

        return try {
            if (parsed.isGlobal) {
                parsed.regex.replace(text, transform)
            } else {
                val firstMatch = parsed.regex.find(text) ?: return text
                text.replaceRange(firstMatch.range, transform(firstMatch))
            }
        } catch (_: Exception) {
            text
        }
    }

    /**
     * Applies an ordered list of [PresetRegexRule]s for a given pipeline stage and placement.
     */
    fun applyRegexRules(
        text: String,
        rules: List<PresetRegexRule>,
        targetPlacement: Int,
        stage: RegexApplyStage,
        depth: Int? = null,
        charName: String = "",
        userName: String = "",
        isEdit: Boolean = false,
    ): String {
        if (text.isEmpty() || rules.isEmpty()) return text
        var current = text
        for (rule in rules) {
            if (!rule.enabled || rule.findRegex.isBlank()) continue
            if (!matchesStage(rule, stage, isEdit)) continue
            if (!matchesPlacement(rule.placement, targetPlacement)) continue
            if (depth != null) {
                if (rule.minDepth != null && depth < rule.minDepth) continue
                if (rule.maxDepth != null && depth > rule.maxDepth) continue
            }
            current = applySingleRule(
                text = current,
                findRegex = rule.findRegex,
                replaceString = rule.replaceString,
                trimStrings = rule.trimStrings,
                substituteRegex = rule.substituteRegex,
                charName = charName,
                userName = userName,
            )
        }
        return current
    }

    private fun matchesStage(rule: PresetRegexRule, stage: RegexApplyStage, isEdit: Boolean): Boolean = when (stage) {
        RegexApplyStage.PERSIST -> {
            val isPersistent = !rule.markdownOnly && !rule.promptOnly
            isPersistent && (!isEdit || rule.runOnEdit)
        }
        RegexApplyStage.DISPLAY -> rule.markdownOnly
        RegexApplyStage.PROMPT -> rule.promptOnly
    }

    private fun matchesPlacement(rulePlacements: List<Int>, targetPlacement: Int): Boolean {
        if (rulePlacements.isEmpty()) return targetPlacement == PresetRegexRule.PLACEMENT_AI_OUTPUT
        return when (targetPlacement) {
            // Support both ST v1.12+ (1 = User Input) and older exports (0 = User Input)
            PresetRegexRule.PLACEMENT_USER_INPUT -> 1 in rulePlacements || 0 in rulePlacements
            else -> targetPlacement in rulePlacements
        }
    }

    private fun substituteMacrosInPattern(
        pattern: String,
        substituteMode: Int,
        charName: String,
        userName: String,
    ): String {
        if (substituteMode == 0 || !pattern.contains("{{")) return pattern
        val safeChar = if (substituteMode == 2) Regex.escape(charName) else charName
        val safeUser = if (substituteMode == 2) Regex.escape(userName) else userName
        return RoleplayPromptAssembler.evaluateMacros(
            text = pattern,
            charName = safeChar,
            userName = safeUser,
        )
    }

    private fun expandReplacementTemplate(
        template: String,
        match: MatchResult,
        trimmedMatch: String,
    ): String {
        if (template.isEmpty()) return ""
        // Replace $1, $2, $&, $$ BEFORE substituting {{match}} so literal '$' inside matched text is never treated as a group ref.
        val withGroups = if (template.contains('$')) {
            CAPTURE_REF_REGEX.replace(template) { ref ->
                val token = ref.groupValues[1]
                when (token) {
                    "$" -> "$"
                    "&" -> trimmedMatch
                    else -> {
                        val idx = token.toIntOrNull()
                        if (idx != null && idx >= 0 && idx < match.groupValues.size) {
                            match.groupValues[idx]
                        } else {
                            ""
                        }
                    }
                }
            }
        } else {
            template
        }
        return if (withGroups.contains("{{match}}", ignoreCase = true)) {
            withGroups.replace("{{match}}", trimmedMatch, ignoreCase = true)
        } else {
            withGroups
        }
    }

    private fun compileFindRegexUncached(rawPattern: String): ParsedJsRegex? = try {
        val (pattern, options, isGlobal) = splitJsRegexLiteral(rawPattern)
        ParsedJsRegex(Regex(pattern, options), isGlobal)
    } catch (_: Exception) {
        null
    }

    private fun splitJsRegexLiteral(rawPattern: String): Triple<String, Set<RegexOption>, Boolean> {
        val trimmed = rawPattern.trim()
        if (trimmed.startsWith("/") && trimmed.length >= 2) {
            val lastSlash = trimmed.lastIndexOf('/')
            if (lastSlash > 0) {
                val flagsPart = trimmed.substring(lastSlash + 1)
                if (flagsPart.all { it in "gimsuyd" }) {
                    val body = trimmed.substring(1, lastSlash)
                        .replace("\\/", "/")
                    val options = mutableSetOf<RegexOption>()
                    if ('i' in flagsPart) options += RegexOption.IGNORE_CASE
                    if ('m' in flagsPart) options += RegexOption.MULTILINE
                    if ('s' in flagsPart) options += RegexOption.DOT_MATCHES_ALL
                    val isGlobal = 'g' in flagsPart
                    return Triple(body, options, isGlobal)
                }
            }
        }
        return Triple(rawPattern, emptySet(), true)
    }

    private fun extractRawRegexObjects(elem: JsonElement): List<JsonObject> = when (elem) {
        is JsonArray -> elem.mapNotNull { it as? JsonObject }
        is JsonObject -> {
            val embedded = (elem["extensions"] as? JsonObject)?.get("regex_scripts") as? JsonArray
                ?: elem["regex_scripts"] as? JsonArray
                ?: elem["regexes"] as? JsonArray
            when {
                embedded != null -> embedded.mapNotNull { it as? JsonObject }
                elem.containsKey("findRegex") || elem.containsKey("scriptName") -> listOf(elem)
                else -> emptyList()
            }
        }
        else -> emptyList()
    }

    private fun parseRegexObject(obj: JsonObject, fallbackName: String): PresetRegexRule {
        val id = obj["id"]?.asStringOrNull()?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val name = obj["scriptName"]?.asStringOrNull()?.trim()?.takeIf { it.isNotBlank() }
            ?: obj["name"]?.asStringOrNull()?.trim()?.takeIf { it.isNotBlank() }
            ?: fallbackName
        val findRegex = obj["findRegex"]?.asStringOrNull().orEmpty()
        val replaceString = obj["replaceString"]?.asStringOrNull().orEmpty()
        val trimStrings = (obj["trimStrings"] as? JsonArray)
            ?.mapNotNull { it.asStringOrNull() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        val placement = (obj["placement"] as? JsonArray)
            ?.mapNotNull { it.asIntOrNull() }
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(PresetRegexRule.PLACEMENT_AI_OUTPUT)
        val disabled = obj["disabled"]?.asBooleanOrNull() ?: false
        val enabled = obj["enabled"]?.asBooleanOrNull() ?: !disabled
        val markdownOnly = obj["markdownOnly"]?.asBooleanOrNull() ?: false
        val promptOnly = obj["promptOnly"]?.asBooleanOrNull() ?: false
        val runOnEdit = obj["runOnEdit"]?.asBooleanOrNull() ?: false
        val substituteRegex = obj["substituteRegex"]?.asIntOrNull()?.coerceIn(0, 2) ?: 0
        val minDepth = obj["minDepth"]?.asIntOrNull()
        val maxDepth = obj["maxDepth"]?.asIntOrNull()

        return PresetRegexRule(
            id = id,
            scriptName = name,
            enabled = enabled,
            findRegex = findRegex,
            replaceString = replaceString,
            trimStrings = trimStrings,
            placement = placement,
            markdownOnly = markdownOnly,
            promptOnly = promptOnly,
            runOnEdit = runOnEdit,
            substituteRegex = substituteRegex,
            minDepth = minDepth,
            maxDepth = maxDepth,
        )
    }

    private fun JsonElement.asStringOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull
    private fun JsonElement.asIntOrNull(): Int? = (this as? JsonPrimitive)?.intOrNull
    private fun JsonElement.asBooleanOrNull(): Boolean? = (this as? JsonPrimitive)?.booleanOrNull
}
