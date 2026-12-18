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
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.StyleSpan
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.BusinessProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToLong

enum class BusinessDocumentType(
    val title: String,
    val menuLabel: String,
    val idLabel: String,
    val defaultNote: String,
    val filePrefix: String
) {
    QUOTATION(
        title = "Cotización",
        menuLabel = "Crear cotización",
        idLabel = "RIF",
        defaultNote = "La cotización es válida por 7 días.",
        filePrefix = "Cotizacion_Marauno_Parts"
    ),
    DELIVERY_NOTE(
        title = "Nota de entrega",
        menuLabel = "Crear nota de entrega",
        idLabel = "RIF/Cédula",
        defaultNote = "",
        filePrefix = "Nota_de_entrega_Marauno_Parts"
    )
}

data class BusinessDocumentLineItem(
    val description: String,
    val quantity: Int,
    val unitPriceUsd: Double
) {
    val lineTotalUsd: Double
        get() = quantity.coerceAtLeast(0) * unitPriceUsd.coerceAtLeast(0.0)
}

data class BusinessDocumentDraft(
    val type: BusinessDocumentType,
    val dateText: String,
    val customerName: String,
    val customerAddress: String,
    val customerPhone: String,
    val customerTaxId: String,
    val items: List<BusinessDocumentLineItem>,
    val discountUsd: Double = 0.0,
    val note: String = type.defaultNote,
    val docNumber: String = ""
) {
    val subtotalUsd: Double
        get() = items.sumOf { it.lineTotalUsd }

    val effectiveDiscountUsd: Double
        get() = discountUsd.coerceAtLeast(0.0)

    val totalUsd: Double
        get() = (subtotalUsd - effectiveDiscountUsd).coerceAtLeast(0.0)
}

object BusinessDocumentPdfGenerator {

    const val DEFAULT_CITY = "San Diego"
    private const val COMPANY_NAME = "Marauno Parts C.A"
    private const val COMPANY_RIF = "J-29766904-3"
    private const val QUOTATION_GREETING =
        "Estimado cliente, nos es grato dirigirnos a usted para presentarle nuestros productos y/o servicios:"
    private const val FOOTER_PHONE = "0412-4431998"
    private const val FOOTER_EMAIL = "Maraunopartsca@gmail.com"
    private const val FOOTER_HANDLE = "@maraunopartsca"

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val CONTENT_LEFT = 60f
    private const val CONTENT_RIGHT = 535f
    private const val TABLE_WIDTH = CONTENT_RIGHT - CONTENT_LEFT
    private const val COL_DESC_WIDTH = 195f
    private const val COL_QTY_WIDTH = 73f
    private const val COL_PRICE_WIDTH = 117f
    private const val COL_TOTAL_WIDTH = TABLE_WIDTH - COL_DESC_WIDTH - COL_QTY_WIDTH - COL_PRICE_WIDTH
    private const val TABLE_HEADER_HEIGHT = 38f
    private const val MIN_ROW_HEIGHT = 31f
    private const val MIN_VISUAL_ROWS = 4
    private const val ROW_LIMIT_Y = 602f
    private const val TOTALS_LIMIT_Y = 610f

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

    private val SPANISH_MONTHS = arrayOf(
        "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    )

    private val CARACAS_TZ: TimeZone = TimeZone.getTimeZone("America/Caracas")
    private val UTC_TZ: TimeZone = TimeZone.getTimeZone("UTC")

    fun defaultDateText(
        nowMillis: Long = System.currentTimeMillis(),
        city: String = DEFAULT_CITY
    ): String {
        val cal = Calendar.getInstance(CARACAS_TZ).apply { timeInMillis = nowMillis }
        return formatCalendarDate(cal, city)
    }

    fun formatDateFromUtcMillis(utcMillis: Long, existingDateText: String): String {
        val city = existingDateText.substringBefore(',', missingDelimiterValue = "")
            .trim()
            .ifBlank { DEFAULT_CITY }
        val cal = Calendar.getInstance(UTC_TZ).apply { timeInMillis = utcMillis }
        return formatCalendarDate(cal, city)
    }

    private fun formatCalendarDate(cal: Calendar, city: String): String {
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = SPANISH_MONTHS[cal.get(Calendar.MONTH).coerceIn(0, 11)]
        val year = cal.get(Calendar.YEAR)
        val cleanCity = city.trim().ifBlank { DEFAULT_CITY }
        return "$cleanCity, $day de $month $year"
    }

    fun formatDocumentAmount(amount: Double, includeDollarSign: Boolean = true): String {
        val normalized = if (abs(amount) < 0.005) 0.0 else amount
        val roundedWhole = normalized.roundToLong().toDouble()
        val number = if (abs(normalized - roundedWhole) < 0.005) {
            normalized.roundToLong().toString()
        } else {
            String.format(Locale.US, "%.2f", normalized)
        }
        return if (includeDollarSign) "$number$" else number
    }

    fun buildSafeFileName(
        draft: BusinessDocumentDraft,
        timestamp: Long = System.currentTimeMillis()
    ): String {
        val normalized = Normalizer.normalize(draft.customerName.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
            .take(36)
        val docCode = draft.docNumber.trim()
            .replace(Regex("[^A-Za-z0-9-]+"), "_")
            .trim('_')
            .take(18)
        val docPart = if (docCode.isNotEmpty()) "_$docCode" else ""
        val suffix = if (normalized.isNotEmpty()) "_$normalized" else ""
        return "${draft.type.filePrefix}${docPart}${suffix}_$timestamp.pdf"
    }

    suspend fun generatePdfUri(
        context: Context,
        draft: BusinessDocumentDraft,
        profile: BusinessProfile = BusinessProfile.DEFAULT
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val pdfDocument = PdfDocument()
        val logoBitmap = decodeLogoBitmap(context, profile)
        try {
            renderDraftToDocument(pdfDocument, draft, logoBitmap, profile)
            val outDir = File(context.cacheDir, "shared_listings").apply {
                if (!exists()) mkdirs()
            }
            val cutoff = System.currentTimeMillis() - 86_400_000L
            outDir.listFiles()?.forEach { file ->
                if (file.extension.equals("pdf", ignoreCase = true) && file.lastModified() < cutoff) {
                    file.delete()
                }
            }
            val pdfFile = File(outDir, buildSafeFileName(draft))
            FileOutputStream(pdfFile).use { stream ->
                pdfDocument.writeTo(stream)
            }
            val authority = "${context.packageName}.fileprovider"
            Result.success(FileProvider.getUriForFile(context, authority, pdfFile))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            pdfDocument.close()
            logoBitmap?.recycle()
        }
    }

    suspend fun sharePdf(
        context: Context,
        draft: BusinessDocumentDraft,
        profile: BusinessProfile = BusinessProfile.DEFAULT
    ): Result<Unit> {
        val uriResult = generatePdfUri(context, draft, profile)
        val uri = uriResult.getOrElse { return Result.failure(it) }
        return try {
            launchShareChooser(context, draft, uri, profile)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun previewPdf(
        context: Context,
        draft: BusinessDocumentDraft,
        profile: BusinessProfile = BusinessProfile.DEFAULT
    ): Result<Unit> {
        val uriResult = generatePdfUri(context, draft, profile)
        val uri = uriResult.getOrElse { return Result.failure(it) }
        return try {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(viewIntent)
                Result.success(Unit)
            } catch (_: Exception) {
                launchShareChooser(context, draft, uri, profile)
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun launchShareChooser(
        context: Context,
        draft: BusinessDocumentDraft,
        uri: Uri,
        profile: BusinessProfile
    ) {
        val companyName = profile.displayCompanyName
        val subject = buildString {
            append(draft.type.title)
            if (draft.docNumber.isNotBlank()) {
                append(' ').append(draft.docNumber.trim())
            }
            append(" - ")
            append(companyName)
            if (draft.customerName.isNotBlank()) {
                append(" (").append(draft.customerName.trim()).append(')')
            }
        }
        val docPrefix = if (draft.docNumber.isNotBlank()) {
            "${draft.type.title} ${draft.docNumber.trim()}"
        } else {
            draft.type.title
        }
        val body = "$docPrefix de $companyName · Total: ${formatDocumentAmount(draft.totalUsd)}"
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            clipData = ClipData.newUri(context.contentResolver, subject, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Compartir ${draft.type.title}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    fun decodeLogoBitmap(
        context: Context,
        profile: BusinessProfile = BusinessProfile.DEFAULT
    ): Bitmap? {
        val customBase64 = profile.logoBase64?.trim()
        if (!customBase64.isNullOrEmpty()) {
            val decoded = runCatching {
                val bytes = Base64.decode(customBase64, Base64.DEFAULT)
                if (bytes.isEmpty()) null
                else BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
            if (decoded != null) return decoded
        }
        return runCatching {
            val opts = BitmapFactory.Options().apply { inScaled = false }
            BitmapFactory.decodeResource(context.resources, R.drawable.img_marauno_parts_logo, opts)
        }.getOrNull()
    }

    private class MeasuredRow(
        val item: BusinessDocumentLineItem?,
        val descLayout: StaticLayout?,
        val height: Float
    )

    private class PagePlan(
        val isFirstPage: Boolean,
        val tableStartY: Float,
        val rows: List<MeasuredRow>,
        val includeTotals: Boolean
    )

    private fun renderDraftToDocument(
        pdfDocument: PdfDocument,
        draft: BusinessDocumentDraft,
        logoBitmap: Bitmap?,
        profile: BusinessProfile
    ) {
        val regularTypeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        val boldTypeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

        val cellTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 10.5f
            typeface = regularTypeface
        }
        val noteBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 10.5f
            typeface = regularTypeface
        }
        val clientPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 11f
            typeface = regularTypeface
        }
        val greetingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 10.5f
            typeface = regularTypeface
        }

        val isDelivery = draft.type == BusinessDocumentType.DELIVERY_NOTE
        val clientLayouts = buildClientLayouts(draft, clientPaint, boldLabels = isDelivery)
        val greetingLayout = if (!isDelivery) {
            buildStaticLayout(QUOTATION_GREETING, greetingPaint, TABLE_WIDTH.toInt(), Layout.Alignment.ALIGN_NORMAL)
        } else {
            null
        }

        var firstPageCursorY = 224f
        for (layout in clientLayouts) {
            firstPageCursorY += layout.height + 5f
        }
        val firstTableStartY = if (greetingLayout != null) {
            firstPageCursorY + 8f + greetingLayout.height + 10f
        } else {
            maxOf(firstPageCursorY + 24f, 344f)
        }

        val measuredRows = mutableListOf<MeasuredRow>()
        val descAvailWidth = (COL_DESC_WIDTH - 22f).toInt().coerceAtLeast(60)
        for (item in draft.items) {
            val layout = buildStaticLayout(
                item.description.trim(),
                cellTextPaint,
                descAvailWidth,
                Layout.Alignment.ALIGN_NORMAL
            )
            val rowH = maxOf(MIN_ROW_HEIGHT, layout.height + 14f)
            measuredRows.add(MeasuredRow(item = item, descLayout = layout, height = rowH))
        }
        while (measuredRows.size < MIN_VISUAL_ROWS) {
            measuredRows.add(MeasuredRow(item = null, descLayout = null, height = MIN_ROW_HEIGHT))
        }

        val trimmedNote = draft.note.trim()
        val noteLayout = if (trimmedNote.isNotEmpty()) {
            buildStaticLayout(trimmedNote, noteBodyPaint, 250, Layout.Alignment.ALIGN_NORMAL)
        } else {
            null
        }
        val showDiscountLine = !isDelivery || draft.effectiveDiscountUsd > 0.005
        val rightBlockHeight = (if (showDiscountLine) 54f else 30f) + 38f
        val leftBlockHeight = if (noteLayout != null) 20f + noteLayout.height else 0f
        val totalsBlockHeight = 20f + maxOf(rightBlockHeight, leftBlockHeight)

        val pages = mutableListOf<PagePlan>()
        var rowIndex = 0
        var isFirst = true
        val continuationTableStartY = 178f

        while (rowIndex < measuredRows.size) {
            val tableStartY = if (isFirst) firstTableStartY else continuationTableStartY
            var y = tableStartY + TABLE_HEADER_HEIGHT
            val pageRows = mutableListOf<MeasuredRow>()
            while (rowIndex < measuredRows.size) {
                val candidate = measuredRows[rowIndex]
                val fits = y + candidate.height <= ROW_LIMIT_Y || pageRows.isEmpty()
                if (!fits) break
                pageRows.add(candidate)
                y += candidate.height
                rowIndex++
            }
            val isLastRowBatch = rowIndex >= measuredRows.size
            val totalsFitHere = isLastRowBatch && (y + totalsBlockHeight <= TOTALS_LIMIT_Y)
            pages.add(
                PagePlan(
                    isFirstPage = isFirst,
                    tableStartY = tableStartY,
                    rows = pageRows,
                    includeTotals = totalsFitHere
                )
            )
            if (isLastRowBatch && !totalsFitHere) {
                pages.add(
                    PagePlan(
                        isFirstPage = false,
                        tableStartY = continuationTableStartY,
                        rows = emptyList(),
                        includeTotals = true
                    )
                )
            }
            isFirst = false
        }

        val totalPages = pages.size
        pages.forEachIndexed { idx, plan ->
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, idx + 1).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            drawTopWaves(canvas)
            drawLogo(canvas, logoBitmap)
            drawDate(
                canvas,
                draft.dateText.trim().ifBlank { defaultDateText(city = profile.displayCity) },
                regularTypeface
            )

            if (plan.isFirstPage) {
                drawFirstPageHeader(
                    canvas = canvas,
                    draft = draft,
                    profile = profile,
                    clientLayouts = clientLayouts,
                    greetingLayout = greetingLayout,
                    regularTypeface = regularTypeface,
                    boldTypeface = boldTypeface
                )
            } else {
                drawContinuationHeader(
                    canvas = canvas,
                    draft = draft,
                    profile = profile,
                    boldTypeface = boldTypeface
                )
            }

            var cursorY = plan.tableStartY
            if (plan.rows.isNotEmpty()) {
                cursorY = drawItemsTable(
                    canvas = canvas,
                    startY = plan.tableStartY,
                    rows = plan.rows,
                    isDeliveryNote = isDelivery,
                    regularTypeface = regularTypeface
                )
            }

            if (plan.includeTotals) {
                drawTotalsAndNote(
                    canvas = canvas,
                    startY = cursorY + 20f,
                    draft = draft,
                    noteLayout = noteLayout,
                    showDiscountLine = showDiscountLine,
                    regularTypeface = regularTypeface,
                    boldTypeface = boldTypeface
                )
            }

            drawBottomWaves(canvas)
            drawFooterContacts(canvas, regularTypeface, profile)

            if (totalPages > 1) {
                val pagePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 9f
                    typeface = regularTypeface
                    textAlign = Paint.Align.RIGHT
                    alpha = 215
                }
                canvas.drawText(
                    "Página ${idx + 1} de $totalPages",
                    PAGE_WIDTH - 28f,
                    PAGE_HEIGHT - 14f,
                    pagePaint
                )
            }

            pdfDocument.finishPage(page)
        }
    }

    private fun buildClientLayouts(
        draft: BusinessDocumentDraft,
        paint: TextPaint,
        boldLabels: Boolean
    ): List<StaticLayout> {
        val entries = listOf(
            "Nombre/Razón Social: " to draft.customerName.trim(),
            "Dirección: " to draft.customerAddress.trim(),
            "Teléfono: " to draft.customerPhone.trim(),
            "${draft.type.idLabel}: " to draft.customerTaxId.trim()
        )
        return entries.map { (label, value) ->
            val text: CharSequence = if (boldLabels) {
                SpannableStringBuilder().apply {
                    append(label)
                    setSpan(StyleSpan(Typeface.BOLD), 0, label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    append(value)
                }
            } else {
                "$label$value"
            }
            buildStaticLayout(text, paint, TABLE_WIDTH.toInt(), Layout.Alignment.ALIGN_NORMAL)
        }
    }

    private fun buildStaticLayout(
        text: CharSequence,
        paint: TextPaint,
        width: Int,
        alignment: Layout.Alignment
    ): StaticLayout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
        .setAlignment(alignment)
        .setIncludePad(false)
        .setLineSpacing(2f, 1.0f)
        .build()

    private fun drawTopWaves(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        // Sweeping light-gray arc across the top-right edge
        paint.color = COLOR_GRAY_TOP
        val topGray = Path().apply {
            moveTo(210f, 0f)
            lineTo(PAGE_WIDTH.toFloat(), 0f)
            lineTo(PAGE_WIDTH.toFloat(), 40f)
            cubicTo(510f, 6f, 445f, 14f, 388f, 24f)
            cubicTo(320f, 34f, 265f, 16f, 210f, 0f)
            close()
        }
        canvas.drawPath(topGray, paint)

        // Black wave curving from top-left down-left edge up to top edge
        paint.color = Color.BLACK
        val blackWave = Path().apply {
            moveTo(0f, 0f)
            lineTo(316f, 0f)
            cubicTo(202f, 26f, 88f, 82f, 0f, 166f)
            close()
        }
        canvas.drawPath(blackWave, paint)

        // Orange-red crescent band sitting above the black wave
        paint.color = COLOR_ORANGE
        val orangeWave = Path().apply {
            moveTo(0f, 0f)
            lineTo(286f, 0f)
            cubicTo(175f, 20f, 74f, 62f, 0f, 120f)
            close()
        }
        canvas.drawPath(orangeWave, paint)

        // Dark charcoal corner wedge at top-left
        paint.color = COLOR_CHARCOAL
        val charcoalWave = Path().apply {
            moveTo(0f, 0f)
            lineTo(298f, 0f)
            cubicTo(178f, 14f, 72f, 38f, 0f, 94f)
            close()
        }
        canvas.drawPath(charcoalWave, paint)
    }

    private fun drawLogo(canvas: Canvas, logoBitmap: Bitmap?) {
        val box = RectF(190f, 52f, 296f, 130f)
        val bgColor = if (logoBitmap != null && logoBitmap.width > 4 && logoBitmap.height > 4) {
            logoBitmap.getPixel(4, 4)
        } else {
            COLOR_LOGO_FALLBACK
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
        }
        canvas.drawRect(box, bgPaint)
        if (logoBitmap == null) return

        val padX = 6f
        val padY = 4f
        val availW = box.width() - padX * 2f
        val availH = box.height() - padY * 2f
        val scale = minOf(availW / logoBitmap.width.toFloat(), availH / logoBitmap.height.toFloat())
        val drawW = logoBitmap.width * scale
        val drawH = logoBitmap.height * scale
        val left = box.centerX() - drawW / 2f
        val top = box.centerY() - drawH / 2f
        val dst = RectF(left, top, left + drawW, top + drawH)
        val src = Rect(0, 0, logoBitmap.width, logoBitmap.height)
        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(logoBitmap, src, dst, bmpPaint)
    }

    private fun drawDate(canvas: Canvas, dateText: String, regularTypeface: Typeface) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 12f
            typeface = regularTypeface
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(dateText, CONTENT_RIGHT + 12f, 105f, paint)
    }

    private fun drawFirstPageHeader(
        canvas: Canvas,
        draft: BusinessDocumentDraft,
        profile: BusinessProfile,
        clientLayouts: List<StaticLayout>,
        greetingLayout: StaticLayout?,
        regularTypeface: Typeface,
        boldTypeface: Typeface
    ) {
        val companyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 21f
            typeface = boldTypeface
            isFakeBoldText = true
        }
        canvas.drawText(profile.displayCompanyName, CONTENT_LEFT + 3f, 154f, companyPaint)

        val taxIdText = profile.taxId.trim()
        if (taxIdText.isNotEmpty()) {
            val rifPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INK
                textSize = 11.5f
                typeface = regularTypeface
            }
            canvas.drawText(taxIdText, CONTENT_LEFT + 3f, 177f, rifPaint)
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 23f
            typeface = boldTypeface
            isFakeBoldText = true
        }
        canvas.drawText(draft.type.title, CONTENT_LEFT + 1f, 204f, titlePaint)

        val cleanDocNumber = draft.docNumber.trim()
        if (cleanDocNumber.isNotEmpty()) {
            val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_SLATE
                textSize = 12f
                typeface = boldTypeface
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("N.º $cleanDocNumber", CONTENT_RIGHT, 204f, numPaint)
        }

        var y = 224f
        for (layout in clientLayouts) {
            canvas.save()
            canvas.translate(CONTENT_LEFT + 1f, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + 5f
        }

        if (greetingLayout != null) {
            y += 8f
            canvas.save()
            canvas.translate(CONTENT_LEFT, y)
            greetingLayout.draw(canvas)
            canvas.restore()
        }
    }

    private fun drawContinuationHeader(
        canvas: Canvas,
        draft: BusinessDocumentDraft,
        profile: BusinessProfile,
        boldTypeface: Typeface
    ) {
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 15f
            typeface = boldTypeface
            isFakeBoldText = true
        }
        val numSuffix = draft.docNumber.trim().takeIf { it.isNotEmpty() }?.let { " · $it" }.orEmpty()
        canvas.drawText("${profile.displayCompanyName} · ${draft.type.title}$numSuffix", CONTENT_LEFT, 158f, titlePaint)
    }

    private fun drawItemsTable(
        canvas: Canvas,
        startY: Float,
        rows: List<MeasuredRow>,
        isDeliveryNote: Boolean,
        regularTypeface: Typeface
    ): Float {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.25f
        }

        val xDesc = CONTENT_LEFT
        val xQty = xDesc + COL_DESC_WIDTH
        val xPrice = xQty + COL_QTY_WIDTH
        val xTotal = xPrice + COL_PRICE_WIDTH
        val xRight = CONTENT_RIGHT

        // Header bar
        fillPaint.color = COLOR_SLATE
        canvas.drawRect(xDesc, startY, xRight, startY + TABLE_HEADER_HEIGHT, fillPaint)

        val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10.5f
            typeface = regularTypeface
        }
        val headerBaseline = startY + TABLE_HEADER_HEIGHT / 2f -
            (headerTextPaint.descent() + headerTextPaint.ascent()) / 2f

        if (isDeliveryNote) {
            headerTextPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("Descripción", xDesc + COL_DESC_WIDTH / 2f, headerBaseline, headerTextPaint)
        } else {
            headerTextPaint.textAlign = Paint.Align.LEFT
            canvas.drawText("Descripción", xDesc + 12f, headerBaseline, headerTextPaint)
        }
        headerTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("Cantidad", xQty + COL_QTY_WIDTH / 2f, headerBaseline, headerTextPaint)
        canvas.drawText("Precio por unidad", xPrice + COL_PRICE_WIDTH / 2f, headerBaseline, headerTextPaint)
        canvas.drawText("Total", xTotal + COL_TOTAL_WIDTH / 2f, headerBaseline, headerTextPaint)

        if (isDeliveryNote) {
            dividerPaint.color = COLOR_DIVIDER_HEADER
            canvas.drawLine(xQty, startY, xQty, startY + TABLE_HEADER_HEIGHT, dividerPaint)
            canvas.drawLine(xPrice, startY, xPrice, startY + TABLE_HEADER_HEIGHT, dividerPaint)
            canvas.drawLine(xTotal, startY, xTotal, startY + TABLE_HEADER_HEIGHT, dividerPaint)
        }

        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 10.5f
            typeface = regularTypeface
            textAlign = Paint.Align.CENTER
        }

        var y = startY + TABLE_HEADER_HEIGHT
        rows.forEachIndexed { index, row ->
            fillPaint.color = if (index % 2 == 0) Color.WHITE else COLOR_ZEBRA
            canvas.drawRect(xDesc, y, xRight, y + row.height, fillPaint)

            val item = row.item
            if (item != null) {
                val layout = row.descLayout
                if (layout != null) {
                    val descTop = y + (row.height - layout.height) / 2f
                    canvas.save()
                    canvas.translate(xDesc + 11f, descTop)
                    layout.draw(canvas)
                    canvas.restore()
                }
                val baseline = y + row.height / 2f - (numPaint.descent() + numPaint.ascent()) / 2f
                canvas.drawText(item.quantity.toString(), xQty + COL_QTY_WIDTH / 2f, baseline, numPaint)
                canvas.drawText(
                    formatDocumentAmount(item.unitPriceUsd),
                    xPrice + COL_PRICE_WIDTH / 2f,
                    baseline,
                    numPaint
                )
                canvas.drawText(
                    formatDocumentAmount(item.lineTotalUsd),
                    xTotal + COL_TOTAL_WIDTH / 2f,
                    baseline,
                    numPaint
                )
            }

            if (isDeliveryNote) {
                dividerPaint.color = COLOR_DIVIDER_BODY
                canvas.drawLine(xQty, y, xQty, y + row.height, dividerPaint)
                canvas.drawLine(xPrice, y, xPrice, y + row.height, dividerPaint)
                canvas.drawLine(xTotal, y, xTotal, y + row.height, dividerPaint)
            }

            y += row.height
        }

        return y
    }

    private fun drawTotalsAndNote(
        canvas: Canvas,
        startY: Float,
        draft: BusinessDocumentDraft,
        noteLayout: StaticLayout?,
        showDiscountLine: Boolean,
        regularTypeface: Typeface,
        boldTypeface: Typeface
    ) {
        if (noteLayout != null) {
            val noteTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 11.5f
                typeface = boldTypeface
                isFakeBoldText = true
            }
            canvas.drawText("Nota:", CONTENT_LEFT, startY + 20f, noteTitlePaint)
            canvas.save()
            canvas.translate(CONTENT_LEFT, startY + 34f)
            noteLayout.draw(canvas)
            canvas.restore()
        }

        val totalsLeft = 332f
        val totalsRight = CONTENT_RIGHT
        val valueRightX = totalsRight - 18f

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 10f
            typeface = boldTypeface
            isFakeBoldText = true
            textAlign = Paint.Align.LEFT
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 11f
            typeface = regularTypeface
            textAlign = Paint.Align.RIGHT
        }

        var rightY = startY + 10f
        canvas.drawText("SUBTOTAL:", totalsLeft, rightY, labelPaint)
        canvas.drawText(formatDocumentAmount(draft.subtotalUsd), valueRightX, rightY, valuePaint)
        rightY += 22f

        if (showDiscountLine) {
            canvas.drawText("DESCUENTO", totalsLeft, rightY, labelPaint)
            if (draft.effectiveDiscountUsd > 0.005) {
                canvas.drawText(
                    formatDocumentAmount(draft.effectiveDiscountUsd),
                    valueRightX,
                    rightY,
                    valuePaint
                )
            }
            rightY += 16f
        } else {
            rightY -= 4f
        }

        val barTop = rightY
        val barHeight = 38f
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_SLATE
            style = Paint.Style.FILL
        }
        canvas.drawRect(totalsLeft, barTop, totalsRight, barTop + barHeight, barPaint)

        val totalLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11.5f
            typeface = boldTypeface
            isFakeBoldText = true
            textAlign = Paint.Align.LEFT
        }
        val totalValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 12f
            typeface = boldTypeface
            isFakeBoldText = true
            textAlign = Paint.Align.RIGHT
        }
        val totalBaseline = barTop + barHeight / 2f -
            (totalLabelPaint.descent() + totalLabelPaint.ascent()) / 2f
        canvas.drawText("TOTAL:", totalsLeft + 12f, totalBaseline, totalLabelPaint)
        canvas.drawText(formatDocumentAmount(draft.totalUsd), valueRightX, totalBaseline, totalValuePaint)
    }

    private fun drawBottomWaves(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        // Sweeping gray band rising toward the right edge (no BCV seal)
        paint.color = COLOR_GRAY_BOTTOM
        val grayWave = Path().apply {
            moveTo(0f, 678f)
            cubicTo(190f, 742f, 405f, 706f, PAGE_WIDTH.toFloat(), 604f)
            lineTo(PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat())
            lineTo(0f, PAGE_HEIGHT.toFloat())
            close()
        }
        canvas.drawPath(grayWave, paint)

        // Primary orange-red wave anchoring the footer
        paint.color = COLOR_ORANGE
        val orangeWave = Path().apply {
            moveTo(0f, 646f)
            cubicTo(180f, 766f, 402f, 774f, PAGE_WIDTH.toFloat(), 654f)
            lineTo(PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat())
            lineTo(0f, PAGE_HEIGHT.toFloat())
            close()
        }
        canvas.drawPath(orangeWave, paint)
    }

    private fun drawFooterContacts(
        canvas: Canvas,
        regularTypeface: Typeface,
        profile: BusinessProfile
    ) {
        val centerY = 791f
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            typeface = regularTypeface
        }
        val textBaseline = centerY - (textPaint.descent() + textPaint.ascent()) / 2f
        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val iconStrokeOrange = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_ORANGE
            style = Paint.Style.STROKE
            strokeWidth = 1.4f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val iconFillOrange = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_ORANGE
            style = Paint.Style.FILL
        }

        val phoneText = profile.phone.trim()
        val emailText = profile.email.trim()
        val handleText = profile.socialHandle.trim()

        if (phoneText.isNotEmpty()) {
            val phoneCx = 42f
            canvas.drawCircle(phoneCx, centerY, 11f, circlePaint)
            val handset = Path().apply {
                moveTo(phoneCx - 4.2f, centerY - 3.6f)
                lineTo(phoneCx - 2.0f, centerY - 4.8f)
                lineTo(phoneCx - 0.8f, centerY - 2.4f)
                lineTo(phoneCx - 2.2f, centerY - 1.2f)
                cubicTo(
                    phoneCx - 1.5f, centerY + 0.5f,
                    phoneCx - 0.3f, centerY + 1.7f,
                    phoneCx + 1.4f, centerY + 2.3f
                )
                lineTo(phoneCx + 2.6f, centerY + 0.9f)
                lineTo(phoneCx + 4.9f, centerY + 2.2f)
                lineTo(phoneCx + 3.6f, centerY + 4.5f)
                cubicTo(
                    phoneCx + 0.8f, centerY + 5.1f,
                    phoneCx - 4.9f, centerY - 0.6f,
                    phoneCx - 4.2f, centerY - 3.6f
                )
                close()
            }
            canvas.drawPath(handset, iconFillOrange)
            canvas.drawText(phoneText, phoneCx + 17f, textBaseline, textPaint)
        }

        if (emailText.isNotEmpty()) {
            val mailCx = 178f
            canvas.drawCircle(mailCx, centerY, 11f, circlePaint)
            val envRect = RectF(mailCx - 5.6f, centerY - 3.8f, mailCx + 5.6f, centerY + 3.8f)
            canvas.drawRect(envRect, iconStrokeOrange)
            canvas.drawLine(envRect.left, envRect.top, mailCx, centerY + 0.8f, iconStrokeOrange)
            canvas.drawLine(envRect.right, envRect.top, mailCx, centerY + 0.8f, iconStrokeOrange)
            canvas.drawText(emailText, mailCx + 17f, textBaseline, textPaint)
        }

        if (handleText.isNotEmpty()) {
            val globeCx = 420f
            val globePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
            }
            val r = 9.2f
            canvas.drawCircle(globeCx, centerY, r, globePaint)
            canvas.drawOval(RectF(globeCx - r * 0.48f, centerY - r, globeCx + r * 0.48f, centerY + r), globePaint)
            canvas.drawLine(globeCx - r, centerY, globeCx + r, centerY, globePaint)
            canvas.drawLine(globeCx - r * 0.84f, centerY - r * 0.48f, globeCx + r * 0.84f, centerY - r * 0.48f, globePaint)
            canvas.drawLine(globeCx - r * 0.84f, centerY + r * 0.48f, globeCx + r * 0.84f, centerY + r * 0.48f, globePaint)
            canvas.drawText(handleText, globeCx + 16f, textBaseline, textPaint)
        }
    }
}
