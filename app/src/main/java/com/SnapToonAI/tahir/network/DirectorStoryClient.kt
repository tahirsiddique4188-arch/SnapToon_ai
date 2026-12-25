package com.SnapToonAI.tahir.network

import android.content.Context
import com.SnapToonAI.tahir.model.CartoonCharacter
import com.SnapToonAI.tahir.model.CartoonProject
import com.SnapToonAI.tahir.model.CartoonScene
import com.SnapToonAI.tahir.model.DialogueLine
import com.SnapToonAI.tahir.model.VideoFormat
import com.SnapToonAI.tahir.model.VideoStyleMode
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
import java.util.UUID
import java.util.concurrent.TimeUnit

@Serializable
private data class DirChar(
    val id: String,
    val name: String,
    val role: String = "Character",
    val voiceName: String = "Kore",
    val voiceStyle: String = "Expressive cartoon voice",
    val shirtHex: String = "#3B82F6",
    val pantsHex: String = "#1E293B",
    val skinHex: String = "#F6C7A3",
    val hairHex: String = "#1E293B",
    val hatType: String = "none",
    val accessory: String = "none",
    val species: String = "human",
    val ageGroup: String = "kid",
    val hairStyle: String = "short_tuft",
    val outfit: String = "hoodie",
    val handProp: String = "none",
    val pose: String = "idle_breathe"
)

@Serializable
private data class DirLine(
    val speakerId: String,
    val text: String,
    val emotion: String = "happy",
    val actingDirection: String = "Speak expressively with natural pacing"
)

@Serializable
private data class DirScene(
    val sceneNumber: Int = 1,
    val title: String = "Scene",
    val place: String = "city_road",
    val activeCharacterIds: List<String> = emptyList(),
    val props: List<String> = emptyList(),
    val accentHex: String = "#5B5CE6",
    val bgDrawJs: String = "",
    val customDrawJs: String = "",
    val lines: List<DirLine> = emptyList()
)

@Serializable
private data class DirPlan(
    val title: String = "SnapToon Story",
    val characters: List<DirChar> = emptyList(),
    val scenes: List<DirScene> = emptyList()
)

class DirectorStoryClient(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun extractJsonObject(raw: String): String {
        val cleaned = raw
            .replace("```json", "")
            .replace("```", "")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        return if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
    }

    private fun callChatCompletions(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        jsonMode: Boolean
    ): Result<String> {
        if (apiKey.isBlank()) return Result.failure(IllegalArgumentException("Director API Key is empty."))
        val endpoint = "${baseUrl.trimEnd('/')}/chat/completions"

        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            put(JSONObject().put("role", "user").put("content", userPrompt))
        }
        val bodyObj = JSONObject().apply {
            put("model", model.trim())
            put("messages", messages)
            put("temperature", 0.75)
            if (jsonMode) {
                put("response_format", JSONObject().put("type", "json_object"))
            }
        }

        val req = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer ${apiKey.trim()}")
            .addHeader("Content-Type", "application/json")
            .post(bodyObj.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        return try {
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errMsg = try {
                        JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty().ifBlank { raw.take(220) }
                    } catch (_: Exception) { raw.take(220) }
                    return Result.failure(RuntimeException("Director API HTTP ${resp.code}: $errMsg"))
                }
                val content = JSONObject(raw)
                    .getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
                Result.success(content.trim())
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun writeStoryFromIdea(
        baseUrl: String,
        apiKey: String,
        model: String,
        idea: String,
        language: String,
        format: VideoFormat
    ): Result<String> = withContext(Dispatchers.IO) {
        val lenGuide = if (format == VideoFormat.SHORTS) "6 to 9 punchy dialogue lines (~25 to 35 seconds)" else "14 to 22 engaging dialogue lines (~2 minutes)"
        val sys = "You are a viral animated cartoon screenwriter. Write strictly in $language script with clear scene locations and character emotions. Output ONLY the story text."
        val usr = "Format: ${format.label} ($lenGuide). Idea: $idea"
        callChatCompletions(baseUrl, apiKey, model, sys, usr, jsonMode = false)
    }

    suspend fun autoDirectCartoon(
        baseUrl: String,
        apiKey: String,
        model: String,
        storyPrompt: String,
        language: String,
        format: VideoFormat,
        mode: VideoStyleMode,
        uploadedImageUris: List<String>
    ): Result<CartoonProject> = withContext(Dispatchers.IO) {
        val strictLang = when (language.lowercase()) {
            "bengali" -> "ALL spoken dialogue and titles MUST be in natural Bengali script (বাংলা). Never output English dialogue."
            "hindi" -> "ALL spoken dialogue and titles MUST be in natural Hindi Devanagari script (हिंदी)."
            else -> "ALL spoken dialogue and titles MUST be in crisp natural English."
        }
        val modeGuide = when (mode) {
            VideoStyleMode.PENCIL_SKETCH -> "STYLE: MONOCHROME GRAPHITE PENCIL SKETCH. In bgDrawJs use ONLY #0F172A strokes on #FFFFFF paper with roughLine, roughRect, roughCircle, hatchRect (ZERO colors, ZERO roundRect)."
            VideoStyleMode.MOTION_EXPLAINER -> "STYLE: KINETIC MOTION EXPLAINER. Write crisp educational icons, arrows, charts, and bold labels in bgDrawJs & customDrawJs."
            else -> "STYLE: RICH 2D VECTOR CARTOON. Write colorful, multi-layered story backgrounds and props in bgDrawJs & customDrawJs."
        }

        val sys = """
            You are SnapToon AI Auto-Director. Return ONLY raw valid JSON (no markdown fences) matching:
            {
              "title": "Short catchy title",
              "characters": [
                {
                  "id": "char_1",
                  "name": "Name",
                  "role": "Role",
                  "voiceName": "Kore|Puck|Charon|Fenrir|Aoede|Zephyr|Leda|Orus",
                  "voiceStyle": "Tone in English",
                  "shirtHex": "#3B82F6",
                  "pantsHex": "#1E293B",
                  "skinHex": "#F6C7A3",
                  "hairHex": "#1E293B",
                  "hatType": "none|cap|straw_hat|helmet|glasses|crown|ghost",
                  "accessory": "none|bag|vest|tie|cape",
                  "species": "human|cat|dog|bird|rabbit|robot"
                }
              ],
              "scenes": [
                {
                  "sceneNumber": 1,
                  "title": "Short title",
                  "place": "bus_stop|tea_stall|city_road|farm_barn|space_night|desert|forest|office|classroom|ocean",
                  "activeCharacterIds": ["char_1"],
                  "props": ["umbrella", "tree", "exclamation"],
                  "accentHex": "#5B5CE6",
                  "bgDrawJs": "REQUIRED 6-to-10-layer Canvas2D JS background code using (ctx, w, h, t, p, camShift): sky gradient, moon/sun/stars, distant skyline/hills (+ camShift*0.2), midground setting like bus shelter/tea stall/buildings/lamp cones (+ camShift*0.55), foreground road/pavement/reflections, and animated ambient life (rain/clouds/steam/fireflies using t). NEVER use ctx.roundRect (use rrPath(ctx,x,y,bw,bh,r)). Helpers: rrPath, roughLine, roughRect, roughCircle, hatchRect, drawCloud, drawPineTree.",
                  "customDrawJs": "Optional bespoke story items using (ctx, w, h, t, p, mouth, emotion)",
                  "lines": [
                    {
                      "speakerId": "char_1",
                      "text": "Spoken dialogue strictly in $language",
                      "emotion": "happy|excited|shocked|scared|angry|sad|calm",
                      "actingDirection": "Short delivery instruction"
                    }
                  ]
                }
              ]
            }
            RULES:
            1. $strictLang
            2. $modeGuide
            3. Assign exact 'species' ('human','cat','dog','bird','rabbit','robot') to every character (e.g. a talking cat MUST have species='cat').
            4. Assign distinct 'voiceName' values across characters.
            5. Decide exact scene count freely (typically 3-8 scenes for Shorts, 6-14 for Long) to tell the complete story naturally.
            6. Every scene's bgDrawJs must be rich, layered, and story-accurate (never just a plain circle).
        """.trimIndent()

        val usr = "Video Format: ${format.label}. Story / Prompt:\n$storyPrompt"
        val res = callChatCompletions(baseUrl, apiKey, model, sys, usr, jsonMode = true)
        res.fold(
            onSuccess = { raw ->
                try {
                    val jsonStr = extractJsonObject(raw)
                    val parsed = jsonParser.decodeFromString<DirPlan>(jsonStr)
                    if (parsed.scenes.isEmpty()) {
                        return@withContext Result.failure(IllegalStateException("Director returned 0 scenes."))
                    }
                    val chars = if (parsed.characters.isEmpty()) {
                        listOf(CartoonCharacter(id = "char_1", name = "Hero", voiceName = "Puck"))
                    } else {
                        parsed.characters.map {
                            CartoonCharacter(
                                id = it.id,
                                name = it.name,
                                role = it.role,
                                voiceName = it.voiceName,
                                voiceStyle = it.voiceStyle,
                                shirtHex = it.shirtHex,
                                pantsHex = it.pantsHex,
                                skinHex = it.skinHex,
                                hairHex = it.hairHex,
                                hatType = it.hatType,
                                accessory = it.accessory,
                                species = it.species.ifBlank { "human" },
                                ageGroup = it.ageGroup.ifBlank { "kid" },
                                hairStyle = it.hairStyle.ifBlank { "short_tuft" },
                                outfit = it.outfit.ifBlank { "hoodie" },
                                handProp = it.handProp.ifBlank { "none" },
                                pose = it.pose.ifBlank { "idle_breathe" }
                            )
                        }
                    }
                    val scenes = parsed.scenes.mapIndexed { idx, s ->
                        CartoonScene(
                            sceneNumber = idx + 1,
                            title = s.title,
                            place = s.place,
                            activeCharacterIds = s.activeCharacterIds.ifEmpty { listOf(chars.first().id) },
                            props = s.props,
                            accentHex = s.accentHex.ifBlank { "#5B5CE6" },
                            bgDrawJs = s.bgDrawJs,
                            customDrawJs = s.customDrawJs,
                            uploadedImageUri = if (mode == VideoStyleMode.IMAGE_TO_VIDEO) uploadedImageUris.getOrNull(idx) ?: uploadedImageUris.firstOrNull() else null,
                            chromaKeyEnabled = mode == VideoStyleMode.CHROMA_STUDIO,
                            lines = s.lines.map { line ->
                                DialogueLine(
                                    id = UUID.randomUUID().toString(),
                                    speakerId = line.speakerId,
                                    text = line.text,
                                    emotion = line.emotion,
                                    actingDirection = line.actingDirection,
                                    durationMs = (line.text.length * 75L).coerceIn(2200L, 9500L)
                                )
                            }
                        )
                    }
                    Result.success(
                        CartoonProject(
                            id = UUID.randomUUID().toString(),
                            title = parsed.title.ifBlank { "SnapToon Story" },
                            prompt = storyPrompt,
                            language = language,
                            format = format,
                            mode = mode,
                            characters = chars,
                            scenes = scenes
                        )
                    )
                } catch (e: Exception) {
                    Result.failure(IllegalStateException("Director JSON parse error: ${e.message}"))
                }
            },
            onFailure = { Result.failure(it) }
        )
    }
}
