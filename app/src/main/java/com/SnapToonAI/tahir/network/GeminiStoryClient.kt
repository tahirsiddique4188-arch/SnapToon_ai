package com.SnapToonAI.tahir.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.SnapToonAI.tahir.model.CartoonCharacter
import com.SnapToonAI.tahir.model.CartoonProject
import com.SnapToonAI.tahir.model.CartoonScene
import com.SnapToonAI.tahir.model.CreationMode
import com.SnapToonAI.tahir.model.DialogueLine
import com.SnapToonAI.tahir.model.VideoFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

@Serializable
private data class AiStoryPayload(
    val title: String = "Untitled Cartoon",
    val characters: List<AiChar> = emptyList(),
    val scenes: List<AiScene> = emptyList()
)

@Serializable
private data class AiChar(
    val id: String,
    val name: String,
    val role: String = "Character",
    val voiceName: String = "Kore",
    val voiceStyle: String = "Expressive cartoon voice",
    val shirtHex: String = "#06B6D4",
    val hairHex: String = "#1E293B",
    val skinHex: String = "#F6C7A3"
)

@Serializable
private data class AiScene(
    val sceneNumber: Int = 1,
    val title: String = "Scene",
    val backgroundType: String = "city_street",
    val cameraMotion: String = "zoom_in",
    val particleEffect: String = "sparkles",
    val lines: List<AiLine> = emptyList()
)

@Serializable
private data class AiLine(
    val speakerId: String,
    val text: String,
    val emotion: String = "happy",
    val actingDirection: String = "Speak cheerfully"
)

class GeminiStoryClient(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun generateCartoonScript(
        apiKey: String,
        model: String,
        storyPrompt: String,
        language: String,
        format: VideoFormat,
        sceneCount: Int,
        uploadedImageUris: List<String> = emptyList()
    ): Result<CartoonProject> = withContext(Dispatchers.IO) {
        try {
            if (apiKey.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Please set your Gemini API key in Settings first."))
            }

            val isImageMode = uploadedImageUris.isNotEmpty()
            val targetScenes = if (isImageMode) uploadedImageUris.size else sceneCount
            val formatGuide = if (format == VideoFormat.SHORTS) {
                "YouTube Shorts (9:16 vertical, fast-paced, punchy 30-55 second story)"
            } else {
                "YouTube Long Video (16:9 widescreen, cinematic multi-scene story with rich dialogue)"
            }

            val systemInstruction = """
                You are SnapToon AI, an expert 2D cartoon scriptwriter and director.
                Return ONLY valid raw JSON (no markdown fences, no commentary) matching this schema:
                {
                  "title": "Short catchy title",
                  "characters": [
                    {
                      "id": "char_1",
                      "name": "Name",
                      "role": "Hero/Friend/Narrator",
                      "voiceName": "Kore|Puck|Charon|Fenrir|Aoede|Zephyr|Leda|Orus",
                      "voiceStyle": "short acting tone",
                      "shirtHex": "#06B6D4",
                      "hairHex": "#1E293B",
                      "skinHex": "#F6C7A3"
                    }
                  ],
                  "scenes": [
                    {
                      "sceneNumber": 1,
                      "title": "Scene title",
                      "backgroundType": "city_street|forest_quest|village_morning|classroom|cozy_room|night_sky",
                      "cameraMotion": "zoom_in|zoom_out|pan_left|pan_right|static",
                      "particleEffect": "none|sparkles|rain|snow|leaves",
                      "lines": [
                        {
                          "speakerId": "char_1",
                          "text": "Spoken dialogue in $language. You may include <laugh>, <sigh>, or <short pause> naturally.",
                          "emotion": "happy|excited|angry|surprised|sad|calm",
                          "actingDirection": "Short delivery instruction for TTS"
                        }
                      ]
                    }
                  ]
                }
                Rules:
                - Video format: $formatGuide.
                - Create exactly $targetScenes scenes.
                - Assign distinct voiceName values to different characters.
                - Keep every dialogue line natural, expressive, and in $language.
            """.trimIndent()

            val parts = JSONArray()
            parts.put(JSONObject().put("text", systemInstruction))

            val userInstruction = if (isImageMode) {
                "Create a $targetScenes-scene cartoon story in $language based on these uploaded images in exact order. User note: ${storyPrompt.ifBlank { "Make an engaging cartoon story matching these images." }}"
            } else {
                "Story idea: $storyPrompt"
            }
            parts.put(JSONObject().put("text", userInstruction))

            for (uriStr in uploadedImageUris) {
                val base64Img = encodeUriToJpegBase64(Uri.parse(uriStr))
                if (base64Img != null) {
                    parts.put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject()
                                .put("mime_type", "image/jpeg")
                                .put("data", base64Img)
                        )
                    )
                }
            }

            val bodyObj = JSONObject().apply {
                put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.85)
                    put("responseMimeType", "application/json")
                })
            }

            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            val req = Request.Builder()
                .url(url)
                .post(bodyObj.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errMsg = extractApiError(raw) ?: "HTTP ${resp.code}"
                    return@withContext Result.failure(RuntimeException("Gemini Story API error: $errMsg"))
                }

                val textOut = JSONObject(raw)
                    .getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")
                    .trim()
                    .removePrefix("```json")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()

                val parsed = json.decodeFromString<AiStoryPayload>(textOut)

                val characters = parsed.characters.ifEmpty {
                    listOf(
                        AiChar("char_1", "Aarav", "Hero", "Puck", "Energetic cartoon boy", "#06B6D4"),
                        AiChar("char_2", "Riya", "Friend", "Aoede", "Cheerful cartoon girl", "#8B5CF6")
                    )
                }.map {
                    CartoonCharacter(
                        id = it.id,
                        name = it.name,
                        role = it.role,
                        voiceName = it.voiceName,
                        voiceStyle = it.voiceStyle,
                        shirtHex = it.shirtHex,
                        hairHex = it.hairHex,
                        skinHex = it.skinHex
                    )
                }

                val scenes = parsed.scenes.mapIndexed { idx, s ->
                    CartoonScene(
                        sceneNumber = idx + 1,
                        title = s.title,
                        backgroundType = s.backgroundType,
                        cameraMotion = s.cameraMotion,
                        particleEffect = s.particleEffect,
                        uploadedImageUri = uploadedImageUris.getOrNull(idx),
                        lines = s.lines.map { line ->
                            DialogueLine(
                                id = UUID.randomUUID().toString(),
                                speakerId = line.speakerId,
                                text = line.text,
                                emotion = line.emotion,
                                actingDirection = line.actingDirection,
                                durationMs = (line.text.length * 75L).coerceIn(2200L, 9000L)
                            )
                        }
                    )
                }

                val project = CartoonProject(
                    id = UUID.randomUUID().toString(),
                    title = parsed.title.ifBlank { "SnapToon Story" },
                    prompt = storyPrompt,
                    language = language,
                    format = format,
                    mode = if (isImageMode) CreationMode.IMAGE_TO_VIDEO else CreationMode.STORY_TO_CARTOON,
                    characters = characters,
                    scenes = scenes
                )
                Result.success(project)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun encodeUriToJpegBase64(uri: Uri): String? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bmp = BitmapFactory.decodeStream(stream) ?: return null
                val maxDim = 768
                val scale = minOf(maxDim.toFloat() / bmp.width, maxDim.toFloat() / bmp.height, 1f)
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true)
                } else bmp
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractApiError(raw: String): String? {
        return try {
            JSONObject(raw).optJSONObject("error")?.optString("message")
        } catch (_: Exception) {
            null
        }
    }
}
