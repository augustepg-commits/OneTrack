package com.example.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

class PhotoStudioProcessor(
    private val userApiKeyProvider: () -> String? = { null },
    private val devApiClient: GeminiDeveloperApiClient = GeminiDeveloperApiClient()
) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    // Image generation model per Firebase AI Logic guidelines (no thinkingConfig for gemini-nano-banana-2.1)
    private val imageStudioModel by lazy {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
        }
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = config
        )
    }

    suspend fun loadBitmapFromUrl(url: String, maxSide: Int = 1280): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val bytes = resp.body?.bytes() ?: return@withContext null
                if (bytes.isEmpty()) return@withContext null
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
                scaleToMaxSide(decoded, maxSide).also { scaled ->
                    if (scaled !== decoded) decoded.recycle()
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Uses Gemini image editing (user's Google AI Studio key if configured, or Firebase AI Logic)
     * to remove the cluttered background, place the part on #FFFFFF, and enhance studio lighting.
     */
    suspend fun enhanceWithAiStudio(sourceBitmap: Bitmap): Bitmap {
        val input = scaleToMaxSide(sourceBitmap, maxSide = 1024)
        val studioPrompt =
            "Professional commercial e-commerce product photography of this exact automotive spare part. " +
                "Completely remove the original background and place the spare part centered on a clean pure solid #FFFFFF white studio background. " +
                "Keep every real physical detail, shape, printed SKU/part numbers, brand markings, and proportions faithfully unchanged. " +
                "Enhance sharpness and image quality, apply bright balanced softbox studio lighting with clean highlights and shadow detail, " +
                "and add only a very subtle natural soft contact shadow directly beneath the part."
        try {
            val personalKey = userApiKeyProvider()?.trim()?.takeIf { it.isNotEmpty() }
            if (personalKey != null) {
                return withTimeout(60_000L) {
                    devApiClient.editImageToStudioWhite(
                        apiKey = personalKey,
                        bitmap = input,
                        prompt = studioPrompt
                    )
                }
            }

            val response = withTimeout(60_000L) {
                imageStudioModel.generateContent(
                    content {
                        image(input)
                        text(studioPrompt)
                    }
                )
            }

            val outputPart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()

            return outputPart?.image
                ?: throw IllegalStateException(
                    "El estudio IA no devolvió una imagen procesada. Intenta nuevamente."
                )
        } finally {
            if (input !== sourceBitmap) {
                input.recycle()
            }
        }
    }

    /**
     * Deterministic on-device studio enhancement:
     * 1) Upscale/normalize resolution for sharp catalog rendering
     * 2) Auto-levels + shadow lift + studio contrast/vibrance
     * 3) 3x3 unsharp-mask clarity sharpening
     * 4) Optional perimeter flood-fill background removal onto pure #FFFFFF studio canvas
     */
    suspend fun enhanceLocally(
        sourceBitmap: Bitmap,
        whitenBackground: Boolean
    ): Bitmap = withContext(Dispatchers.Default) {
        val normalized = normalizeStudioResolution(sourceBitmap, minTargetSide = 880, maxTargetSide = 1200)
        var lit: Bitmap? = null
        var sharpened: Bitmap? = null
        try {
            lit = applyStudioLighting(normalized)
            sharpened = applySharpen(lit, amount = 0.28f)
            if (whitenBackground) {
                applyPerimeterWhiteStudioBackdrop(sharpened)
            } else {
                sharpened.also { sharpened = null }
            }
        } finally {
            if (normalized !== sourceBitmap) normalized.recycle()
            lit?.recycle()
            sharpened?.recycle()
        }
    }

    private fun scaleToMaxSide(source: Bitmap, maxSide: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxSide && h <= maxSide) return source
        val ratio = minOf(maxSide.toFloat() / w, maxSide.toFloat() / h)
        val tw = (w * ratio).roundToInt().coerceAtLeast(1)
        val th = (h * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, tw, th, true)
    }

    private fun normalizeStudioResolution(
        source: Bitmap,
        minTargetSide: Int,
        maxTargetSide: Int
    ): Bitmap {
        val w = source.width
        val h = source.height
        val longest = max(w, h)
        val ratio = when {
            longest > maxTargetSide -> maxTargetSide.toFloat() / longest
            longest < minTargetSide -> (minTargetSide.toFloat() / longest).coerceAtMost(2.2f)
            else -> 1f
        }
        if (abs(ratio - 1f) < 0.04f) {
            return source.copy(Bitmap.Config.ARGB_8888, false)
        }
        val tw = (w * ratio).roundToInt().coerceAtLeast(1)
        val th = (h * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, tw, th, true)
    }

    private fun applyStudioLighting(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        // Histogram-based auto exposure / shadow recovery
        val hist = IntArray(256)
        val step = max(1, pixels.size / 12_000)
        var sampledCount = 0
        var i = 0
        while (i < pixels.size) {
            val c = pixels[i]
            val luma = ((Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000)
                .coerceIn(0, 255)
            hist[luma]++
            sampledCount++
            i += step
        }

        val lowTarget = (sampledCount * 0.015f).roundToInt()
        val highTarget = (sampledCount * 0.985f).roundToInt()
        var acc = 0
        var lowLuma = 0
        var highLuma = 255
        for (v in 0..255) {
            acc += hist[v]
            if (acc >= lowTarget) {
                lowLuma = v
                break
            }
        }
        acc = 0
        for (v in 0..255) {
            acc += hist[v]
            if (acc >= highTarget) {
                highLuma = v
                break
            }
        }

        val blackPoint = lowLuma.coerceAtMost(36).toFloat()
        val whitePoint = max(highLuma, 175).toFloat()
        val span = (whitePoint - blackPoint).coerceAtLeast(80f)

        // Precompute LUT with gentle shadow lift (gamma 0.92) + highlight headroom
        val lut = IntArray(256) { v ->
            val stretched = ((v - blackPoint) / span).coerceIn(0f, 1f)
            val lifted = stretched.pow(0.92f)
            (lifted * 255f).roundToInt().coerceIn(0, 255)
        }

        for (idx in pixels.indices) {
            val c = pixels[idx]
            val a = Color.alpha(c)
            val r = lut[Color.red(c)]
            val g = lut[Color.green(c)]
            val b = lut[Color.blue(c)]
            pixels[idx] = Color.argb(a, r, g, b)
        }

        val leveled = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        leveled.setPixels(pixels, 0, w, 0, 0, w, h)

        // Subtle studio clarity & vibrance boost via ColorMatrix
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val satMatrix = ColorMatrix().apply { setSaturation(1.07f) }
        val contrast = 1.07f
        val translate = (-0.5f * contrast + 0.5f) * 255f + 4f
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        satMatrix.postConcat(contrastMatrix)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(satMatrix)
        }
        canvas.drawBitmap(leveled, 0f, 0f, paint)
        leveled.recycle()
        return result
    }

    private fun applySharpen(source: Bitmap, amount: Float): Bitmap {
        val w = source.width
        val h = source.height
        val src = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        val dst = src.copyOf()

        for (y in 1 until h - 1) {
            val rowOffset = y * w
            for (x in 1 until w - 1) {
                val idx = rowOffset + x
                val c = src[idx]
                val top = src[idx - w]
                val bot = src[idx + w]
                val left = src[idx - 1]
                val right = src[idx + 1]

                val rC = Color.red(c)
                val gC = Color.green(c)
                val bC = Color.blue(c)

                val avgR = (Color.red(top) + Color.red(bot) + Color.red(left) + Color.red(right)) * 0.25f
                val avgG = (Color.green(top) + Color.green(bot) + Color.green(left) + Color.green(right)) * 0.25f
                val avgB = (Color.blue(top) + Color.blue(bot) + Color.blue(left) + Color.blue(right)) * 0.25f

                val rOut = (rC + (rC - avgR) * amount * 2.2f).roundToInt().coerceIn(0, 255)
                val gOut = (gC + (gC - avgG) * amount * 2.2f).roundToInt().coerceIn(0, 255)
                val bOut = (bC + (bC - avgB) * amount * 2.2f).roundToInt().coerceIn(0, 255)
                dst[idx] = Color.argb(Color.alpha(c), rOut, gOut, bOut)
            }
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(dst, 0, w, 0, 0, w, h)
        }
    }

    private fun applyPerimeterWhiteStudioBackdrop(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val total = w * h
        val pixels = IntArray(total)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        // Estimate background RGB from the 4 corners & perimeter midpoints
        val sampleCoords = listOf(
            2 to 2, (w - 3).coerceAtLeast(0) to 2,
            2 to (h - 3).coerceAtLeast(0), (w - 3).coerceAtLeast(0) to (h - 3).coerceAtLeast(0),
            w / 2 to 2, w / 2 to (h - 3).coerceAtLeast(0),
            2 to h / 2, (w - 3).coerceAtLeast(0) to h / 2
        )
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var validSamples = 0
        for ((sx, sy) in sampleCoords) {
            val c = pixels[sy * w + sx]
            sumR += Color.red(c)
            sumG += Color.green(c)
            sumB += Color.blue(c)
            validSamples++
        }
        val bgR = (sumR / validSamples).toInt()
        val bgG = (sumG / validSamples).toInt()
        val bgB = (sumB / validSamples).toInt()

        // Edge-connected BFS flood fill so white/silver logos inside the part stay untouched
        val isBg = BooleanArray(total)
        val visited = BooleanArray(total)
        val queue = IntArray(total)
        var qHead = 0
        var qTail = 0

        fun colorDistToRef(c: Int, refR: Int, refG: Int, refB: Int): Float {
            val dr = (Color.red(c) - refR).toFloat()
            val dg = (Color.green(c) - refG).toFloat()
            val db = (Color.blue(c) - refB).toFloat()
            return sqrt(dr * dr + dg * dg + db * db)
        }

        fun tryEnqueueBorder(idx: Int) {
            if (visited[idx]) return
            visited[idx] = true
            val c = pixels[idx]
            val isAlreadyVeryBright = Color.red(c) > 228 && Color.green(c) > 228 && Color.blue(c) > 228
            if (isAlreadyVeryBright || colorDistToRef(c, bgR, bgG, bgB) <= 58f) {
                isBg[idx] = true
                queue[qTail++] = idx
            }
        }

        for (x in 0 until w) {
            tryEnqueueBorder(x)
            tryEnqueueBorder((h - 1) * w + x)
        }
        for (y in 0 until h) {
            tryEnqueueBorder(y * w)
            tryEnqueueBorder(y * w + (w - 1))
        }

        while (qHead < qTail) {
            val curr = queue[qHead++]
            val cx = curr % w
            val cy = curr / w
            val cCurr = pixels[curr]
            val currR = Color.red(cCurr)
            val currG = Color.green(cCurr)
            val currB = Color.blue(cCurr)

            fun checkNeighbor(nIdx: Int) {
                if (visited[nIdx]) return
                visited[nIdx] = true
                val nc = pixels[nIdx]
                val distGlobal = colorDistToRef(nc, bgR, bgG, bgB)
                val distLocal = colorDistToRef(nc, currR, currG, currB)
                val isBrightNeutral = Color.red(nc) > 222 && Color.green(nc) > 222 && Color.blue(nc) > 222 &&
                    max(Color.red(nc), max(Color.green(nc), Color.blue(nc))) -
                    min(Color.red(nc), min(Color.green(nc), Color.blue(nc))) < 22
                if ((distGlobal <= 56f && distLocal <= 24f) || isBrightNeutral) {
                    isBg[nIdx] = true
                    queue[qTail++] = nIdx
                }
            }

            if (cx > 0) checkNeighbor(curr - 1)
            if (cx < w - 1) checkNeighbor(curr + 1)
            if (cy > 0) checkNeighbor(curr - w)
            if (cy < h - 1) checkNeighbor(curr + w)
        }

        // Only replace background if flood fill reached a meaningful outer border (not a tight close-up)
        val bgRatio = qTail.toFloat() / total.toFloat()
        if (bgRatio > 0.04f && bgRatio < 0.94f) {
            for (idx in pixels.indices) {
                if (isBg[idx]) {
                    pixels[idx] = Color.WHITE
                } else {
                    // Feather 1-pixel edge boundary softly toward pure white
                    val x = idx % w
                    val y = idx / w
                    val touchesBg = (x > 0 && isBg[idx - 1]) ||
                        (x < w - 1 && isBg[idx + 1]) ||
                        (y > 0 && isBg[idx - w]) ||
                        (y < h - 1 && isBg[idx + w])
                    if (touchesBg) {
                        val c = pixels[idx]
                        val r = ((Color.red(c) * 3 + 255) / 4).coerceIn(0, 255)
                        val g = ((Color.green(c) * 3 + 255) / 4).coerceIn(0, 255)
                        val b = ((Color.blue(c) * 3 + 255) / 4).coerceIn(0, 255)
                        pixels[idx] = Color.argb(255, r, g, b)
                    }
                }
            }
        }

        // Compose onto a pure white #FFFFFF studio canvas with 5% breathing margin
        val cutout = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
        val outSize = max(w, h)
        val studio = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(studio)
        canvas.drawColor(Color.WHITE)

        val padding = outSize * 0.05f
        val avail = outSize - padding * 2f
        val drawScale = minOf(avail / w.toFloat(), avail / h.toFloat())
        val drawW = w * drawScale
        val drawH = h * drawScale
        val left = (outSize - drawW) / 2f
        val top = (outSize - drawH) / 2f

        val destRect = android.graphics.RectF(left, top, left + drawW, top + drawH)
        canvas.drawBitmap(cutout, null, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
        cutout.recycle()
        return studio
    }
}
