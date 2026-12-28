package com.vortexstudio.ai.data

import com.vortexstudio.ai.model.BansosDefaults
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.WorkspaceBuildConfig

class AiProviderRouter(
    val openRouterClient: OpenRouterClient = OpenRouterClient(),
    val bansosClient: BansosClient = BansosClient()
) {

    suspend fun generateWithFallback(
        aiProvider: String,
        openRouterApiKey: String,
        openRouterStartingModel: String,
        openRouterPriorityOrder: List<String>,
        bansosApiKey: String,
        bansosBaseUrl: String,
        bansosStartingModel: String,
        bansosPriorityOrder: List<String>,
        autoFallbackEnabled: Boolean,
        mode: BuildMode,
        repoName: String,
        userPrompt: String,
        workspaceConfig: WorkspaceBuildConfig = WorkspaceBuildConfig(),
        isAutoFix: Boolean = false,
        errorContext: String = "",
        timeoutOverrideSeconds: Long? = null,
        onAttemptStart: (model: String, timeoutSeconds: Long, attemptIndex: Int, total: Int) -> Unit = { _, _, _, _ -> },
        onModelFailed: (model: String, code: Int, reason: String) -> Unit = { _, _, _ -> },
        onModelSwitch: (fromModel: String, toModel: String, reason: String) -> Unit = { _, _, _ -> },
        onRateLimitWait: (model: String, waitMs: Long, reason: String) -> Unit = { _, _, _ -> }
    ): ApiResult {
        return when (BansosDefaults.sanitizeProvider(aiProvider)) {
            BansosDefaults.PROVIDER_BANSOS -> bansosClient.generateWithFallback(
                apiKey = bansosApiKey,
                baseUrl = bansosBaseUrl,
                startingModel = bansosStartingModel,
                autoFallbackEnabled = autoFallbackEnabled,
                mode = mode,
                repoName = repoName,
                userPrompt = userPrompt,
                workspaceConfig = workspaceConfig,
                isAutoFix = isAutoFix,
                errorContext = errorContext,
                modelPriorityOrder = bansosPriorityOrder,
                timeoutOverrideSeconds = timeoutOverrideSeconds,
                onAttemptStart = onAttemptStart,
                onModelFailed = onModelFailed,
                onModelSwitch = onModelSwitch,
                onRateLimitWait = onRateLimitWait
            )

            else -> openRouterClient.generateWithFallback(
                apiKey = openRouterApiKey,
                startingModel = openRouterStartingModel,
                autoFallbackEnabled = autoFallbackEnabled,
                mode = mode,
                repoName = repoName,
                userPrompt = userPrompt,
                workspaceConfig = workspaceConfig,
                isAutoFix = isAutoFix,
                errorContext = errorContext,
                modelPriorityOrder = openRouterPriorityOrder,
                timeoutOverrideSeconds = timeoutOverrideSeconds,
                onAttemptStart = onAttemptStart,
                onModelFailed = onModelFailed,
                onModelSwitch = onModelSwitch
            )
        }
    }

    suspend fun testConnection(
        aiProvider: String,
        openRouterApiKey: String,
        openRouterModel: String,
        bansosApiKey: String,
        bansosBaseUrl: String,
        bansosModel: String
    ): PingResult {
        return when (BansosDefaults.sanitizeProvider(aiProvider)) {
            BansosDefaults.PROVIDER_BANSOS -> bansosClient.testConnection(
                apiKey = bansosApiKey,
                baseUrl = bansosBaseUrl,
                activeModel = bansosModel
            )

            else -> {
                val cleanKey = openRouterApiKey.trim()
                if (cleanKey.isBlank()) {
                    return PingResult(
                        ok = false,
                        statusCode = 401,
                        message = "OpenRouter API key is blank. Enter a valid key and try again.",
                        latencyMs = 0L
                    )
                }
                val logicalModel = VortexDefaults.sanitizeModel(openRouterModel)
                val apiModelId = VortexDefaults.resolveOpenRouterApiModelId(logicalModel)
                val start = System.currentTimeMillis()
                when (
                    val result = openRouterClient.generateCompletion(
                        modelId = logicalModel,
                        userPrompt = "Reply with OK",
                        systemPrompt = "Respond with only the word OK.",
                        apiKey = cleanKey,
                        timeoutSeconds = 25L,
                        maxTokens = 8
                    )
                ) {
                    is OpenRouterResult.Success -> PingResult(
                        ok = true,
                        statusCode = 200,
                        message = "OpenRouter active via $logicalModel ($apiModelId)",
                        latencyMs = result.latencyMs
                    )

                    is OpenRouterResult.Failure -> PingResult(
                        ok = false,
                        statusCode = result.code,
                        message = result.message,
                        latencyMs = System.currentTimeMillis() - start
                    )
                }
            }
        }
    }

    suspend fun syncBansosModels(
        apiKey: String,
        baseUrl: String = BansosDefaults.DEFAULT_BASE_URL
    ): BansosModelsResult {
        return bansosClient.fetchModels(apiKey = apiKey, baseUrl = baseUrl)
    }
}
