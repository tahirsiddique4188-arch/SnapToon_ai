package com.SnapToonAI.tahir.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import com.SnapToonAI.tahir.model.CartoonProject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class VideoExportEngine(private val context: Context) {

    suspend fun exportProjectToMp4(
        project: CartoonProject,
        onProgress: (Float, String) -> Unit
    ): Result<File> = withContext(Dispatchers.Default) {
        val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
        val safeTitle = project.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(28).ifBlank { "SnapToon" }
        val outFile = File(exportDir, "${safeTitle}_${project.format.name.lowercase()}_${System.currentTimeMillis()}.mp4")

        val width = project.format.width
        val height = project.format.height
        val fps = 24
        val sampleRate = 24000
        val channelCount = 1

        var webView: WebView? = null
        var frameBitmap: Bitmap? = null
        var videoEncoder: MediaCodec? = null
        var audioEncoder: MediaCodec? = null
        var muxer: MediaMuxer? = null

        try {
            onProgress(0.04f, "Preparing scenes and Gemini 3.8 audio...")

            data class TimelineSegment(
                val sceneIndex: Int,
                val lineIndex: Int,
                val startMs: Long,
                val endMs: Long,
                val pcmSamples: ShortArray
            )

            val segments = mutableListOf<TimelineSegment>()
            var cursorMs = 0L
            project.scenes.forEachIndexed { sIdx, scene ->
                if (scene.lines.isEmpty()) {
                    val dur = 3000L
                    segments.add(TimelineSegment(sIdx, -1, cursorMs, cursorMs + dur, ShortArray((sampleRate * dur / 1000).toInt())))
                    cursorMs += dur
                } else {
                    scene.lines.forEachIndexed { lIdx, line ->
                        val pcm = readWavPcm(line.audioFilePath, sampleRate, line.durationMs)
                        val durMs = (pcm.size * 1000L / sampleRate).coerceAtLeast(1000L)
                        segments.add(TimelineSegment(sIdx, lIdx, cursorMs, cursorMs + durMs, pcm))
                        cursorMs += durMs + 220L
                    }
                }
            }

            val totalDurationMs = cursorMs.coerceAtLeast(2500L)
            val totalFrames = ((totalDurationMs / 1000.0) * fps).toInt().coerceAtLeast(fps * 2)
            val totalSamples = (totalDurationMs * sampleRate / 1000L).toInt()
            val masterPcm = ShortArray(totalSamples)
            segments.forEach { seg ->
                val startSample = (seg.startMs * sampleRate / 1000L).toInt()
                val len = minOf(seg.pcmSamples.size, totalSamples - startSample)
                if (len > 0) System.arraycopy(seg.pcmSamples, 0, masterPcm, startSample, len)
            }

            // Procedural Cartoon Sound Design (zero copyrighted music, zero paid APIs!)
            val isPencil = project.mode.name == "PENCIL_SKETCH"
            val rng = java.util.Random(42L)
            for (i in masterPcm.indices) {
                val sec = i.toDouble() / sampleRate.toDouble()
                val voiceVal = masterPcm[i].toInt()
                var fx = 0.0
                if (isPencil) {
                    // Subtle graphite pencil scribble foley texture
                    val strokeEnv = (kotlin.math.sin(sec * 16.0) * 0.5 + 0.5)
                    fx += (rng.nextDouble() * 2.0 - 1.0) * 320.0 * strokeEnv
                } else {
                    // Gentle upbeat cartoon marimba/pad background bed (ducked low under speech!)
                    val beat = (sec * 2.0) % 4.0
                    val chordFreq = when (beat.toInt()) {
                        0 -> 261.63 // C4
                        1 -> 329.63 // E4
                        2 -> 392.00 // G4
                        else -> 349.23 // F4
                    }
                    val noteEnv = kotlin.math.exp(-((sec * 2.0) % 1.0) * 3.8)
                    val duck = if (kotlin.math.abs(voiceVal) > 900) 0.35 else 1.0
                    fx += kotlin.math.sin(2.0 * Math.PI * chordFreq * sec) * 520.0 * noteEnv * duck
                    fx += kotlin.math.sin(2.0 * Math.PI * (chordFreq * 0.5) * sec) * 260.0 * duck
                }
                val mixed = (voiceVal + fx).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                masterPcm[i] = mixed.toShort()
            }
            // Smooth Hann-windowed transition swoosh ONLY on real scene cuts (eliminates click/pop at dialogue cuts!)
            var prevSceneIdx = -1
            segments.forEach { seg ->
                if (prevSceneIdx >= 0 && seg.sceneIndex != prevSceneIdx) {
                    val startIdx = (seg.startMs * sampleRate / 1000L).toInt()
                    val swooshLen = minOf(sampleRate / 7, masterPcm.size - startIdx)
                    if (swooshLen > 0) {
                        for (k in 0 until swooshLen) {
                            val p = k.toDouble() / swooshLen.toDouble()
                            val env = kotlin.math.sin(Math.PI * p) * kotlin.math.sin(Math.PI * p) // smooth fade-in & fade-out
                            val freq = if (isPencil) 620.0 - 200.0 * p else 220.0 + 180.0 * p
                            val swoosh = kotlin.math.sin(2.0 * Math.PI * freq * (k.toDouble() / sampleRate)) * 520.0 * env
                            val v = (masterPcm[startIdx + k].toInt() + swoosh.toInt()).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            masterPcm[startIdx + k] = v.toShort()
                        }
                    }
                }
                prevSceneIdx = seg.sceneIndex
            }

            val stageHtml = SnapToonStageBuilder.buildStageHtml(context, project, previewAutoPlay = false)
            val pageLoaded = CompletableDeferred<Unit>()
            withContext(Dispatchers.Main) {
                val isWebGl3D = project.mode.name == "THREE_D_WEBGL"
                val wv = WebView(context).apply {
                    setLayerType(if (isWebGl3D) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_SOFTWARE, null)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = true
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (!pageLoaded.isCompleted) pageLoaded.complete(Unit)
                        }
                    }
                }
                wv.measure(
                    View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
                )
                wv.layout(0, 0, width, height)
                wv.loadDataWithBaseURL("https://snaptoon.local/", stageHtml, "text/html", "UTF-8", null)
                webView = wv
            }
            withTimeoutOrNull(8000L) { pageLoaded.await() }

            frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val bitmapCanvas = Canvas(frameBitmap)

            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 4_500_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            val vEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            }
            videoEncoder = vEncoder
            val inputSurface = vEncoder.createInputSurface()
            vEncoder.start()

            val audioFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channelCount).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }
            val aEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }
            audioEncoder = aEncoder

            val mediaMuxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = mediaMuxer
            var videoTrackIndex = -1
            var audioTrackIndex = -1
            var muxerStarted = false

            // CRITICAL FIX: unlockCanvasAndPost() stamps video frames with System.nanoTime()
            // (device uptime, e.g. 1:27:46!). Re-stamp every written video/audio sample with
            // clean monotonic PTS starting from 0 so the MP4 duration matches the exact script!
            val frameDurationUs = 1_000_000L / fps.toLong()
            var videoFrameOut = 0L
            var lastAudioPtsUs = -1L

            val vInfo = MediaCodec.BufferInfo()
            val aInfo = MediaCodec.BufferInfo()

            fun tryStartMuxer() {
                if (videoTrackIndex >= 0 && audioTrackIndex >= 0 && !muxerStarted) {
                    mediaMuxer.start()
                    muxerStarted = true
                }
            }

            fun drainVideo(eos: Boolean) {
                if (eos) vEncoder.signalEndOfInputStream()
                var attempts = 0
                val maxAttempts = if (eos) 120 else 8
                while (attempts < maxAttempts) {
                    attempts++
                    val idx = vEncoder.dequeueOutputBuffer(vInfo, 10_000)
                    when {
                        idx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!eos) break
                        idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            videoTrackIndex = mediaMuxer.addTrack(vEncoder.outputFormat)
                            tryStartMuxer()
                        }
                        idx >= 0 -> {
                            val outBuf = vEncoder.getOutputBuffer(idx)
                            if (outBuf != null && vInfo.size > 0 && muxerStarted &&
                                (vInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                            ) {
                                vInfo.presentationTimeUs = videoFrameOut * frameDurationUs
                                videoFrameOut++
                                outBuf.position(vInfo.offset)
                                outBuf.limit(vInfo.offset + vInfo.size)
                                mediaMuxer.writeSampleData(videoTrackIndex, outBuf, vInfo)
                            }
                            vEncoder.releaseOutputBuffer(idx, false)
                            if ((vInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            fun drainAudio(eos: Boolean) {
                var attempts = 0
                val maxAttempts = if (eos) 120 else 8
                while (attempts < maxAttempts) {
                    attempts++
                    val idx = aEncoder.dequeueOutputBuffer(aInfo, 10_000)
                    when {
                        idx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!eos) break
                        idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            audioTrackIndex = mediaMuxer.addTrack(aEncoder.outputFormat)
                            tryStartMuxer()
                        }
                        idx >= 0 -> {
                            val outBuf = aEncoder.getOutputBuffer(idx)
                            if (outBuf != null && aInfo.size > 0 && muxerStarted &&
                                (aInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                            ) {
                                val pts = if (aInfo.presentationTimeUs > lastAudioPtsUs) {
                                    aInfo.presentationTimeUs
                                } else {
                                    lastAudioPtsUs + 1_000L
                                }
                                lastAudioPtsUs = pts
                                aInfo.presentationTimeUs = pts
                                outBuf.position(aInfo.offset)
                                outBuf.limit(aInfo.offset + aInfo.size)
                                mediaMuxer.writeSampleData(audioTrackIndex, outBuf, aInfo)
                            }
                            aEncoder.releaseOutputBuffer(idx, false)
                            if ((aInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            var audioOffset = 0
            val samplesPerFrame = sampleRate / fps
            val dstRect = Rect(0, 0, width, height)

            for (frame in 0 until totalFrames) {
                val timeMs = (frame * 1000L) / fps
                val timeSec = frame.toFloat() / fps.toFloat()
                val seg = segments.lastOrNull { timeMs >= it.startMs } ?: segments.first()
                val scene = project.scenes[seg.sceneIndex]
                val activeLine = if (seg.lineIndex >= 0 && timeMs <= seg.endMs) scene.lines[seg.lineIndex] else null
                val segDur = (seg.endMs - seg.startMs).coerceAtLeast(1L)
                val progress = ((timeMs - seg.startMs).toFloat() / segDur.toFloat()).coerceIn(0f, 1f)

                val samplePos = (timeMs * sampleRate / 1000L).toInt().coerceIn(0, (masterPcm.size - 1).coerceAtLeast(0))
                var ampSum = 0L
                val win = minOf(320, masterPcm.size - samplePos)
                for (k in 0 until win) ampSum += abs(masterPcm[samplePos + k].toInt())
                val mouthOpen = (if (win > 0) (ampSum.toFloat() / win) / 8500f else 0f).coerceIn(0f, 1f)

                val speakerId = activeLine?.speakerId ?: ""
                val subtitle = activeLine?.text ?: ""
                val emotion = activeLine?.emotion ?: "happy"

                val jsCall = "window.renderFrame(${seg.sceneIndex}, $timeSec, $progress, $mouthOpen, " +
                    "${JSONObject.quote(emotion)}, ${JSONObject.quote(speakerId)}, ${JSONObject.quote(subtitle)});"

                val isSceneCut = (frame == 0) || (seg.sceneIndex != (segments.lastOrNull { ((frame - 1) * 1000L) / fps >= it.startMs }?.sceneIndex ?: -1))
                val safeJs = "try { $jsCall } catch (e) { 'ERR'; }"
                val rendered = CompletableDeferred<Unit>()
                withContext(Dispatchers.Main) {
                    val wv = webView
                    if (wv != null) {
                        wv.evaluateJavascript(safeJs) {
                            wv.invalidate()
                            wv.draw(bitmapCanvas)
                            rendered.complete(Unit)
                        }
                    } else rendered.complete(Unit)
                }
                val done = withTimeoutOrNull(if (isSceneCut) 1200L else 650L) { rendered.await() }
                if (done == null) {
                    withContext(Dispatchers.Main) {
                        try { webView?.draw(bitmapCanvas) } catch (_: Exception) {}
                    }
                }

                val surfaceCanvas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    inputSurface.lockHardwareCanvas()
                } else inputSurface.lockCanvas(null)
                try {
                    surfaceCanvas.drawBitmap(frameBitmap, null, dstRect, null)
                } finally {
                    inputSurface.unlockCanvasAndPost(surfaceCanvas)
                }
                drainVideo(false)

                val targetAudioSample = minOf(masterPcm.size, (frame + 1) * samplesPerFrame + samplesPerFrame)
                while (audioOffset < targetAudioSample) {
                    val inIdx = aEncoder.dequeueInputBuffer(5_000)
                    if (inIdx < 0) { drainAudio(false); break }
                    val count = minOf(1024, masterPcm.size - audioOffset)
                    val inBuf = aEncoder.getInputBuffer(inIdx)!!
                    inBuf.clear()
                    val bb = ByteBuffer.allocate(count * 2).order(ByteOrder.LITTLE_ENDIAN)
                    for (i in 0 until count) bb.putShort(masterPcm[audioOffset + i])
                    inBuf.put(bb.array())
                    aEncoder.queueInputBuffer(inIdx, 0, count * 2, (audioOffset * 1_000_000L) / sampleRate, 0)
                    audioOffset += count
                    drainAudio(false)
                }

                if (frame % 4 == 0) {
                    val pct = 0.08f + 0.86f * (frame.toFloat() / totalFrames.toFloat())
                    onProgress(pct, "Rendering ${width}x${height} HD MP4 (${(pct * 100).toInt()}%)")
                }
            }

            while (audioOffset < masterPcm.size) {
                val inIdx = aEncoder.dequeueInputBuffer(5_000)
                if (inIdx < 0) { drainAudio(false); continue }
                val count = minOf(1024, masterPcm.size - audioOffset)
                val inBuf = aEncoder.getInputBuffer(inIdx)!!
                inBuf.clear()
                val bb = ByteBuffer.allocate(count * 2).order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until count) bb.putShort(masterPcm[audioOffset + i])
                inBuf.put(bb.array())
                aEncoder.queueInputBuffer(inIdx, 0, count * 2, (audioOffset * 1_000_000L) / sampleRate, 0)
                audioOffset += count
                drainAudio(false)
            }

            val eosIdx = aEncoder.dequeueInputBuffer(10_000)
            if (eosIdx >= 0) {
                aEncoder.queueInputBuffer(
                    eosIdx, 0, 0,
                    (masterPcm.size * 1_000_000L) / sampleRate,
                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                )
            }

            onProgress(0.95f, "Finalizing MP4 streams...")
            drainVideo(true)
            drainAudio(true)

            // CRITICAL FIX: Stop & release encoders and MediaMuxer BEFORE copying to Gallery
            // so the MP4 moov atom is completely written and valid for every player & YouTube!
            try { videoEncoder?.stop() } catch (_: Exception) {}
            try { videoEncoder?.release() } catch (_: Exception) {}
            videoEncoder = null

            try { audioEncoder?.stop() } catch (_: Exception) {}
            try { audioEncoder?.release() } catch (_: Exception) {}
            audioEncoder = null

            if (muxerStarted) {
                try { muxer?.stop() } catch (_: Exception) {}
            }
            try { muxer?.release() } catch (_: Exception) {}
            muxer = null

            if (!outFile.exists() || outFile.length() < 1024L) {
                throw IllegalStateException("Exported MP4 is empty or incomplete.")
            }

            onProgress(0.99f, "Saving valid MP4 to Gallery...")
            saveToGallery(outFile)
            onProgress(1.0f, "Saved to Movies/SnapToonAI")

            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try { videoEncoder?.stop(); videoEncoder?.release() } catch (_: Exception) {}
            try { audioEncoder?.stop(); audioEncoder?.release() } catch (_: Exception) {}
            try { muxer?.stop(); muxer?.release() } catch (_: Exception) {}
            try { frameBitmap?.recycle() } catch (_: Exception) {}
            withContext(Dispatchers.Main) {
                try { webView?.destroy() } catch (_: Exception) {}
            }
        }
    }

    private fun readWavPcm(path: String?, targetRate: Int, fallbackMs: Long): ShortArray {
        if (path.isNullOrBlank()) return ShortArray((targetRate * fallbackMs / 1000L).toInt())
        val file = File(path)
        if (!file.exists() || file.length() <= 44) return ShortArray((targetRate * fallbackMs / 1000L).toInt())
        return try {
            val bytes = file.readBytes()
            val srcRate = ByteBuffer.wrap(bytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int.takeIf { it in 8000..96000 } ?: targetRate
            val pcmCount = (bytes.size - 44) / 2
            val src = ShortArray(pcmCount)
            val bb = ByteBuffer.wrap(bytes, 44, pcmCount * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until pcmCount) src[i] = bb.short
            if (srcRate == targetRate) {
                src
            } else {
                val outLen = ((pcmCount.toLong() * targetRate) / srcRate).toInt().coerceAtLeast(1)
                ShortArray(outLen) { idx ->
                    val pos = idx.toDouble() * srcRate.toDouble() / targetRate.toDouble()
                    val i0 = pos.toInt().coerceIn(0, pcmCount - 1)
                    val i1 = (i0 + 1).coerceIn(0, pcmCount - 1)
                    val frac = pos - i0
                    (src[i0] * (1.0 - frac) + src[i1] * frac).toInt().toShort()
                }
            }
        } catch (_: Exception) {
            ShortArray((targetRate * fallbackMs / 1000L).toInt())
        }
    }

    private fun saveToGallery(sourceFile: File) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, sourceFile.name)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/SnapToonAI")
                }
                val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input -> input.copyTo(out) }
                }
            } else {
                val moviesDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "SnapToonAI")
                moviesDir.mkdirs()
                FileInputStream(sourceFile).use { input ->
                    FileOutputStream(File(moviesDir, sourceFile.name)).use { out -> input.copyTo(out) }
                }
            }
        } catch (_: Exception) {}
    }
}
