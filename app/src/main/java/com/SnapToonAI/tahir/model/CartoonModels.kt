package com.SnapToonAI.tahir.model

import kotlinx.serialization.Serializable

@Serializable
enum class VideoFormat(
    val label: String,
    val aspectLabel: String,
    val width: Int,
    val height: Int
) {
    SHORTS("Shorts", "9:16 Vertical", 1080, 1920),
    LONG("Long Video", "16:9 Widescreen", 1920, 1080)
}

@Serializable
enum class CreationMode {
    STORY_TO_CARTOON,
    IMAGE_TO_VIDEO
}

@Serializable
data class CartoonCharacter(
    val id: String,
    val name: String,
    val role: String = "Lead",
    val voiceName: String = "Kore",
    val voiceStyle: String = "Expressive, cheerful cartoon acting",
    val shirtHex: String = "#06B6D4",
    val hairHex: String = "#1E293B",
    val skinHex: String = "#F6C7A3",
    val customImageUri: String? = null
)

@Serializable
data class DialogueLine(
    val id: String,
    val speakerId: String,
    val text: String,
    val emotion: String = "happy",
    val actingDirection: String = "Speak expressively with natural cartoon energy",
    val audioFilePath: String? = null,
    val durationMs: Long = 3000L
)

@Serializable
data class CartoonScene(
    val sceneNumber: Int,
    val title: String,
    val backgroundType: String = "city_street",
    val cameraMotion: String = "zoom_in",
    val particleEffect: String = "sparkles",
    val uploadedImageUri: String? = null,
    val lines: List<DialogueLine> = emptyList()
)

@Serializable
data class CartoonProject(
    val id: String,
    val title: String,
    val prompt: String,
    val language: String = "Bengali",
    val format: VideoFormat = VideoFormat.SHORTS,
    val mode: CreationMode = CreationMode.STORY_TO_CARTOON,
    val characters: List<CartoonCharacter> = emptyList(),
    val scenes: List<CartoonScene> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val lastExportedPath: String? = null
)

data class OtaReleaseInfo(
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val assetName: String
)

object GeminiVoices {
    val presets = listOf(
        "Kore" to "Warm & Expressive",
        "Puck" to "Playful & Energetic",
        "Charon" to "Deep & Dramatic",
        "Fenrir" to "Bold & Heroic",
        "Aoede" to "Bright & Friendly",
        "Zephyr" to "Calm & Narrator",
        "Leda" to "Youthful & Lively",
        "Orus" to "Wise & Steady"
    )

    val emotions = listOf("happy", "excited", "angry", "surprised", "sad", "calm")
    val backgrounds = listOf("city_street", "forest_quest", "village_morning", "classroom", "cozy_room", "night_sky")
    val cameraMotions = listOf("zoom_in", "zoom_out", "pan_left", "pan_right", "static")
    val particles = listOf("none", "sparkles", "rain", "snow", "leaves")
}
