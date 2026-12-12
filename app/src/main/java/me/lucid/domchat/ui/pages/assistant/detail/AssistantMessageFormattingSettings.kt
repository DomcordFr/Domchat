package me.lucid.domchat.ui.pages.assistant.detail

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEachIndexed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.uuid.Uuid
import me.lucid.domchat.R
import me.lucid.domchat.data.model.Assistant
import me.lucid.domchat.data.model.AssistantAffectScope
import me.lucid.domchat.data.model.AssistantRegex
import me.lucid.domchat.data.model.PresetRegexRule
import me.lucid.domchat.ui.components.ui.DebouncedTextField
import me.lucid.domchat.ui.components.ui.HapticSwitch
import me.lucid.domchat.ui.components.ui.SentenceCapitalizationKeyboardOptions
import me.lucid.domchat.ui.components.ui.ToastType
import me.lucid.domchat.ui.context.LocalToaster
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.motion.ExpandableContent
import me.lucid.domchat.ui.theme.LiquidGlassTokens
import me.lucid.domchat.utils.SillyTavernRegexCodec

private val PureBlackBg = Color(0xFF000000)
private val SolidDeleteRed = Color(0xFFE53935)
private val ActionButtonShape = RoundedCornerShape(12.dp)
private val BlackGlassBorder = Brush.verticalGradient(
    listOf(
        Color.White.copy(alpha = 0.22f),
        Color.White.copy(alpha = 0.06f),
        Color.White.copy(alpha = 0.02f),
    )
)

@Composable
fun MessageTemplateSettingsCard(
    assistant: Assistant,
    onUpdate: (Assistant) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent,
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = stringResource(R.string.assistant_page_message_template),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.assistant_page_message_template_desc),
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 16.sp,
                color = Color.White.copy(alpha = 0.62f)
            )
            Text(
                buildAnnotatedString {
                    append(stringResource(R.string.assistant_page_template_variables_label)); append(" ")
                    append(stringResource(R.string.assistant_page_template_variable_role)); append(": ")
                    withStyle(SpanStyle(color = Color.White, fontFamily = FontFamily.Monospace)) { append("{{ role }}") }
                    append(", ")
                    append(stringResource(R.string.assistant_page_template_variable_message)); append(": ")
                    withStyle(SpanStyle(color = Color.White, fontFamily = FontFamily.Monospace)) { append("{{ message }}") }
                    append(", ")
                    append(stringResource(R.string.assistant_page_template_variable_time)); append(": ")
                    withStyle(SpanStyle(color = Color.White, fontFamily = FontFamily.Monospace)) { append("{{ time }}") }
                    append(", ")
                    append(stringResource(R.string.assistant_page_template_variable_date)); append(": ")
                    withStyle(SpanStyle(color = Color.White, fontFamily = FontFamily.Monospace)) { append("{{ date }}") }
                },
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 16.sp,
                color = Color.White.copy(alpha = 0.62f)
            )

            DebouncedTextField(
                value = assistant.messageTemplate,
                onValueChange = { onUpdate(assistant.copy(messageTemplate = it)) },
                stateKey = "advanced_message_template_${assistant.id}",
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                maxLines = 8
            )
        }
    }
}

@Composable
fun MessageRegexSettingsCard(
    assistant: Assistant,
    onUpdate: (Assistant) -> Unit
) {
    val haptics = rememberPremiumHaptics()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toaster = LocalToaster.current
    var lastAddedRegexId by remember { mutableStateOf<Uuid?>(null) }

    val importStRegexLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val files = uris.map { uri ->
                        val fileName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                            val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            if (nameIdx >= 0 && cursor.moveToFirst()) cursor.getString(nameIdx) else null
                        } ?: uri.lastPathSegment
                        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: error("Could not read ${fileName ?: "selected file"}.")
                        fileName to bytes
                    }
                    SillyTavernRegexCodec.parseRegexesFromFiles(files).getOrThrow()
                }
            }
            result.onSuccess { importedRules ->
                val converted = importedRules.map { rule ->
                    val scopes = buildSet {
                        if (PresetRegexRule.PLACEMENT_USER_INPUT in rule.placement || 0 in rule.placement) {
                            add(AssistantAffectScope.USER)
                        }
                        if (PresetRegexRule.PLACEMENT_AI_OUTPUT in rule.placement || rule.placement.isEmpty()) {
                            add(AssistantAffectScope.ASSISTANT)
                        }
                    }.ifEmpty { setOf(AssistantAffectScope.ASSISTANT) }
                    AssistantRegex(
                        id = Uuid.random(),
                        name = rule.scriptName,
                        enabled = rule.enabled,
                        findRegex = rule.findRegex,
                        replaceString = rule.replaceString,
                        affectingScope = scopes,
                        visualOnly = rule.markdownOnly,
                    )
                }
                // Upsert by normalized name so re-importing a Tavo .zip or ST pack updates existing character rules
                val merged = assistant.regexes.toMutableList()
                val indexByName = HashMap<String, Int>()
                merged.forEachIndexed { idx, existing ->
                    val key = existing.name.trim().lowercase()
                    if (key.isNotEmpty() && !indexByName.containsKey(key)) indexByName[key] = idx
                }
                var addedCount = 0
                var updatedCount = 0
                for (incoming in converted) {
                    val key = incoming.name.trim().lowercase()
                    val existingIdx = if (key.isNotEmpty()) indexByName[key] else null
                    if (existingIdx != null) {
                        merged[existingIdx] = incoming.copy(id = merged[existingIdx].id)
                        updatedCount++
                    } else {
                        if (key.isNotEmpty()) indexByName[key] = merged.size
                        merged.add(incoming)
                        addedCount++
                    }
                }
                lastAddedRegexId = converted.firstOrNull()?.id
                onUpdate(assistant.copy(regexes = merged))
                haptics.perform(HapticPattern.Success)
                val msg = when {
                    addedCount > 0 && updatedCount > 0 -> "Added $addedCount and updated $updatedCount regex rule(s)"
                    updatedCount > 0 -> "Updated $updatedCount existing regex rule(s)"
                    else -> "Imported $addedCount regex rule(s)"
                }
                toaster.show(msg, type = ToastType.Success)
            }.onFailure { err ->
                toaster.show(err.message ?: "Failed to import regex file(s)", type = ToastType.Error)
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent,
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .animateContentSize(animationSpec = spring(dampingRatio = 0.90f, stiffness = 155f)),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.assistant_page_regex_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (assistant.regexes.isNotEmpty()) {
                            RegexBadgeChip("${assistant.regexes.size}")
                        }
                    }
                    Text(
                        text = stringResource(R.string.assistant_page_regex_desc),
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        color = Color.White.copy(alpha = 0.62f)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        onClick = {
                            haptics.perform(HapticPattern.Pop)
                            importStRegexLauncher.launch(arrayOf("*/*"))
                        },
                        shape = ActionButtonShape,
                        color = PureBlackBg,
                        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileDownload,
                                contentDescription = "Import SillyTavern Regex JSON",
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "ST",
                                fontSize = 12.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            haptics.perform(HapticPattern.Pop)
                            val newId = Uuid.random()
                            lastAddedRegexId = newId
                            onUpdate(
                                assistant.copy(
                                    regexes = assistant.regexes + AssistantRegex(
                                        id = newId,
                                        affectingScope = setOf(AssistantAffectScope.ASSISTANT),
                                    )
                                )
                            )
                        },
                        shape = ActionButtonShape,
                        color = PureBlackBg,
                        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Add",
                                fontSize = 12.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            if (assistant.regexes.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureBlackBg,
                    border = BorderStroke(0.5.dp, BlackGlassBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No regex rules configured. Tap Add or import a SillyTavern Regex .json file.",
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = Color.White.copy(alpha = 0.56f),
                        modifier = Modifier.padding(14.dp),
                    )
                }
            } else {
                assistant.regexes.fastForEachIndexed { index, regex ->
                    key(regex.id) {
                        val isFresh = regex.id == lastAddedRegexId
                        var revealed by remember(regex.id) { mutableStateOf(!isFresh) }
                        LaunchedEffect(regex.id) {
                            if (!revealed) {
                                delay(24)
                                revealed = true
                            }
                        }
                        ExpandableContent(visible = revealed) {
                            RegexEditorCard(
                                regex = regex,
                                assistant = assistant,
                                index = index,
                                initiallyExpanded = isFresh,
                                onUpdate = onUpdate,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RegexEditorCard(
    regex: AssistantRegex,
    assistant: Assistant,
    index: Int,
    initiallyExpanded: Boolean,
    onUpdate: (Assistant) -> Unit
) {
    val haptics = rememberPremiumHaptics()
    var expanded by remember(regex.id) { mutableStateOf(initiallyExpanded) }
    val regexPatternError = remember(regex.findRegex) {
        SillyTavernRegexCodec.validateFindRegex(regex.findRegex)
    }

    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = PureBlackBg,
        border = BorderStroke(
            width = 0.5.dp,
            brush = if (expanded) LiquidGlassTokens.SpecularBorderBrush else BlackGlassBorder,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        haptics.perform(HapticPattern.Pop)
                        expanded = !expanded
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = regex.name.ifBlank { "Regex Rule #${index + 1}" },
                            fontSize = 13.5.sp,
                            lineHeight = 16.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (regex.enabled) Color.White else Color.White.copy(alpha = 0.48f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (regex.visualOnly) {
                            RegexBadgeChip("Visual")
                        }
                    }
                    Text(
                        text = regex.findRegex.ifBlank { "Tap to set pattern" },
                        fontSize = 11.5.sp,
                        lineHeight = 14.5.sp,
                        fontFamily = if (regex.findRegex.isNotBlank()) FontFamily.Monospace else FontFamily.Default,
                        color = if (regexPatternError != null) SolidDeleteRed else Color.White.copy(alpha = 0.52f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                HapticSwitch(
                    checked = regex.enabled,
                    onCheckedChange = { enabled ->
                        onUpdate(assistant.copy(regexes = assistant.regexes.mapIndexed { i, r -> if (i == index) r.copy(enabled = enabled) else r }))
                    }
                )
                IconButton(
                    onClick = {
                        haptics.perform(HapticPattern.Pop)
                        expanded = !expanded
                    },
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            ExpandableContent(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                    DebouncedTextField(
                        value = regex.name,
                        onValueChange = { value ->
                            onUpdate(assistant.copy(regexes = assistant.regexes.mapIndexed { i, r -> if (i == index) r.copy(name = value) else r }))
                        },
                        label = stringResource(R.string.assistant_page_regex_name),
                        placeholder = "e.g. Strip OOC tags",
                        keyboardOptions = SentenceCapitalizationKeyboardOptions,
                        singleLine = true,
                        stateKey = "adv_regex_name_${regex.id}",
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        DebouncedTextField(
                            value = regex.findRegex,
                            onValueChange = { value ->
                                onUpdate(assistant.copy(regexes = assistant.regexes.mapIndexed { i, r -> if (i == index) r.copy(findRegex = value) else r }))
                            },
                            label = stringResource(R.string.assistant_page_regex_find_regex),
                            placeholder = "e.g. /\\(OOC:.*?\\)/g",
                            isError = regexPatternError != null,
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            stateKey = "adv_regex_find_${regex.id}",
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (regexPatternError != null) {
                            Text(
                                text = "Invalid regex: $regexPatternError",
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                color = SolidDeleteRed,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }
                    }

                    DebouncedTextField(
                        value = regex.replaceString,
                        onValueChange = { value ->
                            onUpdate(assistant.copy(regexes = assistant.regexes.mapIndexed { i, r -> if (i == index) r.copy(replaceString = value) else r }))
                        },
                        label = stringResource(R.string.assistant_page_regex_replace_string),
                        placeholder = "Replacement text (empty = remove match)",
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        stateKey = "adv_regex_replace_${regex.id}",
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Scope toggle chips
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = stringResource(R.string.assistant_page_regex_affecting_scopes),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.68f),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            AssistantAffectScope.entries.forEach { scope ->
                                val selected = scope in regex.affectingScope
                                Surface(
                                    onClick = {
                                        haptics.perform(HapticPattern.Pop)
                                        val newScopes = if (selected) regex.affectingScope - scope else regex.affectingScope + scope
                                        onUpdate(assistant.copy(regexes = assistant.regexes.mapIndexed { i, r -> if (i == index) r.copy(affectingScope = newScopes) else r }))
                                    },
                                    shape = ActionButtonShape,
                                    color = PureBlackBg,
                                    border = BorderStroke(
                                        width = if (selected) 1.dp else 0.5.dp,
                                        brush = if (selected) LiquidGlassTokens.SpecularBorderBrush else LiquidGlassTokens.SpecularBorderSubtle,
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        }
                                        Text(
                                            text = scope.name.lowercase().replaceFirstChar { it.uppercase() },
                                            fontSize = 12.sp,
                                            lineHeight = 14.sp,
                                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Medium,
                                            color = if (selected) Color.White else Color.White.copy(alpha = 0.62f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Visual only switch row (pure black glass card)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PureBlackBg,
                        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.assistant_page_regex_visual_only),
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                )
                                Text(
                                    text = "Changes display only without modifying saved history",
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    color = Color.White.copy(alpha = 0.54f),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            HapticSwitch(
                                checked = regex.visualOnly,
                                onCheckedChange = { checked ->
                                    onUpdate(assistant.copy(regexes = assistant.regexes.mapIndexed { i, r -> if (i == index) r.copy(visualOnly = checked) else r }))
                                }
                            )
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                    // Right-aligned solid red delete button with white icon & text
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Surface(
                            onClick = {
                                haptics.perform(HapticPattern.Pop)
                                onUpdate(assistant.copy(regexes = assistant.regexes.filterIndexed { i, _ -> i != index }))
                            },
                            shape = ActionButtonShape,
                            color = SolidDeleteRed,
                            border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = stringResource(R.string.delete),
                                    fontSize = 12.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegexBadgeChip(text: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = PureBlackBg,
        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.88f),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
