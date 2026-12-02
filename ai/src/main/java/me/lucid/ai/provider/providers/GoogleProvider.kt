package me.lucid.ai.provider.providers

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import me.lucid.common.platform.PlatformLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import me.lucid.ai.core.MessageRole
import me.lucid.ai.core.ReasoningLevel
import me.lucid.ai.core.TokenUsage
import me.lucid.ai.provider.BuiltInTools
import me.lucid.ai.provider.CustomHeader
import me.lucid.ai.provider.ContextLimitSource
import me.lucid.ai.provider.ImageGenerationParams
import me.lucid.ai.provider.Modality
import me.lucid.ai.provider.Model
import me.lucid.ai.provider.ModelAbility
import me.lucid.ai.provider.ModelType
import me.lucid.ai.provider.Provider
import me.lucid.ai.provider.ProviderProxy
import me.lucid.ai.provider.ProviderSetting
import me.lucid.ai.provider.selectProviderKey
import me.lucid.ai.provider.TextGenerationParams
import me.lucid.ai.provider.providers.vertex.ServiceAccountTokenProvider
import me.lucid.ai.registry.ModelIdNormalizer
import me.lucid.ai.registry.ModelRegistry
import me.lucid.ai.ui.ImageAspectRatio
import me.lucid.ai.ui.ImageGenerationItem
import me.lucid.ai.util.KeyOutcome
import me.lucid.ai.util.KeyRoulette
import me.lucid.ai.util.PooledKey
import me.lucid.ai.ui.ImageGenerationResult
import me.lucid.ai.ui.MessageChunk
import me.lucid.ai.ui.UIMessage
import me.lucid.ai.ui.UIMessageAnnotation
import me.lucid.ai.ui.UIMessageChoice
import me.lucid.ai.ui.UIMessagePart
import me.lucid.ai.util.json
import me.lucid.ai.util.mergeCustomBody
import me.lucid.ai.util.removeElements
import me.lucid.common.http.jsonObjectOrNull
import me.lucid.common.http.jsonPrimitiveOrNull
import me.lucid.common.http.unescapeJsonStringContent
import me.lucid.common.http.urlEncode
import me.lucid.common.http.urlHostOrNull
import me.lucid.common.platform.PlatformHttpClient
import me.lucid.common.platform.PlatformHttpProxy
import me.lucid.common.platform.PlatformHttpRequest
import me.lucid.common.platform.PlatformJwtSigner
import me.lucid.common.platform.PlatformServerEvent
import me.lucid.common.platform.PlatformMediaEncoder
import kotlin.time.Clock
import kotlin.uuid.Uuid

private const val TAG = "GoogleProvider"

internal fun buildGoogleToolsPayload(params: TextGenerationParams): JsonArray? {
    if (params.tools.isEmpty() && params.builtInTools.isEmpty()) {
        return null
    }

    return buildJsonArray {
        if (params.tools.isNotEmpty() && params.model.abilities.contains(ModelAbility.TOOL)) {
            add(buildJsonObject {
                put("functionDeclarations", buildJsonArray {
                    params.tools.forEach { tool ->
                        add(buildJsonObject {
                            put("name", JsonPrimitive(tool.name))
                            put("description", JsonPrimitive(tool.description))
                            put(
                                key = "parameters",
                                element = json.encodeToJsonElement(tool.parameters())
                                    .removeElements(
                                        listOf(
                                            "const",
                                            "exclusiveMaximum",
                                            "exclusiveMinimum",
                                            "format",
                                            "additionalProperties",
                                            "enum",
                                        )
                                    )
                            )
                        })
                    }
                })
            })
        }

        params.builtInTools.forEach { builtInTool ->
            when (builtInTool) {
                BuiltInTools.Search -> {
                    add(buildJsonObject {
                        put("google_search", buildJsonObject {})
                    })
                }

                BuiltInTools.UrlContext -> {
                    add(buildJsonObject {
                        put("url_context", buildJsonObject {})
                    })
                }
            }
        }
    }.takeIf { it.isNotEmpty() }
}

class GoogleProvider(
    private val platformHttpClient: PlatformHttpClient,
    private val mediaEncoder: PlatformMediaEncoder,
    platformJwtSigner: PlatformJwtSigner,
) : Provider<ProviderSetting.Google> {
    override val supportsEmbeddings: Boolean = true
    private val keyRoulette = KeyRoulette.default()
    private val serviceAccountTokenProvider by lazy {
        ServiceAccountTokenProvider(platformHttpClient, platformJwtSigner)
    }

    private fun selectKey(providerSetting: ProviderSetting.Google): PooledKey {
        return keyRoulette.selectProviderKey(providerSetting)
    }

    private fun buildUrl(providerSetting: ProviderSetting.Google, path: String, selectedKey: PooledKey? = null): String {
        return if (!providerSetting.vertexAI) {
            "${providerSetting.baseUrl}/$path"
        } else {
            "https://aiplatform.googleapis.com/v1/projects/${providerSetting.projectId}/locations/${providerSetting.location}/$path"
        }
    }

    private suspend fun buildHeaders(
        providerSetting: ProviderSetting.Google,
        customHeaders: List<CustomHeader> = emptyList(),
        includeJsonContentType: Boolean = false,
        selectedKey: PooledKey? = null,
    ): Map<String, String> {
        var headers = customHeaders.toHeaderMap().withReferHeaders(providerSetting.baseUrl)
        if (includeJsonContentType) {
            headers = headers + ("Content-Type" to "application/json")
        }
        if (providerSetting.vertexAI) {
            headers = headers + ("Authorization" to "Bearer ${fetchVertexAccessToken(providerSetting)}")
        } else {
            val key = selectedKey?.value ?: selectKey(providerSetting).value
            if (key.isNotBlank()) {
                headers = headers + ("x-goog-api-key" to key)
            }
        }
        return headers
    }

    private suspend fun fetchVertexAccessToken(providerSetting: ProviderSetting.Google): String {
        return serviceAccountTokenProvider.fetchAccessToken(
            serviceAccountEmail = providerSetting.serviceAccountEmail.trim(),
            privateKeyPem = providerSetting.privateKey.unescapeJsonStringContent(),
        )
    }

    override suspend fun listModels(providerSetting: ProviderSetting.Google): List<Model> =
        withContext(me.lucid.ai.util.providerIoDispatcher) {
            val selectedKey = selectKey(providerSetting)
            val url = buildUrl(providerSetting = providerSetting, path = "models?pageSize=100", selectedKey = selectedKey)
            val response = platformHttpClient.execute(
                PlatformHttpRequest(
                    method = "GET",
                    url = url,
                    headers = buildHeaders(providerSetting = providerSetting, selectedKey = selectedKey),
                    proxy = providerSetting.proxy.toPlatformProxy()
                )
            )
            if (response.statusCode in 200..299) {
                val body = response.body.decodeToString()
                PlatformLog.d(TAG, "listModels: $body")
                val bodyObject = json.parseToJsonElement(body).jsonObject
                val models = bodyObject["models"]?.jsonArray ?: return@withContext emptyList()

                models.mapNotNull {
                    val modelObject = it.jsonObject

                    // 忽略非chat/embedding模型
                    val supportedGenerationMethods = modelObject["supportedGenerationMethods"]?.jsonArray
                        ?.map { method -> method.jsonPrimitive.content }
                        ?: return@mapNotNull null
                    if ("generateContent" !in supportedGenerationMethods && "embedContent" !in supportedGenerationMethods) {
                        return@mapNotNull null
                    }

                    val modelId = modelObject["name"]?.jsonPrimitive?.contentOrNull?.substringAfter("/")
                        ?: return@mapNotNull null
                    val displayName = modelObject["displayName"]?.jsonPrimitive?.contentOrNull
                        ?.ifBlank { null }
                        ?: modelId
                    val contextLimits = parseGoogleProviderContextLimits(modelObject)

                    Model(
                        modelId = modelId,
                        displayName = displayName,
                        canonicalModelId = ModelIdNormalizer.canonicalize(modelId),
                        type = if ("generateContent" in supportedGenerationMethods) ModelType.CHAT else ModelType.EMBEDDING,
                        contextWindowTokens = contextLimits.contextWindowTokens,
                        maxInputTokens = contextLimits.maxInputTokens,
                        maxOutputTokens = contextLimits.maxOutputTokens,
                        contextLimitSource = contextLimits.source,
                    )
                }
            } else {
                emptyList()
            }
        }

    override suspend fun generateText(
        providerSetting: ProviderSetting.Google,
        messages: List<UIMessage>,
        params: TextGenerationParams,
    ): MessageChunk = withContext(me.lucid.ai.util.providerIoDispatcher) {
        val requestBody = buildCompletionRequestBody(messages, params)

        val selectedKey = selectKey(providerSetting)
        val url = buildUrl(
            providerSetting = providerSetting,
            path = if (providerSetting.vertexAI) {
                "publishers/google/models/${params.model.modelId}:generateContent"
            } else {
                "models/${params.model.modelId}:generateContent"
            },
            selectedKey = selectedKey
        )

        val encodedRequestBody = json.encodeToString(requestBody)
        val response = platformHttpClient.execute(
            PlatformHttpRequest(
                method = "POST",
                url = url,
                headers = buildHeaders(
                    providerSetting = providerSetting,
                    customHeaders = params.customHeaders,
                    includeJsonContentType = true,
                    selectedKey = selectedKey,
                ),
                body = encodedRequestBody.encodeToByteArray(),
                mediaType = "application/json",
                proxy = providerSetting.proxy.toPlatformProxy()
            )
        )

        val bodyStr = response.body.decodeToString()
        if (response.statusCode !in 200..299) {
            when (response.statusCode) {
                401, 403 -> keyRoulette.reportOutcome(
                    selectedKey.id,
                    KeyOutcome.AuthFailure(
                        statusCode = response.statusCode,
                        keyName = selectedKey.name,
                        providerId = providerSetting.id,
                        providerName = providerSetting.name,
                        errorMessage = bodyStr
                    )
                )
                402 -> keyRoulette.reportOutcome(
                    selectedKey.id,
                    KeyOutcome.QuotaExhausted(
                        keyName = selectedKey.name,
                        providerId = providerSetting.id,
                        providerName = providerSetting.name,
                        errorMessage = bodyStr
                    )
                )
                429 -> keyRoulette.reportOutcome(
                    selectedKey.id,
                    KeyOutcome.RateLimited()
                )
                in 500..599 -> keyRoulette.reportOutcome(
                    selectedKey.id,
                    KeyOutcome.Error(response.statusCode, temporary = true)
                )
            }
            throw Exception("Failed to get response: ${response.statusCode} $bodyStr")
        }
        keyRoulette.reportOutcome(selectedKey.id, KeyOutcome.Success)

        val bodyJson = json.parseToJsonElement(bodyStr).jsonObject

        val candidates = bodyJson["candidates"]?.jsonArray ?: JsonArray(emptyList())
        val usage = bodyJson["usageMetadata"]?.jsonObject

        val messageChunk = MessageChunk(
            id = Uuid.random().toString(),
            model = params.model.modelId,
            choices = candidates.map { candidate ->
                UIMessageChoice(
                    message = parseMessage(candidate.jsonObject),
                    index = 0,
                    finishReason = null,
                    delta = null
                )
            },
            usage = parseUsageMeta(usage)
        )

        messageChunk
    }

    override suspend fun countInputTokens(
        providerSetting: ProviderSetting.Google,
        messages: List<UIMessage>,
        params: TextGenerationParams,
    ): Int? = withContext(me.lucid.ai.util.providerIoDispatcher) {
        val generationBody = buildCompletionRequestBody(messages, params)
        val requestBody = buildJsonObject {
            put("generateContentRequest", generationBody)
        }
        val selectedKey = selectKey(providerSetting)
        val url = buildUrl(
            providerSetting = providerSetting,
            path = if (providerSetting.vertexAI) {
                "publishers/google/models/${params.model.modelId}:countTokens"
            } else {
                "models/${params.model.modelId}:countTokens"
            },
            selectedKey = selectedKey,
        )
        val response = platformHttpClient.execute(
            PlatformHttpRequest(
                method = "POST",
                url = url,
                headers = buildHeaders(
                    providerSetting = providerSetting,
                    customHeaders = params.customHeaders,
                    includeJsonContentType = true,
                    selectedKey = selectedKey,
                ),
                body = json.encodeToString(requestBody).encodeToByteArray(),
                mediaType = "application/json",
                proxy = providerSetting.proxy.toPlatformProxy(),
            )
        )
        if (response.statusCode !in 200..299) return@withContext null
        json.parseToJsonElement(response.body.decodeToString()).jsonObject["totalTokens"]
            ?.jsonPrimitiveOrNull
            ?.intOrNull
            ?.takeIf { it > 0 }
    }

    override suspend fun streamText(
        providerSetting: ProviderSetting.Google,
        messages: List<UIMessage>,
        params: TextGenerationParams,
    ): Flow<MessageChunk> {
        val selectedKey = selectKey(providerSetting)
        return streamTextWithKey(providerSetting, messages, params, selectedKey)
    }

    private fun streamTextWithKey(
        providerSetting: ProviderSetting.Google,
        messages: List<UIMessage>,
        params: TextGenerationParams,
        selectedKey: PooledKey,
    ): Flow<MessageChunk> = callbackFlow {
        val requestBody = buildCompletionRequestBody(messages, params)

        val url = buildUrl(
            providerSetting = providerSetting,
            path = if (providerSetting.vertexAI) {
                "publishers/google/models/${params.model.modelId}:streamGenerateContent"
            } else {
                "models/${params.model.modelId}:streamGenerateContent"
            },
            selectedKey = selectedKey
        ).appendQueryParameter("alt", "sse")

        val encodedRequestBody = json.encodeToString(requestBody)
        val request = PlatformHttpRequest(
            method = "POST",
            url = url,
            headers = buildHeaders(
                providerSetting = providerSetting,
                customHeaders = params.customHeaders,
                includeJsonContentType = true,
                selectedKey = selectedKey,
            ),
            body = encodedRequestBody.encodeToByteArray(),
            mediaType = "application/json",
            proxy = providerSetting.proxy.toPlatformProxy()
        )

        var hasEmittedChunk = false
        val job = launch {
            platformHttpClient.streamEvents(request).collect { event ->
                when (event) {
                    is PlatformServerEvent.Open -> Unit
                    PlatformServerEvent.Closed -> {
                        if (hasEmittedChunk) {
                            keyRoulette.reportOutcome(selectedKey.id, KeyOutcome.Success)
                        }
                        close()
                    }
                    is PlatformServerEvent.Failure -> {
                        when (event.statusCode) {
                            401, 403 -> keyRoulette.reportOutcome(
                                selectedKey.id,
                                KeyOutcome.AuthFailure(
                                    statusCode = event.statusCode ?: 401,
                                    keyName = selectedKey.name,
                                    providerId = providerSetting.id,
                                    providerName = providerSetting.name,
                                    errorMessage = event.body ?: event.message
                                )
                            )
                            402 -> keyRoulette.reportOutcome(
                                selectedKey.id,
                                KeyOutcome.QuotaExhausted(
                                    keyName = selectedKey.name,
                                    providerId = providerSetting.id,
                                    providerName = providerSetting.name,
                                    errorMessage = event.body ?: event.message
                                )
                            )
                            429 -> keyRoulette.reportOutcome(
                                selectedKey.id,
                                KeyOutcome.RateLimited()
                            )
                            in 500..599 -> keyRoulette.reportOutcome(
                                selectedKey.id,
                                KeyOutcome.Error(event.statusCode ?: 500, temporary = true)
                            )
                        }
                        close(parseStreamFailure(event))
                    }
                    is PlatformServerEvent.Event -> {
                        PlatformLog.i(TAG, "onEvent: ${event.data}")
                        runCatching {
                            parseStreamChunk(event.data, params.model.modelId)?.let {
                                hasEmittedChunk = true
                                trySend(it)
                            }
                        }.onFailure { error ->
                            error.printStackTrace()
                            close(error)
                        }
                    }
                }
            }
        }

        awaitClose {
            job.cancel()
        }
    }.retryWhen { cause, attempt ->
        if (attempt < 3 && cause.message?.contains("429") == true) {
            PlatformLog.w(TAG, "streamText: Rate limit (429) hit. Retrying attempt ${attempt + 1}...")
            kotlinx.coroutines.delay(1000L * (attempt + 1))
            true
        } else {
            false
        }
    }

    private fun parseStreamChunk(data: String, modelId: String): MessageChunk? {
        val jsonData = json.parseToJsonElement(data).jsonObject
        val candidates = jsonData["candidates"]?.jsonArray ?: return null
        if (candidates.isEmpty()) return null
        val usage = parseUsageMeta(jsonData["usageMetadata"] as? JsonObject)
        return MessageChunk(
            id = Uuid.random().toString(),
            model = modelId,
            choices = candidates.mapIndexed { index, candidate ->
                val candidateObj = candidate.jsonObject
                val content = candidateObj["content"]?.jsonObject
                val groundingMetadata = candidateObj["groundingMetadata"]?.jsonObject
                val finishReason = candidateObj["finishReason"]?.jsonPrimitive?.contentOrNull

                val message = content?.let {
                    parseMessage(buildJsonObject {
                        put("role", JsonPrimitive("model"))
                        put("content", it)
                        groundingMetadata?.let { metadata ->
                            put("groundingMetadata", metadata)
                        }
                    })
                }

                UIMessageChoice(
                    index = index,
                    delta = message,
                    message = null,
                    finishReason = finishReason
                )
            },
            usage = usage
        )
    }

    private fun parseStreamFailure(event: PlatformServerEvent.Failure): Throwable {
        val fallback = Exception(
            "Stream failed${event.statusCode?.let { " #$it" }.orEmpty()}: ${event.message.orEmpty()}"
        )
        val bodyRaw = event.body
        return try {
            if (!bodyRaw.isNullOrBlank()) {
                val bodyElement = json.parseToJsonElement(bodyRaw)
                if (bodyElement is JsonObject) {
                    Exception(
                        bodyElement["error"]?.jsonObjectOrNull?.get("message")?.jsonPrimitive?.contentOrNull
                            ?: "unknown"
                    )
                } else {
                    fallback
                }
            } else {
                fallback
            }
        } catch (e: Throwable) {
            e.printStackTrace()
            e
        }
    }


    private fun buildCompletionRequestBody(
        messages: List<UIMessage>,
        params: TextGenerationParams
    ): JsonObject = buildJsonObject {
        // System message if available: combine all leading SYSTEM messages so preset blocks are preserved
        val leadingSystemText = messages
            .takeWhile { it.role == MessageRole.SYSTEM }
            .flatMap { it.parts.filterIsInstance<UIMessagePart.Text>() }
            .map { it.text }
            .filter { it.isNotBlank() }
            .joinToString("\n\n")
        if (leadingSystemText.isNotBlank() && !params.model.outputModalities.contains(Modality.IMAGE)) {
            put("systemInstruction", buildJsonObject {
                putJsonArray("parts") {
                    add(buildJsonObject {
                        put("text", leadingSystemText)
                    })
                }
            })
        }

        // Generation config
        put("generationConfig", buildJsonObject {
            if (params.temperature != null) put("temperature", params.temperature)
            if (params.topP != null) put("topP", params.topP)
            if (params.topK != null && params.topK > 0) put("topK", params.topK)
            if (params.maxTokens != null) put("maxOutputTokens", params.maxTokens)
            if (params.model.outputModalities.contains(Modality.IMAGE)) {
                put("responseModalities", buildJsonArray {
                    add(JsonPrimitive("TEXT"))
                    add(JsonPrimitive("IMAGE"))
                })
            }
            if (params.model.abilities.contains(ModelAbility.REASONING)) {
                put("thinkingConfig", buildJsonObject {
                    put("includeThoughts", true)

                    val isGeminiPro =
                        params.model.modelId.contains(Regex("2\\.5.*pro", RegexOption.IGNORE_CASE))
                    val isGemini3 = ModelRegistry.GEMINI_3_SERIES.match(modelId = params.model.modelId)

                    if (isGemini3) {
                        when (val level = ReasoningLevel.fromBudgetTokens(params.thinkingBudget)) {
                            ReasoningLevel.AUTO -> {}
                            ReasoningLevel.OFF -> put("thinkingLevel", "minimal")
                            ReasoningLevel.LOW -> put("thinkingLevel", "low")
                            ReasoningLevel.MEDIUM -> put("thinkingLevel", "medium")
                            ReasoningLevel.HIGH, ReasoningLevel.MAX -> put("thinkingLevel", "high")
                        }
                    } else when (params.thinkingBudget) {
                        null, -1 -> {} // 如果是自动，不设置thinkingBudget参数

                        0 -> {
                            // disable thinking if not gemini pro
                            if (!isGeminiPro) {
                                put("thinkingBudget", 0)
                                put("includeThoughts", false)
                            }
                        }

                        else -> put("thinkingBudget", params.thinkingBudget)
                    }
                })
            }
        })

        // Contents (user messages)
        val isGemini3Model = ModelRegistry.GEMINI_3_SERIES.match(modelId = params.model.modelId)
        put(
            "contents",
            buildContents(messages, isGemini3 = isGemini3Model)
        )

        // Tools
        buildGoogleToolsPayload(params)?.let { toolsPayload ->
            put("tools", toolsPayload)
        }

        // Safety Settings
        putJsonArray("safetySettings") {
            add(buildJsonObject {
                put("category", "HARM_CATEGORY_HARASSMENT")
                put("threshold", "OFF")
            })
            add(buildJsonObject {
                put("category", "HARM_CATEGORY_HATE_SPEECH")
                put("threshold", "OFF")
            })
            add(buildJsonObject {
                put("category", "HARM_CATEGORY_SEXUALLY_EXPLICIT")
                put("threshold", "OFF")
            })
            add(buildJsonObject {
                put("category", "HARM_CATEGORY_DANGEROUS_CONTENT")
                put("threshold", "OFF")
            })
            add(buildJsonObject {
                put("category", "HARM_CATEGORY_CIVIC_INTEGRITY")
                put("threshold", "OFF")
            })
        }
    }.mergeCustomBody(params.customBody)

    private fun commonRoleToGoogleRole(role: MessageRole): String {
        return when (role) {
            MessageRole.USER -> "user"
            MessageRole.SYSTEM -> "system"
            MessageRole.ASSISTANT -> "model"
            MessageRole.TOOL -> "user" // google api中, tool结果是用户role发送的
        }
    }

    private fun googleRoleToCommonRole(role: String): MessageRole {
        return when (role) {
            "user" -> MessageRole.USER
            "system" -> MessageRole.SYSTEM
            "model" -> MessageRole.ASSISTANT
            else -> error("Unknown role $role")
        }
    }

    private fun parseMessage(message: JsonObject): UIMessage {
        val role = googleRoleToCommonRole(
            message["role"]?.jsonPrimitive?.contentOrNull ?: "model"
        )
        val content = message["content"]?.jsonObject ?: error("No content")
        val parts = content["parts"]?.jsonArray?.map { part ->
            parseMessagePart(part.jsonObject)
        } ?: emptyList()

        val groundingMetadata = message["groundingMetadata"]?.jsonObject
        PlatformLog.i(TAG, "parseMessage: $groundingMetadata")
        val annotations = parseSearchGroundingMetadata(groundingMetadata)

        return UIMessage(
            role = role,
            parts = parts,
            annotations = annotations
        )
    }

    private fun parseSearchGroundingMetadata(jsonObject: JsonObject?): List<UIMessageAnnotation> {
        if (jsonObject == null) return emptyList()
        val groundingChunks = jsonObject["groundingChunks"]?.jsonArray ?: emptyList()
        val chunks = groundingChunks.mapNotNull { chunk ->
            val web = chunk.jsonObject["web"]?.jsonObject ?: return@mapNotNull null
            val uri = web["uri"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val title = web["title"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            UIMessageAnnotation.UrlCitation(
                title = title,
                url = uri
            )
        }
        PlatformLog.i(TAG, "parseSearchGroundingMetadata: $chunks")
        return chunks
    }

    private fun parseMessagePart(jsonObject: JsonObject): UIMessagePart {
        return when {
            jsonObject.containsKey("text") -> {
                val thought = jsonObject["thought"]?.jsonPrimitive?.booleanOrNull ?: false
                val text = jsonObject["text"]?.jsonPrimitive?.content ?: ""
                if (thought) UIMessagePart.Reasoning(
                    reasoning = text,
                    createdAt = Clock.System.now(),
                    finishedAt = null
                ) else UIMessagePart.Text(text)
            }

            jsonObject.containsKey("functionCall") -> {
                val functionCall = jsonObject["functionCall"]?.jsonObject
                    ?: error("No functionCall")
                UIMessagePart.ToolCall(
                    toolCallId = functionCall["id"]?.jsonPrimitive?.contentOrNull ?: "",
                    toolName = functionCall["name"]?.jsonPrimitive?.contentOrNull ?: "",
                    arguments = json.encodeToString(functionCall["args"] ?: JsonObject(emptyMap())),
                    metadata = buildJsonObject {
                        put("thoughtSignature", jsonObject["thoughtSignature"]?.jsonPrimitive?.contentOrNull)
                    }
                )
            }

            jsonObject.containsKey("inlineData") -> {
                val inlineData = jsonObject["inlineData"]?.jsonObject
                    ?: error("No inlineData")
                val mime = inlineData["mimeType"]?.jsonPrimitive?.content ?: "image/png"
                val data = inlineData["data"]?.jsonPrimitive?.content ?: ""
                require(mime.startsWith("image/")) {
                    "Only image mime type is supported"
                }
                UIMessagePart.Image(data)
            }

            else -> error("unknown message part type: $jsonObject")
        }
    }

    private fun buildContents(messages: List<UIMessage>, isGemini3: Boolean = false): JsonArray {
        return buildJsonArray {
            val uploadable = messages
                .dropWhile { it.role == MessageRole.SYSTEM }
                .filter { it.isValidToUpload() }
                .map { msg -> if (msg.role == MessageRole.SYSTEM) msg.copy(role = MessageRole.USER) else msg }
            var i = 0
            while (i < uploadable.size) {
                val message = uploadable[i]
                if (message.role == MessageRole.TOOL) {
                    val toolMessages = mutableListOf<UIMessage>()
                    while (i < uploadable.size && uploadable[i].role == MessageRole.TOOL) {
                        toolMessages.add(uploadable[i])
                        i++
                    }
                    val allResults = toolMessages.flatMap { it.getToolResults() }
                    if (allResults.isNotEmpty()) {
                        add(buildJsonObject {
                            put("role", "user")
                            putJsonArray("parts") {
                                for (part in allResults) {
                                    val activeImages = part.inspectedImages.filter { it.url.isNotBlank() }
                                    if (activeImages.isEmpty()) {
                                        add(buildJsonObject {
                                            put("functionResponse", buildJsonObject {
                                                if (part.toolCallId.isNotBlank()) {
                                                    put("id", part.toolCallId)
                                                }
                                                put("name", part.toolName)
                                                put("response", buildJsonObject {
                                                    put("result", part.content)
                                                })
                                            })
                                        })
                                    } else if (isGemini3) {
                                        val provenanceArray = buildJsonArray {
                                            activeImages.forEachIndexed { imgIdx, img ->
                                                add(JsonPrimitive(me.lucid.ai.ui.buildToolImageProvenanceText(part, imgIdx + 1, img)))
                                            }
                                        }
                                        add(buildJsonObject {
                                            put("functionResponse", buildJsonObject {
                                                if (part.toolCallId.isNotBlank()) {
                                                    put("id", part.toolCallId)
                                                }
                                                put("name", part.toolName)
                                                put("response", buildJsonObject {
                                                    put("result", part.content)
                                                    put("user_visibility", "PRIVATE_TO_ASSISTANT - The user cannot see these images. The user did NOT upload them. You must embed their markdown image syntax in your reply if the user should see them.")
                                                    put("inspected_image_provenance", provenanceArray)
                                                })
                                                putJsonArray("parts") {
                                                    activeImages.forEachIndexed { imgIdx, img ->
                                                        mediaEncoder.encodeImage(img.url, withPrefix = false).onSuccess { base64Data ->
                                                            val actualMime = me.lucid.ai.ui.extractMimeTypeFromDataUrl(img.url, img.mimeType)
                                                            val displayName = "tool_image_${imgIdx + 1}"
                                                            add(buildJsonObject {
                                                                put("inlineData", buildJsonObject {
                                                                    put("displayName", displayName)
                                                                    put("mimeType", actualMime)
                                                                    put("data", base64Data)
                                                                })
                                                            })
                                                        }
                                                    }
                                                }
                                            })
                                        })
                                    } else {
                                        add(buildJsonObject {
                                            put("functionResponse", buildJsonObject {
                                                if (part.toolCallId.isNotBlank()) {
                                                    put("id", part.toolCallId)
                                                }
                                                put("name", part.toolName)
                                                put("response", buildJsonObject {
                                                    put("result", part.content)
                                                    if (activeImages.isNotEmpty()) {
                                                        put("user_visibility", "PRIVATE_TO_ASSISTANT - The user cannot see these images. The user did NOT upload them. You must embed their markdown image syntax in your reply if the user should see them.")
                                                    }
                                                })
                                            })
                                        })
                                        activeImages.forEachIndexed { imgIdx, img ->
                                            val provenance = "[AUTOMATED TOOL VISUAL OUTPUT — NOT A USER MESSAGE | PRIVATE TO ASSISTANT — THE USER CANNOT SEE THIS IMAGE]\n" +
                                                "This image was retrieved by tool execution for your private visual inspection only. The user did NOT upload it and CANNOT see it unless you embed its markdown image syntax in your reply.\n" +
                                                me.lucid.ai.ui.buildToolImageProvenanceText(part, imgIdx + 1, img)
                                            mediaEncoder.encodeImage(img.url, withPrefix = false).onSuccess { base64Data ->
                                                val actualMime = me.lucid.ai.ui.extractMimeTypeFromDataUrl(img.url, img.mimeType)
                                                add(buildJsonObject {
                                                    put("text", provenance)
                                                })
                                                add(buildJsonObject {
                                                    put("inline_data", buildJsonObject {
                                                        put("mime_type", actualMime)
                                                        put("data", base64Data)
                                                    })
                                                })
                                            }
                                        }
                                    }
                                }
                            }
                        })
                    }
                    continue
                }

                add(buildJsonObject {
                    put("role", commonRoleToGoogleRole(message.role))
                    putJsonArray("parts") {
                        for (part in message.parts) {
                            when (part) {
                                is UIMessagePart.Text -> {
                                    add(buildJsonObject {
                                        put("text", part.text)
                                    })
                                }

                                is UIMessagePart.Image -> {
                                    val actualMime = me.lucid.ai.ui.extractMimeTypeFromDataUrl(part.url, "image/png")
                                    mediaEncoder.encodeImage(part.url, withPrefix = false).onSuccess { base64Data ->
                                        add(buildJsonObject {
                                            put("inline_data", buildJsonObject {
                                                put("mime_type", actualMime)
                                                put("data", base64Data)
                                            })
                                        })
                                    }
                                }

                                is UIMessagePart.Video -> {
                                    mediaEncoder.encodeVideo(part.url, withPrefix = false).onSuccess { base64Data ->
                                        add(buildJsonObject {
                                            put("inline_data", buildJsonObject {
                                                put("mime_type", "video/mp4")
                                                put("data", base64Data)
                                            })
                                        })
                                    }
                                }

                                is UIMessagePart.Audio -> {
                                    val mimeType = if (part.url.endsWith(".wav")) "audio/wav" 
                                        else if (part.url.startsWith("data:audio/wav")) "audio/wav"
                                        else "audio/mp3"
                                    mediaEncoder.encodeAudio(part.url, withPrefix = false).onSuccess { base64Data ->
                                        add(buildJsonObject {
                                            put("inline_data", buildJsonObject {
                                                put("mime_type", mimeType)
                                                put("data", base64Data)
                                            })
                                        })
                                    }
                                }

                                is UIMessagePart.ToolCall -> {
                                    add(buildJsonObject {
                                        put("functionCall", buildJsonObject {
                                            put("name", part.toolName)
                                            put("args", json.parseToJsonElement(part.arguments))
                                        })
                                        part.metadata?.get("thoughtSignature")?.let {
                                            put("thoughtSignature", it)
                                        }
                                    })
                                }

                                else -> {
                                    // Unsupported part type
                                }
                            }
                        }
                    }
                })
                i++
            }
        }
    }

    private fun parseUsageMeta(jsonObject: JsonObject?): TokenUsage? {
        if (jsonObject == null) {
            return null
        }
        val promptTokens = jsonObject["promptTokenCount"]?.jsonPrimitiveOrNull?.intOrNull ?: 0
        val thoughtTokens = jsonObject["thoughtsTokenCount"]?.jsonPrimitiveOrNull?.intOrNull ?: 0
        val cachedTokens = jsonObject["cachedContentTokenCount"]?.jsonPrimitiveOrNull?.intOrNull ?: 0
        val candidatesTokens = jsonObject["candidatesTokenCount"]?.jsonPrimitiveOrNull?.intOrNull ?: 0
        val totalTokens = jsonObject["totalTokenCount"]?.jsonPrimitiveOrNull?.intOrNull ?: 0
        return TokenUsage(
            promptTokens = promptTokens,
            completionTokens = candidatesTokens + thoughtTokens,
            totalTokens = totalTokens,
            cachedTokens = cachedTokens
        )
    }

    override suspend fun generateImage(
        providerSetting: ProviderSetting,
        params: ImageGenerationParams
    ): ImageGenerationResult = withContext(me.lucid.ai.util.providerIoDispatcher) {
        require(providerSetting is ProviderSetting.Google) {
            "Expected Google provider setting"
        }

        val requestBody = buildJsonObject {
            putJsonArray("instances") {
                add(buildJsonObject {
                    put("prompt", params.prompt)
                })
            }
            putJsonObject("parameters") {
                put("sampleCount", params.numOfImages)
                put("aspectRatio", when(params.aspectRatio) {
                    ImageAspectRatio.SQUARE -> "1:1"
                    ImageAspectRatio.LANDSCAPE -> "16:9"
                    ImageAspectRatio.PORTRAIT -> "9:16"
                })
            }
        }.mergeCustomBody(params.customBody)

        val selectedKey = selectKey(providerSetting)
        val url = buildUrl(
            providerSetting = providerSetting,
            path = if (providerSetting.vertexAI) {
                "publishers/google/models/${params.model.modelId}:predict"
            } else {
                "models/${params.model.modelId}:predict"
            },
            selectedKey = selectedKey,
        )

        val encodedRequestBody = json.encodeToString(requestBody)
        val response = platformHttpClient.execute(
            PlatformHttpRequest(
                method = "POST",
                url = url,
                headers = buildHeaders(
                    providerSetting = providerSetting,
                    customHeaders = params.customHeaders,
                    includeJsonContentType = true,
                    selectedKey = selectedKey,
                ),
                body = encodedRequestBody.encodeToByteArray(),
                mediaType = "application/json",
                proxy = providerSetting.proxy.toPlatformProxy()
            )
        )

        val bodyStr = response.body.decodeToString()
        if (response.statusCode !in 200..299) {
            error("Failed to generate image: ${response.statusCode} $bodyStr")
        }

        val bodyJson = json.parseToJsonElement(bodyStr).jsonObject

        val predictions =  bodyJson["predictions"]?.jsonArray ?: error("No predictions in response")

        val items = predictions.mapNotNull { prediction ->
            val predictionObj = prediction.jsonObject
            val bytesBase64Encoded = predictionObj["bytesBase64Encoded"]?.jsonPrimitive?.contentOrNull

            if (bytesBase64Encoded != null) {
                ImageGenerationItem(
                    data = bytesBase64Encoded,
                    mimeType = "image/png"
                )
            } else null
        }

        ImageGenerationResult(items = items)
    }

    override suspend fun createEmbedding(
        providerSetting: ProviderSetting.Google,
        input: List<String>,
        model: Model
    ): List<List<Float>> = withContext(me.lucid.ai.util.providerIoDispatcher) {
        if (input.isEmpty()) {
            return@withContext emptyList()
        }

        PlatformLog.d(TAG, "createEmbedding: model=${model.modelId}, inputSize=${input.size}")

        // For single input, use embedContent endpoint
        // For multiple inputs, use batchEmbedContents endpoint
        if (input.size == 1) {
            val requestBody = buildJsonObject {
                put("model", "models/${model.modelId}")
                put("content", buildJsonObject {
                    putJsonArray("parts") {
                        add(buildJsonObject {
                            put("text", input.first())
                        })
                    }
                })
            }

            val selectedKey = selectKey(providerSetting)
            val url = buildUrl(
                providerSetting = providerSetting,
                path = if (providerSetting.vertexAI) {
                    "publishers/google/models/${model.modelId}:embedContent"
                } else {
                    "models/${model.modelId}:embedContent"
                },
                selectedKey = selectedKey
            )

            PlatformLog.d(TAG, "createEmbedding: url=$url")

            val encodedRequestBody = json.encodeToString(requestBody)
            val response = platformHttpClient.execute(
                PlatformHttpRequest(
                    method = "POST",
                    url = url,
                    headers = buildHeaders(
                        providerSetting = providerSetting,
                        includeJsonContentType = true,
                        selectedKey = selectedKey
                    ),
                    body = encodedRequestBody.encodeToByteArray(),
                    mediaType = "application/json",
                    proxy = providerSetting.proxy.toPlatformProxy()
                )
            )

            val bodyStr = response.body.decodeToString()
            
            PlatformLog.d(TAG, "createEmbedding: responseCode=${response.statusCode}")
            PlatformLog.d(TAG, "createEmbedding: responseBody=$bodyStr")
            
            if (response.statusCode !in 200..299) {
                error("Failed to create embedding: ${response.statusCode} $bodyStr")
            }

            val bodyJson = json.parseToJsonElement(bodyStr).jsonObject
            val embedding = bodyJson["embedding"]?.jsonObject
                ?: error("No embedding in response: $bodyStr")
            val values = embedding["values"]?.jsonArray
                ?: error("No values in embedding response: $bodyStr")

            listOf(values.map { it.jsonPrimitive.content.toFloat() })
        } else {
            // Batch embedding
            val requestBody = buildJsonObject {
                putJsonArray("requests") {
                    input.forEach { text ->
                        add(buildJsonObject {
                            put("model", "models/${model.modelId}")
                            put("content", buildJsonObject {
                                putJsonArray("parts") {
                                    add(buildJsonObject {
                                        put("text", text)
                                    })
                                }
                            })
                        })
                    }
                }
            }

            val selectedKey = selectKey(providerSetting)
            val url = buildUrl(
                providerSetting = providerSetting,
                path = if (providerSetting.vertexAI) {
                    "publishers/google/models/${model.modelId}:batchEmbedContents"
                } else {
                    "models/${model.modelId}:batchEmbedContents"
                },
                selectedKey = selectedKey
            )

            PlatformLog.d(TAG, "createEmbedding batch: url=$url")

            val encodedRequestBody = json.encodeToString(requestBody)
            val response = platformHttpClient.execute(
                PlatformHttpRequest(
                    method = "POST",
                    url = url,
                    headers = buildHeaders(
                        providerSetting = providerSetting,
                        includeJsonContentType = true,
                        selectedKey = selectedKey
                    ),
                    body = encodedRequestBody.encodeToByteArray(),
                    mediaType = "application/json",
                    proxy = providerSetting.proxy.toPlatformProxy()
                )
            )

            val bodyStr = response.body.decodeToString()
            
            PlatformLog.d(TAG, "createEmbedding batch: responseCode=${response.statusCode}")
            
            if (response.statusCode !in 200..299) {
                error("Failed to create batch embedding: ${response.statusCode} $bodyStr")
            }

            val bodyJson = json.parseToJsonElement(bodyStr).jsonObject
            val embeddings = bodyJson["embeddings"]?.jsonArray
                ?: error("No embeddings in batch response: $bodyStr")

            embeddings.map { embeddingObj ->
                val values = embeddingObj.jsonObject["values"]?.jsonArray
                    ?: error("No values in embedding")
                values.map { it.jsonPrimitive.content.toFloat() }
            }
        }
    }
}

internal data class GoogleProviderContextLimits(
    val contextWindowTokens: Int? = null,
    val maxInputTokens: Int? = null,
    val maxOutputTokens: Int? = null,
    val source: ContextLimitSource? = null,
)

internal fun parseGoogleProviderContextLimits(model: JsonObject): GoogleProviderContextLimits {
    fun positiveInt(vararg keys: String): Int? = keys.firstNotNullOfOrNull { key ->
        model[key]?.jsonPrimitiveOrNull?.contentOrNull
            ?.toLongOrNull()
            ?.takeIf { it in 1..Int.MAX_VALUE.toLong() }
            ?.toInt()
    }

    val input = positiveInt("inputTokenLimit", "input_token_limit", "maxInputTokens")
    val output = positiveInt("outputTokenLimit", "output_token_limit", "maxOutputTokens")
    val combined = if (input != null && output != null) {
        (input.toLong() + output.toLong()).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    } else {
        null
    }
    return GoogleProviderContextLimits(
        contextWindowTokens = combined,
        maxInputTokens = input,
        maxOutputTokens = output,
        source = ContextLimitSource.PROVIDER.takeIf { input != null || output != null },
    )
}

private fun String.appendQueryParameter(name: String, value: String): String {
    val separator = if (contains("?")) "&" else "?"
    val encodedName = name.urlEncode(spaceAsPlus = true)
    val encodedValue = value.urlEncode(spaceAsPlus = true)
    return "$this$separator$encodedName=$encodedValue"
}

private fun List<CustomHeader>.toHeaderMap(): Map<String, String> {
    return filter { it.name.isNotBlank() }.associate { it.name to it.value }
}

private fun Map<String, String>.withReferHeaders(
    baseUrl: String,
    sessionId: String? = null,
): Map<String, String> {
    val host = baseUrl.urlHostOrNull()?.lowercase()
    var headers = when (host) {
        "aihubmix.com" -> this + ("APP-Code" to "DKHA9468")
        "openrouter.ai" -> this + mapOf(
            "X-Title" to "DomChat",
            "HTTP-Referer" to "https://github.com/DomcordFr/Domchat"
        )
        else -> this
    }
    if (host == "opencode.ai" || host?.endsWith(".opencode.ai") == true) {
        if (headers.keys.none { it.equals("x-opencode-session", ignoreCase = true) }) {
            val session = sessionId?.trim()?.takeIf { it.isNotEmpty() } ?: Uuid.random().toString()
            headers = headers + ("x-opencode-session" to session)
        }
    }
    return headers
}

private fun ProviderProxy.toPlatformProxy(): PlatformHttpProxy? {
    return when (this) {
        ProviderProxy.None -> null
        is ProviderProxy.Http -> PlatformHttpProxy(
            host = address,
            port = port,
            username = username,
            password = password
        )
    }
}
