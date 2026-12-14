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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

object ShareListingHelper {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun formatUsd(amount: Double): String =
        String.format(Locale.US, "$%.2f", amount)

    fun buildCustomerShareText(product: Product, includeLinks: Boolean = false): String {
        val sb = StringBuilder()
        sb.append("*").append(product.title.trim()).append("*\n")
        sb.append("Precio: ").append(formatUsd(product.salePriceUsd)).append(" USD\n")
        if (product.vehicleCompatibility.isNotBlank()) {
            sb.append("Aplica para: ").append(product.vehicleCompatibility.trim()).append("\n")
        }
        if (product.sku.isNotBlank()) {
            sb.append("Código / Nro. Parte: ").append(product.sku.trim()).append("\n")
        }
        if (product.description.isNotBlank()) {
            sb.append("\n").append(product.description.trim())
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
                        val req = Request.Builder().url(url).build()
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
            val intent = when {
                uris.size > 1 -> Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "image/jpeg"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    putExtra(Intent.EXTRA_TEXT, shareText)
                    putExtra(Intent.EXTRA_SUBJECT, product.title)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                uris.size == 1 -> Intent(Intent.ACTION_SEND).apply {
                    type = "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                    putExtra(Intent.EXTRA_TEXT, shareText)
                    putExtra(Intent.EXTRA_SUBJECT, product.title)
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
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
