package com.vortexstudio.ai.data

import android.content.Context
import android.content.SharedPreferences
import com.vortexstudio.ai.model.BansosDefaults
import com.vortexstudio.ai.model.BansosProviderConfig
import org.json.JSONArray

class BansosPreferences(context: Context) {

    companion object {
        private const val PREFS_NAME = "vortex_studio_preferences"
        private const val KEY_BANSOS_API_KEY = "bansos_api_key"
        private const val KEY_BANSOS_BASE_URL = "bansos_base_url"
        private const val KEY_AI_PROVIDER = "ai_provider"
        private const val KEY_BANSOS_ACTIVE_MODEL = "bansos_active_model"
        private const val KEY_BANSOS_MODEL_PRIORITY_ORDER = "bansos_model_priority_order"
        private const val KEY_BANSOS_SYNCED_MODELS = "bansos_synced_models"
        private const val KEY_BANSOS_LAST_SYNC_MS = "bansos_last_sync_ms"
    }

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun getBansosApiKey(): String {
        return prefs.getString(KEY_BANSOS_API_KEY, "").orEmpty().trim()
    }

    fun setBansosApiKey(apiKey: String): Boolean {
        return prefs.edit().putString(KEY_BANSOS_API_KEY, apiKey.trim()).commit()
    }

    fun clearBansosApiKey(): Boolean {
        return prefs.edit().remove(KEY_BANSOS_API_KEY).commit()
    }

    fun getBansosBaseUrl(): String {
        val raw = prefs.getString(KEY_BANSOS_BASE_URL, BansosDefaults.DEFAULT_BASE_URL)
        val sanitized = BansosDefaults.sanitizeBaseUrl(raw)
        if (sanitized != raw) {
            prefs.edit().putString(KEY_BANSOS_BASE_URL, sanitized).apply()
        }
        return sanitized
    }

    fun setBansosBaseUrl(baseUrl: String): Boolean {
        val sanitized = BansosDefaults.sanitizeBaseUrl(baseUrl)
        return prefs.edit().putString(KEY_BANSOS_BASE_URL, sanitized).commit()
    }

    fun getAiProvider(): String {
        val raw = prefs.getString(KEY_AI_PROVIDER, BansosDefaults.PROVIDER_OPENROUTER)
        val sanitized = BansosDefaults.sanitizeProvider(raw)
        if (sanitized != raw) {
            prefs.edit().putString(KEY_AI_PROVIDER, sanitized).apply()
        }
        return sanitized
    }

    fun setAiProvider(provider: String): Boolean {
        val sanitized = BansosDefaults.sanitizeProvider(provider)
        return prefs.edit().putString(KEY_AI_PROVIDER, sanitized).commit()
    }

    fun getBansosActiveModel(): String {
        val raw = prefs.getString(KEY_BANSOS_ACTIVE_MODEL, BansosDefaults.DEFAULT_MODEL)
        val sanitized = BansosDefaults.sanitizeModel(raw, allowCustom = true)
        if (sanitized != raw) {
            prefs.edit().putString(KEY_BANSOS_ACTIVE_MODEL, sanitized).apply()
        }
        return sanitized
    }

    fun setBansosActiveModel(model: String) {
        val sanitized = BansosDefaults.sanitizeModel(model, allowCustom = true)
        prefs.edit().putString(KEY_BANSOS_ACTIVE_MODEL, sanitized).apply()
    }

    fun getBansosModelPriorityOrder(): List<String> {
        val raw = prefs.getString(KEY_BANSOS_MODEL_PRIORITY_ORDER, null)
        if (raw.isNullOrBlank()) return BansosDefaults.availableModels
        return try {
            val arr = JSONArray(raw)
            val parsed = buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val entry = arr.optString(i).trim()
                    if (entry.isNotEmpty()) add(entry)
                }
            }
            val sanitized = BansosDefaults.sanitizeModelOrder(parsed, allowCustom = true)
            if (sanitized != parsed) {
                setBansosModelPriorityOrder(sanitized)
            }
            sanitized
        } catch (_: Exception) {
            BansosDefaults.availableModels
        }
    }

    fun setBansosModelPriorityOrder(order: List<String>) {
        val sanitized = BansosDefaults.sanitizeModelOrder(order, allowCustom = true)
        val arr = JSONArray()
        sanitized.forEach { arr.put(it) }
        prefs.edit().putString(KEY_BANSOS_MODEL_PRIORITY_ORDER, arr.toString()).apply()
    }

    fun resetBansosModelPriorityOrder(): List<String> {
        setBansosModelPriorityOrder(BansosDefaults.availableModels)
        return BansosDefaults.availableModels
    }

    fun getSyncedModels(): List<String> {
        val raw = prefs.getString(KEY_BANSOS_SYNCED_MODELS, null)
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i).trim()
                    if (id.isNotEmpty()) add(id)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun setSyncedModels(models: List<String>, timestampMs: Long = System.currentTimeMillis()) {
        val arr = JSONArray()
        models.map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { arr.put(it) }
        prefs.edit()
            .putString(KEY_BANSOS_SYNCED_MODELS, arr.toString())
            .putLong(KEY_BANSOS_LAST_SYNC_MS, timestampMs)
            .apply()
    }

    fun getLastSyncTimestampMs(): Long {
        return prefs.getLong(KEY_BANSOS_LAST_SYNC_MS, 0L)
    }

    fun saveBansosSettings(
        apiKey: String,
        baseUrl: String,
        aiProvider: String
    ): Boolean {
        return prefs.edit()
            .putString(KEY_BANSOS_API_KEY, apiKey.trim())
            .putString(KEY_BANSOS_BASE_URL, BansosDefaults.sanitizeBaseUrl(baseUrl))
            .putString(KEY_AI_PROVIDER, BansosDefaults.sanitizeProvider(aiProvider))
            .commit()
    }

    fun getConfig(): BansosProviderConfig {
        return BansosProviderConfig(
            apiKey = getBansosApiKey(),
            baseUrl = getBansosBaseUrl(),
            aiProvider = getAiProvider(),
            activeModel = getBansosActiveModel(),
            modelPriorityOrder = getBansosModelPriorityOrder()
        )
    }
}
