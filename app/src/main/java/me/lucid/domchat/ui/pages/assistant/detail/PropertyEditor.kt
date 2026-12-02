package me.lucid.domchat.ui.pages.assistant.detail

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.mutableIntStateOf
import me.lucid.domchat.ui.motion.ExpandableContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import me.lucid.ai.provider.CustomBody
import me.lucid.ai.provider.CustomHeader
import me.lucid.domchat.R
import me.lucid.domchat.ui.components.richtext.rememberHighlightCodeVisualTransformation
import me.lucid.domchat.ui.hooks.HapticPattern
import me.lucid.domchat.ui.hooks.rememberPremiumHaptics
import me.lucid.domchat.ui.theme.LiquidGlassTokens
import me.lucid.domchat.ui.theme.appFieldColors

private val PropertyPureBlack = Color(0xFF000000)
private val PropertyDeleteRedSolid = Color(0xFFE53935)
private val PropertyBtnShape = RoundedCornerShape(12.dp)
private val PropertyCardBorder = Brush.verticalGradient(
    listOf(
        Color.White.copy(alpha = 0.22f),
        Color.White.copy(alpha = 0.06f),
        Color.White.copy(alpha = 0.02f),
    )
)

private val jsonLenient = Json {
    ignoreUnknownKeys = true
    isLenient = true
    prettyPrint = true
}

@Composable
fun CustomHeaders(headers: List<CustomHeader>, onUpdate: (List<CustomHeader>) -> Unit) {
    val haptics = rememberPremiumHaptics()
    val cardShape = RoundedCornerShape(16.dp)
    val inputShape = RoundedCornerShape(12.dp)
    var lastAddedHeaderCount by remember { mutableIntStateOf(-1) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.90f, stiffness = 155f))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PropertySectionHeader(
            title = stringResource(R.string.assistant_page_custom_headers),
            subtitle = "Sent as HTTP headers on API requests",
            count = headers.size,
            addLabel = stringResource(R.string.assistant_page_add_header),
            onAdd = {
                haptics.perform(HapticPattern.Pop)
                lastAddedHeaderCount = headers.size + 1
                onUpdate(headers + CustomHeader("", ""))
            },
        )

        if (headers.isEmpty()) {
            PropertyEmptyBox("No custom headers added.")
        } else {
            headers.forEachIndexed { index, header ->
                val isFresh = index == headers.lastIndex && headers.size == lastAddedHeaderCount
                var revealed by remember(index, headers.size) { mutableStateOf(!isFresh) }
                LaunchedEffect(isFresh) {
                    if (isFresh && !revealed) {
                        delay(24)
                        revealed = true
                    }
                }
                var headerName by remember(index, headers.size) { mutableStateOf(header.name) }
                var headerValue by remember(index, headers.size) { mutableStateOf(header.value) }
                LaunchedEffect(header.name, header.value) {
                    if (headerName.trim() != header.name) headerName = header.name
                    if (headerValue.trim() != header.value) headerValue = header.value
                }

                ExpandableContent(visible = revealed) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = cardShape,
                    colors = CardDefaults.cardColors(containerColor = PropertyPureBlack),
                    border = BorderStroke(0.5.dp, PropertyCardBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = headerName.trim().ifBlank { "Header #${index + 1}" },
                                fontSize = 12.5.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = if (headerName.isNotBlank()) FontFamily.Monospace else FontFamily.Default,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            PropertyRedDeleteButton(
                                contentDescription = stringResource(R.string.assistant_page_delete_header),
                                onClick = {
                                    haptics.perform(HapticPattern.Pop)
                                    val updatedHeaders = headers.toMutableList()
                                    updatedHeaders.removeAt(index)
                                    onUpdate(updatedHeaders)
                                },
                            )
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                        OutlinedTextField(
                            value = headerName,
                            onValueChange = {
                                headerName = it
                                val updatedHeaders = headers.toMutableList()
                                updatedHeaders[index] = updatedHeaders[index].copy(name = it.trim())
                                onUpdate(updatedHeaders)
                            },
                            label = { Text(stringResource(R.string.assistant_page_header_name)) },
                            placeholder = { Text("e.g. X-Title") },
                            singleLine = true,
                            textStyle = LocalTextStyle.current.merge(fontFamily = FontFamily.Monospace),
                            modifier = Modifier.fillMaxWidth(),
                            shape = inputShape,
                            colors = appFieldColors(),
                        )

                        OutlinedTextField(
                            value = headerValue,
                            onValueChange = {
                                headerValue = it
                                val updatedHeaders = headers.toMutableList()
                                updatedHeaders[index] = updatedHeaders[index].copy(value = it.trim())
                                onUpdate(updatedHeaders)
                            },
                            label = { Text(stringResource(R.string.assistant_page_header_value)) },
                            placeholder = { Text("Header value") },
                            singleLine = true,
                            textStyle = LocalTextStyle.current.merge(fontFamily = FontFamily.Monospace),
                            modifier = Modifier.fillMaxWidth(),
                            shape = inputShape,
                            colors = appFieldColors(),
                        )
                    }
                }
                }
            }
        }
    }
}

@Composable
fun CustomBodies(customBodies: List<CustomBody>, onUpdate: (List<CustomBody>) -> Unit) {
    val context = LocalContext.current
    val haptics = rememberPremiumHaptics()
    val cardShape = RoundedCornerShape(16.dp)
    val inputShape = RoundedCornerShape(12.dp)
    var lastAddedBodyCount by remember { mutableIntStateOf(-1) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.90f, stiffness = 155f))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PropertySectionHeader(
            title = stringResource(R.string.assistant_page_custom_bodies),
            subtitle = "Merged into the JSON request payload",
            count = customBodies.size,
            addLabel = stringResource(R.string.assistant_page_add_body),
            onAdd = {
                haptics.perform(HapticPattern.Pop)
                lastAddedBodyCount = customBodies.size + 1
                onUpdate(customBodies + CustomBody("", JsonPrimitive("")))
            },
        )

        if (customBodies.isEmpty()) {
            PropertyEmptyBox("No custom body parameters added.")
        } else {
            customBodies.forEachIndexed { index, body ->
                val isFresh = index == customBodies.lastIndex && customBodies.size == lastAddedBodyCount
                var revealed by remember(index, customBodies.size) { mutableStateOf(!isFresh) }
                LaunchedEffect(isFresh) {
                    if (isFresh && !revealed) {
                        delay(24)
                        revealed = true
                    }
                }
                var bodyKey by remember(index, customBodies.size) { mutableStateOf(body.key) }
                var bodyValueString by remember(index, customBodies.size) {
                    mutableStateOf(jsonLenient.encodeToString(JsonElement.serializer(), body.value))
                }
                var jsonParseError by remember(index, customBodies.size) { mutableStateOf<String?>(null) }

                ExpandableContent(visible = revealed) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = cardShape,
                    colors = CardDefaults.cardColors(containerColor = PropertyPureBlack),
                    border = BorderStroke(0.5.dp, PropertyCardBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = bodyKey.trim().ifBlank { "Parameter #${index + 1}" },
                                fontSize = 12.5.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = if (bodyKey.isNotBlank()) FontFamily.Monospace else FontFamily.Default,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            PropertyRedDeleteButton(
                                contentDescription = stringResource(R.string.assistant_page_delete_body),
                                onClick = {
                                    haptics.perform(HapticPattern.Pop)
                                    val updatedBodies = customBodies.toMutableList()
                                    updatedBodies.removeAt(index)
                                    onUpdate(updatedBodies)
                                },
                            )
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

                        OutlinedTextField(
                            value = bodyKey,
                            onValueChange = {
                                bodyKey = it
                                val updatedBodies = customBodies.toMutableList()
                                updatedBodies[index] = updatedBodies[index].copy(key = it.trim())
                                onUpdate(updatedBodies)
                            },
                            label = { Text(stringResource(R.string.assistant_page_body_key)) },
                            placeholder = { Text("e.g. provider or seed") },
                            singleLine = true,
                            textStyle = LocalTextStyle.current.merge(fontFamily = FontFamily.Monospace),
                            modifier = Modifier.fillMaxWidth(),
                            shape = inputShape,
                            colors = appFieldColors(),
                        )

                        OutlinedTextField(
                            value = bodyValueString,
                            onValueChange = { newString ->
                                bodyValueString = newString
                                try {
                                    val newJsonValue = jsonLenient.parseToJsonElement(newString)
                                    val updatedBodies = customBodies.toMutableList()
                                    updatedBodies[index] = updatedBodies[index].copy(value = newJsonValue)
                                    onUpdate(updatedBodies)
                                    jsonParseError = null
                                } catch (e: Exception) {
                                    jsonParseError = context.getString(
                                        R.string.assistant_page_invalid_json,
                                        e.message?.take(100) ?: ""
                                    )
                                }
                            },
                            label = { Text(stringResource(R.string.assistant_page_body_value)) },
                            modifier = Modifier.fillMaxWidth(),
                            isError = jsonParseError != null,
                            supportingText = if (jsonParseError != null) {
                                { Text(jsonParseError!!, color = PropertyDeleteRedSolid, fontSize = 11.sp, lineHeight = 14.sp) }
                            } else null,
                            minLines = 2,
                            maxLines = 6,
                            visualTransformation = rememberHighlightCodeVisualTransformation(
                                language = "json",
                                code = bodyValueString
                            ),
                            textStyle = LocalTextStyle.current.merge(fontFamily = FontFamily.Monospace),
                            shape = inputShape,
                            colors = appFieldColors(),
                        )
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun PropertySectionHeader(
    title: String,
    subtitle: String,
    count: Int,
    addLabel: String,
    onAdd: () -> Unit,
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
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (count > 0) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = PropertyPureBlack,
                        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
                    ) {
                        Text(
                            text = "$count",
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Text(
                text = subtitle,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                color = Color.White.copy(alpha = 0.62f),
            )
        }
        Spacer(Modifier.width(10.dp))
        Surface(
            onClick = onAdd,
            shape = PropertyBtnShape,
            color = PropertyPureBlack,
            border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = addLabel,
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

@Composable
private fun PropertyEmptyBox(message: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PropertyPureBlack,
        border = BorderStroke(0.5.dp, PropertyCardBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = Color.White.copy(alpha = 0.56f),
            modifier = Modifier.padding(14.dp),
        )
    }
}

@Composable
private fun PropertyRedDeleteButton(
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = PropertyBtnShape,
        color = PropertyDeleteRedSolid,
        border = BorderStroke(0.5.dp, LiquidGlassTokens.SpecularBorderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "Delete",
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
        }
    }
}
