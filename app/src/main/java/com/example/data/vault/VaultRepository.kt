package com.example.data.vault

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.security.KeystoreCipher
import com.example.domain.model.AiProvider
import com.example.domain.model.BusinessProfile
import com.example.domain.model.MoneyMakerGeneratorType
import com.example.domain.model.SavedMoneyMakerOutput
import com.example.domain.model.VaultConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.vaultDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "omnirouter_local_vault",
)

data class ParsedBackupBundle(
    val vaultConfig: VaultConfig,
    val businessProfile: BusinessProfile?,
    val savedOutputs: List<SavedMoneyMakerOutput>,
)

class VaultRepository(private val context: Context) {

    private object Keys {
        val GEMINI_KEY = stringPreferencesKey("enc_gemini_key")
        val NVIDIA_KEY = stringPreferencesKey("enc_nvidia_key")
        val OPENROUTER_KEY = stringPreferencesKey("enc_openrouter_key")
        val GEMINI_MODEL = stringPreferencesKey("model_gemini")
        val NVIDIA_MODEL = stringPreferencesKey("model_nvidia")
        val OPENROUTER_MODEL = stringPreferencesKey("model_openrouter")
        val PRIORITY_ORDER = stringPreferencesKey("priority_order")
        val AUTO_RUN_RESEARCH = booleanPreferencesKey("auto_run_research")

        val BIZ_NAME = stringPreferencesKey("biz_name")
        val BIZ_TAX_STATUS = stringPreferencesKey("biz_tax_status")
        val BIZ_SERVICE_AREA = stringPreferencesKey("biz_service_area")
        val BIZ_PAYMENT_RAILS = stringPreferencesKey("biz_payment_rails")
        val BIZ_CORE_SKILLS = stringPreferencesKey("biz_core_skills")
    }

    val vaultConfigFlow: Flow<VaultConfig> = context.vaultDataStore.data.map { prefs ->
        val rawOrder = prefs[Keys.PRIORITY_ORDER]
            ?.split(",")
            ?.mapNotNull { AiProvider.fromId(it.trim()) }
            .orEmpty()
        val normalizedOrder = buildList {
            rawOrder.forEach { if (it !in this) add(it) }
            AiProvider.entries.forEach { if (it !in this) add(it) }
        }
        VaultConfig(
            geminiKey = KeystoreCipher.decrypt(prefs[Keys.GEMINI_KEY].orEmpty()),
            nvidiaKey = KeystoreCipher.decrypt(prefs[Keys.NVIDIA_KEY].orEmpty()),
            openRouterKey = KeystoreCipher.decrypt(prefs[Keys.OPENROUTER_KEY].orEmpty()),
            geminiModel = prefs[Keys.GEMINI_MODEL] ?: AiProvider.GEMINI.defaultModel,
            nvidiaModel = prefs[Keys.NVIDIA_MODEL] ?: AiProvider.NVIDIA_NIM.defaultModel,
            openRouterModel = prefs[Keys.OPENROUTER_MODEL] ?: AiProvider.OPENROUTER.defaultModel,
            priorityOrder = normalizedOrder,
        )
    }

    val businessProfileFlow: Flow<BusinessProfile> = context.vaultDataStore.data.map { prefs ->
        BusinessProfile(
            businessName = prefs[Keys.BIZ_NAME] ?: BusinessProfile.DEFAULT_BUSINESS_NAME,
            taxStatus = prefs[Keys.BIZ_TAX_STATUS] ?: BusinessProfile.DEFAULT_TAX_STATUS,
            serviceArea = prefs[Keys.BIZ_SERVICE_AREA] ?: BusinessProfile.DEFAULT_SERVICE_AREA,
            paymentRails = prefs[Keys.BIZ_PAYMENT_RAILS] ?: BusinessProfile.DEFAULT_PAYMENT_RAILS,
            coreSkills = prefs[Keys.BIZ_CORE_SKILLS] ?: BusinessProfile.DEFAULT_CORE_SKILLS,
        )
    }

    val autoRunResearchFlow: Flow<Boolean> = context.vaultDataStore.data.map { prefs ->
        prefs[Keys.AUTO_RUN_RESEARCH] ?: false
    }

    suspend fun updateKey(provider: AiProvider, key: String) {
        val trimmed = key.trim()
        context.vaultDataStore.edit { prefs ->
            val prefKey = when (provider) {
                AiProvider.GEMINI -> Keys.GEMINI_KEY
                AiProvider.NVIDIA_NIM -> Keys.NVIDIA_KEY
                AiProvider.OPENROUTER -> Keys.OPENROUTER_KEY
            }
            if (trimmed.isEmpty()) {
                prefs.remove(prefKey)
            } else {
                prefs[prefKey] = KeystoreCipher.encrypt(trimmed)
            }
        }
    }

    suspend fun updateModel(provider: AiProvider, model: String) {
        val value = model.trim()
        context.vaultDataStore.edit { prefs ->
            when (provider) {
                AiProvider.GEMINI -> prefs[Keys.GEMINI_MODEL] = value
                AiProvider.NVIDIA_NIM -> prefs[Keys.NVIDIA_MODEL] = value
                AiProvider.OPENROUTER -> prefs[Keys.OPENROUTER_MODEL] = value
            }
        }
    }

    suspend fun resetModelToDefault(provider: AiProvider) {
        updateModel(provider, provider.defaultModel)
    }

    suspend fun updatePriorityOrder(order: List<AiProvider>) {
        val normalized = buildList {
            order.forEach { if (it !in this) add(it) }
            AiProvider.entries.forEach { if (it !in this) add(it) }
        }
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.PRIORITY_ORDER] = normalized.joinToString(",") { it.id }
        }
    }

    suspend fun setAutoRunResearch(enabled: Boolean) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.AUTO_RUN_RESEARCH] = enabled
        }
    }

    suspend fun updateBusinessProfile(profile: BusinessProfile) {
        context.vaultDataStore.edit { prefs ->
            prefs[Keys.BIZ_NAME] = profile.businessName
            prefs[Keys.BIZ_TAX_STATUS] = profile.taxStatus
            prefs[Keys.BIZ_SERVICE_AREA] = profile.serviceArea
            prefs[Keys.BIZ_PAYMENT_RAILS] = profile.paymentRails
            prefs[Keys.BIZ_CORE_SKILLS] = profile.coreSkills
        }
    }

    suspend fun resetBusinessProfile() {
        updateBusinessProfile(BusinessProfile())
    }

    suspend fun applyBackupConfig(config: VaultConfig, businessProfile: BusinessProfile? = null) {
        context.vaultDataStore.edit { prefs ->
            if (config.geminiKey.isBlank()) prefs.remove(Keys.GEMINI_KEY)
            else prefs[Keys.GEMINI_KEY] = KeystoreCipher.encrypt(config.geminiKey.trim())

            if (config.nvidiaKey.isBlank()) prefs.remove(Keys.NVIDIA_KEY)
            else prefs[Keys.NVIDIA_KEY] = KeystoreCipher.encrypt(config.nvidiaKey.trim())

            if (config.openRouterKey.isBlank()) prefs.remove(Keys.OPENROUTER_KEY)
            else prefs[Keys.OPENROUTER_KEY] = KeystoreCipher.encrypt(config.openRouterKey.trim())

            prefs[Keys.GEMINI_MODEL] = config.geminiModel.ifBlank { AiProvider.GEMINI.defaultModel }
            prefs[Keys.NVIDIA_MODEL] = config.nvidiaModel.ifBlank { AiProvider.NVIDIA_NIM.defaultModel }
            prefs[Keys.OPENROUTER_MODEL] = config.openRouterModel.ifBlank { AiProvider.OPENROUTER.defaultModel }
            prefs[Keys.PRIORITY_ORDER] = config.priorityOrder.joinToString(",") { it.id }

            if (businessProfile != null) {
                prefs[Keys.BIZ_NAME] = businessProfile.businessName
                prefs[Keys.BIZ_TAX_STATUS] = businessProfile.taxStatus
                prefs[Keys.BIZ_SERVICE_AREA] = businessProfile.serviceArea
                prefs[Keys.BIZ_PAYMENT_RAILS] = businessProfile.paymentRails
                prefs[Keys.BIZ_CORE_SKILLS] = businessProfile.coreSkills
            }
        }
    }

    fun exportBackupJson(
        config: VaultConfig,
        includeKeys: Boolean,
        businessProfile: BusinessProfile = BusinessProfile(),
        savedOutputs: List<SavedMoneyMakerOutput> = emptyList(),
    ): String {
        val root = JSONObject()
        root.put("app", "OmniRouter")
        root.put("schemaVersion", 2)
        root.put("exportedAtEpochMs", System.currentTimeMillis())

        val priorityArray = JSONArray()
        config.priorityOrder.forEach { priorityArray.put(it.id) }
        root.put("priorityOrder", priorityArray)

        val models = JSONObject().apply {
            put(AiProvider.GEMINI.id, config.geminiModel)
            put(AiProvider.NVIDIA_NIM.id, config.nvidiaModel)
            put(AiProvider.OPENROUTER.id, config.openRouterModel)
        }
        root.put("models", models)

        val keys = JSONObject().apply {
            put(AiProvider.GEMINI.id, if (includeKeys) config.geminiKey else "")
            put(AiProvider.NVIDIA_NIM.id, if (includeKeys) config.nvidiaKey else "")
            put(AiProvider.OPENROUTER.id, if (includeKeys) config.openRouterKey else "")
        }
        root.put("keys", keys)

        val bizJson = JSONObject().apply {
            put("businessName", businessProfile.businessName)
            put("taxStatus", businessProfile.taxStatus)
            put("serviceArea", businessProfile.serviceArea)
            put("paymentRails", businessProfile.paymentRails)
            put("coreSkills", businessProfile.coreSkills)
        }
        root.put("businessProfile", bizJson)

        val outputsArr = JSONArray()
        savedOutputs.forEach { out ->
            outputsArr.put(
                JSONObject().apply {
                    put("generatorType", out.generatorType.id)
                    put("title", out.title)
                    put("content", out.content)
                    put("providerId", out.provider?.id ?: JSONObject.NULL)
                    put("modelUsed", out.modelUsed ?: JSONObject.NULL)
                    put("createdAt", out.createdAt)
                },
            )
        }
        root.put("savedOutputs", outputsArr)

        return root.toString(2)
    }

    fun parseBackupBundle(rawJson: String): Result<ParsedBackupBundle> = runCatching {
        val root = JSONObject(rawJson.trim())
        val keysObj = root.optJSONObject("keys") ?: JSONObject()
        val modelsObj = root.optJSONObject("models") ?: JSONObject()
        val orderArr = root.optJSONArray("priorityOrder") ?: JSONArray()

        val parsedOrder = buildList {
            for (i in 0 until orderArr.length()) {
                AiProvider.fromId(orderArr.optString(i))?.let { if (it !in this) add(it) }
            }
            AiProvider.entries.forEach { if (it !in this) add(it) }
        }

        val vaultConfig = VaultConfig(
            geminiKey = keysObj.optString(AiProvider.GEMINI.id, "").trim(),
            nvidiaKey = keysObj.optString(AiProvider.NVIDIA_NIM.id, "").trim(),
            openRouterKey = keysObj.optString(AiProvider.OPENROUTER.id, "").trim(),
            geminiModel = modelsObj.optString(AiProvider.GEMINI.id, AiProvider.GEMINI.defaultModel)
                .ifBlank { AiProvider.GEMINI.defaultModel },
            nvidiaModel = modelsObj.optString(AiProvider.NVIDIA_NIM.id, AiProvider.NVIDIA_NIM.defaultModel)
                .ifBlank { AiProvider.NVIDIA_NIM.defaultModel },
            openRouterModel = modelsObj.optString(AiProvider.OPENROUTER.id, AiProvider.OPENROUTER.defaultModel)
                .ifBlank { AiProvider.OPENROUTER.defaultModel },
            priorityOrder = parsedOrder,
        )

        val bizObj = root.optJSONObject("businessProfile")
        val businessProfile = bizObj?.let {
            BusinessProfile(
                businessName = it.optString("businessName", BusinessProfile.DEFAULT_BUSINESS_NAME),
                taxStatus = it.optString("taxStatus", BusinessProfile.DEFAULT_TAX_STATUS),
                serviceArea = it.optString("serviceArea", BusinessProfile.DEFAULT_SERVICE_AREA),
                paymentRails = it.optString("paymentRails", BusinessProfile.DEFAULT_PAYMENT_RAILS),
                coreSkills = it.optString("coreSkills", BusinessProfile.DEFAULT_CORE_SKILLS),
            )
        }

        val outputsArr = root.optJSONArray("savedOutputs") ?: JSONArray()
        val savedOutputs = buildList {
            for (i in 0 until outputsArr.length()) {
                val obj = outputsArr.optJSONObject(i) ?: continue
                val content = obj.optString("content", "")
                if (content.isBlank()) continue
                val type = MoneyMakerGeneratorType.entries.firstOrNull {
                    it.id == obj.optString("generatorType")
                } ?: MoneyMakerGeneratorType.PROPOSAL
                add(
                    SavedMoneyMakerOutput(
                        generatorType = type,
                        title = obj.optString("title", type.label),
                        content = content,
                        provider = AiProvider.fromId(obj.optString("providerId")),
                        modelUsed = obj.optString("modelUsed").takeIf { it.isNotBlank() && it != "null" },
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    ),
                )
            }
        }

        ParsedBackupBundle(
            vaultConfig = vaultConfig,
            businessProfile = businessProfile,
            savedOutputs = savedOutputs,
        )
    }

    fun parseBackupJson(rawJson: String): Result<VaultConfig> =
        parseBackupBundle(rawJson).map { it.vaultConfig }

    fun generateDotEnv(config: VaultConfig, includeKeys: Boolean): String {
        val gemini = if (includeKeys && config.geminiKey.isNotBlank()) config.geminiKey else "YOUR_GEMINI_API_KEY"
        val nvidia = if (includeKeys && config.nvidiaKey.isNotBlank()) config.nvidiaKey else "YOUR_NVIDIA_NIM_API_KEY"
        val openRouter = if (includeKeys && config.openRouterKey.isNotBlank()) config.openRouterKey else "YOUR_OPENROUTER_API_KEY"
        val order = config.priorityOrder.joinToString(",") { it.id }

        return """
            |# OmniRouter Free AI Hub - Termux / Linux Environment Config
            |# Generated by OmniRouter Android
            |
            |OMNIROUTER_PRIORITY="$order"
            |
            |# 1. Google Gemini (Native Endpoint)
            |GEMINI_API_KEY="$gemini"
            |GEMINI_MODEL="${config.geminiModel}"
            |
            |# 2. NVIDIA NIM (OpenAI-Compatible)
            |NVIDIA_NIM_API_KEY="$nvidia"
            |NVIDIA_NIM_MODEL="${config.nvidiaModel}"
            |
            |# 3. OpenRouter (Free Tier Router)
            |OPENROUTER_API_KEY="$openRouter"
            |OPENROUTER_MODEL="${config.openRouterModel}"
        """.trimMargin() + "\n"
    }

    fun generateTermuxLauncherSh(config: VaultConfig): String {
        val orderBash = config.priorityOrder.joinToString(" ") { "\"${it.id}\"" }
        return """
            |#!/usr/bin/env bash
            |# OmniRouter CLI Auto-Fallback Gateway for Termux & Linux (run_router.sh)
            |# Usage: ./run_router.sh "Write a Termux battery monitor script"
            |set -euo pipefail
            |
            |SCRIPT_DIR="$(cd "$(dirname "${'$'}{BASH_SOURCE[0]}")" && pwd)"
            |ENV_FILE="${'$'}{SCRIPT_DIR}/.env"
            |
            |if [[ -f "${'$'}ENV_FILE" ]]; then
            |  set -a
            |  # shellcheck disable=SC1090
            |  source "${'$'}ENV_FILE"
            |  set +a
            |fi
            |
            |for cmd in curl jq; do
            |  if ! command -v "${'$'}cmd" >/dev/null 2>&1; then
            |    echo "Missing dependency: ${'$'}cmd (Termux: pkg install ${'$'}cmd)" >&2
            |    exit 1
            |  fi
            |done
            |
            |PROMPT="${'$'}{1:-}"
            |if [[ -z "${'$'}PROMPT" ]]; then
            |  echo "Usage: ${'$'}0 \"<prompt>\"" >&2
            |  exit 1
            |fi
            |
            |PRIORITY=($orderBash)
            |
            |call_gemini() {
            |  [[ -z "${'$'}{GEMINI_API_KEY:-}" || "${'$'}GEMINI_API_KEY" == "YOUR_GEMINI_API_KEY" ]] && return 1
            |  local model="${'$'}{GEMINI_MODEL:-gemini-2.5-flash-lite}"
            |  local payload
            |  payload=$(jq -n --arg p "${'$'}PROMPT" '{contents:[{role:"user",parts:[{text:${'$'}p}]}]}')
            |  local resp code body
            |  resp=$(curl -sS -w "\n%{http_code}" --max-time 25 \
            |    -X POST "https://generativelanguage.googleapis.com/v1beta/models/${'$'}{model}:generateContent" \
            |    -H "Content-Type: application/json" \
            |    -H "x-goog-api-key: ${'$'}{GEMINI_API_KEY}" \
            |    -d "${'$'}payload") || return 1
            |  code="${'$'}{resp##*$'\n'}"
            |  body="${'$'}{resp%$'\n'*}"
            |  [[ "${'$'}code" == "200" ]] || { echo "[Gemini HTTP ${'$'}code] failing over..." >&2; return 1; }
            |  echo "[Answered by Google Gemini · ${'$'}model]"
            |  echo "${'$'}body" | jq -r '.candidates[0].content.parts[0].text // empty'
            |}
            |
            |call_nvidia() {
            |  [[ -z "${'$'}{NVIDIA_NIM_API_KEY:-}" || "${'$'}NVIDIA_NIM_API_KEY" == "YOUR_NVIDIA_NIM_API_KEY" ]] && return 1
            |  local model="${'$'}{NVIDIA_NIM_MODEL:-meta/llama-3.1-8b-instruct}"
            |  local payload
            |  payload=$(jq -n --arg m "${'$'}model" --arg p "${'$'}PROMPT" \
            |    '{model:${'$'}m,messages:[{role:"user",content:${'$'}p}],temperature:0.4}')
            |  local resp code body
            |  resp=$(curl -sS -w "\n%{http_code}" --max-time 25 \
            |    -X POST "https://integrate.api.nvidia.com/v1/chat/completions" \
            |    -H "Content-Type: application/json" \
            |    -H "Authorization: Bearer ${'$'}{NVIDIA_NIM_API_KEY}" \
            |    -d "${'$'}payload") || return 1
            |  code="${'$'}{resp##*$'\n'}"
            |  body="${'$'}{resp%$'\n'*}"
            |  [[ "${'$'}code" == "200" ]] || { echo "[NVIDIA NIM HTTP ${'$'}code] failing over..." >&2; return 1; }
            |  echo "[Answered by NVIDIA NIM · ${'$'}model]"
            |  echo "${'$'}body" | jq -r '.choices[0].message.content // empty'
            |}
            |
            |call_openrouter() {
            |  [[ -z "${'$'}{OPENROUTER_API_KEY:-}" || "${'$'}OPENROUTER_API_KEY" == "YOUR_OPENROUTER_API_KEY" ]] && return 1
            |  local model="${'$'}{OPENROUTER_MODEL:-openrouter/free}"
            |  local payload
            |  payload=$(jq -n --arg m "${'$'}model" --arg p "${'$'}PROMPT" \
            |    '{model:${'$'}m,messages:[{role:"user",content:${'$'}p}]}')
            |  local resp code body
            |  resp=$(curl -sS -w "\n%{http_code}" --max-time 25 \
            |    -X POST "https://openrouter.ai/api/v1/chat/completions" \
            |    -H "Content-Type: application/json" \
            |    -H "Authorization: Bearer ${'$'}{OPENROUTER_API_KEY}" \
            |    -d "${'$'}payload") || return 1
            |  code="${'$'}{resp##*$'\n'}"
            |  body="${'$'}{resp%$'\n'*}"
            |  [[ "${'$'}code" == "200" ]] || { echo "[OpenRouter HTTP ${'$'}code] failing over..." >&2; return 1; }
            |  echo "[Answered by OpenRouter · ${'$'}model]"
            |  echo "${'$'}body" | jq -r '.choices[0].message.content // empty'
            |}
            |
            |for provider in "${'$'}{PRIORITY[@]}"; do
            |  case "${'$'}provider" in
            |    gemini) call_gemini && exit 0 ;;
            |    nvidia_nim) call_nvidia && exit 0 ;;
            |    openrouter) call_openrouter && exit 0 ;;
            |  esac
            |done
            |
            |echo "All configured providers failed or returned rate limits." >&2
            |exit 1
        """.trimMargin() + "\n"
    }
}
