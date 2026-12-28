package com.vortexstudio.ai.state

import androidx.compose.runtime.Immutable
import com.vortexstudio.ai.data.ApiResult
import com.vortexstudio.ai.data.BansosClient
import com.vortexstudio.ai.data.BansosModelsResult
import com.vortexstudio.ai.data.BansosPreferences
import com.vortexstudio.ai.data.PingResult
import com.vortexstudio.ai.model.BansosDefaults
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.WorkspaceBuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Immutable
data class BansosUiState(
    val bansosApiKey: String = "",
    val bansosBaseUrl: String = BansosDefaults.DEFAULT_BASE_URL,
    val aiProvider: String = BansosDefaults.PROVIDER_OPENROUTER,
    val bansosActiveModel: String = BansosDefaults.DEFAULT_MODEL,
    val bansosModelPriorityOrder: List<String> = BansosDefaults.availableModels,
    val syncedModels: List<String> = emptyList(),
    val isSyncingModels: Boolean = false,
    val isTestingBansos: Boolean = false,
    val lastTestResult: PingResult? = null,
    val lastSyncError: String? = null,
    val lastSyncTimestampMs: Long = 0L,
    val requestsInLastMinute: Int = 0,
    val rateLimitRpm: Int = BansosDefaults.RATE_LIMIT_RPM
)

class BansosProviderController(
    private val prefs: BansosPreferences,
    val client: BansosClient = BansosClient()
) {
    private val _state = MutableStateFlow(
        BansosUiState(
            bansosApiKey = prefs.getBansosApiKey(),
            bansosBaseUrl = prefs.getBansosBaseUrl(),
            aiProvider = prefs.getAiProvider(),
            bansosActiveModel = prefs.getBansosActiveModel(),
            bansosModelPriorityOrder = prefs.getBansosModelPriorityOrder(),
            syncedModels = prefs.getSyncedModels(),
            lastSyncTimestampMs = prefs.getLastSyncTimestampMs()
        )
    )
    val state: StateFlow<BansosUiState> = _state.asStateFlow()

    fun isBansosActive(): Boolean {
        return _state.value.aiProvider == BansosDefaults.PROVIDER_BANSOS
    }

    fun setAiProvider(provider: String) {
        val sanitized = BansosDefaults.sanitizeProvider(provider)
        prefs.setAiProvider(sanitized)
        _state.update { it.copy(aiProvider = sanitized) }
    }

    fun setBansosApiKey(apiKey: String) {
        val clean = apiKey.trim()
        prefs.setBansosApiKey(clean)
        _state.update { it.copy(bansosApiKey = clean, lastTestResult = null) }
    }

    fun setBansosBaseUrl(baseUrl: String) {
        val sanitized = BansosDefaults.sanitizeBaseUrl(baseUrl)
        prefs.setBansosBaseUrl(sanitized)
        _state.update { it.copy(bansosBaseUrl = sanitized, lastTestResult = null) }
    }

    fun saveSettings(apiKey: String, baseUrl: String, aiProvider: String) {
        val cleanKey = apiKey.trim()
        val cleanUrl = BansosDefaults.sanitizeBaseUrl(baseUrl)
        val cleanProvider = BansosDefaults.sanitizeProvider(aiProvider)
        prefs.saveBansosSettings(cleanKey, cleanUrl, cleanProvider)
        _state.update {
            it.copy(
                bansosApiKey = cleanKey,
                bansosBaseUrl = cleanUrl,
                aiProvider = cleanProvider
            )
        }
    }

    fun setBansosActiveModel(model: String) {
        val sanitized = BansosDefaults.sanitizeModel(model, allowCustom = true)
        prefs.setBansosActiveModel(sanitized)
        _state.update { it.copy(bansosActiveModel = sanitized) }
    }

    fun setModelPriorityOrder(order: List<String>) {
        val sanitized = BansosDefaults.sanitizeModelOrder(order, allowCustom = true)
        prefs.setBansosModelPriorityOrder(sanitized)
        _state.update { it.copy(bansosModelPriorityOrder = sanitized) }
    }

    fun moveModelInPriorityOrder(model: String, moveUp: Boolean) {
        val current = _state.value.bansosModelPriorityOrder.toMutableList()
        val index = current.indexOfFirst { it.equals(model.trim(), ignoreCase = true) }
        if (index < 0) return
        val target = if (moveUp) index - 1 else index + 1
        if (target !in current.indices) return
        val item = current.removeAt(index)
        current.add(target, item)
        setModelPriorityOrder(current)
    }

    fun moveModelInPriorityOrderByDelta(model: String, delta: Int) {
        if (delta == 0) return
        moveModelInPriorityOrder(model, moveUp = delta < 0)
    }

    fun resetModelPriorityOrder() {
        val defaults = prefs.resetBansosModelPriorityOrder()
        _state.update { it.copy(bansosModelPriorityOrder = defaults) }
    }

    suspend fun refreshRateLimitStats() {
        val count = client.getRequestsInLastMinute()
        _state.update { it.copy(requestsInLastMinute = count) }
    }

    suspend fun syncModels(): BansosModelsResult {
        val snapshot = _state.value
        _state.update { it.copy(isSyncingModels = true, lastSyncError = null) }
        val result = client.fetchModels(
            apiKey = snapshot.bansosApiKey,
            baseUrl = snapshot.bansosBaseUrl
        )
        when (result) {
            is BansosModelsResult.Success -> {
                val now = System.currentTimeMillis()
                prefs.setSyncedModels(result.models, now)
                _state.update {
                    it.copy(
                        isSyncingModels = false,
                        syncedModels = result.models,
                        lastSyncTimestampMs = now,
                        lastSyncError = null
                    )
                }
            }

            is BansosModelsResult.Failure -> {
                _state.update {
                    it.copy(
                        isSyncingModels = false,
                        lastSyncError = result.message
                    )
                }
            }
        }
        return result
    }

    suspend fun testConnection(): PingResult {
        val snapshot = _state.value
        _state.update { it.copy(isTestingBansos = true, lastTestResult = null) }
        val result = client.testConnection(
            apiKey = snapshot.bansosApiKey,
            baseUrl = snapshot.bansosBaseUrl,
            activeModel = snapshot.bansosActiveModel
        )
        refreshRateLimitStats()
        _state.update {
            it.copy(
                isTestingBansos = false,
                lastTestResult = result
            )
        }
        return result
    }

    suspend fun generateWithFallback(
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
        val snapshot = _state.value
        val result = client.generateWithFallback(
            apiKey = snapshot.bansosApiKey,
            baseUrl = snapshot.bansosBaseUrl,
            startingModel = snapshot.bansosActiveModel,
            autoFallbackEnabled = autoFallbackEnabled,
            mode = mode,
            repoName = repoName,
            userPrompt = userPrompt,
            workspaceConfig = workspaceConfig,
            isAutoFix = isAutoFix,
            errorContext = errorContext,
            modelPriorityOrder = snapshot.bansosModelPriorityOrder,
            timeoutOverrideSeconds = timeoutOverrideSeconds,
            onAttemptStart = onAttemptStart,
            onModelFailed = onModelFailed,
            onModelSwitch = onModelSwitch,
            onRateLimitWait = onRateLimitWait
        )
        refreshRateLimitStats()
        return result
    }
}
