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

    fun getApiKey(): String = prefs.getString("gemini_api_key", "") ?: ""
    fun saveApiKey(key: String) {
        prefs.edit().putString("gemini_api_key", key.trim()).apply()
    }

    fun getStoryModel(): String = prefs.getString("story_model", "gemini-2.5-flash") ?: "gemini-2.5-flash"
    fun saveStoryModel(model: String) {
        prefs.edit().putString("story_model", model.trim()).apply()
    }

    fun getTtsModel(): String = prefs.getString("tts_model", "gemini-3.8-flash-tts") ?: "gemini-3.8-flash-tts"
    fun saveTtsModel(model: String) {
        prefs.edit().putString("tts_model", model.trim()).apply()
    }

    private val projectsFile: File
        get() = File(context.filesDir, "snaptoon_projects.json")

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

    fun deleteProject(projectId: String) {
        val list = loadProjects().filterNot { it.id == projectId }
        projectsFile.writeText(json.encodeToString(list))
    }
}
