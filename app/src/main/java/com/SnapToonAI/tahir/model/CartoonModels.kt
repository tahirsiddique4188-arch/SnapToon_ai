package com.SnapToonAI.tahir.model

import kotlinx.serialization.Serializable

@Serializable
enum class VideoFormat(
    val label: String,
    val aspectLabel: String,
    val width: Int,
    val height: Int
) {
    SHORTS("Shorts 9:16", "Vertical HD", 720, 1280),
    LONG("Long 16:9", "Widescreen HD", 1280, 720)
}

@Serializable
enum class VideoStyleMode(
    val title: String,
    val subtitle: String
) {
    THREE_D_WEBGL("3D WebGL Cartoon", "Articulated 3D rigs on phone GPU"),
    PENCIL_SKETCH("Pencil Sketch", "Hand-drawn whiteboard animation"),
    CARTOON_2D("2D Cartoon Story", "Modular flat vector characters"),
    MOTION_EXPLAINER("Motion Explainer", "Kinetic text, icons & charts"),
    IMAGE_TO_VIDEO("Image to Video", "Animate photos & illustrations"),
    CHROMA_STUDIO("Chroma Studio", "Green-screen & custom PNG cast")
}

@Serializable
data class CartoonCharacter(
    val id: String,
    val name: String,
    val role: String = "Lead",
    val voiceName: String = "Kore",
    val voiceStyle: String = "Expressive cartoon voice",
    val shirtHex: String = "#3B82F6",
    val pantsHex: String = "#1E293B",
    val skinHex: String = "#F6C7A3",
    val hairHex: String = "#1E293B",
    val hatType: String = "none",        // none, cap, straw_hat, helmet, glasses, crown, scarf, collar_bell
    val accessory: String = "none",      // none, bag, vest, tie, cape
    val species: String = "human",       // human, cat, dog, bird, rabbit, robot
    // v3.0 Modular 3D/2D Rig Components
    val ageGroup: String = "kid",        // kid, adult, elder
    val hairStyle: String = "short_tuft",// short_tuft, spiky, curly, ponytail, long_wave, bald
    val outfit: String = "hoodie",       // hoodie, tshirt, panjabi, suit, apron
    val handProp: String = "none",       // none, umbrella, tea_cup, phone, bag, flashlight, book, stick, mic
    val pose: String = "idle_breathe"    // idle_breathe, talk_gesture, walk, wave, point, shocked_jump, sit, hold_item
)

@Serializable
data class DialogueLine(
    val id: String,
    val speakerId: String,
    val text: String,
    val emotion: String = "happy",
    val actingDirection: String = "Speak expressively with clear energy",
    val audioFilePath: String? = null,
    val durationMs: Long = 3200L
)

@Serializable
data class CartoonScene(
    val sceneNumber: Int,
    val title: String,
    val place: String = "bus_stop",          // bus_stop, farm_barn, space_night, city_road, desert, forest, office, classroom, ocean
    val activeCharacterIds: List<String> = emptyList(),
    val props: List<String> = emptyList(),    // cow, barn, red_car, jets, planet, ufo, tree, exclamation
    val accentHex: String = "#5B5CE6",
    val bgDrawJs: String = "",
    val customDrawJs: String = "",            // Optional AI custom Canvas JS / Pencil SVG strokes
    val uploadedImageUri: String? = null,
    val chromaKeyEnabled: Boolean = false,
    val lines: List<DialogueLine> = emptyList()
)

@Serializable
data class CartoonProject(
    val id: String,
    val title: String,
    val prompt: String,
    val language: String = "Bengali",
    val format: VideoFormat = VideoFormat.LONG,
    val mode: VideoStyleMode = VideoStyleMode.THREE_D_WEBGL,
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

object CharacterComponents {
    val species = listOf("human", "cat", "dog", "bird", "rabbit", "robot")
    val ageGroups = listOf("kid", "adult", "elder")
    val hairStyles = listOf("short_tuft", "spiky", "curly", "ponytail", "long_wave", "bald")
    val outfits = listOf("hoodie", "tshirt", "panjabi", "suit", "apron")
    val hats = listOf("none", "cap", "straw_hat", "helmet", "glasses", "crown", "scarf", "collar_bell")
    val handProps = listOf("none", "umbrella", "tea_cup", "phone", "bag", "flashlight", "book", "stick", "mic")
    val poses = listOf("idle_breathe", "talk_gesture", "walk", "wave", "point", "shocked_jump", "sit", "hold_item")
    val emotions = listOf("happy", "excited", "shocked", "scared", "angry", "sad", "calm")
}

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

    val storyModels = listOf(
        "gemini-3.5-flash-lite",
        "gemini-3.8-flash"
    )

    val ttsModels = listOf(
        "gemini-3.8-flash-tts",
        "gemini-3.8-flash-lite-tts"
    )
}
