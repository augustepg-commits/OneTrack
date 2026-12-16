package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.model.SaleChannel
import com.example.data.share.ShareListingHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.ui.theme.CobaltContainer
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
import com.example.ui.theme.GoogleSansFamily
import com.example.ui.theme.MercadoAmber
import com.example.ui.theme.MercadoAmberContainer
import com.example.ui.theme.OnCobaltContainer
import com.example.ui.theme.OnDangerRedContainer
import com.example.ui.theme.OnMercadoAmberContainer
import com.example.ui.theme.OnProfitEmeraldContainer
import com.example.ui.theme.ProfitEmerald
import com.example.ui.theme.ProfitEmeraldContainer
import com.example.ui.theme.StudioInputSurface

@Composable
fun studioOutlinedFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = StudioInputSurface,
    unfocusedContainerColor = StudioInputSurface,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    cursorColor = MaterialTheme.colorScheme.primary
)

private object Base64BitmapMemoryCache {
    private val maxKb = (Runtime.getRuntime().maxMemory() / 1024L / 8L)
        .toInt()
        .coerceIn(8 * 1024, 32 * 1024)

    private val cache = object : LruCache<String, ImageBitmap>(maxKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            // Estimate ~4 bytes/px in KB (safe upper bound even for RGB_565)
            return ((value.width * value.height * 4) / 1024).coerceAtLeast(1)
        }
    }

    fun get(key: String): ImageBitmap? = cache.get(key)

    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }
}

private fun decodeSampledBase64Bitmap(base64: String, maxSidePx: Int): ImageBitmap? {
    val bytes = ShareListingHelper.decodeBase64Bytes(base64) ?: return null
    if (bytes.isEmpty()) return null
    val options = BitmapFactory.Options()
    if (maxSidePx > 0) {
        options.inJustDecodeBounds = true
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        var sampleSize = 1
        while ((options.outWidth / sampleSize) > maxSidePx * 2 ||
            (options.outHeight / sampleSize) > maxSidePx * 2
        ) {
            sampleSize *= 2
        }
        options.inJustDecodeBounds = false
        options.inSampleSize = sampleSize
    }
    options.inPreferredConfig = Bitmap.Config.RGB_565
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
}

@Composable
fun ProductThumbnailImage(
    remoteUrl: String?,
    localBase64: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    targetSizePx: Int = 420
) {
    val bgColor = MaterialTheme.colorScheme.surfaceVariant
    val context = LocalContext.current
    when {
        !remoteUrl.isNullOrBlank() -> {
            val request = remember(remoteUrl, targetSizePx, context) {
                ImageRequest.Builder(context)
                    .data(remoteUrl)
                    .crossfade(false)
                    .apply {
                        if (targetSizePx > 0) {
                            size(targetSizePx)
                            precision(Precision.INEXACT)
                        }
                    }
                    .build()
            }
            var remoteLoaded by remember(remoteUrl) { mutableStateOf(false) }
            var remoteError by remember(remoteUrl) { mutableStateOf(false) }

            Box(modifier = modifier.background(bgColor)) {
                if (remoteError && !localBase64.isNullOrBlank()) {
                    Base64Image(
                        base64 = localBase64,
                        contentDescription = contentDescription,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = contentScale,
                        maxSidePx = targetSizePx
                    )
                } else {
                    if (!remoteLoaded) {
                        PlaceholderPartBox(modifier = Modifier.fillMaxSize())
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = contentDescription,
                        contentScale = contentScale,
                        modifier = Modifier.fillMaxSize(),
                        onSuccess = {
                            remoteLoaded = true
                            remoteError = false
                        },
                        onError = {
                            remoteError = true
                        }
                    )
                }
            }
        }
        !localBase64.isNullOrBlank() -> {
            Base64Image(
                base64 = localBase64,
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = contentScale,
                maxSidePx = targetSizePx
            )
        }
        else -> {
            PlaceholderPartBox(modifier = modifier)
        }
    }
}

@Composable
fun Base64Image(
    base64: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    maxSidePx: Int = 420
) {
    val cacheKey = remember(base64, maxSidePx) {
        val head = if (base64.length > 24) base64.substring(0, 24) else base64
        "${maxSidePx}_${base64.length}_${base64.hashCode()}_$head"
    }
    val cachedBitmap = remember(cacheKey) { Base64BitmapMemoryCache.get(cacheKey) }
    val imageBitmap by produceState(initialValue = cachedBitmap, key1 = cacheKey) {
        if (value == null) {
            val decoded = withContext(Dispatchers.Default) {
                decodeSampledBase64Bitmap(base64, maxSidePx)
            }
            if (decoded != null) {
                Base64BitmapMemoryCache.put(cacheKey, decoded)
            }
            value = decoded
        }
    }
    val bitmap = imageBitmap
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        PlaceholderPartBox(modifier = modifier)
    }
}

@Composable
fun PlaceholderPartBox(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Build,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(30.dp)
        )
    }
}

@Composable
fun ChannelBadge(channelCode: String, modifier: Modifier = Modifier) {
    val channel = SaleChannel.fromCode(channelCode)
    val (bg, fg, border) = when (channel) {
        SaleChannel.ML -> Triple(MercadoAmberContainer, OnMercadoAmberContainer, MercadoAmber.copy(alpha = 0.42f))
        SaleChannel.FB -> Triple(CobaltContainer, OnCobaltContainer, CobaltPrimary.copy(alpha = 0.42f))
        SaleChannel.DIRECT -> Triple(ProfitEmeraldContainer, OnProfitEmeraldContainer, ProfitEmerald.copy(alpha = 0.42f))
    }
    Surface(
        modifier = modifier,
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(0.75.dp, border)
    ) {
        Text(
            text = channel.shortLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = GoogleSansFamily,
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.Bold
            ),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

private data class BadgePalette(
    val label: String,
    val bg: androidx.compose.ui.graphics.Color,
    val fg: androidx.compose.ui.graphics.Color,
    val border: androidx.compose.ui.graphics.Color
)

@Composable
fun StockBadge(stock: Long, lowStockThreshold: Long, modifier: Modifier = Modifier) {
    val palette = when {
        stock <= 0L -> BadgePalette("Agotado", DangerRedContainer, OnDangerRedContainer, DangerRed.copy(alpha = 0.4f))
        stock <= lowStockThreshold -> BadgePalette("Bajo: $stock", MercadoAmberContainer, OnMercadoAmberContainer, MercadoAmber.copy(alpha = 0.4f))
        else -> BadgePalette("Stock: $stock", ProfitEmeraldContainer, OnProfitEmeraldContainer, ProfitEmerald.copy(alpha = 0.4f))
    }
    Surface(
        modifier = modifier,
        color = palette.bg,
        contentColor = palette.fg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(0.75.dp, palette.border)
    ) {
        Text(
            text = palette.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = GoogleSansFamily,
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.SemiBold
            ),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun ChannelBadgesRow(
    hasMl: Boolean,
    hasFb: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hasMl) ChannelBadge(SaleChannel.ML.code)
        if (hasFb) ChannelBadge(SaleChannel.FB.code)
        if (!hasMl && !hasFb) ChannelBadge(SaleChannel.DIRECT.code)
    }
}
