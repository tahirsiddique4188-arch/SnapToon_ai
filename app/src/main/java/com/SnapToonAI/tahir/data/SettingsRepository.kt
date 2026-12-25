package com.SnapToonAI.tahir.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.SnapToonAI.tahir.model.CartoonProject
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class SettingsRepository(private val context: Context) {

    companion object {
        const val PRESET_GROQ_URL = "https://api.groq.com/openai/v1"
        const val PRESET_GROQ_MODEL = "llama-3.3-70b-versatile"
        const val PRESET_GROK_URL = "https://api.x.ai/v1"
        const val PRESET_GROK_MODEL = "grok-2-latest"
        const val PRESET_OPENROUTER_URL = "https://openrouter.ai/api/v1"
        const val PRESET_OPENROUTER_MODEL = "meta-llama/llama-3.3-70b-instruct:free"
    }

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val prefs: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "snaptoon_secure_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            context.getSharedPreferences("snaptoon_fallback_prefs", Context.MODE_PRIVATE)
        }
    }

    // Gemini API Key (reserved primarily for Voice / TTS!)
    fun getApiKey(): String = prefs.getString("gemini_api_key", "") ?: ""
    fun saveApiKey(key: String) {
        prefs.edit().putString("gemini_api_key", key.trim()).apply()
    }

    fun getStoryModel(): String {
        val saved = prefs.getString("story_model", "gemini-3.5-flash-lite") ?: "gemini-3.5-flash-lite"
        return if (saved.contains("2.5-flash") || saved.isBlank()) {
            saveStoryModel("gemini-3.5-flash-lite")
            "gemini-3.5-flash-lite"
        } else saved
    }

    fun saveStoryModel(model: String) {
        prefs.edit().putString("story_model", model.trim()).apply()
    }

    // Dual-Engine Design & Story API (Groq / Grok / OpenRouter / Custom OpenAI-compatible)
    fun getDirectorProvider(): String = prefs.getString("director_provider", "groq") ?: "groq"
    fun saveDirectorProvider(provider: String) {
        prefs.edit().putString("director_provider", provider.trim().lowercase()).apply()
    }

    fun getDirectorBaseUrl(): String {
        val saved = prefs.getString("director_base_url", PRESET_GROQ_URL) ?: PRESET_GROQ_URL
        return if (saved.isBlank()) PRESET_GROQ_URL else saved
    }
    fun saveDirectorBaseUrl(url: String) {
        prefs.edit().putString("director_base_url", url.trim().trimEnd('/')).apply()
    }

    fun getDirectorApiKey(): String = prefs.getString("director_api_key", "") ?: ""
    fun saveDirectorApiKey(key: String) {
        prefs.edit().putString("director_api_key", key.trim()).apply()
    }

    fun getDirectorModel(): String {
        val saved = prefs.getString("director_model", PRESET_GROQ_MODEL) ?: PRESET_GROQ_MODEL
        return if (saved.isBlank()) PRESET_GROQ_MODEL else saved
    }
    fun saveDirectorModel(model: String) {
        prefs.edit().putString("director_model", model.trim()).apply()
    }

    fun getOmniVoiceUrl(): String = prefs.getString("omnivoice_server_url", "") ?: ""
    fun saveOmniVoiceUrl(url: String) {
        prefs.edit().putString("omnivoice_server_url", url.trim()).apply()
    }

    fun getTtsModel(): String = prefs.getString("tts_model", "gemini-3.8-flash-tts") ?: "gemini-3.8-flash-tts"
    fun saveTtsModel(model: String) {
        prefs.edit().putString("tts_model", model.trim()).apply()
    }

    private val projectsFile: File
        get() = File(context.filesDir, "snaptoon_projects_v3.json")

    fun loadProjects(): List<CartoonProject> {
        return try {
            if (!projectsFile.exists()) return emptyList()
            json.decodeFromString<List<CartoonProject>>(projectsFile.readText())
                .sortedByDescending { it.createdAtMillis }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveProject(project: CartoonProject) {
        val list = loadProjects().toMutableList()
        val idx = list.indexOfFirst { it.id == project.id }
        if (idx >= 0) list[idx] = project else list.add(0, project)
        projectsFile.writeText(json.encodeToString(list))
    }
}
