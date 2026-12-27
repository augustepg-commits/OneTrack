package com.example.data.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.StyleSpan
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.BusinessProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer
import kotlin.math.roundToInt

data class ShipmentReceiptInput(
    val dateText: String,
    val customerName: String?,
    val customerPhone: String?,
    val channelLabel: String,
    val note: String?,
    val items: List<BusinessDocumentLineItem>,
    val totalUsd: Double,
    val shippingCarrier: String? = null,
    val trackingNumber: String? = null,
    val isShipped: Boolean = true,
    val paymentMethod: String? = null,
    val paidAmountUsd: Double? = null,
    val bsRateLabel: String? = null,
    val bsRateValue: Double? = null
)

object ShipmentReceiptGenerator {

    private const val COMPANY_NAME = "Mi Negocio"
    private const val COMPANY_RIF = ""
    private const val DOCUMENT_TITLE = "Recibo de envío"
    private const val PURCHASE_TITLE = "Recibo de compra"
    private const val DISPATCH_GREETING =
        "Estimado cliente, le informamos que su pedido ha sido enviado. A continuación el detalle de su compra:"
    private const val PURCHASE_GREETING =
        "Estimado cliente, le compartimos el detalle de su compra:"
    private const val THANK_YOU_NOTE =
        "¡Gracias por su compra! Adjuntamos la foto del comprobante de su envío."
    private const val THANK_YOU_SIMPLE_NOTE =
        "¡Muchas gracias por su compra!"

    private const val LOGICAL_WIDTH = 595f
    private const val MIN_LOGICAL_HEIGHT = 842f
    private const val TARGET_WIDTH_PX = 1080
    private const val MAX_HEIGHT_PX = 4096
    private const val CONTENT_LEFT = 60f
    private const val CONTENT_RIGHT = 535f
    private const val TABLE_WIDTH = CONTENT_RIGHT - CONTENT_LEFT
    private const val COL_DESC_WIDTH = 215f
    private const val COL_QTY_WIDTH = 63f
    private const val COL_PRICE_WIDTH = 107f
    private const val COL_TOTAL_WIDTH = TABLE_WIDTH - COL_DESC_WIDTH - COL_QTY_WIDTH - COL_PRICE_WIDTH
    private const val TABLE_HEADER_HEIGHT = 38f
    private const val MIN_ROW_HEIGHT = 31f
    private const val MIN_VISUAL_ROWS = 3

    private const val COLOR_ORANGE = 0xFFF4420F.toInt()
    private const val COLOR_SLATE = 0xFF4D5C79.toInt()
    private const val COLOR_ZEBRA = 0xFFDDE2EB.toInt()
    private const val COLOR_GRAY_TOP = 0xFFC9C9C9.toInt()
    private const val COLOR_GRAY_BOTTOM = 0xFFA6A6A6.toInt()
    private const val COLOR_CHARCOAL = 0xFF4D5055.toInt()
    private const val COLOR_NAVY = 0xFF051838.toInt()
    private const val COLOR_INK = 0xFF111827.toInt()
    private const val COLOR_DIVIDER_BODY = 0xFFC3CCD9.toInt()
    private const val COLOR_DIVIDER_HEADER = 0x88FFFFFF.toInt()
    private const val COLOR_LOGO_FALLBACK = 0xFF1E1E1E.toInt()
    private const val COLOR_BADGE_BG = 0xFFDCFCE7.toInt()
    private const val COLOR_BADGE_BORDER = 0xFF16A34A.toInt()
    private const val COLOR_BADGE_TEXT = 0xFF166534.toInt()

    fun buildWhatsAppDispatchMessage(
        customerName: String?,
        totalUsd: Double,
        itemCount: Int,
        shippingCarrier: String? = null,
        trackingNumber: String? = null,
        isShipped: Boolean = true,
        hasProof: Boolean = true,
        profile: BusinessProfile = BusinessProfile.DEFAULT,
        paymentMethod: String? = null,
        includePaymentInfo: Boolean = !isShipped,
        bsRateLabel: String? = null,
        bsRateValue: Double? = null
    ): String {
        val cleanName = customerName?.trim().orEmpty()
        val greeting = if (cleanName.isNotEmpty()) "¡Hola $cleanName!" else "¡Hola!"
        val count = itemCount.coerceAtLeast(1)
        val itemsLabel = if (count == 1) "1 unidad" else "$count unidades"
        val totalStr = BusinessDocumentPdfGenerator.formatDocumentAmount(totalUsd)
        val validRate = bsRateValue?.takeIf { !it.isNaN() && it > 0.0 }
        val bsLine = validRate?.let { rate ->
            val label = bsRateLabel?.trim()?.takeIf { it.isNotEmpty() } ?: "Bolívares"
            val amountBs = com.example.data.currency.VenezuelaExchangeRateService.formatBs(totalUsd.coerceAtLeast(0.0) * rate)
            val rateStr = com.example.data.currency.VenezuelaExchangeRateService.formatRate(rate)
            "Monto en Bs. ($label · $rateStr): *$amountBs*\n"
        }
        val companyName = profile.displayCompanyName
        val cleanCarrier = shippingCarrier?.trim().orEmpty()
        val cleanTracking = trackingNumber?.trim().orEmpty()
        return buildString {
            append(greeting).append('\n')
            if (isShipped) {
                append("Tu pedido de *").append(companyName).append("* (")
                append(itemsLabel).append(" · *Total: ").append(totalStr).append("*) ya fue enviado.\n")
                if (bsLine != null) append(bsLine)
                if (cleanCarrier.isNotEmpty()) {
                    append("Agencia: *").append(cleanCarrier).append("*\n")
                }
                if (cleanTracking.isNotEmpty()) {
                    append("Guía: *").append(cleanTracking).append("*\n")
                }
                if (hasProof) {
                    append("Te compartimos tu recibo de envío junto con el comprobante.\n")
                } else {
                    append("Te compartimos tu recibo de envío.\n")
                }
            } else {
                append("Te compartimos el recibo de tu pedido en *").append(companyName).append("* (")
                append(itemsLabel).append(" · *Total: ").append(totalStr).append("*).\n")
                if (bsLine != null) append(bsLine)
                if (cleanCarrier.isNotEmpty()) {
                    append("Agencia: *").append(cleanCarrier).append("*\n")
                }
                if (cleanTracking.isNotEmpty()) {
                    append("Guía: *").append(cleanTracking).append("*\n")
                }
            }
            if (includePaymentInfo) {
                val paymentBlock = profile.formatPaymentInfoForMessage(paymentMethod)
                if (paymentBlock.isNotEmpty()) {
                    append("\n*Datos de pago:*\n").append(paymentBlock).append('\n')
                }
            }
            append("¡Muchas gracias por tu compra!")
        }
    }

    suspend fun compressImageUriToBase64(
        context: Context,
        uri: Uri,
        maxSide: Int = 1080,
        maxBase64Chars: Int = 260_000
    ): String? = withContext(Dispatchers.IO) {
        var decoded: Bitmap? = null
        var working: Bitmap? = null
        try {
            val base = ShareListingHelper.decodeUprightBitmapFromUri(context, uri, maxSide = maxSide)
                ?: return@withContext null
            decoded = base
            val targetMaxBytes = (maxBase64Chars * 3) / 4
            var current: Bitmap = base
            working = current
            var encoded = ByteArray(0)
            var scaleStep = 0
            while (scaleStep < 3) {
                var quality = 82
                do {
                    val out = ByteArrayOutputStream()
                    current.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    encoded = out.toByteArray()
                    quality -= 12
                } while (encoded.size > targetMaxBytes && quality >= 34)
                if (encoded.size <= targetMaxBytes) break
                val nextW = (current.width * 0.72f).roundToInt().coerceAtLeast(160)
                val nextH = (current.height * 0.72f).roundToInt().coerceAtLeast(160)
                val resized = Bitmap.createScaledBitmap(current, nextW, nextH, true)
                if (current !== base && current !== resized) current.recycle()
                current = resized
                working = resized
                scaleStep++
            }
            if (encoded.isEmpty()) return@withContext null
            val b64 = Base64.encodeToString(encoded, Base64.NO_WRAP)
            if (b64.length <= maxBase64Chars) b64 else null
        } catch (_: Exception) {
            null
        } finally {
            val w = working
            if (w != null && w !== decoded && !w.isRecycled) w.recycle()
            val d = decoded
            if (d != null && !d.isRecycled) d.recycle()
        }
    }

    suspend fun generateReceiptJpgUri(
        context: Context,
        input: ShipmentReceiptInput,
        profile: BusinessProfile = BusinessProfile.DEFAULT
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val logoBitmap = BusinessDocumentPdfGenerator.decodeLogoBitmap(context, profile)
        var outputBitmap: Bitmap? = null
        try {
            outputBitmap = renderReceiptBitmap(context, input, logoBitmap, profile)
            val outDir = prepareShareDir(context)
            val safeName = buildSafeReceiptFileName(input.customerName)
            val outFile = File(outDir, safeName)
            FileOutputStream(outFile).use { stream ->
                outputBitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)
            }
            val authority = "${context.packageName}.fileprovider"
            Result.success(FileProvider.getUriForFile(context, authority, outFile))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            outputBitmap?.recycle()
            logoBitmap?.recycle()
        }
    }

    suspend fun shareReceiptAndProofViaWhatsApp(
        context: Context,
        input: ShipmentReceiptInput,
        proofPhotoUri: Uri,
        rawPhone: String?,
        profile: BusinessProfile = BusinessProfile.DEFAULT
    ): Result<Unit> {
        val receiptUri = generateReceiptJpgUri(context, input, profile).getOrElse {
            return Result.failure(it)
        }
        val proofUri = normalizeProofPhotoToShareUri(context, proofPhotoUri).getOrElse {
            return Result.failure(it)
        }
        val totalUnits = input.items.sumOf { it.quantity }.coerceAtLeast(1)
        val caption = buildWhatsAppDispatchMessage(
            customerName = input.customerName,
            totalUsd = input.totalUsd,
            itemCount = totalUnits,
            shippingCarrier = input.shippingCarrier,
            trackingNumber = input.trackingNumber,
            isShipped = input.isShipped,
            hasProof = true,
            profile = profile
        )
        return launchReceiptShare(
            context = context,
            uris = arrayListOf(receiptUri, proofUri),
            title = if (input.isShipped) DOCUMENT_TITLE else PURCHASE_TITLE,
            caption = caption,
            rawPhone = rawPhone,
            profile = profile
        )
    }

    suspend fun shareReceiptAndOptionalProofBase64(
        context: Context,
        input: ShipmentReceiptInput,
        proofBase64: String?,
        rawPhone: String?,
        profile: BusinessProfile = BusinessProfile.DEFAULT
    ): Result<Unit> {
        val receiptUri = generateReceiptJpgUri(context, input, profile).getOrElse {
            return Result.failure(it)
        }
        val proofUri = if (!proofBase64.isNullOrBlank()) {
            writeProofBase64ToShareUri(context, proofBase64)
        } else {
            null
        }
        val uris = arrayListOf(receiptUri).apply {
            if (proofUri != null) add(proofUri)
        }
        val totalUnits = input.items.sumOf { it.quantity }.coerceAtLeast(1)
        val caption = buildWhatsAppDispatchMessage(
            customerName = input.customerName,
            totalUsd = input.totalUsd,
            itemCount = totalUnits,
            shippingCarrier = input.shippingCarrier,
            trackingNumber = input.trackingNumber,
            isShipped = input.isShipped,
            hasProof = proofUri != null,
            profile = profile
        )
        return launchReceiptShare(
            context = context,
            uris = uris,
            title = if (input.isShipped) DOCUMENT_TITLE else PURCHASE_TITLE,
            caption = caption,
            rawPhone = rawPhone,
            profile = profile
        )
    }

    suspend fun shareProofBase64ViaWhatsApp(
        context: Context,
        proofBase64: String,
        caption: String,
        rawPhone: String?,
        profile: BusinessProfile = BusinessProfile.DEFAULT
    ): Result<Unit> {
        val proofUri = writeProofBase64ToShareUri(context, proofBase64)
            ?: return Result.failure(IllegalStateException("No se pudo preparar el comprobante."))
        return launchReceiptShare(
            context = context,
            uris = arrayListOf(proofUri),
            title = "Comprobante de envío",
            caption = caption,
            rawPhone = rawPhone,
            profile = profile
        )
    }

    private suspend fun writeProofBase64ToShareUri(context: Context, base64: String): Uri? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bytes = ShareListingHelper.decodeBase64Bytes(base64)
                if (bytes == null || bytes.isEmpty()) return@runCatching null
                val outDir = prepareShareDir(context)
                val file = File(outDir, "proof_envio_${System.currentTimeMillis()}.jpg")
                FileOutputStream(file).use { it.write(bytes) }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }.getOrNull()
        }

    private fun launchReceiptShare(
        context: Context,
        uris: ArrayList<Uri>,
        title: String,
        caption: String,
        rawPhone: String?,
        profile: BusinessProfile
    ): Result<Unit> {
        val companyName = profile.displayCompanyName
        val sharedClip = ClipData.newUri(context.contentResolver, title, uris.first()).apply {
            for (i in 1 until uris.size) {
                addItem(ClipData.Item(uris[i]))
            }
        }
        val digits = ShareListingHelper.normalizeWhatsAppPhone(rawPhone.orEmpty())

        fun buildIntent(targetPackage: String?): Intent {
            val action = if (uris.size > 1) Intent.ACTION_SEND_MULTIPLE else Intent.ACTION_SEND
            return Intent(action).apply {
                type = "image/jpeg"
                if (uris.size > 1) {
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                } else {
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                }
                putExtra(Intent.EXTRA_TEXT, caption)
                putExtra(Intent.EXTRA_SUBJECT, "$title - $companyName")
                clipData = sharedClip
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (targetPackage != null) {
                    setPackage(targetPackage)
                    if (digits.isNotEmpty()) {
                        putExtra("jid", "$digits@s.whatsapp.net")
                    }
                }
            }
        }

        return try {
            try {
                context.startActivity(buildIntent("com.whatsapp"))
                Result.success(Unit)
            } catch (_: Exception) {
                try {
                    context.startActivity(buildIntent("com.whatsapp.w4b"))
                    Result.success(Unit)
                } catch (_: Exception) {
                    val chooser = Intent.createChooser(
                        buildIntent(null),
                        "Compartir $title"
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(chooser)
                    Result.success(Unit)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun normalizeProofPhotoToShareUri(
        context: Context,
        sourceUri: Uri
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var bitmap: Bitmap? = null
        try {
            bitmap = ShareListingHelper.decodeUprightBitmapFromUri(context, sourceUri, maxSide = 1600)
                ?: return@withContext Result.failure(
                    IllegalStateException("No se pudo leer la foto del comprobante.")
                )
            val outDir = prepareShareDir(context)
            val file = File(outDir, "proof_envio_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)
            }
            val authority = "${context.packageName}.fileprovider"
            Result.success(FileProvider.getUriForFile(context, authority, file))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            bitmap?.recycle()
        }
    }

    private fun prepareShareDir(context: Context): File {
        val outDir = File(context.cacheDir, "shared_listings").apply {
            if (!exists()) mkdirs()
        }
        val cutoff = System.currentTimeMillis() - 86_400_000L
        outDir.listFiles()?.forEach { file ->
            val isStaleReceipt = file.name.startsWith("Recibo_Envio_") ||
                file.name.startsWith("proof_envio_")
            if (isStaleReceipt && file.lastModified() < cutoff) {
                file.delete()
            }
        }
        return outDir
    }

    private fun buildSafeReceiptFileName(customerName: String?): String {
        val normalized = Normalizer.normalize(customerName.orEmpty().trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
            .take(32)
        val suffix = if (normalized.isNotEmpty()) "_$normalized" else ""
        return "Recibo_Envio${suffix}_${System.currentTimeMillis()}.jpg"
    }

    private class MeasuredRow(
        val item: BusinessDocumentLineItem?,
        val descLayout: StaticLayout?,
        val height: Float
    )

    private fun renderReceiptBitmap(
        context: Context,
        input: ShipmentReceiptInput,
        logoBitmap: Bitmap?,
        profile: BusinessProfile
    ): Bitmap {
        val regular = runCatching {
            ResourcesCompat.getFont(context, R.font.instrument_sans)
        }.getOrNull() ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        val bold = runCatching {
            ResourcesCompat.getFont(context, R.font.instrument_sans_bold)
        }.getOrNull() ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

        val detailPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 11f
            typeface = regular
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 10.5f
            typeface = regular
        }

        val detailEntries = buildList {
            val name = input.customerName?.trim().orEmpty()
            val phone = input.customerPhone?.trim().orEmpty()
            val carrier = input.shippingCarrier?.trim().orEmpty()
            val tracking = input.trackingNumber?.trim().orEmpty()
            val payMethod = input.paymentMethod?.trim().orEmpty()
            val note = input.note?.trim().orEmpty()
            add("Cliente: " to name.ifEmpty { "Cliente" })
            if (phone.isNotEmpty()) add("Teléfono: " to phone)
            if (input.channelLabel.isNotBlank()) add("Canal: " to input.channelLabel.trim())
            if (carrier.isNotEmpty()) add("Agencia: " to carrier)
            if (tracking.isNotEmpty()) add("Guía: " to tracking)
            if (payMethod.isNotEmpty()) add("Método de pago: " to payMethod)
            val paid = input.paidAmountUsd
            if (paid != null && paid > 0.005 && paid < input.totalUsd - 0.005) {
                val paidStr = BusinessDocumentPdfGenerator.formatDocumentAmount(paid)
                val remStr = BusinessDocumentPdfGenerator.formatDocumentAmount(input.totalUsd - paid)
                add("Abonado: " to "$paidStr (Resta $remStr)")
            }
            if (note.isNotEmpty()) add("Nota: " to note)
        }
        val detailLayouts = detailEntries.map { (label, value) ->
            val styled = SpannableStringBuilder().apply {
                append(label)
                setSpan(StyleSpan(Typeface.BOLD), 0, label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                append(value)
            }
            staticLayout(styled, detailPaint, TABLE_WIDTH.toInt())
        }
        val greetingText = if (input.isShipped) DISPATCH_GREETING else PURCHASE_GREETING
        val thankYouText = if (input.isShipped) THANK_YOU_NOTE else THANK_YOU_SIMPLE_NOTE
        val greetingLayout = staticLayout(greetingText, bodyPaint, TABLE_WIDTH.toInt())
        val thankYouLayout = staticLayout(thankYouText, bodyPaint, 245)

        val descAvailWidth = (COL_DESC_WIDTH - 20f).toInt().coerceAtLeast(60)
        val rows = mutableListOf<MeasuredRow>()
        for (item in input.items) {
            val layout = staticLayout(item.description.trim(), bodyPaint, descAvailWidth)
            rows.add(MeasuredRow(item, layout, maxOf(MIN_ROW_HEIGHT, layout.height + 14f)))
        }
        while (rows.size < MIN_VISUAL_ROWS) {
            rows.add(MeasuredRow(null, null, MIN_ROW_HEIGHT))
        }

        var cursorY = 224f
        detailLayouts.forEach { cursorY += it.height + 5f }
        val greetingY = cursorY + 8f
        val tableStartY = greetingY + greetingLayout.height + 12f
        val tableBottomY = tableStartY + TABLE_HEADER_HEIGHT + rows.sumOf { it.height.toDouble() }.toFloat()
        val totalsStartY = tableBottomY + 20f
        val totalsBlockHeight = maxOf(68f, 20f + thankYouLayout.height)
        val logicalHeight = maxOf(MIN_LOGICAL_HEIGHT, totalsStartY + totalsBlockHeight + 215f)

        val desiredScale = TARGET_WIDTH_PX / LOGICAL_WIDTH
        val scale = if (logicalHeight * desiredScale > MAX_HEIGHT_PX) {
            MAX_HEIGHT_PX / logicalHeight
        } else {
            desiredScale
        }
        val bmpW = (LOGICAL_WIDTH * scale).roundToInt().coerceAtLeast(1)
        val bmpH = (logicalHeight * scale).roundToInt().coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        canvas.save()
        canvas.scale(scale, scale)

        drawTopWaves(canvas)
        drawLogo(canvas, logoBitmap)
        drawHeader(canvas, input, profile, detailLayouts, greetingLayout, greetingY, regular, bold)
        drawItemsTable(canvas, tableStartY, rows, regular)
        drawTotalsAndNote(canvas, totalsStartY, input.totalUsd, thankYouLayout, regular, bold)

        canvas.save()
        canvas.translate(0f, logicalHeight - MIN_LOGICAL_HEIGHT)
        drawBottomWaves(canvas)
        drawFooterContacts(canvas, regular, profile)
        canvas.restore()

        canvas.restore()
        return bitmap
    }

    private fun drawHeader(
        canvas: Canvas,
        input: ShipmentReceiptInput,
        profile: BusinessProfile,
        detailLayouts: List<StaticLayout>,
        greetingLayout: StaticLayout,
        greetingY: Float,
        regular: Typeface,
        bold: Typeface
    ) {
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 12f
            typeface = regular
            textAlign = Paint.Align.RIGHT
        }
        val cleanDate = input.dateText.trim().ifBlank {
            BusinessDocumentPdfGenerator.defaultDateText(city = profile.displayCity)
        }
        canvas.drawText(cleanDate, CONTENT_RIGHT + 12f, 105f, datePaint)

        val companyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 21f
            typeface = bold
            isFakeBoldText = true
        }
        canvas.drawText(profile.displayCompanyName, CONTENT_LEFT + 3f, 154f, companyPaint)

        val taxIdText = profile.taxId.trim()
        if (taxIdText.isNotEmpty()) {
            val rifPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INK
                textSize = 11.5f
                typeface = regular
            }
            canvas.drawText(taxIdText, CONTENT_LEFT + 3f, 177f, rifPaint)
        }

        val docTitle = if (input.isShipped) DOCUMENT_TITLE else PURCHASE_TITLE
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 22.5f
            typeface = bold
            isFakeBoldText = true
        }
        canvas.drawText(docTitle, CONTENT_LEFT + 1f, 204f, titlePaint)

        val badgeText = if (input.isShipped) "✓ ENVIADO" else "COMPROBANTE"
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (input.isShipped) COLOR_BADGE_TEXT else COLOR_NAVY
            textSize = 10f
            typeface = bold
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val badgeW = badgeTextPaint.measureText(badgeText) + 20f
        val badgeH = 22f
        val badgeLeft = (CONTENT_LEFT + titlePaint.measureText(docTitle) + 14f)
            .coerceAtMost(CONTENT_RIGHT - badgeW)
        val badgeTop = 185f
        val badgeRect = RectF(badgeLeft, badgeTop, badgeLeft + badgeW, badgeTop + badgeH)
        canvas.drawRoundRect(
            badgeRect,
            badgeH / 2f,
            badgeH / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (input.isShipped) COLOR_BADGE_BG else COLOR_ZEBRA
                style = Paint.Style.FILL
            }
        )
        canvas.drawRoundRect(
            badgeRect,
            badgeH / 2f,
            badgeH / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (input.isShipped) COLOR_BADGE_BORDER else COLOR_SLATE
                style = Paint.Style.STROKE
                strokeWidth = 1.1f
            }
        )
        val badgeBase = badgeRect.centerY() - (badgeTextPaint.descent() + badgeTextPaint.ascent()) / 2f
        canvas.drawText(badgeText, badgeRect.centerX(), badgeBase, badgeTextPaint)

        var y = 224f
        detailLayouts.forEach { layout ->
            canvas.save()
            canvas.translate(CONTENT_LEFT + 1f, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + 5f
        }

        canvas.save()
        canvas.translate(CONTENT_LEFT, greetingY)
        greetingLayout.draw(canvas)
        canvas.restore()
    }

    private fun drawItemsTable(
        canvas: Canvas,
        startY: Float,
        rows: List<MeasuredRow>,
        regular: Typeface
    ) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val xDesc = CONTENT_LEFT
        val xQty = xDesc + COL_DESC_WIDTH
        val xPrice = xQty + COL_QTY_WIDTH
        val xTotal = xPrice + COL_PRICE_WIDTH

        fill.color = COLOR_SLATE
        canvas.drawRect(xDesc, startY, CONTENT_RIGHT, startY + TABLE_HEADER_HEIGHT, fill)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10.5f
            typeface = regular
            textAlign = Paint.Align.LEFT
        }
        val hBase = startY + TABLE_HEADER_HEIGHT / 2f - (headerPaint.descent() + headerPaint.ascent()) / 2f
        canvas.drawText("Descripción", xDesc + 11f, hBase, headerPaint)
        headerPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("Cant.", xQty + COL_QTY_WIDTH / 2f, hBase, headerPaint)
        canvas.drawText("Precio c/u", xPrice + COL_PRICE_WIDTH / 2f, hBase, headerPaint)
        canvas.drawText("Total", xTotal + COL_TOTAL_WIDTH / 2f, hBase, headerPaint)

        divider.color = COLOR_DIVIDER_HEADER
        listOf(xQty, xPrice, xTotal).forEach { x ->
            canvas.drawLine(x, startY, x, startY + TABLE_HEADER_HEIGHT, divider)
        }

        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 10.5f
            typeface = regular
            textAlign = Paint.Align.CENTER
        }
        var y = startY + TABLE_HEADER_HEIGHT
        rows.forEachIndexed { idx, row ->
            fill.color = if (idx % 2 == 0) Color.WHITE else COLOR_ZEBRA
            canvas.drawRect(xDesc, y, CONTENT_RIGHT, y + row.height, fill)

            val item = row.item
            if (item != null) {
                row.descLayout?.let { layout ->
                    canvas.save()
                    canvas.translate(xDesc + 10f, y + (row.height - layout.height) / 2f)
                    layout.draw(canvas)
                    canvas.restore()
                }
                val base = y + row.height / 2f - (numPaint.descent() + numPaint.ascent()) / 2f
                canvas.drawText(item.quantity.toString(), xQty + COL_QTY_WIDTH / 2f, base, numPaint)
                canvas.drawText(
                    BusinessDocumentPdfGenerator.formatDocumentAmount(item.unitPriceUsd),
                    xPrice + COL_PRICE_WIDTH / 2f,
                    base,
                    numPaint
                )
                canvas.drawText(
                    BusinessDocumentPdfGenerator.formatDocumentAmount(item.lineTotalUsd),
                    xTotal + COL_TOTAL_WIDTH / 2f,
                    base,
                    numPaint
                )
            }
            divider.color = COLOR_DIVIDER_BODY
            listOf(xQty, xPrice, xTotal).forEach { x ->
                canvas.drawLine(x, y, x, y + row.height, divider)
            }
            y += row.height
        }
    }

    private fun drawTotalsAndNote(
        canvas: Canvas,
        startY: Float,
        totalUsd: Double,
        thankYouLayout: StaticLayout,
        regular: Typeface,
        bold: Typeface
    ) {
        val noteTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11.5f
            typeface = bold
            isFakeBoldText = true
        }
        canvas.drawText("Nota:", CONTENT_LEFT, startY + 18f, noteTitle)
        canvas.save()
        canvas.translate(CONTENT_LEFT, startY + 30f)
        thankYouLayout.draw(canvas)
        canvas.restore()

        val totalsLeft = 332f
        val valueRightX = CONTENT_RIGHT - 18f
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 10f
            typeface = bold
            isFakeBoldText = true
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 11f
            typeface = regular
            textAlign = Paint.Align.RIGHT
        }
        val formattedTotal = BusinessDocumentPdfGenerator.formatDocumentAmount(totalUsd)
        canvas.drawText("SUBTOTAL:", totalsLeft, startY + 10f, labelPaint)
        canvas.drawText(formattedTotal, valueRightX, startY + 10f, valuePaint)

        val barTop = startY + 26f
        val barH = 38f
        canvas.drawRect(
            totalsLeft,
            barTop,
            CONTENT_RIGHT,
            barTop + barH,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SLATE; style = Paint.Style.FILL }
        )
        val totalLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11.5f
            typeface = bold
            isFakeBoldText = true
        }
        val totalValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 12f
            typeface = bold
            isFakeBoldText = true
            textAlign = Paint.Align.RIGHT
        }
        val base = barTop + barH / 2f - (totalLabel.descent() + totalLabel.ascent()) / 2f
        canvas.drawText("TOTAL:", totalsLeft + 12f, base, totalLabel)
        canvas.drawText(formattedTotal, valueRightX, base, totalValue)
    }

    private fun drawTopWaves(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        paint.color = COLOR_GRAY_TOP
        canvas.drawPath(Path().apply {
            moveTo(210f, 0f); lineTo(LOGICAL_WIDTH, 0f); lineTo(LOGICAL_WIDTH, 40f)
            cubicTo(510f, 6f, 445f, 14f, 388f, 24f)
            cubicTo(320f, 34f, 265f, 16f, 210f, 0f); close()
        }, paint)
        paint.color = Color.BLACK
        canvas.drawPath(Path().apply {
            moveTo(0f, 0f); lineTo(316f, 0f)
            cubicTo(202f, 26f, 88f, 82f, 0f, 166f); close()
        }, paint)
        paint.color = COLOR_ORANGE
        canvas.drawPath(Path().apply {
            moveTo(0f, 0f); lineTo(286f, 0f)
            cubicTo(175f, 20f, 74f, 62f, 0f, 120f); close()
        }, paint)
        paint.color = COLOR_CHARCOAL
        canvas.drawPath(Path().apply {
            moveTo(0f, 0f); lineTo(298f, 0f)
            cubicTo(178f, 14f, 72f, 38f, 0f, 94f); close()
        }, paint)
    }

    private fun drawLogo(canvas: Canvas, logoBitmap: Bitmap?) {
        val box = RectF(190f, 52f, 296f, 130f)
        val bgColor = if (logoBitmap != null && logoBitmap.width > 4 && logoBitmap.height > 4) {
            logoBitmap.getPixel(4, 4)
        } else {
            COLOR_LOGO_FALLBACK
        }
        canvas.drawRect(box, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor; style = Paint.Style.FILL })
        if (logoBitmap == null) return
        val scale = minOf((box.width() - 12f) / logoBitmap.width, (box.height() - 8f) / logoBitmap.height)
        val dw = logoBitmap.width * scale
        val dh = logoBitmap.height * scale
        val dst = RectF(box.centerX() - dw / 2f, box.centerY() - dh / 2f, box.centerX() + dw / 2f, box.centerY() + dh / 2f)
        canvas.drawBitmap(logoBitmap, Rect(0, 0, logoBitmap.width, logoBitmap.height), dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    private fun drawBottomWaves(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        paint.color = COLOR_GRAY_BOTTOM
        canvas.drawPath(Path().apply {
            moveTo(0f, 678f)
            cubicTo(190f, 742f, 405f, 706f, LOGICAL_WIDTH, 604f)
            lineTo(LOGICAL_WIDTH, MIN_LOGICAL_HEIGHT); lineTo(0f, MIN_LOGICAL_HEIGHT); close()
        }, paint)
        paint.color = COLOR_ORANGE
        canvas.drawPath(Path().apply {
            moveTo(0f, 646f)
            cubicTo(180f, 766f, 402f, 774f, LOGICAL_WIDTH, 654f)
            lineTo(LOGICAL_WIDTH, MIN_LOGICAL_HEIGHT); lineTo(0f, MIN_LOGICAL_HEIGHT); close()
        }, paint)
    }

    private fun drawFooterContacts(
        canvas: Canvas,
        regular: Typeface,
        profile: BusinessProfile
    ) {
        val cy = 791f
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 11f; typeface = regular
        }
        val base = cy - (textPaint.descent() + textPaint.ascent()) / 2f
        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        val strokeOrange = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_ORANGE; style = Paint.Style.STROKE; strokeWidth = 1.4f
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        val fillOrange = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_ORANGE; style = Paint.Style.FILL }

        val phoneText = profile.phone.trim()
        val emailText = profile.email.trim()
        val handleText = profile.socialHandle.trim()

        if (phoneText.isNotEmpty()) {
            val phoneCx = 42f
            canvas.drawCircle(phoneCx, cy, 11f, circlePaint)
            canvas.drawPath(Path().apply {
                moveTo(phoneCx - 4.2f, cy - 3.6f); lineTo(phoneCx - 2.0f, cy - 4.8f)
                lineTo(phoneCx - 0.8f, cy - 2.4f); lineTo(phoneCx - 2.2f, cy - 1.2f)
                cubicTo(phoneCx - 1.5f, cy + 0.5f, phoneCx - 0.3f, cy + 1.7f, phoneCx + 1.4f, cy + 2.3f)
                lineTo(phoneCx + 2.6f, cy + 0.9f); lineTo(phoneCx + 4.9f, cy + 2.2f)
                lineTo(phoneCx + 3.6f, cy + 4.5f)
                cubicTo(phoneCx + 0.8f, cy + 5.1f, phoneCx - 4.9f, cy - 0.6f, phoneCx - 4.2f, cy - 3.6f)
                close()
            }, fillOrange)
            canvas.drawText(phoneText, phoneCx + 17f, base, textPaint)
        }

        if (emailText.isNotEmpty()) {
            val mailCx = 178f
            canvas.drawCircle(mailCx, cy, 11f, circlePaint)
            val env = RectF(mailCx - 5.6f, cy - 3.8f, mailCx + 5.6f, cy + 3.8f)
            canvas.drawRect(env, strokeOrange)
            canvas.drawLine(env.left, env.top, mailCx, cy + 0.8f, strokeOrange)
            canvas.drawLine(env.right, env.top, mailCx, cy + 0.8f, strokeOrange)
            canvas.drawText(emailText, mailCx + 17f, base, textPaint)
        }

        if (handleText.isNotEmpty()) {
            val globeCx = 420f
            val globe = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 1.2f
            }
            val r = 9.2f
            canvas.drawCircle(globeCx, cy, r, globe)
            canvas.drawOval(RectF(globeCx - r * 0.48f, cy - r, globeCx + r * 0.48f, cy + r), globe)
            canvas.drawLine(globeCx - r, cy, globeCx + r, cy, globe)
            canvas.drawLine(globeCx - r * 0.84f, cy - r * 0.48f, globeCx + r * 0.84f, cy - r * 0.48f, globe)
            canvas.drawLine(globeCx - r * 0.84f, cy + r * 0.48f, globeCx + r * 0.84f, cy + r * 0.48f, globe)
            canvas.drawText(handleText, globeCx + 16f, base, textPaint)
        }
    }

    private fun staticLayout(text: CharSequence, paint: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setLineSpacing(2f, 1.0f)
            .build()
}
