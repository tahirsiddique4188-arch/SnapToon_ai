package com.SnapToonAI.tahir.network

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID

class OfflineAndroidTtsFallback(private val context: Context) {

    suspend fun synthesizeLine(
        projectId: String,
        lineId: String,
        text: String,
        language: String
    ): Result<GeneratedVoiceClip> = withContext(Dispatchers.IO) {
        val ready = CompletableDeferred<Boolean>()
        var tts: TextToSpeech? = null
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (!ready.isCompleted) ready.complete(status == TextToSpeech.SUCCESS)
            }
            val ok = withTimeoutOrNull(6000L) { ready.await() } ?: false
            if (!ok) {
                return@withContext Result.failure(IllegalStateException("Device offline TTS unavailable."))
            }

            val locale = when (language.lowercase()) {
                "bengali" -> Locale("bn", "IN")
                "hindi" -> Locale("hi", "IN")
                else -> Locale("en", "IN")
            }
            val langRes = tts.setLanguage(locale)
            if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.US)
            }
            tts.setSpeechRate(1.02f)

            val voiceDir = File(context.cacheDir, "voices/$projectId").apply { mkdirs() }
            val outWav = File(voiceDir, "${lineId}_local.wav")
            val uttId = UUID.randomUUID().toString()
            val done = CompletableDeferred<Boolean>()

            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    if (utteranceId == uttId && !done.isCompleted) done.complete(true)
                }
                override fun onError(utteranceId: String?) {
                    if (utteranceId == uttId && !done.isCompleted) done.complete(false)
                }
            })

            val cleanText = text.replace(Regex("""<[^>]+>|\[[^\]]+\]"""), " ").trim()
            val res = tts.synthesizeToFile(cleanText, null, outWav, uttId)
            if (res != TextToSpeech.SUCCESS) {
                return@withContext Result.failure(IllegalStateException("Offline TTS synthesis failed."))
            }

            val synthOk = withTimeoutOrNull(18_000L) { done.await() } ?: false
            if (!synthOk || !outWav.exists() || outWav.length() <= 44L) {
                return@withContext Result.failure(IllegalStateException("Offline TTS produced empty file."))
            }

            val bytes = outWav.readBytes()
            val sampleRate = try {
                ByteBuffer.wrap(bytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int.takeIf { it in 8000..96000 } ?: 22050
            } catch (_: Exception) { 22050 }
            val durationMs = (((bytes.size - 44).coerceAtLeast(1)) * 1000L) / (sampleRate * 2L)
            Result.success(GeneratedVoiceClip(outWav, durationMs.coerceAtLeast(900L)))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try { tts?.stop(); tts?.shutdown() } catch (_: Exception) {}
        }
    }
}
