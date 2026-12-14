package com.example.data.share

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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

    suspend fun compressUriToBase64(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext null
            val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: return@withContext null

            val maxSide = 720
            val ratio = minOf(
                maxSide.toFloat() / original.width.toFloat(),
                maxSide.toFloat() / original.height.toFloat(),
                1f
            )
            val targetW = (original.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (original.height * ratio).toInt().coerceAtLeast(1)
            val scaled = if (targetW != original.width || targetH != original.height) {
                Bitmap.createScaledBitmap(original, targetW, targetH, true)
            } else {
                original
            }

            var quality = 76
            var encodedBytes: ByteArray
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                encodedBytes = out.toByteArray()
                quality -= 12
            } while (encodedBytes.size > 110_000 && quality >= 35)

            if (scaled !== original) scaled.recycle()
            original.recycle()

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
