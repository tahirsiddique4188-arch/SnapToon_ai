package com.SnapToonAI.tahir.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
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
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

@Serializable
private data class AiStoryPayload(
    val title: String = "SnapToon Story",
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
    val shirtHex: String = "#3B82F6",
    val pantsHex: String = "#1E293B",
    val skinHex: String = "#F6C7A3",
    val hairHex: String = "#1E293B",
    val hatType: String = "none",
    val accessory: String = "none",
    val species: String = "human"
)

@Serializable
private data class AiScene(
    val sceneNumber: Int = 1,
    val title: String = "Scene",
    val place: String = "farm_barn",
    val activeCharacterIds: List<String> = emptyList(),
    val props: List<String> = emptyList(),
    val accentHex: String = "#5B5CE6",
    val bgDrawJs: String = "",
    val customDrawJs: String = "",
    val lines: List<AiLine> = emptyList()
)

@Serializable
private data class AiLine(
    val speakerId: String,
    val text: String,
    val emotion: String = "happy",
    val actingDirection: String = "Speak expressively"
)

class GeminiStoryClient(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun writeStoryFromIdea(
        apiKey: String,
        model: String,
        idea: String,
        language: String,
        format: VideoFormat
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (apiKey.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Please add your Gemini API key in Settings first."))
            }
            val lengthHint = if (format == VideoFormat.SHORTS) {
                "engaging 45-60 second short story with a hook, twist, and memorable ending"
            } else {
                "rich 2-3 minute full cartoon story with multiple scenes, dialogue, and emotional arc"
            }
            val promptText = "Write an original $lengthHint strictly in $language based on this idea: $idea. Return ONLY the story text in $language, no markdown headers."

            val bodyObj = JSONObject().apply {
                put("contents", JSONArray().put(
                    JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", promptText)))
                ))
            }
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            val req = Request.Builder()
                .url(url)
                .post(bodyObj.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(RuntimeException("Gemini error: ${extractApiError(raw) ?: "HTTP ${resp.code}"}"))
                }
                val textOut = JSONObject(raw)
                    .getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")
                    .trim()
                Result.success(textOut)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun autoDirectCartoon(
        apiKey: String,
        model: String,
        storyPrompt: String,
        language: String,
        format: VideoFormat,
        mode: VideoStyleMode,
        uploadedImageUris: List<String> = emptyList()
    ): Result<CartoonProject> = withContext(Dispatchers.IO) {
        try {
            if (apiKey.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Please add your Gemini API key in Settings first."))
            }

            val isImageMode = mode == VideoStyleMode.IMAGE_TO_VIDEO || (mode == VideoStyleMode.CHROMA_STUDIO && uploadedImageUris.isNotEmpty())

            val strictLanguageRule = when (language.lowercase()) {
                "hindi" -> "STRICT LANGUAGE RULE: EVERY dialogue line 'text' MUST be 100% Devanagari Hindi (हिन्दी). NEVER output Bengali script."
                "bengali" -> "STRICT LANGUAGE RULE: EVERY dialogue line 'text' MUST be 100% Bengali (বাংলা). NEVER output Hindi script."
                else -> "STRICT LANGUAGE RULE: EVERY dialogue line 'text' MUST be 100% English."
            }

            val modeGuide = when (mode) {
                VideoStyleMode.PENCIL_SKETCH -> "STYLE: PENCIL / WHITEBOARD SKETCH ANIMATION on crisp white paper! In 'customDrawJs', write clean black-ink pencil sketch drawing code using ctx (strokeStyle='#1E293B', lineWidth=3.5, sketchy hand-drawn shapes, stick/cartoon figures, arrows, icons, props) that progressively reveals with progress 'p' (0..1) so a live pencil draws the scene!"
                VideoStyleMode.MOTION_EXPLAINER -> "STYLE: KINETIC MOTION EXPLAINER! In 'customDrawJs', draw modern animated infographics, bold icons, glowing cards, bar charts, smartphones, arrows, and motion graphics synchronized with time 't' and progress 'p'."
                else -> "STYLE: MODULAR FLAT 2D VECTOR CARTOON (clean charming flat geometric 2D characters, places & props)! Choose the exact matching 'place', 'activeCharacterIds', and 'props' for every scene so the right characters and items appear in the right place! Optionally include 'customDrawJs' to draw any extra unique story object (e.g., magic portal, glowing phone, monster, trophy) on top of the scene."
            }

            val sceneRule = if (uploadedImageUris.isNotEmpty() && mode == VideoStyleMode.IMAGE_TO_VIDEO) {
                "Create exactly ${uploadedImageUris.size} scenes matching the uploaded images in order."
            } else {
                "NO FIXED SCENE LIMIT: Automatically decide the exact ideal number of scenes (typically 4 to 10 scenes for Shorts, or 8 to 16 scenes for Long Videos) to tell the COMPLETE story naturally without cutting anything short!"
            }

            val systemInstruction = """
                You are SnapToon AI Auto-Director. You turn any idea or full story into a complete, production-ready 2D animated video plan.
                Return ONLY valid raw JSON (no markdown fences) matching this exact schema:
                {
                  "title": "Short catchy title",
                  "characters": [
                    {
                      "id": "char_1",
                      "name": "Character Name",
                      "role": "Role",
                      "voiceName": "Kore|Puck|Charon|Fenrir|Aoede|Zephyr|Leda|Orus",
                      "voiceStyle": "Acting tone in English",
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
                      "title": "Short punchy scene title",
                      "place": "farm_barn|space_night|city_road|desert|forest|office|classroom|ocean",
                      "activeCharacterIds": ["char_1"],
                      "props": ["cow", "barn", "red_car", "jets", "planet", "ufo", "tree", "ghost", "phone", "letter", "rocket", "exclamation"],
                      "accentHex": "#5B5CE6",
                      "bgDrawJs": "REQUIRED rich layered Canvas2D JS background code using (ctx, w, h, t, p, camShift) crafted specifically for this exact scene location, lighting, sky/wall, distant layer, midground buildings/nature/furniture, foreground ground/floor, and ambient motion. NEVER use ctx.roundRect (use rrPath(ctx,x,y,bw,bh,r) instead). Available helpers: rrPath, roughLine, roughRect, roughCircle, hatchRect, drawCloud, drawPineTree.",
                      "customDrawJs": "Optional vanilla JS body using (ctx, w, h, t, p, mouth, emotion) or empty string",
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
                1. $strictLanguageRule
                2. $sceneRule
                3. $modeGuide
                4. Automatically decide HOW MANY characters the story needs (1, 2, 3, or more), assign each the EXACT matching 'species' ('human', 'cat', 'dog', 'bird', 'rabbit', or 'robot' — e.g., a talking cat MUST have species='cat' and fur-toned skinHex/shirtHex), plus a distinct 'voiceName', outfit color, hatType, and accessory.
                5. Put ONLY the characters who are actually present in each scene into 'activeCharacterIds', and ONLY relevant items into 'props' (0 to 3 props per scene).
                6. NO HARDCODED OR EMPTY BACKGROUNDS: ALWAYS write rich, cinematic, 6-to-10-layer 'bgDrawJs' for EVERY scene (NEVER just a plain sky and circle!): (a) multi-stop sky/wall gradient, (b) moon/sun/stars or ceiling lights, (c) distant skyline/hills/trees (+ camShift * 0.2), (d) detailed midground setting (bus stop shelter, glowing streetlamp cones, tea stall counter & kettle, shop awning, windows, trees, etc. + camShift * 0.55), (e) foreground road/pavement/puddles/grass with light reflections, and (f) animated ambient life (falling diagonal rain streaks with ripples, rising steam, drifting clouds, or fireflies using t). Also use 'customDrawJs' to draw bespoke story items right in the scene (umbrella over character, samosa glass jar, steaming cup, bus headlights, etc.) matching the dialogue! In PENCIL_SKETCH mode, draw ONLY crisp monochrome graphite (#0F172A strokes on #FFFFFF paper) using roughLine, roughRect, roughCircle, and hatchRect with ZERO colors.
            """.trimIndent()

            val parts = JSONArray()
            parts.put(JSONObject().put("text", systemInstruction))
            parts.put(JSONObject().put("text", "Video Format: ${format.label}. Story / Prompt:\n$storyPrompt"))

            for (uriStr in uploadedImageUris) {
                val b64 = encodeUriToJpegBase64(Uri.parse(uriStr))
                if (b64 != null) {
                    parts.put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject().put("mime_type", "image/jpeg").put("data", b64)
                        )
                    )
                }
            }

            val bodyObj = JSONObject().apply {
                put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.8)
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
                    return@withContext Result.failure(RuntimeException("Gemini Story API error: ${extractApiError(raw) ?: "HTTP ${resp.code}"}"))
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
                    listOf(AiChar("char_1", "Host", "Narrator", "Puck", "Energetic storyteller"))
                }.map {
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
                        species = it.species.ifBlank { "human" }
                    )
                }

                val scenes = parsed.scenes.mapIndexed { idx, s ->
                    CartoonScene(
                        sceneNumber = idx + 1,
                        title = s.title,
                        place = s.place,
                        activeCharacterIds = s.activeCharacterIds.ifEmpty { listOf(characters.first().id) },
                        props = s.props,
                        accentHex = s.accentHex.ifBlank { "#5B5CE6" },
                        bgDrawJs = s.bgDrawJs,
                        customDrawJs = s.customDrawJs,
                        uploadedImageUri = if (isImageMode) uploadedImageUris.getOrNull(idx) ?: uploadedImageUris.firstOrNull() else null,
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

                val project = CartoonProject(
                    id = UUID.randomUUID().toString(),
                    title = parsed.title.ifBlank { "SnapToon Story" },
                    prompt = storyPrompt,
                    language = language,
                    format = format,
                    mode = mode,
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
                val maxDim = 720
                val scale = minOf(maxDim.toFloat() / bmp.width, maxDim.toFloat() / bmp.height, 1f)
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true)
                } else bmp
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 80, baos)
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
