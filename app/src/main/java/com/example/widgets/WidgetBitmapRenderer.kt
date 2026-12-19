package com.example.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.R
import com.example.model.SpotiflyPalette
import com.example.playback.PlaybackSnapshot
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object WidgetBitmapRenderer {

    private const val MAX_BITMAP_BYTES = 1_800_000f
    private const val MAX_SIDE_PX = 1080

    fun render(
        context: Context,
        widgetId: Int,
        snap: PlaybackSnapshot,
        widthDp: Int = 0,
        heightDp: Int = 0,
    ): Bitmap {
        val logo = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_splash_logo)
        }.getOrNull()
        val art = snap.coverBitmap ?: logo
        val progress = if (snap.durationSecs > 0) {
            (snap.positionSecs.toFloat() / snap.durationSecs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val density = context.resources.displayMetrics.density.coerceIn(1.5f, 4.0f)
        val (targetW, targetH) = computeSafeTargetPixels(widgetId, widthDp, heightDp, density)

        val raw = when (widgetId) {
            1 -> renderMiniPill(art, snap, progress)
            2 -> renderRedWave(art, snap, progress)
            3 -> renderCircleGlow(art, snap, progress)
            4 -> renderGreenSquare(art, snap, progress)
            5 -> renderPhotoSquare(art, snap, progress)
            6 -> renderWideBlur(art, snap, progress)
            else -> renderLongPill(art, logo, snap, progress)
        }

        if (raw.width == targetW && raw.height == targetH) return raw
        val fitScale = minOf(targetW.toFloat() / raw.width, targetH.toFloat() / raw.height)
        val finalW = (raw.width * fitScale).roundToInt().coerceAtLeast(1)
        val finalH = (raw.height * fitScale).roundToInt().coerceAtLeast(1)
        if (finalW == raw.width && finalH == raw.height) return raw
        val scaled = Bitmap.createScaledBitmap(raw, finalW, finalH, true)
        if (scaled !== raw) raw.recycle()
        return scaled
    }

    private fun computeSafeTargetPixels(
        widgetId: Int,
        widthDp: Int,
        heightDp: Int,
        density: Float,
    ): Pair<Int, Int> {
        val (defaultWdp, defaultHdp) = when (widgetId) {
            1 -> 280 to 70
            2 -> 280 to 140
            3 -> 160 to 160
            4 -> 160 to 160
            5 -> 200 to 200
            6 -> 320 to 152
            else -> 320 to 140
        }
        val safeWdp = if (widthDp > 0) widthDp.coerceIn(40, 640) else defaultWdp
        val safeHdp = if (heightDp > 0) heightDp.coerceIn(40, 520) else defaultHdp
        var pxW = (safeWdp * density).roundToInt().coerceAtLeast(160)
        var pxH = (safeHdp * density).roundToInt().coerceAtLeast(120)

        val maxSide = maxOf(pxW, pxH)
        if (maxSide > MAX_SIDE_PX) {
            val s = MAX_SIDE_PX.toFloat() / maxSide
            pxW = (pxW * s).roundToInt().coerceAtLeast(1)
            pxH = (pxH * s).roundToInt().coerceAtLeast(1)
        }
        val bytes = pxW.toFloat() * pxH.toFloat() * 4f
        if (bytes > MAX_BITMAP_BYTES) {
            val s = sqrt(MAX_BITMAP_BYTES / bytes)
            pxW = (pxW * s).roundToInt().coerceAtLeast(1)
            pxH = (pxH * s).roundToInt().coerceAtLeast(1)
        }
        return pxW to pxH
    }

    // W1: Black mini pill (Golden Hour / JVKE style)
    private fun renderMiniPill(art: Bitmap?, snap: PlaybackSnapshot, progress: Float): Bitmap {
        val w = 704
        val h = 176
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val bgPaint = paint(Color.parseColor("#111111"))
        c.drawRoundRect(0f, 0f, w.toFloat(), h.toFloat(), h / 2f, h / 2f, bgPaint)

        // Cover art
        drawRoundedBitmap(c, art, RectF(34f, 36f, 138f, 140f), 20f, Color.parseColor("#2A2A2D"))
        // Small white wave badge overlapping bottom-right of cover
        c.drawCircle(132f, 128f, 22f, paint(Color.parseColor("#111111")))
        c.drawCircle(132f, 128f, 19f, paint(Color.WHITE))
        drawWaveLogo(c, 132f, 128f, 11f, Color.parseColor("#111111"))

        // Title & artist
        val titleP = textPaint(Color.WHITE, 34f, true)
        val artistP = textPaint(Color.argb(150, 255, 255, 255), 26f, false)
        c.drawText(ellipsize(snap.title, titleP, 360f), 172f, 82f, titleP)
        c.drawText(ellipsize(snap.artist, artistP, 360f), 172f, 120f, artistP)

        // Progress arc + play/pause at right
        val cx = w - 88f
        val cy = h / 2f
        val r = 64f
        val trackArc = strokePaint(Color.argb(60, 255, 255, 255), 7f)
        val activeArc = strokePaint(Color.WHITE, 7f)
        val oval = RectF(cx - r, cy - r, cx + r, cy + r)
        c.drawArc(oval, -90f, 120f, false, trackArc)
        c.drawArc(oval, -90f, 120f * progress.coerceAtLeast(0.08f), false, activeArc)
        drawPlayPauseIcon(c, cx, cy, 24f, snap.isPlaying, Color.WHITE)

        return bmp
    }

    // W2: Deep red card with waveform & controls
    private fun renderRedWave(art: Bitmap?, snap: PlaybackSnapshot, progress: Float): Bitmap {
        val w = 720
        val h = 360
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        c.drawRoundRect(0f, 0f, w.toFloat(), h.toFloat(), 52f, 52f, paint(Color.parseColor("#B41E24")))

        // Top-left cover art
        drawRoundedBitmap(c, art, RectF(42f, 40f, 168f, 166f), 22f, Color.parseColor("#7D1317"))
        // Top-right logo circle
        c.drawCircle(w - 64f, 68f, 24f, paint(Color.WHITE))
        drawWaveLogo(c, w - 64f, 68f, 14f, Color.parseColor("#B41E24"))

        val titleP = textPaint(Color.WHITE, 38f, true)
        val artistP = textPaint(Color.argb(180, 255, 255, 255), 28f, false)
        c.drawText(ellipsize(snap.title, titleP, 420f), 198f, 92f, titleP)
        c.drawText(ellipsize(snap.artist, artistP, 420f), 198f, 134f, artistP)

        // Waveform
        drawWaveform(c, 42f, 224f, w - 84f, 46f, 54, progress, 1, Color.WHITE, Color.argb(95, 255, 255, 255))

        // Timestamps
        val timeP = textPaint(Color.argb(190, 255, 255, 255), 22f, false)
        c.drawText(SpotiflyPalette.formatDuration(snap.positionSecs), 42f, 278f, timeP)
        val totalText = SpotiflyPalette.formatDuration(snap.durationSecs)
        c.drawText(totalText, w - 42f - timeP.measureText(totalText), 278f, timeP)

        // Bottom controls
        drawPrevIcon(c, 68f, 316f, 24f, Color.WHITE)
        drawPlayPauseIcon(c, 152f, 316f, 24f, snap.isPlaying, Color.WHITE)
        drawNextIcon(c, 236f, 316f, 24f, Color.WHITE)

        // Source pill
        drawPillBadge(c, w - 260f, 294f, 218f, 44f, snap.sourceLabel, Color.argb(55, 255, 255, 255), Color.WHITE, 20f)
        return bmp
    }

    // W3: Circular blurred glow widget
    private fun renderCircleGlow(art: Bitmap?, snap: PlaybackSnapshot, progress: Float): Bitmap {
        val s = 480
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = s / 2f
        val cy = s / 2f

        val clip = Path().apply { addCircle(cx, cy, cx - 4f, Path.Direction.CW) }
        c.save()
        c.clipPath(clip)

        drawBlurredCover(c, art, s, s, Color.parseColor("#B53A22"))
        val scrim = paint(Color.BLACK).apply {
            shader = LinearGradient(0f, 0f, 0f, s.toFloat(), Color.argb(135, 180, 45, 25), Color.argb(175, 90, 20, 12), Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), scrim)

        // Top logo
        c.drawCircle(cx, 96f, 28f, paint(Color.WHITE))
        drawWaveLogo(c, cx, 96f, 16f, Color.parseColor("#B53A22"))

        // Center title & artist
        val titleP = textPaint(Color.WHITE, 38f, true).apply { textAlign = Paint.Align.CENTER }
        val artistP = textPaint(Color.argb(185, 255, 255, 255), 28f, false).apply { textAlign = Paint.Align.CENTER }
        c.drawText(ellipsize(snap.title, titleP, 360f), cx, 214f, titleP)
        c.drawText(ellipsize(snap.artist, artistP, 320f), cx, 258f, artistP)

        // Bottom curved progress arc
        val arcRect = RectF(66f, 66f, s - 66f, s - 66f)
        c.drawArc(arcRect, 35f, 110f, false, strokePaint(Color.argb(95, 255, 255, 255), 9f))
        c.drawArc(arcRect, 145f, -110f * progress.coerceAtLeast(0.08f), false, strokePaint(Color.WHITE, 9f))

        // Knob dot
        val angleRad = Math.toRadians((145f - 110f * progress.coerceAtLeast(0.08f)).toDouble())
        val r = (s - 132f) / 2f
        c.drawCircle(cx + r * cos(angleRad).toFloat(), cy + r * sin(angleRad).toFloat(), 11f, paint(Color.WHITE))

        // Pause / play circle
        c.drawCircle(cx, 336f, 40f, paint(Color.argb(225, 255, 255, 255)))
        drawPlayPauseIcon(c, cx, 336f, 26f, snap.isPlaying, Color.parseColor("#6E2114"))
        c.restore()
        return bmp
    }

    // W4: Green blurred square
    private fun renderGreenSquare(art: Bitmap?, snap: PlaybackSnapshot, progress: Float): Bitmap {
        val s = 440
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val clip = Path().apply { addRoundRect(RectF(0f, 0f, s.toFloat(), s.toFloat()), 68f, 68f, Path.Direction.CW) }
        c.save()
        c.clipPath(clip)

        drawBlurredCover(c, art, s, s, Color.parseColor("#2E5A33"))
        val scrim = paint(Color.BLACK).apply {
            shader = LinearGradient(0f, 0f, 0f, s.toFloat(), Color.argb(120, 28, 72, 34), Color.argb(185, 16, 48, 22), Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), scrim)

        // Equalizer bars top-left
        drawEqBars(c, 42f, 48f, 44f, Color.WHITE)

        // Title & artist
        val titleP = textPaint(Color.WHITE, 42f, true)
        val artistP = textPaint(Color.argb(185, 255, 255, 255), 30f, false)
        c.drawText(ellipsize(snap.title, titleP, 260f), 42f, 206f, titleP)
        c.drawText(ellipsize(snap.artist, artistP, 260f), 42f, 252f, artistP)

        // Play/pause circle on right
        c.drawCircle(s - 78f, 212f, 42f, paint(Color.argb(230, 255, 255, 255)))
        drawPlayPauseIcon(c, s - 78f, 212f, 25f, snap.isPlaying, Color.parseColor("#1F4A27"))

        // Subtle progress bar + source pill
        c.drawRoundRect(42f, 314f, s - 42f, 322f, 4f, 4f, paint(Color.argb(80, 255, 255, 255)))
        c.drawRoundRect(42f, 314f, 42f + (s - 84f) * progress, 322f, 4f, 4f, paint(Color.WHITE))
        drawPillBadge(c, 36f, 348f, s - 72f, 54f, snap.sourceLabel, Color.argb(85, 0, 0, 0), Color.WHITE, 23f)

        c.restore()
        return bmp
    }

    // W5: Framed square photo card
    private fun renderPhotoSquare(art: Bitmap?, snap: PlaybackSnapshot, progress: Float): Bitmap {
        val s = 540
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        c.drawRoundRect(0f, 0f, s.toFloat(), s.toFloat(), 84f, 84f, paint(Color.parseColor("#2A2623")))
        val inner = RectF(24f, 24f, s - 24f, s - 24f)
        drawRoundedBitmap(c, art, inner, 64f, Color.parseColor("#54504D"))

        val innerClip = Path().apply { addRoundRect(inner, 64f, 64f, Path.Direction.CW) }
        c.save()
        c.clipPath(innerClip)

        val scrim = paint(Color.BLACK).apply {
            shader = LinearGradient(0f, s * 0.45f, 0f, s.toFloat(), Color.TRANSPARENT, Color.argb(200, 20, 15, 10), Shader.TileMode.CLAMP)
        }
        c.drawRect(inner, scrim)

        // Top-left source chip
        c.drawRoundRect(48f, 48f, 300f, 118f, 35f, 35f, paint(Color.argb(175, 40, 35, 32)))
        drawRoundedBitmap(c, art, RectF(56f, 56f, 110f, 110f), 27f, Color.DKGRAY)
        val chipTitle = textPaint(Color.WHITE, 19f, true)
        val chipSub = textPaint(Color.argb(180, 255, 255, 255), 17f, false)
        c.drawText("Spotifly", 124f, 78f, chipTitle)
        c.drawText(ellipsize(snap.title, chipSub, 160f), 124f, 102f, chipSub)

        // Top-right heart button
        c.drawCircle(s - 84f, 83f, 35f, paint(Color.argb(175, 40, 35, 32)))
        drawHeartIcon(c, s - 84f, 83f, 18f, snap.isLiked, Color.WHITE)

        // Time + progress bar
        val timeP = textPaint(Color.WHITE, 23f, true)
        c.drawText(SpotiflyPalette.formatDuration(snap.positionSecs), 54f, 384f, timeP)
        val rem = "-${SpotiflyPalette.formatDuration((snap.durationSecs - snap.positionSecs).coerceAtLeast(0))}"
        c.drawText(rem, s - 54f - timeP.measureText(rem), 384f, timeP)
        c.drawRoundRect(54f, 402f, s - 54f, 412f, 5f, 5f, paint(Color.argb(100, 255, 255, 255)))
        c.drawRoundRect(54f, 402f, 54f + (s - 108f) * progress, 412f, 5f, 5f, paint(Color.WHITE))

        // Bottom circular controls
        val cy = 460f
        c.drawCircle(s / 2f - 96f, cy, 34f, paint(Color.argb(180, 40, 35, 32)))
        drawPrevIcon(c, s / 2f - 96f, cy, 20f, Color.WHITE)

        c.drawCircle(s / 2f, cy, 36f, paint(Color.argb(195, 40, 35, 32)))
        drawPlayPauseIcon(c, s / 2f, cy, 22f, snap.isPlaying, Color.WHITE)

        c.drawCircle(s / 2f + 96f, cy, 34f, paint(Color.argb(180, 40, 35, 32)))
        drawNextIcon(c, s / 2f + 96f, cy, 20f, Color.WHITE)

        c.restore()
        return bmp
    }

    // W6: Wide blurred card with large left album art
    private fun renderWideBlur(art: Bitmap?, snap: PlaybackSnapshot, progress: Float): Bitmap {
        val w = 880
        val h = 420
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val clip = Path().apply { addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 64f, 64f, Path.Direction.CW) }
        c.save()
        c.clipPath(clip)

        drawBlurredCover(c, art, w, h, Color.parseColor("#6B1D14"))
        val scrim = paint(Color.BLACK).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), 0f, Color.argb(135, 90, 22, 14), Color.argb(170, 50, 14, 10), Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), scrim)

        // Left album art
        drawRoundedBitmap(c, art, RectF(36f, 40f, 376f, 380f), 32f, Color.parseColor("#3B100B"))

        // Right metadata
        val x0 = 408f
        val rw = w - x0 - 38f
        val titleP = textPaint(Color.WHITE, 42f, true)
        val artistP = textPaint(Color.argb(185, 255, 255, 255), 30f, false)
        c.drawText(ellipsize(snap.title, titleP, rw - 60f), x0, 88f, titleP)
        c.drawText(ellipsize(snap.artist, artistP, rw - 60f), x0, 130f, artistP)
        drawEqBars(c, w - 82f, 48f, 38f, Color.WHITE)
        drawPillBadge(c, x0, 152f, 250f, 42f, snap.sourceLabel, Color.argb(60, 255, 255, 255), Color.WHITE, 19f)

        // Waveform
        drawWaveform(c, x0, 232f, rw, 50f, 42, progress, 3, Color.WHITE, Color.argb(105, 255, 255, 255))

        // Line progress bar + timestamps
        c.drawRoundRect(x0, 286f, x0 + rw, 294f, 4f, 4f, paint(Color.argb(90, 255, 255, 255)))
        val px = x0 + rw * progress
        c.drawRoundRect(x0, 286f, px, 294f, 4f, 4f, paint(Color.WHITE))
        c.drawCircle(px, 290f, 10f, paint(Color.WHITE))

        val timeP = textPaint(Color.argb(195, 255, 255, 255), 22f, false)
        c.drawText(SpotiflyPalette.formatDuration(snap.positionSecs), x0, 326f, timeP)
        val durText = SpotiflyPalette.formatDuration(snap.durationSecs)
        c.drawText(durText, x0 + rw - timeP.measureText(durText), 326f, timeP)

        // Transport row
        val cy = 362f
        val mid = x0 + rw / 2f
        drawPrevIcon(c, mid - 110f, cy, 24f, Color.WHITE)
        c.drawCircle(mid, cy, 42f, paint(Color.WHITE))
        drawPlayPauseIcon(c, mid, cy, 26f, snap.isPlaying, Color.parseColor("#5A140D"))
        drawNextIcon(c, mid + 110f, cy, 24f, Color.WHITE)
        drawHeartIcon(c, x0 + rw - 28f, cy, 18f, snap.isLiked, Color.WHITE)

        c.restore()
        return bmp
    }

    // W7: Long dark pill (Midnight Melodies style)
    private fun renderLongPill(art: Bitmap?, logo: Bitmap?, snap: PlaybackSnapshot, progress: Float): Bitmap {
        val w = 960
        val h = 420
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        c.drawRoundRect(0f, 0f, w.toFloat(), h.toFloat(), h / 2f, h / 2f, paint(Color.parseColor("#141415")))

        // Large circular album art / logo
        val artRect = RectF(46f, 52f, 362f, 368f)
        drawRoundedBitmap(c, art ?: logo, artRect, 158f, Color.BLACK)

        // Overlapping white source badge
        c.drawCircle(318f, 314f, 44f, paint(Color.parseColor("#141415")))
        c.drawCircle(318f, 314f, 38f, paint(Color.WHITE))
        c.drawRoundRect(298f, 300f, 338f, 328f, 8f, 8f, paint(Color.parseColor("#FF0033")))
        val tri = Path().apply {
            moveTo(313f, 307f)
            lineTo(313f, 321f)
            lineTo(327f, 314f)
            close()
        }
        c.drawPath(tri, paint(Color.WHITE))

        // Title, artist, source
        val titleP = textPaint(Color.WHITE, 52f, true)
        val artistP = textPaint(Color.argb(175, 255, 255, 255), 38f, false)
        val subP = textPaint(Color.argb(135, 255, 255, 255), 26f, false)
        c.drawText(ellipsize(snap.title, titleP, 500f), 406f, 118f, titleP)
        c.drawText(ellipsize(snap.artist, artistP, 500f), 406f, 174f, artistP)
        c.drawText("${snap.sourceLabel} · Spotifly", 406f, 224f, subP)

        // Big white play/pause circle
        c.drawCircle(468f, 316f, 56f, paint(Color.WHITE))
        drawPlayPauseIcon(c, 468f, 316f, 30f, snap.isPlaying, Color.parseColor("#141415"))

        // Waveform + time right side
        val timeP = textPaint(Color.argb(180, 255, 255, 255), 24f, false)
        val tStr = "${SpotiflyPalette.formatDuration(snap.positionSecs)} / ${SpotiflyPalette.formatDuration(snap.durationSecs)}"
        c.drawText(tStr, w - 76f - timeP.measureText(tStr), 274f, timeP)
        drawWaveform(c, 554f, 316f, 330f, 52f, 32, progress, 5, Color.WHITE, Color.argb(85, 255, 255, 255))

        return bmp
    }

    // --- Drawing helpers ---

    private fun paint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }

    private fun strokePaint(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
    }

    private fun textPaint(color: Int, size: Float, bold: Boolean) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        this.color = color
        textSize = size
        typeface = if (bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
    }

    private fun ellipsize(text: String, p: Paint, maxW: Float): String {
        if (p.measureText(text) <= maxW) return text
        var end = text.length
        while (end > 1 && p.measureText(text.substring(0, end) + "…") > maxW) end--
        return text.substring(0, end).trimEnd() + "…"
    }

    private fun drawRoundedBitmap(c: Canvas, bmp: Bitmap?, dst: RectF, radius: Float, fallback: Int) {
        if (bmp == null) {
            c.drawRoundRect(dst, radius, radius, paint(fallback))
            return
        }
        val shader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val matrix = Matrix()
        val scale = maxOf(dst.width() / bmp.width, dst.height() / bmp.height)
        matrix.setScale(scale, scale)
        val dx = dst.left + (dst.width() - bmp.width * scale) / 2f
        val dy = dst.top + (dst.height() - bmp.height * scale) / 2f
        matrix.postTranslate(dx, dy)
        shader.setLocalMatrix(matrix)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader }
        c.drawRoundRect(dst, radius, radius, p)
    }

    private fun drawBlurredCover(c: Canvas, bmp: Bitmap?, w: Int, h: Int, fallbackColor: Int) {
        if (bmp == null) {
            c.drawColor(fallbackColor)
            return
        }
        // Smooth cross-API soft blur via balanced downscale + bilinear upscale
        val tiny = Bitmap.createScaledBitmap(bmp, 48, 48, true)
        val soft = Bitmap.createScaledBitmap(tiny, w, h, true)
        c.drawBitmap(soft, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        if (tiny !== bmp) tiny.recycle()
        if (soft !== tiny) soft.recycle()
    }

    private fun drawWaveLogo(c: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val p = strokePaint(color, r * 0.24f)
        val path1 = Path().apply {
            moveTo(cx - r * 0.72f, cy + r * 0.2f)
            quadTo(cx - r * 0.1f, cy - r * 0.65f, cx + r * 0.72f, cy - r * 0.45f)
        }
        val path2 = Path().apply {
            moveTo(cx - r * 0.48f, cy + r * 0.45f)
            quadTo(cx, cy - r * 0.2f, cx + r * 0.65f, cy - r * 0.02f)
        }
        val path3 = Path().apply {
            moveTo(cx - r * 0.22f, cy + r * 0.66f)
            quadTo(cx + r * 0.12f, cy + r * 0.2f, cx + r * 0.56f, cy + r * 0.34f)
        }
        c.drawPath(path1, p)
        c.drawPath(path2, p)
        c.drawPath(path3, p)
    }

    private fun drawWaveform(
        c: Canvas,
        x: Float,
        cy: Float,
        width: Float,
        maxH: Float,
        bars: Int,
        progress: Float,
        seed: Int,
        activeColor: Int,
        inactiveColor: Int,
    ) {
        val step = width / bars
        val barW = (step * 0.48f).coerceAtLeast(3f)
        for (i in 0 until bars) {
            val hFrac = (0.2f + 0.8f * abs(sin(i * 0.5 + seed) * cos(i * 0.17 + seed * 2)) + ((i * 7 + seed) % 5) * 0.03f)
                .toFloat()
                .coerceIn(0.18f, 1f)
            val bh = maxH * hFrac
            val bx = x + i * step
            val col = if (i.toFloat() / bars < progress) activeColor else inactiveColor
            c.drawRoundRect(bx, cy - bh / 2f, bx + barW, cy + bh / 2f, barW / 2f, barW / 2f, paint(col))
        }
    }

    private fun drawPlayPauseIcon(c: Canvas, cx: Float, cy: Float, size: Float, isPlaying: Boolean, color: Int) {
        val p = paint(color)
        if (isPlaying) {
            val bw = size * 0.30f
            val gap = size * 0.18f
            c.drawRoundRect(cx - gap - bw, cy - size * 0.6f, cx - gap, cy + size * 0.6f, 4f, 4f, p)
            c.drawRoundRect(cx + gap, cy - size * 0.6f, cx + gap + bw, cy + size * 0.6f, 4f, 4f, p)
        } else {
            val path = Path().apply {
                moveTo(cx - size * 0.4f, cy - size * 0.6f)
                lineTo(cx - size * 0.4f, cy + size * 0.6f)
                lineTo(cx + size * 0.65f, cy)
                close()
            }
            c.drawPath(path, p)
        }
    }

    private fun drawPrevIcon(c: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        val p = paint(color)
        c.drawRoundRect(cx - size * 0.62f, cy - size * 0.56f, cx - size * 0.42f, cy + size * 0.56f, 2f, 2f, p)
        val path = Path().apply {
            moveTo(cx + size * 0.56f, cy - size * 0.55f)
            lineTo(cx + size * 0.56f, cy + size * 0.55f)
            lineTo(cx - size * 0.35f, cy)
            close()
        }
        c.drawPath(path, p)
    }

    private fun drawNextIcon(c: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        val p = paint(color)
        c.drawRoundRect(cx + size * 0.42f, cy - size * 0.56f, cx + size * 0.62f, cy + size * 0.56f, 2f, 2f, p)
        val path = Path().apply {
            moveTo(cx - size * 0.56f, cy - size * 0.55f)
            lineTo(cx - size * 0.56f, cy + size * 0.55f)
            lineTo(cx + size * 0.35f, cy)
            close()
        }
        c.drawPath(path, p)
    }

    private fun drawHeartIcon(c: Canvas, cx: Float, cy: Float, r: Float, filled: Boolean, color: Int) {
        val path = Path().apply {
            moveTo(cx, cy + r * 0.78f)
            cubicTo(cx - r * 1.15f, cy + r * 0.05f, cx - r * 1.0f, cy - r * 0.85f, cx, cy - r * 0.25f)
            cubicTo(cx + r * 1.0f, cy - r * 0.85f, cx + r * 1.15f, cy + r * 0.05f, cx, cy + r * 0.78f)
            close()
        }
        val p = if (filled) paint(color) else strokePaint(color, r * 0.19f)
        c.drawPath(path, p)
    }

    private fun drawEqBars(c: Canvas, x: Float, y: Float, h: Float, color: Int) {
        val p = strokePaint(color, 6f)
        val heights = listOf(0.45f, 0.95f, 0.6f, 0.35f)
        heights.forEachIndexed { idx, frac ->
            val bx = x + idx * 12f
            val bh = h * frac
            c.drawLine(bx, y + h, bx, y + h - bh, p)
        }
    }

    private fun drawPillBadge(
        c: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        label: String,
        bgColor: Int,
        fgColor: Int,
        textSize: Float,
    ) {
        c.drawRoundRect(x, y, x + w, y + h, h / 2f, h / 2f, paint(bgColor))
        val tp = textPaint(fgColor, textSize, false).apply { textAlign = Paint.Align.CENTER }
        val textY = y + h / 2f - (tp.descent() + tp.ascent()) / 2f
        c.drawText(ellipsize(label, tp, w - 28f), x + w / 2f, textY, tp)
    }
}
