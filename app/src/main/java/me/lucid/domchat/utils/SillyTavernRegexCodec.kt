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
import java.io.ByteArrayInputStream
import java.util.UUID
import java.util.zip.ZipInputStream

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

data class RegexMergeResult(
    val merged: List<PresetRegexRule>,
    val addedCount: Int,
    val updatedCount: Int,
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
    private val compiledRegexCache = object : LinkedHashMap<String, ParsedJsRegex?>(512, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ParsedJsRegex?>?): Boolean = size > 512
    }
    private val INVALID_MARKER = ParsedJsRegex(Regex("\u0000\u0000\u0000"), false)

    private val CAPTURE_REF_REGEX = Regex("""\$(\d+|&|\$)""")

    fun parseSillyTavernRegexes(
        rawJson: String,
        fileName: String? = null,
    ): Result<List<PresetRegexRule>> = runCatching {
        val cleaned = rawJson.removePrefix("\uFEFF")
        val elem = codecJson.parseToJsonElement(cleaned)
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

    /**
     * Detects ZIP archives by PK magic bytes (supports Tavo regex packs and bundled preset zips
     * even when SAF display names omit the `.zip` extension).
     */
    fun isZipPayload(bytes: ByteArray, fileName: String? = null): Boolean {
        val hasPkHeader = bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte() || bytes[2] == 0x07.toByte()) &&
            (bytes[3] == 0x04.toByte() || bytes[3] == 0x06.toByte() || bytes[3] == 0x08.toByte())
        if (hasPkHeader) return true
        return fileName?.endsWith(".zip", ignoreCase = true) == true &&
            bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
    }

    /**
     * Natural numeric-aware filename comparator so `0001.json`..`0143.json` and `1.json`..`10.json`
     * always import in exact intended execution order.
     */
    val naturalFileNameComparator: Comparator<String> = Comparator { a, b ->
        var i = 0
        var j = 0
        val lenA = a.length
        val lenB = b.length
        while (i < lenA && j < lenB) {
            val ca = a[i]
            val cb = b[j]
            if (ca.isDigit() && cb.isDigit()) {
                val startA = i
                while (i < lenA && a[i].isDigit()) i++
                val startB = j
                while (j < lenB && b[j].isDigit()) j++
                val numA = a.substring(startA, i).trimStart('0')
                val numB = b.substring(startB, j).trimStart('0')
                val lenCmp = numA.length.compareTo(numB.length)
                if (lenCmp != 0) return@Comparator lenCmp
                val strCmp = numA.compareTo(numB)
                if (strCmp != 0) return@Comparator strCmp
                // Tie-break equal numeric values by digit count (e.g. "01" before "1")
                val rawLenCmp = (i - startA).compareTo(j - startB)
                if (rawLenCmp != 0) return@Comparator rawLenCmp
            } else {
                val cmp = ca.lowercaseChar().compareTo(cb.lowercaseChar())
                if (cmp != 0) return@Comparator cmp
                i++
                j++
            }
        }
        lenA.compareTo(lenB)
    }

    /**
     * Extracts all valid UTF-8 `.json` entries from a `.zip` archive in natural filename order,
     * skipping macOS `__MACOSX/` and AppleDouble `._*` metadata entries.
     */
    fun extractJsonEntriesFromZip(zipBytes: ByteArray): List<Pair<String, String>> {
        val entries = mutableListOf<Pair<String, String>>()
        var totalBytesRead = 0L
        val maxTotalBytes = 25L * 1024L * 1024L
        val maxEntries = 500
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            while (entries.size < maxEntries) {
                val entry = zis.nextEntry ?: break
                val name = entry.name
                val baseName = name.substringAfterLast('/')
                val isJunk = entry.isDirectory ||
                    name.startsWith("__MACOSX/", ignoreCase = true) ||
                    name.contains("/__MACOSX/", ignoreCase = true) ||
                    baseName.startsWith("._")
                if (!isJunk && baseName.endsWith(".json", ignoreCase = true)) {
                    val buf = java.io.ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    while (true) {
                        val read = zis.read(chunk)
                        if (read <= 0) break
                        totalBytesRead += read
                        if (totalBytesRead > maxTotalBytes) {
                            error("ZIP archive exceeds 25 MB uncompressed limit.")
                        }
                        buf.write(chunk, 0, read)
                    }
                    val text = buf.toString(Charsets.UTF_8.name()).removePrefix("\uFEFF")
                    entries += name to text
                }
                zis.closeEntry()
            }
        }
        return entries.sortedWith(compareBy(naturalFileNameComparator) { it.first })
    }

    /**
     * Parses a `.zip` regex pack (such as Tavo's `Tavo-Fix.Vexa.v1.0.zip` containing `0001.json`..`0143.json`)
     * into an ordered list of [PresetRegexRule]s.
     */
    fun parseSillyTavernRegexesFromZip(
        zipBytes: ByteArray,
        archiveName: String? = null,
    ): Result<List<PresetRegexRule>> = runCatching {
        val entries = extractJsonEntriesFromZip(zipBytes)
        if (entries.isEmpty()) {
            error("No .json files found inside ${archiveName ?: "ZIP archive"}.")
        }
        val parsed = mutableListOf<PresetRegexRule>()
        var lastErr: Throwable? = null
        for ((entryName, raw) in entries) {
            val res = parseSillyTavernRegexes(raw, entryName)
            res.onSuccess { parsed += it }
                .onFailure { lastErr = it }
        }
        if (parsed.isEmpty()) {
            throw lastErr ?: IllegalArgumentException("No SillyTavern or Tavo regex scripts found in ZIP archive.")
        }
        parsed
    }

    /**
     * Merges [incoming] regex rules into [existing] by deduplicating/upserting on `id` first,
     * then on case-insensitive trimmed `scriptName` so re-importing a pack (or applying a Tavo-Fix
     * pack on top of a preset with bundled regexes) updates rules in place instead of creating duplicates
     * or crashing LazyColumn keys.
     */
    fun mergeRegexRules(
        existing: List<PresetRegexRule>,
        incoming: List<PresetRegexRule>,
    ): RegexMergeResult {
        val result = ArrayList<PresetRegexRule>(existing.size + incoming.size)
        val indexById = HashMap<String, Int>()
        val indexByName = HashMap<String, Int>()

        fun normName(name: String): String = name.trim().lowercase()

        for (rule in existing) {
            val idx = indexById[rule.id]
            if (idx != null) {
                result[idx] = rule
            } else {
                val newIdx = result.size
                result.add(rule)
                indexById[rule.id] = newIdx
                val key = normName(rule.scriptName)
                if (key.isNotEmpty() && !indexByName.containsKey(key)) {
                    indexByName[key] = newIdx
                }
            }
        }

        val initialCount = result.size
        val updatedIndices = HashSet<Int>()

        for (rule in incoming) {
            val key = normName(rule.scriptName)
            val matchIdx = indexById[rule.id] ?: if (key.isNotEmpty()) indexByName[key] else null
            if (matchIdx != null) {
                val previous = result[matchIdx]
                // Preserve existing stable ID if matched by name with a regenerated UUID
                val replacement = if (previous.id != rule.id && !indexById.containsKey(rule.id)) {
                    rule.copy(id = previous.id)
                } else {
                    rule
                }
                result[matchIdx] = replacement
                indexById[replacement.id] = matchIdx
                if (key.isNotEmpty()) indexByName[key] = matchIdx
                if (matchIdx < initialCount) {
                    updatedIndices.add(matchIdx)
                }
            } else {
                val newIdx = result.size
                result.add(rule)
                indexById[rule.id] = newIdx
                if (key.isNotEmpty()) indexByName[key] = newIdx
            }
        }

        return RegexMergeResult(
            merged = result,
            addedCount = result.size - initialCount,
            updatedCount = updatedIndices.size,
        )
    }

    /**
     * Parses one or more selected files (any mix of `.json` and `.zip` archives) in natural
     * filename order, returning deduplicated [PresetRegexRule]s ready to merge.
     */
    fun parseRegexesFromFiles(
        files: List<Pair<String?, ByteArray>>,
    ): Result<List<PresetRegexRule>> = runCatching {
        if (files.isEmpty()) error("No files selected.")
        val sorted = files.sortedWith(compareBy(naturalFileNameComparator) { it.first.orEmpty() })
        val collected = mutableListOf<PresetRegexRule>()
        var lastError: Throwable? = null
        for ((name, bytes) in sorted) {
            val res = if (isZipPayload(bytes, name)) {
                parseSillyTavernRegexesFromZip(bytes, name)
            } else {
                parseSillyTavernRegexes(bytes.toString(Charsets.UTF_8), name)
            }
            res.onSuccess { collected += it }
                .onFailure { lastError = it }
        }
        if (collected.isEmpty()) {
            throw lastError ?: IllegalArgumentException("No SillyTavern or Tavo regex scripts found in selected file(s).")
        }
        mergeRegexRules(emptyList(), collected).merged
    }

    fun formatMergeToast(scopeLabel: String, merge: RegexMergeResult): String = when {
        merge.addedCount > 0 && merge.updatedCount > 0 ->
            "Added ${merge.addedCount} and updated ${merge.updatedCount} $scopeLabel regex script(s)"
        merge.updatedCount > 0 ->
            "Updated ${merge.updatedCount} existing $scopeLabel regex script(s)"
        else ->
            "Imported ${merge.addedCount} $scopeLabel regex script(s)"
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
        val effectiveReplace = if (replaceString.contains("{{")) {
            // Preserve {{match}} while evaluating {{char}}, {{user}}, {{getglobalvar::...}}, {{random::...}}, and {{noop}}
            RoleplayPromptAssembler.evaluatePresetMacros(
                text = replaceString,
                ctx = RoleplayPromptAssembler.PresetMacroContext(
                    charName = charName,
                    userName = userName,
                    variables = RoleplayPromptAssembler.globalVariablesSnapshot(),
                ),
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
                    val body = normalizeJsRegexBody(
                        trimmed.substring(1, lastSlash).replace("\\/", "/")
                    )
                    val options = mutableSetOf<RegexOption>()
                    if ('i' in flagsPart) options += RegexOption.IGNORE_CASE
                    if ('m' in flagsPart) options += RegexOption.MULTILINE
                    if ('s' in flagsPart) options += RegexOption.DOT_MATCHES_ALL
                    val isGlobal = 'g' in flagsPart
                    return Triple(body, options, isGlobal)
                }
            }
        }
        return Triple(normalizeJsRegexBody(rawPattern), emptySet(), true)
    }

    /**
     * Converts JavaScript-specific regex shorthands (`[^]` empty negated class, unbounded
     * `*`/`+` inside `(?<=...)` lookbehinds) into JVM-compatible syntax so presets like Vexa compile.
     */
    private fun normalizeJsRegexBody(pattern: String): String {
        val withEmptyClassFixed = if (pattern.contains("[^]")) {
            val out = StringBuilder(pattern.length + 8)
            var i = 0
            var inCharClass = false
            while (i < pattern.length) {
                val c = pattern[i]
                if (c == '\\' && i + 1 < pattern.length) {
                    out.append(c).append(pattern[i + 1])
                    i += 2
                    continue
                }
                if (!inCharClass && c == '[' && i + 2 < pattern.length && pattern[i + 1] == '^' && pattern[i + 2] == ']') {
                    out.append("[\\s\\S]")
                    i += 3
                    continue
                }
                if (c == '[' && !inCharClass) {
                    inCharClass = true
                } else if (c == ']' && inCharClass) {
                    inCharClass = false
                }
                out.append(c)
                i++
            }
            out.toString()
        } else {
            pattern
        }

        if (!withEmptyClassFixed.contains("(?<=") && !withEmptyClassFixed.contains("(?<!")) {
            return withEmptyClassFixed
        }

        // Java Pattern requires an obvious maximum length inside lookbehinds; replace unbounded * / + with bounded quantifiers.
        val out = StringBuilder(withEmptyClassFixed.length + 32)
        var i = 0
        var lookbehindDepth = 0
        val groupStack = ArrayDeque<Boolean>() // true if lookbehind group
        var inCharClass = false

        while (i < withEmptyClassFixed.length) {
            val c = withEmptyClassFixed[i]
            if (c == '\\' && i + 1 < withEmptyClassFixed.length) {
                out.append(c).append(withEmptyClassFixed[i + 1])
                i += 2
                continue
            }
            if (!inCharClass) {
                if (c == '[') {
                    inCharClass = true
                    out.append(c)
                    i++
                    continue
                }
                if (c == '(') {
                    val isLookbehind = withEmptyClassFixed.startsWith("(?<=", i) || withEmptyClassFixed.startsWith("(?<!", i)
                    groupStack.addLast(isLookbehind)
                    if (isLookbehind) lookbehindDepth++
                    out.append(c)
                    i++
                    continue
                }
                if (c == ')') {
                    val popped = if (groupStack.isNotEmpty()) groupStack.removeLast() else false
                    if (popped && lookbehindDepth > 0) lookbehindDepth--
                    out.append(c)
                    i++
                    continue
                }
                if (lookbehindDepth > 0 && (c == '*' || c == '+')) {
                    val prev = out.lastOrNull()
                    val isQuantifiable = prev != null && prev != '(' && prev != '|' && prev != '^'
                    if (isQuantifiable) {
                        out.append(if (c == '*') "{0,10000}" else "{1,10000}")
                        i++
                        continue
                    }
                }
            } else if (c == ']') {
                inCharClass = false
            }
            out.append(c)
            i++
        }
        return out.toString()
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
        val trimStrings = when (val trimElem = obj["trimStrings"]) {
            is JsonArray -> trimElem.mapNotNull { it.asStringOrNull() }.filter { it.isNotEmpty() }
            is JsonPrimitive -> trimElem.asStringOrNull()?.lines()?.filter { it.isNotEmpty() }.orEmpty()
            else -> emptyList()
        }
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
