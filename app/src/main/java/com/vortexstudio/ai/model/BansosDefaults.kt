package com.vortexstudio.ai.model

import androidx.compose.runtime.Immutable

enum class AiProvider(
    val id: String,
    val label: String,
    val subtitle: String
) {
    OPENROUTER(
        id = BansosDefaults.PROVIDER_OPENROUTER,
        label = "OpenRouter",
        subtitle = "Existing multi-provider router"
    ),
    BANSOS(
        id = BansosDefaults.PROVIDER_BANSOS,
        label = "bansos.gratis",
        subtitle = "OpenAI-compatible endpoint (20 RPM)"
    );

    companion object {
        fun fromId(id: String?): AiProvider {
            return when (id?.trim()?.lowercase()) {
                BansosDefaults.PROVIDER_BANSOS -> BANSOS
                else -> OPENROUTER
            }
        }
    }
}

@Immutable
data class BansosModelInfo(
    val id: String,
    val displayName: String,
    val tierLabel: String,
    val speedHint: String,
    val providerFamily: String
)

@Immutable
data class BansosProviderConfig(
    val apiKey: String = "",
    val baseUrl: String = BansosDefaults.DEFAULT_BASE_URL,
    val aiProvider: String = BansosDefaults.PROVIDER_OPENROUTER,
    val activeModel: String = BansosDefaults.DEFAULT_MODEL,
    val modelPriorityOrder: List<String> = BansosDefaults.availableModels
)

object BansosDefaults {
    const val PROVIDER_OPENROUTER: String = "openrouter"
    const val PROVIDER_BANSOS: String = "bansos"
    const val DEFAULT_BASE_URL: String = "https://bansos.gratis/v1"
    const val DEFAULT_MODEL: String = "claude-opus-5.5"

    const val RATE_LIMIT_RPM: Int = 20
    const val RATE_LIMIT_WINDOW_MS: Long = 60_000L
    const val MIN_REQUEST_INTERVAL_MS: Long = 3_100L
    const val MAX_RATE_LIMIT_RETRIES: Int = 2

    /**
     * Exact 12-model priority order from MOST POWERFUL to FASTEST.
     */
    val availableModels: List<String> = listOf(
        "claude-opus-5.5",
        "gpt-6.3-astra",
        "gemini-4-carbon",
        "claude-fable-5.2",
        "gpt-6.2-sol",
        "qwen4-max",
        "kimi-k3.1-pro",
        "glm-5.4",
        "minimax-m4",
        "gemini-4-neon",
        "deepseek-v4.1-flash-1214",
        "deepseek-v4.1-flash-1017"
    )

    val modelCatalog: List<BansosModelInfo> = listOf(
        BansosModelInfo("claude-opus-5.5", "Claude Opus 5.5", "Flagship", "Deep Reasoning", "Anthropic"),
        BansosModelInfo("gpt-6.3-astra", "GPT-6.3 Astra", "Flagship", "High Capability", "OpenAI"),
        BansosModelInfo("gemini-4-carbon", "Gemini 4 Carbon", "Ultra", "Long Context", "Google"),
        BansosModelInfo("claude-fable-5.2", "Claude Fable 5.2", "Pro", "Balanced Power", "Anthropic"),
        BansosModelInfo("gpt-6.2-sol", "GPT-6.2 Sol", "Pro", "Balanced", "OpenAI"),
        BansosModelInfo("qwen4-max", "Qwen 4 Max", "Pro", "Strong Coding", "Alibaba"),
        BansosModelInfo("kimi-k3.1-pro", "Kimi K3.1 Pro", "Pro", "Analysis & Code", "Moonshot"),
        BansosModelInfo("glm-5.4", "GLM 5.4", "High", "Responsive", "Zhipu"),
        BansosModelInfo("minimax-m4", "MiniMax M4", "High", "Fast Reasoning", "MiniMax"),
        BansosModelInfo("gemini-4-neon", "Gemini 4 Neon", "Fast", "Low Latency", "Google"),
        BansosModelInfo("deepseek-v4.1-flash-1214", "DeepSeek V4.1 Flash (1214)", "Fastest", "Very Fast", "DeepSeek"),
        BansosModelInfo("deepseek-v4.1-flash-1017", "DeepSeek V4.1 Flash (1017)", "Fastest", "Ultra Fast", "DeepSeek")
    )

    private val catalogById: Map<String, BansosModelInfo> = modelCatalog.associateBy { it.id }

    fun sanitizeProvider(provider: String?): String {
        return when (provider?.trim()?.lowercase()) {
            PROVIDER_BANSOS -> PROVIDER_BANSOS
            else -> PROVIDER_OPENROUTER
        }
    }

    fun sanitizeBaseUrl(url: String?): String {
        val raw = url?.trim().orEmpty()
        if (raw.isBlank()) return DEFAULT_BASE_URL

        val withHttps = when {
            raw.startsWith("https://", ignoreCase = true) -> raw
            raw.startsWith("http://", ignoreCase = true) -> "https://" + raw.substring(7)
            else -> "https://$raw"
        }

        var cleaned = withHttps.trimEnd('/')
        if (cleaned.endsWith("/chat/completions", ignoreCase = true)) {
            cleaned = cleaned.dropLast("/chat/completions".length).trimEnd('/')
        } else if (cleaned.endsWith("/models", ignoreCase = true)) {
            cleaned = cleaned.dropLast("/models".length).trimEnd('/')
        }

        return if (cleaned.isBlank() || cleaned.equals("https://", ignoreCase = true)) {
            DEFAULT_BASE_URL
        } else {
            cleaned
        }
    }

    fun sanitizeModel(model: String?, allowCustom: Boolean = false): String {
        val clean = model?.trim().orEmpty()
        if (clean.isBlank()) return DEFAULT_MODEL
        if (catalogById.containsKey(clean)) return clean
        val caseMatch = availableModels.firstOrNull { it.equals(clean, ignoreCase = true) }
        if (caseMatch != null) return caseMatch
        return if (allowCustom) clean else DEFAULT_MODEL
    }

    fun sanitizeModelOrder(order: List<String>, allowCustom: Boolean = false): List<String> {
        val result = LinkedHashSet<String>(availableModels.size)
        for (raw in order) {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) continue
            val exact = availableModels.firstOrNull { it.equals(trimmed, ignoreCase = true) }
            when {
                exact != null -> result.add(exact)
                allowCustom -> result.add(trimmed)
            }
        }
        for (defaultModel in availableModels) {
            result.add(defaultModel)
        }
        return result.toList()
    }

    fun buildFallbackOrder(
        startingModel: String,
        priorityOrder: List<String> = availableModels
    ): List<String> {
        val sanitizedOrder = sanitizeModelOrder(priorityOrder, allowCustom = true)
        val trimmedStart = startingModel.trim()
        val resolvedStart = when {
            trimmedStart.isBlank() -> sanitizedOrder.firstOrNull() ?: DEFAULT_MODEL
            else -> sanitizedOrder.firstOrNull { it.equals(trimmedStart, ignoreCase = true) } ?: trimmedStart
        }
        val queue = LinkedHashSet<String>(sanitizedOrder.size + 1)
        queue.add(resolvedStart)
        queue.addAll(sanitizedOrder)
        return queue.toList()
    }

    fun findModelInfo(modelId: String): BansosModelInfo? {
        val clean = modelId.trim()
        return catalogById[clean] ?: modelCatalog.firstOrNull { it.id.equals(clean, ignoreCase = true) }
    }

    fun tierLabel(modelId: String): String = findModelInfo(modelId)?.tierLabel ?: "Custom"

    fun speedHint(modelId: String): String = findModelInfo(modelId)?.speedHint ?: "Synced"
}
