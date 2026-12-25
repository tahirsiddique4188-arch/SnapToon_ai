package com.SnapToonAI.tahir.network

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit

class OmniVoiceClient(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun synthesizeLine(
        serverUrl: String,
        projectId: String,
        lineId: String,
        text: String,
        language: String,
        voiceStyle: String
    ): Result<GeneratedVoiceClip> = withContext(Dispatchers.IO) {
        try {
            val base = serverUrl.trim().trimEnd('/')
            if (base.isBlank()) {
                return@withContext Result.failure(IllegalStateException("OmniVoice Server URL is empty."))
            }

            val langCode = when (language.lowercase()) {
                "bengali" -> "bn"
                "hindi" -> "hi"
                else -> "en"
            }

            val payload = JSONObject().apply {
                put("text", text)
                put("language", langCode)
                put("instruct", voiceStyle.ifBlank { "expressive, natural cartoon storyteller" })
            }

            val req = Request.Builder()
                .url("$base/tts")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val err = resp.body?.string().orEmpty().take(160)
                    return@withContext Result.failure(
                        IllegalStateException("OmniVoice HTTP ${resp.code}: $err")
                    )
                }
                val bytes = resp.body?.bytes()
                    ?: return@withContext Result.failure(IllegalStateException("Empty OmniVoice audio response."))
                if (bytes.size <= 44) {
                    return@withContext Result.failure(IllegalStateException("Invalid WAV received from OmniVoice."))
                }

                val voiceDir = File(context.cacheDir, "voices/$projectId").apply { mkdirs() }
                val outWav = File(voiceDir, "${lineId}_omni.wav")
                outWav.writeBytes(bytes)

                val sampleRate = try {
                    ByteBuffer.wrap(bytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int.takeIf { it in 8000..96000 } ?: 24000
                } catch (_: Exception) { 24000 }
                val durationMs = (((bytes.size - 44).coerceAtLeast(1)) * 1000L) / (sampleRate * 2L)
                Result.success(GeneratedVoiceClip(outWav, durationMs.coerceAtLeast(900L)))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
