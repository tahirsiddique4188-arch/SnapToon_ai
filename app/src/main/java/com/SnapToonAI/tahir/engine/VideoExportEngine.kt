package com.SnapToonAI.tahir.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.SnapToonAI.tahir.model.CartoonProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class VideoExportEngine(private val context: Context) {

    private val renderer = Cartoon2DRenderer()

    suspend fun exportProjectToMp4(
        project: CartoonProject,
        onProgress: (Float, String) -> Unit
    ): Result<File> = withContext(Dispatchers.Default) {
        val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
        val safeTitle = project.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "SnapToon" }
        val outFile = File(exportDir, "${safeTitle}_${project.format.name.lowercase()}_${System.currentTimeMillis()}.mp4")

        val width = project.format.width
        val height = project.format.height
        val fps = 30
        val sampleRate = 24000
        val channelCount = 1

        var videoEncoder: MediaCodec? = null
        var audioEncoder: MediaCodec? = null
        var muxer: MediaMuxer? = null

        try {
            onProgress(0.05f, "Preparing scenes and audio tracks...")

            // Preload uploaded bitmaps & build unified PCM audio track + timeline
            val sceneBitmaps = mutableMapOf<Int, Bitmap>()
            project.scenes.forEach { sc ->
                sc.uploadedImageUri?.let { uriStr ->
                    decodeBitmap(Uri.parse(uriStr), width, height)?.let { bmp ->
                        sceneBitmaps[sc.sceneNumber] = bmp
                    }
                }
            }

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
                        cursorMs += durMs + 250L // brief natural pause
                    }
                }
            }

            val totalDurationMs = cursorMs.coerceAtLeast(2000L)
            val totalFrames = ((totalDurationMs / 1000.0) * fps).toInt().coerceAtLeast(fps * 2)

            // Configure H.264 Video Encoder
            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, if (width > height) 8_000_000 else 6_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            }
            val inputSurface = videoEncoder.createInputSurface()
            videoEncoder.start()

            // Configure AAC Audio Encoder
            val audioFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channelCount).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }
            audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var videoTrackIndex = -1
            var audioTrackIndex = -1
            var muxerStarted = false

            val vBufferInfo = MediaCodec.BufferInfo()
            val aBufferInfo = MediaCodec.BufferInfo()

            fun drainVideo(endOfStream: Boolean) {
                if (endOfStream) videoEncoder.signalEndOfInputStream()
                while (true) {
                    val idx = videoEncoder.dequeueOutputBuffer(vBufferInfo, 10_000)
                    when {
                        idx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) break
                        idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            videoTrackIndex = muxer.addTrack(videoEncoder.outputFormat)
                            if (videoTrackIndex >= 0 && audioTrackIndex >= 0 && !muxerStarted) {
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        idx >= 0 -> {
                            val encoded = videoEncoder.getOutputBuffer(idx)
                            if (encoded != null && vBufferInfo.size > 0 && muxerStarted &&
                                (vBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                            ) {
                                encoded.position(vBufferInfo.offset)
                                encoded.limit(vBufferInfo.offset + vBufferInfo.size)
                                muxer.writeSampleData(videoTrackIndex, encoded, vBufferInfo)
                            }
                            videoEncoder.releaseOutputBuffer(idx, false)
                            if ((vBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            fun drainAudio(endOfStream: Boolean) {
                while (true) {
                    val idx = audioEncoder.dequeueOutputBuffer(aBufferInfo, 10_000)
                    when {
                        idx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) break
                        idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            audioTrackIndex = muxer.addTrack(audioEncoder.outputFormat)
                            if (videoTrackIndex >= 0 && audioTrackIndex >= 0 && !muxerStarted) {
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        idx >= 0 -> {
                            val encoded = audioEncoder.getOutputBuffer(idx)
                            if (encoded != null && aBufferInfo.size > 0 && muxerStarted &&
                                (aBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                            ) {
                                encoded.position(aBufferInfo.offset)
                                encoded.limit(aBufferInfo.offset + aBufferInfo.size)
                                muxer.writeSampleData(audioTrackIndex, encoded, aBufferInfo)
                            }
                            audioEncoder.releaseOutputBuffer(idx, false)
                            if ((aBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            // Prepare combined PCM buffer for full video duration
            val totalSamples = (totalDurationMs * sampleRate / 1000L).toInt()
            val masterPcm = ShortArray(totalSamples)
            segments.forEach { seg ->
                val startSample = (seg.startMs * sampleRate / 1000L).toInt()
                val len = minOf(seg.pcmSamples.size, totalSamples - startSample)
                if (len > 0) {
                    System.arraycopy(seg.pcmSamples, 0, masterPcm, startSample, len)
                }
            }

            // Encode Audio First (buffers format so muxer starts cleanly)
            onProgress(0.12f, "Encoding Gemini 3.8 audio...")
            var audioOffset = 0
            val chunkSamples = 1024
            while (audioOffset < masterPcm.size) {
                val inIdx = audioEncoder.dequeueInputBuffer(10_000)
                if (inIdx >= 0) {
                    val inBuf = audioEncoder.getInputBuffer(inIdx)!!
                    inBuf.clear()
                    val count = minOf(chunkSamples, masterPcm.size - audioOffset)
                    val bb = ByteBuffer.allocate(count * 2).order(ByteOrder.LITTLE_ENDIAN)
                    for (i in 0 until count) bb.putShort(masterPcm[audioOffset + i])
                    inBuf.put(bb.array())
                    val ptsUs = (audioOffset * 1_000_000L) / sampleRate
                    audioEncoder.queueInputBuffer(inIdx, 0, count * 2, ptsUs, 0)
                    audioOffset += count
                }
                drainAudio(false)
            }
            val eosAudioIdx = audioEncoder.dequeueInputBuffer(10_000)
            if (eosAudioIdx >= 0) {
                audioEncoder.queueInputBuffer(
                    eosAudioIdx, 0, 0,
                    (masterPcm.size * 1_000_000L) / sampleRate,
                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                )
            }

            // Render Video Frames onto Hardware Surface
            for (frame in 0 until totalFrames) {
                val timeMs = (frame * 1000L) / fps
                val timeSec = frame.toFloat() / fps.toFloat()
                val seg = segments.lastOrNull { timeMs >= it.startMs } ?: segments.first()
                val scene = project.scenes[seg.sceneIndex]
                val activeLine = if (seg.lineIndex >= 0 && timeMs <= seg.endMs) scene.lines[seg.lineIndex] else null
                val segDur = (seg.endMs - seg.startMs).coerceAtLeast(1L)
                val progress = ((timeMs - seg.startMs).toFloat() / segDur.toFloat()).coerceIn(0f, 1f)

                // Compute live audio amplitude for lip-sync
                val samplePos = (timeMs * sampleRate / 1000L).toInt().coerceIn(0, (masterPcm.size - 1).coerceAtLeast(0))
                var ampSum = 0L
                val win = minOf(400, masterPcm.size - samplePos)
                for (k in 0 until win) ampSum += abs(masterPcm[samplePos + k].toInt())
                val avgAmp = if (win > 0) (ampSum.toFloat() / win) / 9000f else 0f
                val mouthOpen = avgAmp.coerceIn(0f, 1f)

                val canvas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    inputSurface.lockHardwareCanvas()
                } else {
                    inputSurface.lockCanvas(null)
                }
                try {
                    renderer.renderFrame(
                        canvas = canvas,
                        width = width,
                        height = height,
                        scene = scene,
                        characters = project.characters,
                        activeLine = activeLine,
                        sceneProgress = progress,
                        timeSec = timeSec,
                        mouthOpen = mouthOpen,
                        uploadedBitmap = sceneBitmaps[scene.sceneNumber]
                    )
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                drainVideo(false)
                drainAudio(false)

                if (frame % 6 == 0) {
                    val pct = 0.15f + 0.80f * (frame.toFloat() / totalFrames.toFloat())
                    onProgress(pct, "Rendering ${width}x${height} MP4 (${(pct * 100).toInt()}%)")
                }
            }

            drainVideo(true)
            drainAudio(true)

            onProgress(0.98f, "Saving to device Movies gallery...")
            saveToGallery(outFile)
            onProgress(1.0f, "Export complete!")

            sceneBitmaps.values.forEach { it.recycle() }
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try { videoEncoder?.stop(); videoEncoder?.release() } catch (_: Exception) {}
            try { audioEncoder?.stop(); audioEncoder?.release() } catch (_: Exception) {}
            try { muxer?.stop(); muxer?.release() } catch (_: Exception) {}
        }
    }

    private fun readWavPcm(path: String?, targetRate: Int, fallbackMs: Long): ShortArray {
        if (path.isNullOrBlank()) return ShortArray((targetRate * fallbackMs / 1000L).toInt())
        val file = File(path)
        if (!file.exists() || file.length() <= 44) return ShortArray((targetRate * fallbackMs / 1000L).toInt())
        return try {
            val bytes = file.readBytes()
            val pcmCount = (bytes.size - 44) / 2
            val out = ShortArray(pcmCount)
            val bb = ByteBuffer.wrap(bytes, 44, pcmCount * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until pcmCount) out[i] = bb.short
            out
        } catch (_: Exception) {
            ShortArray((targetRate * fallbackMs / 1000L).toInt())
        }
    }

    private fun decodeBitmap(uri: Uri, reqW: Int, reqH: Int): Bitmap? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bmp = BitmapFactory.decodeStream(stream) ?: return null
                val scale = minOf(reqW.toFloat() / bmp.width, reqH.toFloat() / bmp.height, 1f)
                if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
            }
        } catch (_: Exception) {
            null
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
