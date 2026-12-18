package com.example.data.share

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.model.Product
import com.example.data.model.ProductPhoto
import com.example.data.model.SaleChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs

object ShareListingHelper {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun formatUsd(amount: Double): String {
        val normalized = if (abs(amount) < 0.005) 0.0 else amount
        return if (normalized < 0.0) {
            String.format(Locale.US, "-$%.2f", abs(normalized))
        } else {
            String.format(Locale.US, "$%.2f", normalized)
        }
    }

    fun formatSignedUsd(amount: Double): String {
        val normalized = if (abs(amount) < 0.005) 0.0 else amount
        return if (normalized < 0.0) {
            formatUsd(normalized)
        } else {
            "+${formatUsd(normalized)}"
        }
    }

    fun readClipboardText(context: Context): String? = runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return@runCatching null
        val clip = clipboard.primaryClip ?: return@runCatching null
        if (clip.itemCount <= 0) return@runCatching null
        clip.getItemAt(0)?.coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    }.getOrNull()

    fun buildCustomerShareText(product: Product, includeLinks: Boolean = false): String {
        val sb = StringBuilder()
        sb.append("*").append(product.title.trim()).append("*\n")
        sb.append("Precio: ").append(formatUsd(product.salePriceUsd)).append(" USD")
        if (product.vehicleCompatibility.isNotBlank()) {
            sb.append("\nAplica para: ").append(product.vehicleCompatibility.trim())
        }
        if (includeLinks) {
            if (!product.mlUrl.isNullOrBlank()) {
                sb.append("\n\nMercado Libre: ").append(product.mlUrl)
            }
            if (!product.fbUrl.isNullOrBlank()) {
                sb.append("\nFacebook Marketplace: ").append(product.fbUrl)
            }
        }
        return sb.toString().trim()
    }

    fun copyListingToClipboard(context: Context, product: Product, includeLinks: Boolean = false) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = buildCustomerShareText(product, includeLinks)
        clipboard.setPrimaryClip(ClipData.newPlainText(product.title, text))
    }

    data class ReceiptLineItem(
        val title: String,
        val quantity: Int,
        val unitPriceUsd: Double
    )

    fun normalizeWhatsAppPhone(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        if (digits.length < 7) return ""
        return when {
            digits.length == 11 && digits.startsWith("0") -> "58${digits.drop(1)}"
            digits.length == 10 && (digits.startsWith("412") || digits.startsWith("414") ||
                digits.startsWith("424") || digits.startsWith("416") || digits.startsWith("426")) -> "58$digits"
            else -> digits
        }
    }

    fun buildWhatsAppReceiptText(
        items: List<ReceiptLineItem>,
        channel: SaleChannel,
        customerName: String?,
        customerPhone: String?,
        note: String?,
        dateTimeText: String? = null,
        paymentMethod: String? = null,
        paymentInfoText: String? = null,
        shippingCarrier: String? = null,
        shippingDestination: String? = null,
        customerIdNumber: String? = null,
        trackingNumber: String? = null,
        isPendingShipment: Boolean = false,
        companyName: String? = null,
        paidAmountUsd: Double? = null,
        bsRateLabel: String? = null,
        bsRateValue: Double? = null
    ): String {
        val formattedDate = dateTimeText ?: SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("America/Caracas")
        }.format(Date())
        val total = items.sumOf { it.unitPriceUsd * it.quantity }
        val cleanPaid = paidAmountUsd?.takeIf { it > 0.005 && it < total - 0.005 }
        val remainingUsd = if (cleanPaid != null) (total - cleanPaid).coerceAtLeast(0.0) else total
        val validRate = bsRateValue?.takeIf { !it.isNaN() && it > 0.0 }
        val headerTitle = companyName?.trim()?.takeIf { it.isNotEmpty() } ?: "OneStock"
        val sb = StringBuilder()
        sb.append("*RECIBO DE COMPRA · ").append(headerTitle).append("*\n")
        sb.append("Fecha: ").append(formattedDate).append('\n')
        if (!customerName.isNullOrBlank()) {
            sb.append("Cliente: ").append(customerName.trim()).append('\n')
        }
        if (!customerIdNumber.isNullOrBlank()) {
            sb.append("C.I./RIF: ").append(customerIdNumber.trim()).append('\n')
        }
        if (!customerPhone.isNullOrBlank()) {
            sb.append("Teléfono: ").append(customerPhone.trim()).append('\n')
        }
        sb.append("Canal: ").append(channel.label).append('\n')
        if (!paymentMethod.isNullOrBlank()) {
            sb.append("Método de pago: ").append(paymentMethod.trim()).append('\n')
        }
        sb.append("------------------------\n")
        for (item in items) {
            val lineTotal = item.unitPriceUsd * item.quantity
            sb.append("• ").append(item.quantity).append("x ")
                .append(item.title.trim())
                .append(" — ").append(formatUsd(lineTotal))
            if (item.quantity > 1) {
                sb.append(" (").append(formatUsd(item.unitPriceUsd)).append(" c/u)")
            }
            sb.append('\n')
        }
        sb.append("------------------------\n")
        sb.append("*Total: ").append(formatUsd(total)).append(" USD*\n")
        if (cleanPaid != null) {
            sb.append("Abonado: ").append(formatUsd(cleanPaid)).append(" USD\n")
            sb.append("*Saldo pendiente: ").append(formatUsd(remainingUsd)).append(" USD*\n")
        }
        if (validRate != null) {
            val label = bsRateLabel?.trim()?.takeIf { it.isNotEmpty() } ?: "Bolívares"
            val bsAmount = com.example.data.currency.VenezuelaExchangeRateService.formatBs(remainingUsd * validRate)
            val rateText = com.example.data.currency.VenezuelaExchangeRateService.formatRate(validRate)
            val amountLabel = if (cleanPaid != null) "Monto a pagar pendiente (Bs.)" else "Total a pagar (Bs.)"
            sb.append("*").append(amountLabel).append(": ").append(bsAmount).append("*\n")
            sb.append("Tasa ").append(label).append(": ").append(rateText).append('\n')
        }
        val hasShippingInfo = isPendingShipment ||
            !shippingCarrier.isNullOrBlank() ||
            !shippingDestination.isNullOrBlank() ||
            !trackingNumber.isNullOrBlank()
        if (hasShippingInfo) {
            sb.append("\n*Datos de envío:*\n")
            if (!shippingCarrier.isNullOrBlank()) {
                sb.append("• Agencia: ").append(shippingCarrier.trim()).append('\n')
            }
            if (!shippingDestination.isNullOrBlank()) {
                val destLabel = if (shippingCarrier.equals("Entrega personal", ignoreCase = true)) {
                    "Dirección"
                } else {
                    "Sucursal / Destino"
                }
                sb.append("• ").append(destLabel).append(": ").append(shippingDestination.trim()).append('\n')
            }
            if (!trackingNumber.isNullOrBlank()) {
                sb.append("• Guía: ").append(trackingNumber.trim()).append('\n')
            }
        }
        if (!paymentInfoText.isNullOrBlank()) {
            sb.append("\n*Datos de pago:*\n")
            sb.append(paymentInfoText.trim()).append('\n')
        }
        if (!note.isNullOrBlank()) {
            sb.append("Nota: ").append(note.trim()).append('\n')
        }
        sb.append("¡Gracias por su compra!")
        return sb.toString().trim()
    }

    fun shareReceiptViaWhatsApp(
        context: Context,
        rawPhone: String,
        receiptText: String
    ): Result<Unit> = try {
        val digits = normalizeWhatsAppPhone(rawPhone)
        if (digits.isNotEmpty()) {
            val waUri = Uri.parse("https://wa.me/$digits?text=${Uri.encode(receiptText)}")
            val viewIntent = Intent(Intent.ACTION_VIEW, waUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(viewIntent)
                Result.success(Unit)
            } catch (_: Exception) {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, receiptText)
                }
                context.startActivity(
                    Intent.createChooser(shareIntent, "Enviar recibo por WhatsApp")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                Result.success(Unit)
            }
        } else {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, receiptText)
            }
            context.startActivity(
                Intent.createChooser(shareIntent, "Enviar recibo por WhatsApp")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            Result.success(Unit)
        }
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun openWhatsAppChat(
        context: Context,
        rawPhone: String,
        message: String = ""
    ): Result<Unit> = try {
        val digits = normalizeWhatsAppPhone(rawPhone)
        if (digits.isEmpty()) {
            Result.failure(IllegalArgumentException("Número de teléfono inválido."))
        } else {
            val trimmedMsg = message.trim()
            val url = if (trimmedMsg.isNotEmpty()) {
                "https://wa.me/$digits?text=${Uri.encode(trimmedMsg)}"
            } else {
                "https://wa.me/$digits"
            }
            val uri = Uri.parse(url)
            fun buildIntent(pkg: String?): Intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (pkg != null) setPackage(pkg)
            }
            try {
                context.startActivity(buildIntent("com.whatsapp"))
                Result.success(Unit)
            } catch (_: Exception) {
                try {
                    context.startActivity(buildIntent("com.whatsapp.w4b"))
                    Result.success(Unit)
                } catch (_: Exception) {
                    try {
                        context.startActivity(buildIntent(null))
                        Result.success(Unit)
                    } catch (e: Exception) {
                        if (trimmedMsg.isNotEmpty()) {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, trimmedMsg)
                            }
                            context.startActivity(
                                Intent.createChooser(shareIntent, "Enviar mensaje")
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                            Result.success(Unit)
                        } else {
                            Result.failure(e)
                        }
                    }
                }
            }
        }
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun createCameraCaptureUri(context: Context): Uri {
        val captureDir = File(context.cacheDir, "camera_captures").apply {
            if (!exists()) mkdirs()
        }
        val cutoff = System.currentTimeMillis() - 86_400_000L
        captureDir.listFiles()?.forEach { file ->
            if (file.lastModified() < cutoff) file.delete()
        }
        val photoFile = File(captureDir, "capture_${System.currentTimeMillis()}.jpg")
        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, photoFile)
    }

    suspend fun saveBitmapToCacheUri(
        context: Context,
        bitmap: Bitmap,
        prefix: String = "studio"
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val captureDir = File(context.cacheDir, "camera_captures").apply {
                if (!exists()) mkdirs()
            }
            val file = File(captureDir, "${prefix}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            val authority = "${context.packageName}.fileprovider"
            FileProvider.getUriForFile(context, authority, file)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveBase64ToCacheUri(
        context: Context,
        base64: String
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            if (bytes.isEmpty()) return@withContext null
            val captureDir = File(context.cacheDir, "camera_captures").apply {
                if (!exists()) mkdirs()
            }
            val file = File(captureDir, "local_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { it.write(bytes) }
            val authority = "${context.packageName}.fileprovider"
            FileProvider.getUriForFile(context, authority, file)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun cropIsolatedSquareProductToUri(
        context: Context,
        sourceBitmap: Bitmap,
        ymin: Int,
        xmin: Int,
        ymax: Int,
        xmax: Int,
        squareSizePx: Int = 800
    ): Uri? = withContext(Dispatchers.IO) {
        var region: Bitmap? = null
        var tight: Bitmap? = null
        var cleaned: Bitmap? = null
        var square: Bitmap? = null
        try {
            val cy1 = ymin.coerceIn(0, 999)
            val cx1 = xmin.coerceIn(0, 999)
            val cy2 = ymax.coerceIn(cy1 + 10, 1000)
            val cx2 = xmax.coerceIn(cx1 + 10, 1000)

            val w = sourceBitmap.width
            val h = sourceBitmap.height
            val left = (cx1 * w / 1000f).toInt().coerceIn(0, (w - 2).coerceAtLeast(0))
            val top = (cy1 * h / 1000f).toInt().coerceIn(0, (h - 2).coerceAtLeast(0))
            val right = (cx2 * w / 1000f).toInt().coerceIn(left + 1, w)
            val bottom = (cy2 * h / 1000f).toInt().coerceIn(top + 1, h)
            val cropW = (right - left).coerceAtLeast(1)
            val cropH = (bottom - top).coerceAtLeast(1)
            if (cropW < 40 || cropH < 40) return@withContext null

            region = Bitmap.createBitmap(sourceBitmap, left, top, cropW, cropH)
            val rw = region.width
            val rh = region.height
            val pixels = IntArray(rw * rh)
            region.getPixels(pixels, 0, rw, 0, 0, rw, rh)

            // Sample background brightness from corners of the detected region
            val cornerCoords = listOf(
                2 to 2, (rw - 3).coerceAtLeast(0) to 2,
                2 to (rh - 3).coerceAtLeast(0), (rw - 3).coerceAtLeast(0) to (rh - 3).coerceAtLeast(0)
            )
            var bgR = 0
            var bgG = 0
            var bgB = 0
            for ((sx, sy) in cornerCoords) {
                val c = pixels[sy * rw + sx]
                bgR += android.graphics.Color.red(c)
                bgG += android.graphics.Color.green(c)
                bgB += android.graphics.Color.blue(c)
            }
            bgR /= cornerCoords.size
            bgG /= cornerCoords.size
            bgB /= cornerCoords.size

            // Ignore outer 2px edge in case the box grazed a thin UI divider line
            val rimX = if (rw > 60) 3 else 0
            val rimY = if (rh > 60) 3 else 0
            val rowCounts = IntArray(rh)
            val colCounts = IntArray(rw)

            for (y in rimY until (rh - rimY)) {
                val rowOff = y * rw
                for (x in rimX until (rw - rimX)) {
                    val c = pixels[rowOff + x]
                    val r = android.graphics.Color.red(c)
                    val g = android.graphics.Color.green(c)
                    val b = android.graphics.Color.blue(c)
                    val maxCh = maxOf(r, maxOf(g, b))
                    val minCh = minOf(r, minOf(g, b))
                    val isNearWhiteNeutral = r > 236 && g > 236 && b > 236 && (maxCh - minCh) < 18
                    val dr = r - bgR
                    val dg = g - bgG
                    val db = b - bgB
                    val distSq = dr * dr + dg * dg + db * db
                    if (!isNearWhiteNeutral && distSq > 24 * 24) {
                        rowCounts[y]++
                        colCounts[x]++
                    }
                }
            }

            val minRowHits = (rw / 90).coerceAtLeast(2)
            val minColHits = (rh / 90).coerceAtLeast(2)
            var fgTop = rimY
            var fgBottom = rh - rimY - 1
            var fgLeft = rimX
            var fgRight = rw - rimX - 1

            while (fgTop < fgBottom && rowCounts[fgTop] < minRowHits) fgTop++
            while (fgBottom > fgTop && rowCounts[fgBottom] < minRowHits) fgBottom--
            while (fgLeft < fgRight && colCounts[fgLeft] < minColHits) fgLeft++
            while (fgRight > fgLeft && colCounts[fgRight] < minColHits) fgRight--

            val tightW = fgRight - fgLeft + 1
            val tightH = fgBottom - fgTop + 1
            val useTight = tightW >= 32 && tightH >= 32 &&
                tightW >= rw * 0.14f && tightH >= rh * 0.14f

            tight = if (useTight) {
                Bitmap.createBitmap(region, fgLeft, fgTop, tightW, tightH)
            } else {
                region.also { region = null }
            }

            // Whiten edge-connected light backdrop to pure #FFFFFF so page off-whites disappear cleanly
            val tw = tight.width
            val th = tight.height
            val tTotal = tw * th
            val tPixels = IntArray(tTotal)
            tight.getPixels(tPixels, 0, tw, 0, 0, tw, th)
            val visited = BooleanArray(tTotal)
            val isBg = BooleanArray(tTotal)
            val queue = IntArray(tTotal)
            var qHead = 0
            var qTail = 0

            fun isLightNeutralBackdrop(c: Int): Boolean {
                val r = android.graphics.Color.red(c)
                val g = android.graphics.Color.green(c)
                val b = android.graphics.Color.blue(c)
                val maxCh = maxOf(r, maxOf(g, b))
                val minCh = minOf(r, minOf(g, b))
                return r > 228 && g > 228 && b > 228 && (maxCh - minCh) < 20
            }

            fun enqueueIfBg(idx: Int) {
                if (visited[idx]) return
                visited[idx] = true
                if (isLightNeutralBackdrop(tPixels[idx])) {
                    isBg[idx] = true
                    queue[qTail++] = idx
                }
            }

            for (x in 0 until tw) {
                enqueueIfBg(x)
                enqueueIfBg((th - 1) * tw + x)
            }
            for (y in 0 until th) {
                enqueueIfBg(y * tw)
                enqueueIfBg(y * tw + (tw - 1))
            }
            while (qHead < qTail) {
                val curr = queue[qHead++]
                val cx = curr % tw
                val cy = curr / tw
                if (cx > 0) enqueueIfBg(curr - 1)
                if (cx < tw - 1) enqueueIfBg(curr + 1)
                if (cy > 0) enqueueIfBg(curr - tw)
                if (cy < th - 1) enqueueIfBg(curr + tw)
            }

            val bgFraction = qTail.toFloat() / tTotal.toFloat()
            if (bgFraction in 0.03f..0.95f) {
                for (i in tPixels.indices) {
                    if (isBg[i]) tPixels[i] = android.graphics.Color.WHITE
                }
            }

            cleaned = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888).apply {
                setPixels(tPixels, 0, tw, 0, 0, tw, th)
            }

            // Compose zoomed-in square #FFFFFF thumbnail (86% fill, 7% clean white breathing margin)
            square = Bitmap.createBitmap(squareSizePx, squareSizePx, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(square)
            canvas.drawColor(android.graphics.Color.WHITE)
            val margin = squareSizePx * 0.07f
            val avail = squareSizePx - margin * 2f
            val scale = minOf(avail / tw.toFloat(), avail / th.toFloat())
            val drawW = tw * scale
            val drawH = th * scale
            val drawLeft = (squareSizePx - drawW) / 2f
            val drawTop = (squareSizePx - drawH) / 2f
            val destRect = android.graphics.RectF(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH)
            canvas.drawBitmap(cleaned, null, destRect, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))

            saveBitmapToCacheUri(context, square, prefix = "ml_thumb_sq")
        } catch (_: Exception) {
            null
        } finally {
            region?.takeIf { it !== sourceBitmap }?.recycle()
            tight?.takeIf { it !== sourceBitmap }?.recycle()
            cleaned?.recycle()
            square?.recycle()
        }
    }

    suspend fun cropNormalizedBoxToUri(
        context: Context,
        sourceBitmap: Bitmap,
        ymin: Int,
        xmin: Int,
        ymax: Int,
        xmax: Int
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val cy1 = ymin.coerceIn(0, 999)
            val cx1 = xmin.coerceIn(0, 999)
            val cy2 = ymax.coerceIn(cy1 + 10, 1000)
            val cx2 = xmax.coerceIn(cx1 + 10, 1000)

            val w = sourceBitmap.width
            val h = sourceBitmap.height
            val left = (cx1 * w / 1000f).toInt().coerceIn(0, (w - 2).coerceAtLeast(0))
            val top = (cy1 * h / 1000f).toInt().coerceIn(0, (h - 2).coerceAtLeast(0))
            val right = (cx2 * w / 1000f).toInt().coerceIn(left + 1, w)
            val bottom = (cy2 * h / 1000f).toInt().coerceIn(top + 1, h)
            val cropW = (right - left).coerceAtLeast(1)
            val cropH = (bottom - top).coerceAtLeast(1)

            if (cropW < 40 || cropH < 40) return@withContext null

            val cropped = Bitmap.createBitmap(sourceBitmap, left, top, cropW, cropH)
            try {
                saveBitmapToCacheUri(context, cropped, prefix = "ml_crop")
            } finally {
                if (cropped !== sourceBitmap) cropped.recycle()
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun decodeUprightBitmapFromUri(
        context: Context,
        uri: Uri,
        maxSide: Int = 1280
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > maxSide * 2 || (bounds.outHeight / sampleSize) > maxSide * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                ?: return@withContext null

            val orientation = try {
                bytes.inputStream().use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }

            val rotationDegrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }

            val upright = if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                    .also { if (it !== rawBitmap) rawBitmap.recycle() }
            } else {
                rawBitmap
            }

            val ratio = minOf(
                maxSide.toFloat() / upright.width.toFloat(),
                maxSide.toFloat() / upright.height.toFloat(),
                1f
            )
            if (ratio < 1f) {
                val targetW = (upright.width * ratio).toInt().coerceAtLeast(1)
                val targetH = (upright.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(upright, targetW, targetH, true)
                    .also { if (it !== upright) upright.recycle() }
            } else {
                upright
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun compressUriToBase64(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val scaled = decodeUprightBitmapFromUri(context, uri, maxSide = 720)
                ?: return@withContext null

            var quality = 76
            var encodedBytes: ByteArray
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                encodedBytes = out.toByteArray()
                quality -= 12
            } while (encodedBytes.size > 110_000 && quality >= 35)

            scaled.recycle()

            Base64.encodeToString(encodedBytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64Bytes(base64: String): ByteArray? = try {
        Base64.decode(base64, Base64.DEFAULT)
    } catch (_: Exception) {
        null
    }

    suspend fun shareListingWithCustomer(
        context: Context,
        product: Product,
        localPhotos: List<ProductPhoto>,
        selectedRemoteUrls: List<String>,
        selectedLocalPhotoIds: List<String>,
        includeLinks: Boolean
    ): Result<Unit> {
        return try {
            val uris = withContext(Dispatchers.IO) {
                val shareDir = File(context.cacheDir, "shared_listings").apply {
                    if (!exists()) mkdirs()
                }
                // Clear stale shared images older than 2 hours
                val cutoff = System.currentTimeMillis() - 7_200_000L
                shareDir.listFiles()?.forEach { file ->
                    if (file.lastModified() < cutoff) file.delete()
                }

                val resultUris = ArrayList<Uri>()
                val authority = "${context.packageName}.fileprovider"

                // 1. Export selected remote photo URLs
                selectedRemoteUrls.forEachIndexed { idx, url ->
                    try {
                        val req = Request.Builder()
                            .url(url)
                            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36")
                            .header("Accept", "image/webp,image/apng,image/*,*/*;q=0.8")
                            .build()
                        httpClient.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) {
                                val bytes = resp.body?.bytes()
                                if (bytes != null && bytes.isNotEmpty()) {
                                    val file = File(shareDir, "repuesto_remote_${System.currentTimeMillis()}_$idx.jpg")
                                    FileOutputStream(file).use { it.write(bytes) }
                                    resultUris.add(FileProvider.getUriForFile(context, authority, file))
                                }
                            }
                        }
                    } catch (_: Exception) {
                        // Continue with remaining photos
                    }
                }

                // 2. Export selected local Base64 photos
                localPhotos.filter { it.id in selectedLocalPhotoIds }.forEachIndexed { idx, photo ->
                    val bytes = decodeBase64Bytes(photo.imageBase64)
                    if (bytes != null && bytes.isNotEmpty()) {
                        val file = File(shareDir, "repuesto_local_${System.currentTimeMillis()}_$idx.jpg")
                        FileOutputStream(file).use { it.write(bytes) }
                        resultUris.add(FileProvider.getUriForFile(context, authority, file))
                    }
                }
                resultUris
            }

            val shareText = buildCustomerShareText(product, includeLinks)
            val sharedClipData = if (uris.isNotEmpty()) {
                ClipData.newUri(context.contentResolver, product.title, uris.first()).apply {
                    for (i in 1 until uris.size) {
                        addItem(ClipData.Item(uris[i]))
                    }
                }
            } else {
                null
            }

            val intent = when {
                uris.size > 1 -> Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "image/jpeg"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    putExtra(Intent.EXTRA_TEXT, shareText)
                    putExtra(Intent.EXTRA_SUBJECT, product.title)
                    clipData = sharedClipData
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                uris.size == 1 -> Intent(Intent.ACTION_SEND).apply {
                    type = "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                    putExtra(Intent.EXTRA_TEXT, shareText)
                    putExtra(Intent.EXTRA_SUBJECT, product.title)
                    clipData = sharedClipData
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                else -> Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                    putExtra(Intent.EXTRA_SUBJECT, product.title)
                }
            }

            val chooser = Intent.createChooser(intent, "Enviar repuesto al cliente").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (uris.isNotEmpty()) {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
