package com.SnapToonAI.tahir.network

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit

data class GeneratedVoiceClip(
    val wavFile: File,
    val durationMs: Long
)

class GeminiTtsClient(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun synthesizeLine(
        apiKey: String,
        ttsModel: String,
        projectId: String,
        lineId: String,
        text: String,
        voiceName: String,
        actingStyle: String
    ): Result<GeneratedVoiceClip> = withContext(Dispatchers.IO) {
        try {
            if (apiKey.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Gemini API key is missing."))
            }

            val voiceDir = File(context.cacheDir, "voices/$projectId").apply { mkdirs() }
            val outWav = File(voiceDir, "$lineId.wav")

            // Gemini 3.8 TTS v1beta structured speech_metadata + prebuilt voice config
            val partObj = JSONObject().apply {
                put("text", text)
                if (ttsModel.contains("3.8")) {
                    put("speech_metadata", JSONObject().apply {
                        put("speaker", voiceName)
                        put("style", actingStyle.ifBlank { "Expressive cartoon voice acting" })
                    })
                }
            }

            val bodyObj = JSONObject().apply {
                put("contents", JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(partObj))
                ))
                put("generationConfig", JSONObject().apply {
                    put("responseModalities", JSONArray().put("AUDIO"))
                    put("speechConfig", JSONObject().apply {
                        put("voiceConfig", JSONObject().apply {
                            put("prebuiltVoiceConfig", JSONObject().apply {
                                put("voiceName", voiceName)
                            })
                        })
                    })
                })
            }

            val url = "https://generativelanguage.googleapis.com/v1beta/models/$ttsModel:generateContent?key=$apiKey"
            val req = Request.Builder()
                .url(url)
                .post(bodyObj.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val err = try {
                        JSONObject(raw).optJSONObject("error")?.optString("message")
                    } catch (_: Exception) { null } ?: "HTTP ${resp.code}"
                    return@withContext Result.failure(RuntimeException("Gemini TTS error: $err"))
                }

                val root = JSONObject(raw)
                val parts = root.getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")

                var inlineData: JSONObject? = null
                for (i in 0 until parts.length()) {
                    val p = parts.getJSONObject(i)
                    if (p.has("inlineData")) {
                        inlineData = p.getJSONObject("inlineData")
                        break
                    }
                }

                if (inlineData == null) {
                    return@withContext Result.failure(RuntimeException("No audio returned by Gemini TTS."))
                }

                val mimeType = inlineData.optString("mimeType", "audio/L16;rate=24000")
                val audioBytes = Base64.decode(inlineData.getString("data"), Base64.DEFAULT)

                val sampleRate = parseSampleRate(mimeType)
                val isAlreadyWav = audioBytes.size > 4 &&
                    audioBytes[0] == 'R'.code.toByte() &&
                    audioBytes[1] == 'I'.code.toByte() &&
                    audioBytes[2] == 'F'.code.toByte() &&
                    audioBytes[3] == 'F'.code.toByte()

                val durationMs: Long
                if (isAlreadyWav) {
                    outWav.writeBytes(audioBytes)
                    val pcmBytes = (audioBytes.size - 44).coerceAtLeast(1)
                    durationMs = (pcmBytes * 1000L) / (sampleRate * 2L)
                } else {
                    writePcmAsWav(audioBytes, outWav, sampleRate, 1, 16)
                    durationMs = (audioBytes.size * 1000L) / (sampleRate * 2L)
                }

                Result.success(GeneratedVoiceClip(outWav, durationMs.coerceAtLeast(800L)))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseSampleRate(mime: String): Int {
        val match = Regex("rate=(\\d+)").find(mime)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000
    }

    private fun writePcmAsWav(pcm: ByteArray, outFile: File, sampleRate: Int, channels: Int, bitsPerSample: Int) {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val dataSize = pcm.size
        val chunkSize = 36 + dataSize

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(chunkSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort((channels * bitsPerSample / 8).toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray())
            putInt(dataSize)
        }.array()

        FileOutputStream(outFile).use { fos ->
            fos.write(header)
            fos.write(pcm)
        }
    }
}
