package com.vortexstudio.ai.data

import com.vortexstudio.ai.model.BansosDefaults
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.MinecraftJavaMapper
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.WorkspaceBuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

sealed class BansosModelsResult {
    data class Success(
        val models: List<String>,
        val latencyMs: Long,
        val baseUrl: String
    ) : BansosModelsResult()

    data class Failure(
        val code: Int,
        val message: String,
        val baseUrl: String
    ) : BansosModelsResult()
}

sealed class BansosCompletionResult {
    data class Success(
        val modelUsed: String,
        val content: String,
        val latencyMs: Long,
        val rateLimitRetries: Int = 0
    ) : BansosCompletionResult()

    data class Failure(
        val code: Int,
        val message: String,
        val modelAttempted: String,
        val isTimeout: Boolean = false,
        val isRateLimited: Boolean = false,
        val retryAfterSeconds: Long? = null
    ) : BansosCompletionResult()
}

class BansosClient(
    private val baseClient: OkHttpClient = OkHttpClient.Builder()
        .retryOnConnectionFailure(false)
        .build()
) {

    private val rateLimitMutex = Mutex()
    private val requestTimestampsMs = ArrayDeque<Long>()
    private var lastRequestAtMs: Long = 0L

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val MIN_RETRY_WAIT_MS = 2_000L
        private const val MAX_RETRY_WAIT_MS = 30_000L
        private const val WINDOW_BUFFER_MS = 150L
        private const val MAX_ERROR_SNIPPET = 260
    }

    fun resolveTimeoutSeconds(mode: BuildMode, overrideTimeoutSeconds: Long? = null): Long {
        if (overrideTimeoutSeconds != null && overrideTimeoutSeconds > 0L) {
            return if (mode == BuildMode.MY_EDITION) {
                maxOf(overrideTimeoutSeconds, VortexDefaults.LAUNCHER_TIMEOUT_SECONDS)
            } else {
                overrideTimeoutSeconds
            }
        }
        return if (mode == BuildMode.MY_EDITION) {
            VortexDefaults.LAUNCHER_TIMEOUT_SECONDS
        } else {
            VortexDefaults.STANDARD_TIMEOUT_SECONDS
        }
    }

    private fun clientForTimeout(timeoutSeconds: Long): OkHttpClient {
        val safeTimeout = timeoutSeconds.coerceAtLeast(15L)
        return baseClient.newBuilder()
            .connectTimeout(minOf(safeTimeout, 60L), TimeUnit.SECONDS)
            .readTimeout(safeTimeout, TimeUnit.SECONDS)
            .writeTimeout(safeTimeout, TimeUnit.SECONDS)
            .callTimeout(safeTimeout + 30L, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    private fun monotonicNowMs(): Long = System.nanoTime() / 1_000_000L

    suspend fun getRequestsInLastMinute(): Int = rateLimitMutex.withLock {
        pruneOldTimestampsLocked(monotonicNowMs())
        requestTimestampsMs.size
    }

    private fun pruneOldTimestampsLocked(nowMs: Long) {
        val cutoff = nowMs - BansosDefaults.RATE_LIMIT_WINDOW_MS
        while (requestTimestampsMs.isNotEmpty() && requestTimestampsMs.first() <= cutoff) {
            requestTimestampsMs.removeFirst()
        }
    }

    private suspend fun acquireRateLimitSlot(
        modelId: String,
        onRateLimitWait: (model: String, waitMs: Long, reason: String) -> Unit
    ) {
        while (true) {
            val waitMs = rateLimitMutex.withLock {
                val now = monotonicNowMs()
                pruneOldTimestampsLocked(now)

                val windowWait = if (requestTimestampsMs.size >= BansosDefaults.RATE_LIMIT_RPM) {
                    val oldest = requestTimestampsMs.first()
                    (oldest + BansosDefaults.RATE_LIMIT_WINDOW_MS + WINDOW_BUFFER_MS - now).coerceAtLeast(0L)
                } else {
                    0L
                }

                val spacingWait = if (lastRequestAtMs > 0L) {
                    (lastRequestAtMs + BansosDefaults.MIN_REQUEST_INTERVAL_MS - now).coerceAtLeast(0L)
                } else {
                    0L
                }

                val neededWait = maxOf(windowWait, spacingWait)
                if (neededWait <= 0L) {
                    requestTimestampsMs.addLast(now)
                    lastRequestAtMs = now
                    0L
                } else {
                    neededWait
                }
            }

            if (waitMs <= 0L) return

            val seconds = ((waitMs + 999L) / 1000L).coerceAtLeast(1L)
            onRateLimitWait(
                modelId,
                waitMs,
                "Rate-limit pacing (20 RPM): waiting ${seconds}s before calling $modelId"
            )
            delay(waitMs)
        }
    }

    suspend fun fetchModels(
        apiKey: String,
        baseUrl: String = BansosDefaults.DEFAULT_BASE_URL,
        timeoutSeconds: Long = 25L
    ): BansosModelsResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanUrl = BansosDefaults.sanitizeBaseUrl(baseUrl)
        if (cleanKey.isBlank()) {
            return@withContext BansosModelsResult.Failure(
                code = 401,
                message = "bansos.gratis API key is empty. Add your key in Settings.",
                baseUrl = cleanUrl
            )
        }

        val request = Request.Builder()
            .url("$cleanUrl/models")
            .get()
            .addHeader("Authorization", "Bearer $cleanKey")
            .addHeader("Accept", "application/json")
            .build()

        val startWall = System.currentTimeMillis()
        try {
            clientForTimeout(timeoutSeconds).newCall(request).execute().use { response ->
                val latency = (System.currentTimeMillis() - startWall).coerceAtLeast(0L)
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val message = extractErrorMessage(response.code, rawBody)
                    return@withContext BansosModelsResult.Failure(
                        code = response.code,
                        message = message,
                        baseUrl = cleanUrl
                    )
                }

                val models = parseModelsResponse(rawBody)
                if (models.isEmpty()) {
                    return@withContext BansosModelsResult.Failure(
                        code = 502,
                        message = "Endpoint returned an empty models list from $cleanUrl/models.",
                        baseUrl = cleanUrl
                    )
                }

                BansosModelsResult.Success(
                    models = models,
                    latencyMs = latency,
                    baseUrl = cleanUrl
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ste: SocketTimeoutException) {
            BansosModelsResult.Failure(
                code = 408,
                message = "Timed out fetching models from $cleanUrl/models: ${ste.message ?: "timeout"}",
                baseUrl = cleanUrl
            )
        } catch (ioe: IOException) {
            BansosModelsResult.Failure(
                code = -1,
                message = "Network error contacting $cleanUrl/models: ${ioe.message ?: "unreachable"}",
                baseUrl = cleanUrl
            )
        } catch (t: Throwable) {
            BansosModelsResult.Failure(
                code = -1,
                message = "Failed to parse models response: ${t.message ?: t.javaClass.simpleName}",
                baseUrl = cleanUrl
            )
        }
    }

    suspend fun testConnection(
        apiKey: String,
        baseUrl: String = BansosDefaults.DEFAULT_BASE_URL,
        activeModel: String = BansosDefaults.DEFAULT_MODEL
    ): PingResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanUrl = BansosDefaults.sanitizeBaseUrl(baseUrl)
        if (cleanKey.isBlank()) {
            return@withContext PingResult(
                ok = false,
                statusCode = 401,
                message = "bansos.gratis API key is blank. Enter a valid key and try again.",
                latencyMs = 0L
            )
        }

        val model = BansosDefaults.sanitizeModel(activeModel, allowCustom = true)
        when (val modelsResult = fetchModels(apiKey = cleanKey, baseUrl = cleanUrl, timeoutSeconds = 20L)) {
            is BansosModelsResult.Success -> {
                val hasModel = modelsResult.models.any { it.equals(model, ignoreCase = true) }
                val detail = if (hasModel) {
                    "bansos.gratis online (${modelsResult.models.size} models, $model available)"
                } else {
                    "bansos.gratis online (${modelsResult.models.size} models synced)"
                }
                PingResult(
                    ok = true,
                    statusCode = 200,
                    message = detail,
                    latencyMs = modelsResult.latencyMs
                )
            }

            is BansosModelsResult.Failure -> {
                if (modelsResult.code == 404 || modelsResult.code == 405) {
                    val ping = generateCompletion(
                        apiKey = cleanKey,
                        baseUrl = cleanUrl,
                        modelId = model,
                        userPrompt = "Reply with OK",
                        systemPrompt = "Respond with only the word OK.",
                        timeoutSeconds = 25L,
                        maxTokens = 8,
                        maxRateLimitRetries = 0
                    )
                    when (ping) {
                        is BansosCompletionResult.Success -> PingResult(
                            ok = true,
                            statusCode = 200,
                            message = "bansos.gratis chat active via ${ping.modelUsed}",
                            latencyMs = ping.latencyMs
                        )

                        is BansosCompletionResult.Failure -> PingResult(
                            ok = false,
                            statusCode = ping.code,
                            message = ping.message,
                            latencyMs = 0L
                        )
                    }
                } else {
                    PingResult(
                        ok = false,
                        statusCode = modelsResult.code,
                        message = modelsResult.message,
                        latencyMs = 0L
                    )
                }
            }
        }
    }

    suspend fun generateCompletion(
        apiKey: String,
        baseUrl: String = BansosDefaults.DEFAULT_BASE_URL,
        modelId: String,
        userPrompt: String,
        systemPrompt: String = "",
        timeoutSeconds: Long = 120L,
        maxTokens: Int = 8192,
        temperature: Double = 0.25,
        maxRateLimitRetries: Int = BansosDefaults.MAX_RATE_LIMIT_RETRIES,
        onRateLimitWait: (model: String, waitMs: Long, reason: String) -> Unit = { _, _, _ -> }
    ): BansosCompletionResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanUrl = BansosDefaults.sanitizeBaseUrl(baseUrl)
        val cleanModel = BansosDefaults.sanitizeModel(modelId, allowCustom = true)

        if (cleanKey.isBlank()) {
            return@withContext BansosCompletionResult.Failure(
                code = 401,
                message = "bansos.gratis API key is empty. Configure it in Settings.",
                modelAttempted = cleanModel
            )
        }

        val payload = JSONObject().apply {
            put("model", cleanModel)
            put("temperature", temperature)
            put("max_tokens", maxTokens)
            put("stream", false)
            put(
                "messages",
                JSONArray().apply {
                    if (systemPrompt.isNotBlank()) {
                        put(
                            JSONObject().apply {
                                put("role", "system")
                                put("content", systemPrompt)
                            }
                        )
                    }
                    put(
                        JSONObject().apply {
                            put("role", "user")
                            put("content", userPrompt)
                        }
                    )
                }
            )
        }

        val requestBody = payload.toString().toRequestBody(JSON_MEDIA_TYPE)
        val client = clientForTimeout(timeoutSeconds)
        val totalAttempts = maxRateLimitRetries.coerceAtLeast(0) + 1
        var retriesPerformed = 0

        for (attempt in 1..totalAttempts) {
            acquireRateLimitSlot(cleanModel, onRateLimitWait)

            val request = Request.Builder()
                .url("$cleanUrl/chat/completions")
                .post(requestBody)
                .addHeader("Authorization", "Bearer $cleanKey")
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "application/json")
                .build()

            val startWall = System.currentTimeMillis()
            try {
                client.newCall(request).execute().use { response ->
                    val latency = (System.currentTimeMillis() - startWall).coerceAtLeast(0L)
                    val rawBody = response.body?.string().orEmpty()

                    if (response.code == 429) {
                        val retryAfterSec = parseRetryAfterSeconds(response.header("Retry-After"))
                        val errMsg = extractErrorMessage(429, rawBody)
                        if (attempt < totalAttempts) {
                            val backoffMs = computeRateLimitBackoffMs(retryAfterSec, attempt)
                            retriesPerformed += 1
                            val waitSec = ((backoffMs + 999L) / 1000L).coerceAtLeast(1L)
                            onRateLimitWait(
                                cleanModel,
                                backoffMs,
                                "HTTP 429 on $cleanModel (20 RPM limit). Retrying in ${waitSec}s (attempt ${attempt + 1}/$totalAttempts)..."
                            )
                            delay(backoffMs)
                            continue
                        }
                        return@withContext BansosCompletionResult.Failure(
                            code = 429,
                            message = errMsg,
                            modelAttempted = cleanModel,
                            isRateLimited = true,
                            retryAfterSeconds = retryAfterSec
                        )
                    }

                    if (!response.isSuccessful) {
                        return@withContext BansosCompletionResult.Failure(
                            code = response.code,
                            message = extractErrorMessage(response.code, rawBody),
                            modelAttempted = cleanModel
                        )
                    }

                    val content = extractContent(rawBody)
                    if (content.isBlank()) {
                        return@withContext BansosCompletionResult.Failure(
                            code = 502,
                            message = "Empty choices[0].message.content returned by $cleanModel.",
                            modelAttempted = cleanModel
                        )
                    }

                    return@withContext BansosCompletionResult.Success(
                        modelUsed = cleanModel,
                        content = content,
                        latencyMs = latency,
                        rateLimitRetries = retriesPerformed
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (ste: SocketTimeoutException) {
                return@withContext BansosCompletionResult.Failure(
                    code = 408,
                    message = "Timeout after ${timeoutSeconds}s calling $cleanModel: ${ste.message ?: "socket timeout"}",
                    modelAttempted = cleanModel,
                    isTimeout = true
                )
            } catch (iio: InterruptedIOException) {
                return@withContext BansosCompletionResult.Failure(
                    code = 408,
                    message = "Request timed out after ${timeoutSeconds}s calling $cleanModel.",
                    modelAttempted = cleanModel,
                    isTimeout = true
                )
            } catch (ioe: IOException) {
                return@withContext BansosCompletionResult.Failure(
                    code = -1,
                    message = "Network error calling $cleanModel: ${ioe.message ?: "connection error"}",
                    modelAttempted = cleanModel
                )
            } catch (t: Throwable) {
                return@withContext BansosCompletionResult.Failure(
                    code = -1,
                    message = "Unexpected error parsing response from $cleanModel: ${t.message ?: t.javaClass.simpleName}",
                    modelAttempted = cleanModel
                )
            }
        }

        BansosCompletionResult.Failure(
            code = 429,
            message = "Rate limit exceeded (20 RPM) for $cleanModel after retries.",
            modelAttempted = cleanModel,
            isRateLimited = true
        )
    }

    suspend fun generateWithFallback(
        apiKey: String,
        baseUrl: String = BansosDefaults.DEFAULT_BASE_URL,
        startingModel: String = BansosDefaults.DEFAULT_MODEL,
        autoFallbackEnabled: Boolean = true,
        mode: BuildMode,
        repoName: String,
        userPrompt: String,
        workspaceConfig: WorkspaceBuildConfig = WorkspaceBuildConfig(),
        isAutoFix: Boolean = false,
        errorContext: String = "",
        modelPriorityOrder: List<String> = BansosDefaults.availableModels,
        timeoutOverrideSeconds: Long? = null,
        onAttemptStart: (model: String, timeoutSeconds: Long, attemptIndex: Int, total: Int) -> Unit = { _, _, _, _ -> },
        onModelFailed: (model: String, code: Int, reason: String) -> Unit = { _, _, _ -> },
        onModelSwitch: (fromModel: String, toModel: String, reason: String) -> Unit = { _, _, _ -> },
        onRateLimitWait: (model: String, waitMs: Long, reason: String) -> Unit = { _, _, _ -> }
    ): ApiResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanUrl = BansosDefaults.sanitizeBaseUrl(baseUrl)
        if (cleanKey.isBlank()) {
            return@withContext ApiResult.Failure(
                code = 401,
                message = "bansos.gratis API key is empty. Configure it in Settings.",
                modelAttempted = BansosDefaults.sanitizeModel(startingModel, allowCustom = true)
            )
        }

        val timeoutSeconds = resolveTimeoutSeconds(mode, timeoutOverrideSeconds)
        val queue = if (autoFallbackEnabled) {
            BansosDefaults.buildFallbackOrder(startingModel, modelPriorityOrder)
        } else {
            listOf(BansosDefaults.sanitizeModel(startingModel, allowCustom = true))
        }

        val systemPrompt = buildSystemPrompt()
        val instructionText = if (isAutoFix) {
            buildAutoFixPrompt(mode, repoName, userPrompt, errorContext, workspaceConfig)
        } else {
            buildProjectPrompt(mode, repoName, userPrompt, workspaceConfig)
        }

        val attemptedModels = mutableListOf<String>()
        var lastFailure: BansosCompletionResult.Failure? = null

        for ((index, candidateModel) in queue.withIndex()) {
            attemptedModels.add(candidateModel)
            onAttemptStart(candidateModel, timeoutSeconds, index + 1, queue.size)

            val result = generateCompletion(
                apiKey = cleanKey,
                baseUrl = cleanUrl,
                modelId = candidateModel,
                userPrompt = instructionText,
                systemPrompt = systemPrompt,
                timeoutSeconds = timeoutSeconds,
                maxTokens = 8192,
                temperature = if (isAutoFix) 0.15 else 0.25,
                maxRateLimitRetries = if (queue.size > 1) 1 else BansosDefaults.MAX_RATE_LIMIT_RETRIES,
                onRateLimitWait = onRateLimitWait
            )

            when (result) {
                is BansosCompletionResult.Success -> {
                    return@withContext ApiResult.Success(
                        modelUsed = result.modelUsed,
                        apiModelId = result.modelUsed,
                        content = result.content,
                        latencyMs = result.latencyMs,
                        fallbackSwitches = index,
                        timeoutSeconds = timeoutSeconds
                    )
                }

                is BansosCompletionResult.Failure -> {
                    lastFailure = result
                    onModelFailed(candidateModel, result.code, result.message)

                    val isAuthFailure = result.code == 401 || result.code == 403
                    if (isAuthFailure || index == queue.lastIndex) {
                        return@withContext ApiResult.Failure(
                            code = result.code,
                            message = result.message,
                            modelAttempted = candidateModel,
                            attemptedModels = attemptedModels.toList(),
                            isTimeout = result.isTimeout
                        )
                    }

                    val nextModel = queue[index + 1]
                    val reason = when {
                        result.isRateLimited -> "HTTP 429 rate limit"
                        result.isTimeout -> "timeout (${timeoutSeconds}s)"
                        result.code > 0 -> "HTTP ${result.code}"
                        else -> "request failure"
                    }
                    onModelSwitch(candidateModel, nextModel, reason)
                }
            }
        }

        val finalErr = lastFailure
        ApiResult.Failure(
            code = finalErr?.code ?: -1,
            message = finalErr?.message ?: "All bansos.gratis fallback models failed.",
            modelAttempted = finalErr?.modelAttempted ?: queue.firstOrNull().orEmpty(),
            attemptedModels = attemptedModels.toList(),
            isTimeout = finalErr?.isTimeout ?: false
        )
    }

    private fun parseRetryAfterSeconds(headerValue: String?): Long? {
        val raw = headerValue?.trim().orEmpty()
        if (raw.isBlank()) return null
        return raw.toLongOrNull()?.coerceIn(1L, 60L)
    }

    private fun computeRateLimitBackoffMs(retryAfterSeconds: Long?, attempt: Int): Long {
        if (retryAfterSeconds != null) {
            return (retryAfterSeconds * 1_000L).coerceIn(MIN_RETRY_WAIT_MS, MAX_RETRY_WAIT_MS)
        }
        val exponential = 4_000L * (1L shl (attempt - 1).coerceIn(0, 3))
        return exponential.coerceIn(MIN_RETRY_WAIT_MS, MAX_RETRY_WAIT_MS)
    }

    private fun parseModelsResponse(rawBody: String): List<String> {
        val trimmed = rawBody.trim()
        if (trimmed.isEmpty()) return emptyList()

        val collected = LinkedHashSet<String>()
        if (trimmed.startsWith("[")) {
            collectModelIdsFromArray(JSONArray(trimmed), collected)
            return collected.toList()
        }

        val root = JSONObject(trimmed)
        val dataArr = root.optJSONArray("data")
        if (dataArr != null) {
            collectModelIdsFromArray(dataArr, collected)
        }
        if (collected.isEmpty()) {
            val modelsArr = root.optJSONArray("models")
            if (modelsArr != null) {
                collectModelIdsFromArray(modelsArr, collected)
            }
        }
        return collected.toList()
    }

    private fun collectModelIdsFromArray(array: JSONArray, out: MutableSet<String>) {
        for (i in 0 until array.length()) {
            val item = array.opt(i)
            when (item) {
                is String -> {
                    val id = item.trim()
                    if (id.isNotEmpty()) out.add(id)
                }

                is JSONObject -> {
                    val id = item.optString("id")
                        .ifBlank { item.optString("model") }
                        .ifBlank { item.optString("name") }
                        .trim()
                    if (id.isNotEmpty()) out.add(id)
                }
            }
        }
    }

    internal fun extractContent(rawBody: String): String {
        val root = JSONObject(rawBody)
        val choices = root.optJSONArray("choices") ?: return ""
        if (choices.length() == 0) return ""

        val firstChoice = choices.optJSONObject(0) ?: return ""
        val message = firstChoice.optJSONObject("message")
        if (message != null) {
            val rawContent = message.opt("content")
            when (rawContent) {
                is String -> return rawContent.trim()
                is JSONArray -> {
                    val builder = StringBuilder()
                    for (i in 0 until rawContent.length()) {
                        val part = rawContent.opt(i)
                        when (part) {
                            is String -> builder.append(part)
                            is JSONObject -> {
                                val text = part.optString("text")
                                if (text.isNotEmpty()) builder.append(text)
                            }
                        }
                    }
                    val joined = builder.toString().trim()
                    if (joined.isNotEmpty()) return joined
                }
            }
        }

        val legacyText = firstChoice.optString("text").trim()
        return legacyText
    }

    private fun extractErrorMessage(code: Int, rawBody: String): String {
        val trimmed = rawBody.trim()
        if (trimmed.isNotEmpty()) {
            try {
                val root = JSONObject(trimmed)
                val errNode = root.opt("error")
                when (errNode) {
                    is JSONObject -> {
                        val msg = errNode.optString("message").trim()
                        if (msg.isNotEmpty()) return "HTTP $code: $msg"
                    }

                    is String -> {
                        if (errNode.isNotBlank()) return "HTTP $code: ${errNode.trim()}"
                    }
                }
                val topMessage = root.optString("message").trim()
                if (topMessage.isNotEmpty()) return "HTTP $code: $topMessage"
            } catch (_: Exception) {
                // Fall through to raw snippet
            }
            val snippet = trimmed.replace(Regex("\\s+"), " ").take(MAX_ERROR_SNIPPET)
            return "HTTP $code: $snippet"
        }
        return "HTTP $code: Empty error response from bansos.gratis"
    }

    private fun buildSystemPrompt(): String = """
        You are Vortex Studio AI, a senior software engineer generating complete, compilable project files.
        Return ONLY a valid JSON object matching this exact schema (no markdown fences, no commentary):
        {
          "summary": "short summary of generated project",
          "files": [
            {
              "path": "relative/path/to/file",
              "content": "complete file content"
            }
          ]
        }
    """.trimIndent()

    private fun buildProjectPrompt(
        mode: BuildMode,
        repoName: String,
        userPrompt: String,
        config: WorkspaceBuildConfig
    ): String {
        val toolchain = MinecraftJavaMapper.resolveToolchain(
            minecraftVersion = config.minecraftVersion,
            javaRuntime = config.selectedJavaRuntime,
            universalMode = config.universalMode
        )
        val signingDirective = ProjectTemplateGenerator.buildSigningPromptDirective(
            mode = mode,
            repoName = repoName,
            config = config
        )
        return """
            PROJECT NAME: $repoName
            BUILD MODE: ${mode.label} (${mode.targetTag})
            TOOLCHAIN: Java ${toolchain.javaVersion} (bytecode ${toolchain.bytecodeTarget}), Gradle ${toolchain.gradleVersion}
            UNIVERSAL MODE: ${config.universalMode}

            $signingDirective

            USER REQUIREMENTS:
            $userPrompt
        """.trimIndent()
    }

    private fun buildAutoFixPrompt(
        mode: BuildMode,
        repoName: String,
        userPrompt: String,
        errorContext: String,
        config: WorkspaceBuildConfig
    ): String {
        val signingDirective = ProjectTemplateGenerator.buildSigningPromptDirective(
            mode = mode,
            repoName = repoName,
            config = config
        )
        return """
            AUTO-FIX BUILD FAILURE FOR: $repoName
            BUILD MODE: ${mode.label} (${mode.targetTag})

            $signingDirective

            ORIGINAL REQUIREMENTS:
            $userPrompt

            BUILD ERROR LOG:
            $errorContext

            Fix every compilation and build error and return complete updated files in the required JSON schema.
        """.trimIndent()
    }
}
