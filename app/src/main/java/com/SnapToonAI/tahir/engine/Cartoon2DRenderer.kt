package com.SnapToonAI.tahir.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.SnapToonAI.tahir.model.CartoonCharacter
import com.SnapToonAI.tahir.model.CartoonScene
import com.SnapToonAI.tahir.model.DialogueLine
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class Cartoon2DRenderer {

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(235, 14, 21, 34)
        style = Paint.Style.FILL
    }
    private val bubbleBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#06B6D4")
        style = Paint.Style.STROKE
    }

    fun renderFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        scene: CartoonScene,
        characters: List<CartoonCharacter>,
        activeLine: DialogueLine?,
        sceneProgress: Float,
        timeSec: Float,
        mouthOpen: Float,
        uploadedBitmap: Bitmap? = null
    ) {
        val w = width.toFloat()
        val h = height.toFloat()
        val isLandscape = w > h

        canvas.save()

        // Apply Ken Burns Camera Motion
        val scale = when (scene.cameraMotion) {
            "zoom_in" -> 1.0f + 0.08f * sceneProgress
            "zoom_out" -> 1.08f - 0.08f * sceneProgress
            else -> 1.03f
        }
        val panX = when (scene.cameraMotion) {
            "pan_left" -> -w * 0.04f * sceneProgress
            "pan_right" -> w * 0.04f * sceneProgress
            else -> 0f
        }
        canvas.translate(w / 2f + panX, h / 2f)
        canvas.scale(scale, scale)
        canvas.translate(-w / 2f, -h / 2f)

        // 1. Background (Uploaded Photo OR Procedural 2D Cartoon World)
        if (uploadedBitmap != null) {
            drawCenterCropBitmap(canvas, uploadedBitmap, w, h)
        } else {
            drawProceduralBackground(canvas, w, h, scene.backgroundType, timeSec)
        }

        // 2. 2D Animated Characters (drawn when not pure photo-only mode, or overlaid cleanly)
        if (uploadedBitmap == null && characters.isNotEmpty()) {
            val cast = characters.take(3)
            val groundY = if (isLandscape) h * 0.84f else h * 0.76f
            val charScale = if (isLandscape) h * 0.0023f else w * 0.0026f

            cast.forEachIndexed { index, ch ->
                val spacing = w / (cast.size + 1)
                val cx = spacing * (index + 1)
                val isSpeaking = activeLine?.speakerId == ch.id
                val emotion = if (isSpeaking) activeLine?.emotion ?: "happy" else "calm"
                val bounce = sin(timeSec * (if (isSpeaking) 7.5f else 2.5f) + index).toFloat() * 6f * charScale
                drawCartoonCharacter(
                    canvas = canvas,
                    cx = cx,
                    groundY = groundY + bounce,
                    scale = charScale,
                    character = ch,
                    isSpeaking = isSpeaking,
                    mouthOpen = if (isSpeaking) mouthOpen else 0f,
                    emotion = emotion,
                    timeSec = timeSec,
                    facingRight = index == 0
                )
            }
        }

        // 3. Particle Effects (Sparkles, Rain, Snow, Leaves)
        drawParticles(canvas, w, h, scene.particleEffect, timeSec)

        canvas.restore()

        // 4. Crisp Cartoon Subtitles & Speaker Pill (unaffected by camera pan/zoom)
        if (activeLine != null && activeLine.text.isNotBlank()) {
            val speakerName = characters.firstOrNull { it.id == activeLine.speakerId }?.name ?: "Narrator"
            val cleanText = activeLine.text
                .replace(Regex("<[^>]+>"), "")
                .trim()
            drawSubtitleCard(canvas, w, h, speakerName, cleanText, isLandscape)
        }
    }

    private fun drawCenterCropBitmap(canvas: Canvas, bmp: Bitmap, w: Float, h: Float) {
        val scale = maxOf(w / bmp.width, h / bmp.height)
        val drawW = bmp.width * scale
        val drawH = bmp.height * scale
        val left = (w - drawW) / 2f
        val top = (h - drawH) / 2f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), bgPaint)
    }

    private fun drawProceduralBackground(canvas: Canvas, w: Float, h: Float, type: String, timeSec: Float) {
        val (skyTop, skyBottom, groundColor) = when (type) {
            "forest_quest" -> Triple(Color.parseColor("#38BDF8"), Color.parseColor("#BAE6FD"), Color.parseColor("#16A34A"))
            "village_morning" -> Triple(Color.parseColor("#FB923C"), Color.parseColor("#FDE68A"), Color.parseColor("#65A30D"))
            "classroom" -> Triple(Color.parseColor("#1E293B"), Color.parseColor("#334155"), Color.parseColor("#78350F"))
            "cozy_room" -> Triple(Color.parseColor("#312E81"), Color.parseColor("#4C1D95"), Color.parseColor("#451A03"))
            "night_sky" -> Triple(Color.parseColor("#020617"), Color.parseColor("#1E1B4B"), Color.parseColor("#0F172A"))
            else -> Triple(Color.parseColor("#0EA5E9"), Color.parseColor("#7DD3FC"), Color.parseColor("#334155"))
        }

        bgPaint.shader = LinearGradient(0f, 0f, 0f, h * 0.72f, skyTop, skyBottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, bgPaint)
        bgPaint.shader = null

        // Sun / Moon
        fillPaint.color = if (type == "night_sky") Color.parseColor("#FEF08A") else Color.parseColor("#FDE047")
        canvas.drawCircle(w * 0.82f, h * 0.16f, minOf(w, h) * 0.065f, fillPaint)

        // Drifting Clouds
        if (type != "classroom" && type != "cozy_room") {
            fillPaint.color = Color.argb(if (type == "night_sky") 55 else 210, 255, 255, 255)
            val drift = (timeSec * 22f) % (w + 300f) - 150f
            drawCloud(canvas, drift, h * 0.18f, minOf(w, h) * 0.08f)
            drawCloud(canvas, (drift + w * 0.55f) % (w + 300f) - 150f, h * 0.25f, minOf(w, h) * 0.06f)
        }

        // Skyline / Hills
        val horizonY = h * 0.68f
        if (type == "city_street" || type == "night_sky") {
            val buildingColors = listOf("#1E293B", "#0F172A", "#334155")
            val count = 8
            val bw = w / count
            for (i in 0 until count) {
                val bh = h * (0.14f + ((i * 37) % 10) * 0.02f)
                fillPaint.color = Color.parseColor(buildingColors[i % buildingColors.size])
                val rect = RectF(i * bw, horizonY - bh, (i + 1) * bw + 2f, horizonY)
                canvas.drawRect(rect, fillPaint)
                // Lit windows
                fillPaint.color = Color.parseColor("#38BDF8")
                for (wy in 1..3) {
                    canvas.drawRect(
                        rect.left + bw * 0.2f,
                        rect.top + bh * 0.2f * wy,
                        rect.left + bw * 0.42f,
                        rect.top + bh * 0.2f * wy + bh * 0.08f,
                        fillPaint
                    )
                }
            }
        } else {
            fillPaint.color = Color.parseColor("#15803D")
            canvas.drawOval(RectF(-w * 0.2f, horizonY - h * 0.12f, w * 0.7f, horizonY + h * 0.16f), fillPaint)
            fillPaint.color = Color.parseColor("#166534")
            canvas.drawOval(RectF(w * 0.35f, horizonY - h * 0.1f, w * 1.2f, horizonY + h * 0.18f), fillPaint)
        }

        // Ground plane
        fillPaint.color = groundColor
        canvas.drawRect(0f, horizonY, w, h, fillPaint)
    }

    private fun drawCloud(canvas: Canvas, x: Float, y: Float, r: Float) {
        canvas.drawCircle(x, y, r, fillPaint)
        canvas.drawCircle(x + r * 0.9f, y - r * 0.25f, r * 0.8f, fillPaint)
        canvas.drawCircle(x + r * 1.7f, y, r * 0.75f, fillPaint)
    }

    private fun drawCartoonCharacter(
        canvas: Canvas,
        cx: Float,
        groundY: Float,
        scale: Float,
        character: CartoonCharacter,
        isSpeaking: Boolean,
        mouthOpen: Float,
        emotion: String,
        timeSec: Float,
        facingRight: Boolean
    ) {
        val outline = Color.parseColor("#0F172A")
        strokePaint.color = outline
        strokePaint.strokeWidth = 5f * scale

        val shirtColor = parseColorSafe(character.shirtHex, "#06B6D4")
        val hairColor = parseColorSafe(character.hairHex, "#1E293B")
        val skinColor = parseColorSafe(character.skinHex, "#F6C7A3")

        // Shadow
        fillPaint.color = Color.argb(70, 0, 0, 0)
        canvas.drawOval(RectF(cx - 58f * scale, groundY - 12f * scale, cx + 58f * scale, groundY + 14f * scale), fillPaint)

        // Legs
        fillPaint.color = Color.parseColor("#1E293B")
        val legW = 22f * scale
        val legH = 75f * scale
        canvas.drawRoundRect(RectF(cx - 32f * scale, groundY - legH, cx - 32f * scale + legW, groundY), 10f * scale, 10f * scale, fillPaint)
        canvas.drawRoundRect(RectF(cx + 10f * scale, groundY - legH, cx + 10f * scale + legW, groundY), 10f * scale, 10f * scale, fillPaint)

        // Torso / Jacket
        val bodyBottom = groundY - legH + 8f * scale
        val bodyTop = bodyBottom - 105f * scale
        val torsoRect = RectF(cx - 46f * scale, bodyTop, cx + 46f * scale, bodyBottom)
        fillPaint.color = shirtColor
        canvas.drawRoundRect(torsoRect, 26f * scale, 26f * scale, fillPaint)
        canvas.drawRoundRect(torsoRect, 26f * scale, 26f * scale, strokePaint)

        // Animated Arms
        val wave = if (isSpeaking) sin(timeSec * 10f).toFloat() * 24f * scale else sin(timeSec * 2f).toFloat() * 5f * scale
        strokePaint.color = shirtColor
        strokePaint.strokeWidth = 20f * scale
        canvas.drawLine(cx - 44f * scale, bodyTop + 26f * scale, cx - 76f * scale, bodyTop + 70f * scale - wave, strokePaint)
        canvas.drawLine(cx + 44f * scale, bodyTop + 26f * scale, cx + 76f * scale, bodyTop + 70f * scale + wave, strokePaint)
        strokePaint.color = outline
        strokePaint.strokeWidth = 5f * scale

        // Head
        val headY = bodyTop - 56f * scale
        val headR = 54f * scale
        fillPaint.color = skinColor
        canvas.drawCircle(cx, headY, headR, fillPaint)
        canvas.drawCircle(cx, headY, headR, strokePaint)

        // Hair cap
        fillPaint.color = hairColor
        val hairRect = RectF(cx - headR * 1.04f, headY - headR * 1.08f, cx + headR * 1.04f, headY + headR * 0.1f)
        canvas.drawArc(hairRect, 180f, 180f, true, fillPaint)
        canvas.drawArc(hairRect, 180f, 180f, false, strokePaint)

        // Blinking Eyes
        val blinkCycle = (timeSec % 3.6f)
        val isBlinking = blinkCycle > 3.45f
        val eyeOffset = if (facingRight) 6f * scale else -6f * scale
        val eyeY = headY - 6f * scale
        if (isBlinking) {
            canvas.drawLine(cx - 24f * scale + eyeOffset, eyeY, cx - 10f * scale + eyeOffset, eyeY, strokePaint)
            canvas.drawLine(cx + 10f * scale + eyeOffset, eyeY, cx + 24f * scale + eyeOffset, eyeY, strokePaint)
        } else {
            fillPaint.color = Color.WHITE
            canvas.drawCircle(cx - 17f * scale + eyeOffset, eyeY, 10f * scale, fillPaint)
            canvas.drawCircle(cx + 17f * scale + eyeOffset, eyeY, 10f * scale, fillPaint)
            fillPaint.color = Color.parseColor("#0F172A")
            canvas.drawCircle(cx - 15f * scale + eyeOffset, eyeY, 5.5f * scale, fillPaint)
            canvas.drawCircle(cx + 19f * scale + eyeOffset, eyeY, 5.5f * scale, fillPaint)
        }

        // Expressive Eyebrows
        val browTilt = when (emotion) {
            "angry" -> 7f * scale
            "sad" -> -6f * scale
            "surprised" -> -10f * scale
            else -> 0f
        }
        canvas.drawLine(cx - 26f * scale + eyeOffset, eyeY - 18f * scale - browTilt, cx - 8f * scale + eyeOffset, eyeY - 18f * scale + browTilt, strokePaint)
        canvas.drawLine(cx + 8f * scale + eyeOffset, eyeY - 18f * scale + browTilt, cx + 26f * scale + eyeOffset, eyeY - 18f * scale - browTilt, strokePaint)

        // Audio-Amplitude Lip-Sync Mouth
        val mouthY = headY + 22f * scale
        if (mouthOpen > 0.12f) {
            val openH = (8f + mouthOpen * 16f) * scale
            fillPaint.color = Color.parseColor("#991B1B")
            val mRect = RectF(cx - 14f * scale + eyeOffset, mouthY - openH * 0.4f, cx + 14f * scale + eyeOffset, mouthY + openH * 0.6f)
            canvas.drawOval(mRect, fillPaint)
            canvas.drawOval(mRect, strokePaint)
        } else {
            val path = Path()
            val curve = if (emotion == "sad" || emotion == "angry") -10f * scale else 12f * scale
            path.moveTo(cx - 15f * scale + eyeOffset, mouthY)
            path.quadTo(cx + eyeOffset, mouthY + curve, cx + 15f * scale + eyeOffset, mouthY)
            canvas.drawPath(path, strokePaint)
        }
    }

    private fun drawParticles(canvas: Canvas, w: Float, h: Float, effect: String, timeSec: Float) {
        if (effect == "none") return
        val count = 24
        for (i in 0 until count) {
            val seed = i * 97.3f
            when (effect) {
                "rain" -> {
                    strokePaint.color = Color.argb(150, 186, 230, 253)
                    strokePaint.strokeWidth = 3f
                    val x = (seed * 13f) % w
                    val y = ((seed * 19f + timeSec * 750f) % (h + 80f)) - 40f
                    canvas.drawLine(x, y, x - 8f, y + 32f, strokePaint)
                }
                "snow" -> {
                    fillPaint.color = Color.argb(200, 255, 255, 255)
                    val x = ((seed * 11f + sin(timeSec + i) * 30f) % w + w) % w
                    val y = (seed * 17f + timeSec * 120f) % h
                    canvas.drawCircle(x, y, 5f + (i % 4), fillPaint)
                }
                "leaves" -> {
                    fillPaint.color = Color.parseColor("#4ADE80")
                    val x = ((seed * 15f + cos(timeSec * 1.4f + i) * 50f) % w + w) % w
                    val y = (seed * 23f + timeSec * 150f) % h
                    canvas.drawOval(RectF(x, y, x + 16f, y + 8f), fillPaint)
                }
                else -> { // sparkles
                    val alpha = (110 + 130 * abs(sin(timeSec * 3f + i))).toInt().coerceIn(0, 255)
                    fillPaint.color = Color.argb(alpha, 56, 189, 248)
                    val x = (seed * 17f) % w
                    val y = (seed * 29f) % (h * 0.65f)
                    canvas.drawCircle(x, y, 4f + (i % 3) * 2f, fillPaint)
                }
            }
        }
    }

    private fun drawSubtitleCard(canvas: Canvas, w: Float, h: Float, speaker: String, text: String, isLandscape: Boolean) {
        val marginX = w * 0.06f
        val boxBottom = h * 0.94f
        val fontSize = if (isLandscape) h * 0.036f else w * 0.042f
        textPaint.textSize = fontSize

        val lines = wrapText(text, w - marginX * 2.6f, textPaint).take(3)
        val lineHeight = fontSize * 1.32f
        val boxHeight = (lines.size * lineHeight) + fontSize * 1.75f
        val boxTop = boxBottom - boxHeight

        val cardRect = RectF(marginX, boxTop, w - marginX, boxBottom)
        canvas.drawRoundRect(cardRect, 24f, 24f, bubblePaint)
        bubbleBorder.strokeWidth = 3f
        canvas.drawRoundRect(cardRect, 24f, 24f, bubbleBorder)

        // Speaker name pill
        textPaint.color = Color.parseColor("#06B6D4")
        textPaint.textSize = fontSize * 0.78f
        canvas.drawText(speaker.uppercase(), w / 2f, boxTop + fontSize * 0.95f, textPaint)

        // Dialogue lines
        textPaint.color = Color.WHITE
        textPaint.textSize = fontSize
        lines.forEachIndexed { idx, line ->
            canvas.drawText(line, w / 2f, boxTop + fontSize * 1.35f + (idx + 1) * lineHeight * 0.88f, textPaint)
        }
    }

    private fun wrapText(text: String, maxWidth: Float, paint: Paint): List<String> {
        val words = text.split(" ")
        val result = mutableListOf<String>()
        var current = ""
        for (word in words) {
            val test = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(test) <= maxWidth) {
                current = test
            } else {
                if (current.isNotEmpty()) result.add(current)
                current = word
            }
        }
        if (current.isNotEmpty()) result.add(current)
        return result
    }

    private fun parseColorSafe(hex: String, fallback: String): Int {
        return try {
            Color.parseColor(hex)
        } catch (_: Exception) {
            Color.parseColor(fallback)
        }
    }
}
