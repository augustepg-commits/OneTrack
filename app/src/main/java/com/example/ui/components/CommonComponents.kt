package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.util.concurrent.ConcurrentHashMap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.model.SaleChannel
import com.example.data.share.ShareListingHelper
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext

@Composable
fun OneStockLogoMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.minDimension / 512f
        val bracketBrush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF06B6D4),
                Color(0xFF2563EB),
                Color(0xFF7C3AED)
            ),
            start = Offset(80f * s, 80f * s),
            end = Offset(432f * s, 432f * s)
        )
        val stroke = Stroke(
            width = 28f * s,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        // Four scanner corner brackets
        val tl = Path().apply {
            moveTo(88f * s, 188f * s)
            lineTo(88f * s, 124f * s)
            quadraticTo(88f * s, 88f * s, 124f * s, 88f * s)
            lineTo(188f * s, 88f * s)
        }
        val tr = Path().apply {
            moveTo(324f * s, 88f * s)
            lineTo(388f * s, 88f * s)
            quadraticTo(424f * s, 88f * s, 424f * s, 124f * s)
            lineTo(424f * s, 188f * s)
        }
        val bl = Path().apply {
            moveTo(88f * s, 324f * s)
            lineTo(88f * s, 388f * s)
            quadraticTo(88f * s, 424f * s, 124f * s, 424f * s)
            lineTo(188f * s, 424f * s)
        }
        val br = Path().apply {
            moveTo(324f * s, 424f * s)
            lineTo(388f * s, 424f * s)
            quadraticTo(424f * s, 424f * s, 424f * s, 388f * s)
            lineTo(424f * s, 324f * s)
        }
        drawPath(tl, brush = bracketBrush, style = stroke)
        drawPath(tr, brush = bracketBrush, style = stroke)
        drawPath(bl, brush = bracketBrush, style = stroke)
        drawPath(br, brush = bracketBrush, style = stroke)

        // Top face
        val topFace = Path().apply {
            moveTo(256f * s, 136f * s)
            lineTo(352f * s, 191f * s)
            lineTo(256f * s, 246f * s)
            lineTo(160f * s, 191f * s)
            close()
        }
        drawPath(
            topFace,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF22D3EE), Color(0xFF0EA5E9)),
                start = Offset(170f * s, 130f * s),
                end = Offset(342f * s, 230f * s)
            )
        )
        val topFacet = Path().apply {
            moveTo(256f * s, 136f * s)
            lineTo(352f * s, 191f * s)
            lineTo(256f * s, 191f * s)
            close()
        }
        drawPath(topFacet, color = Color(0xFF0284C7), alpha = 0.45f)

        // Left face
        val leftFace = Path().apply {
            moveTo(154f * s, 202f * s)
            lineTo(250f * s, 257f * s)
            lineTo(250f * s, 368f * s)
            lineTo(154f * s, 313f * s)
            close()
        }
        drawPath(
            leftFace,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF06B6D4), Color(0xFF2563EB)),
                start = Offset(150f * s, 195f * s),
                end = Offset(250f * s, 370f * s)
            )
        )
        val leftFacet = Path().apply {
            moveTo(154f * s, 202f * s)
            lineTo(250f * s, 368f * s)
            lineTo(154f * s, 313f * s)
            close()
        }
        drawPath(leftFacet, color = Color(0xFF1D4ED8), alpha = 0.35f)

        // Right face
        val rightFace = Path().apply {
            moveTo(358f * s, 202f * s)
            lineTo(262f * s, 257f * s)
            lineTo(262f * s, 368f * s)
            lineTo(358f * s, 313f * s)
            close()
        }
        drawPath(
            rightFace,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF2563EB), Color(0xFF312E81)),
                start = Offset(262f * s, 195f * s),
                end = Offset(362f * s, 370f * s)
            )
        )
        val rightFacet = Path().apply {
            moveTo(358f * s, 202f * s)
            lineTo(262f * s, 368f * s)
            lineTo(358f * s, 313f * s)
            close()
        }
        drawPath(rightFacet, color = Color(0xFF1E1B4B), alpha = 0.4f)

        // Package tape accent
        val tapeTop = Path().apply {
            moveTo(201f * s, 168f * s)
            lineTo(221f * s, 156f * s)
            lineTo(317f * s, 211f * s)
            lineTo(297f * s, 223f * s)
            close()
        }
        drawPath(tapeTop, color = Color(0xFF1E3A8A))

        val tapeSide = Path().apply {
            moveTo(297f * s, 223f * s)
            lineTo(317f * s, 211f * s)
            lineTo(317f * s, 258f * s)
            lineTo(297f * s, 270f * s)
            close()
        }
        drawPath(tapeSide, color = Color(0xFF172554))
    }
}

@Composable
fun OneStockWordmark(modifier: Modifier = Modifier) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = onSurface, fontWeight = FontWeight.SemiBold)) {
                append("One")
            }
            withStyle(SpanStyle(color = onSurfaceVariant, fontWeight = FontWeight.SemiBold)) {
                append("Stock")
            }
        },
        style = MaterialTheme.typography.titleLarge,
        modifier = modifier
    )
}

@Composable
fun studioOutlinedFieldColors(): TextFieldColors {
    val ext = LocalOneStockColors.current
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = ext.cardSurface,
        unfocusedContainerColor = ext.cardSurface,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        cursorColor = MaterialTheme.colorScheme.primary
    )
}

@OptIn(ExperimentalCoroutinesApi::class)
private val Base64DecodeDispatcher = Dispatchers.Default.limitedParallelism(2)

private fun base64Fingerprint(base64: String, maxSidePx: Int): String {
    val len = base64.length
    if (len <= 96) return "${maxSidePx}_${len}_$base64"
    val p1 = len / 3
    val p2 = (len * 2) / 3
    return buildString(112) {
        append(maxSidePx).append('_').append(len).append('_')
        append(base64, 0, 24)
        append(base64, p1, p1 + 24)
        append(base64, p2, p2 + 24)
        append(base64, len - 24, len)
    }
}

private object Base64BitmapMemoryCache {
    private val maxKb = (Runtime.getRuntime().maxMemory() / 1024L / 8L)
        .toInt()
        .coerceIn(8 * 1024, 32 * 1024)

    private val cache = object : LruCache<String, ImageBitmap>(maxKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return (value.asAndroidBitmap().allocationByteCount / 1024).coerceAtLeast(1)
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
        while ((options.outWidth / (sampleSize * 2)) >= maxSidePx ||
            (options.outHeight / (sampleSize * 2)) >= maxSidePx
        ) {
            sampleSize *= 2
        }
        options.inJustDecodeBounds = false
        options.inSampleSize = sampleSize
    }
    options.inPreferredConfig = Bitmap.Config.RGB_565
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
}

private val MlFullSizeImageRegex = Regex(
    "(https?://[^/]*mlstatic\\.com/[^?#]+?)-[OF]\\.(jpg|jpeg|webp)(?=\\?|$)",
    RegexOption.IGNORE_CASE
)

private val FailedMlFastThumbs: MutableSet<String> = ConcurrentHashMap.newKeySet()

private fun markFastThumbFailed(url: String) {
    if (FailedMlFastThumbs.size > 2048) {
        FailedMlFastThumbs.clear()
    }
    FailedMlFastThumbs.add(url)
}

private fun toFastGridThumbnailUrl(rawUrl: String, targetSizePx: Int): String {
    if (targetSizePx <= 0 || targetSizePx > 480) return rawUrl
    val candidate = MlFullSizeImageRegex.replace(rawUrl) { match ->
        "${match.groupValues[1]}-I.${match.groupValues[2]}"
    }
    return if (candidate != rawUrl && FailedMlFastThumbs.contains(candidate)) rawUrl else candidate
}

@Composable
fun ProductThumbnailImage(
    remoteUrl: String?,
    localBase64: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    targetSizePx: Int = 360
) {
    val ext = LocalOneStockColors.current
    val bgColor = ext.mediaSurface
    val context = LocalContext.current
    when {
        !remoteUrl.isNullOrBlank() -> {
            val fastThumbUrl = remember(remoteUrl, targetSizePx) {
                toFastGridThumbnailUrl(remoteUrl, targetSizePx)
            }
            val hasSeparateFallback = fastThumbUrl != remoteUrl
            var useFallbackUrl by remember(remoteUrl, targetSizePx) { mutableStateOf(false) }
            var remoteError by remember(remoteUrl, targetSizePx) { mutableStateOf(false) }
            val activeUrl = if (useFallbackUrl || !hasSeparateFallback) remoteUrl else fastThumbUrl

            val request = remember(activeUrl, targetSizePx, context) {
                ImageRequest.Builder(context)
                    .data(activeUrl)
                    .memoryCacheKey("${targetSizePx}_$activeUrl")
                    .diskCacheKey(activeUrl)
                    .crossfade(false)
                    .apply {
                        if (targetSizePx > 0) {
                            size(targetSizePx)
                            precision(Precision.INEXACT)
                        }
                    }
                    .build()
            }

            when {
                remoteError && !localBase64.isNullOrBlank() -> {
                    Base64Image(
                        base64 = localBase64,
                        contentDescription = contentDescription,
                        modifier = modifier,
                        contentScale = contentScale,
                        maxSidePx = targetSizePx
                    )
                }
                remoteError -> {
                    PlaceholderPartBox(modifier = modifier)
                }
                else -> {
                    AsyncImage(
                        model = request,
                        contentDescription = contentDescription,
                        contentScale = contentScale,
                        modifier = modifier.background(bgColor),
                        onSuccess = {
                            if (remoteError) remoteError = false
                        },
                        onError = {
                            if (hasSeparateFallback && !useFallbackUrl) {
                                markFastThumbFailed(fastThumbUrl)
                                useFallbackUrl = true
                            } else {
                                remoteError = true
                            }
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
    maxSidePx: Int = 360
) {
    val cacheKey = remember(base64, maxSidePx) { base64Fingerprint(base64, maxSidePx) }
    val cachedBitmap = remember(cacheKey) { Base64BitmapMemoryCache.get(cacheKey) }
    if (cachedBitmap != null) {
        Image(
            bitmap = cachedBitmap,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
        return
    }
    val imageBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = cacheKey) {
        val decoded = withContext(Base64DecodeDispatcher) {
            decodeSampledBase64Bitmap(base64, maxSidePx)
        }
        if (decoded != null) {
            Base64BitmapMemoryCache.put(cacheKey, decoded)
        }
        value = decoded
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
    val ext = LocalOneStockColors.current
    Box(
        modifier = modifier.background(ext.mediaSurface),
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
    val ext = LocalOneStockColors.current
    val channel = SaleChannel.fromCode(channelCode)
    val (bg, fg, border) = when (channel) {
        SaleChannel.ML -> Triple(ext.warningContainer, ext.onWarningContainer, ext.warning.copy(alpha = 0.35f))
        SaleChannel.FB -> Triple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        SaleChannel.DIRECT -> Triple(ext.successContainer, ext.onSuccessContainer, ext.success.copy(alpha = 0.35f))
    }
    Surface(
        modifier = modifier,
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(0.75.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (channel == SaleChannel.ML) {
                Image(
                    painter = painterResource(id = R.drawable.ic_mercadolibre_logo),
                    contentDescription = "Mercado Libre",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(width = 16.dp, height = 12.dp)
                )
            }
            Text(
                text = channel.shortLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InstrumentSansFontFamily,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

private data class BadgePalette(
    val label: String,
    val bg: Color,
    val fg: Color
)

private val StockBadgeShape = RoundedCornerShape(999.dp)

@Composable
fun StockBadge(
    stock: Long,
    lowStockThreshold: Long,
    modifier: Modifier = Modifier,
    compactStatusOnly: Boolean = false
) {
    val ext = LocalOneStockColors.current
    val palette = when {
        stock <= 0L -> BadgePalette("Agotado", ext.badgeOutBg, ext.badgeOutFg)
        stock <= lowStockThreshold -> BadgePalette(
            if (compactStatusOnly) "Stock bajo" else "Stock bajo: $stock",
            ext.badgeWarningBg,
            ext.badgeWarningFg
        )
        else -> BadgePalette(
            if (compactStatusOnly) "Disponible" else "Disponible: $stock",
            ext.badgeAvailableBg,
            ext.badgeAvailableFg
        )
    }
    Box(
        modifier = modifier
            .background(palette.bg, StockBadgeShape)
            .border(1.dp, palette.fg.copy(alpha = 0.22f), StockBadgeShape)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = palette.label,
            color = palette.fg,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            softWrap = false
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

@Composable
fun rememberSkeletonPulseAlpha(label: String = "skeleton_pulse"): Float {
    val transition = rememberInfiniteTransition(label = label)
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "${label}_alpha"
    )
    return alpha
}

/**
 * Animated two-position sliding toggle for sale delivery mode:
 * - Left (`isPendingShipment = false`): "Entrega" (in-person / direct delivery)
 * - Right (`isPendingShipment = true`): "Enviar" (queued in Pedidos por enviar)
 */
@Composable
fun DeliveryModeToggle(
    isPendingShipment: Boolean,
    onModeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    helperText: String? = null
) {
    val ext = LocalOneStockColors.current
    val thumbBg by animateColorAsState(
        targetValue = if (isPendingShipment) ext.warningContainer else ext.successContainer,
        animationSpec = tween(durationMillis = 200),
        label = "delivery_mode_thumb_bg"
    )
    val thumbBorder by animateColorAsState(
        targetValue = if (isPendingShipment) ext.warning else ext.success,
        animationSpec = tween(durationMillis = 200),
        label = "delivery_mode_thumb_border"
    )
    val entregaTint by animateColorAsState(
        targetValue = if (!isPendingShipment) ext.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 180),
        label = "delivery_mode_entrega_tint"
    )
    val enviarTint by animateColorAsState(
        targetValue = if (isPendingShipment) ext.onWarningContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 180),
        label = "delivery_mode_enviar_tint"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ext.surfaceInput,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            ) {
                val segmentWidth = maxWidth / 2f
                val thumbOffset by animateDpAsState(
                    targetValue = if (isPendingShipment) segmentWidth else 0.dp,
                    animationSpec = tween(durationMillis = 220),
                    label = "delivery_mode_thumb_offset"
                )

                Box(
                    modifier = Modifier
                        .offset(x = thumbOffset)
                        .width(segmentWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(thumbBg)
                        .border(1.25.dp, thumbBorder.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = enabled) { onModeChange(false) }
                            .semantics {
                                role = Role.RadioButton
                                selected = !isPendingShipment
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Storefront,
                            contentDescription = null,
                            tint = if (enabled) entregaTint else entregaTint.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Entrega",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (!isPendingShipment) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (enabled) entregaTint else entregaTint.copy(alpha = 0.5f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = enabled) { onModeChange(true) }
                            .semantics {
                                role = Role.RadioButton
                                selected = isPendingShipment
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalShipping,
                            contentDescription = null,
                            tint = if (enabled) enviarTint else enviarTint.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Enviar",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isPendingShipment) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (enabled) enviarTint else enviarTint.copy(alpha = 0.5f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        if (!helperText.isNullOrBlank()) {
            Text(
                text = helperText,
                style = MaterialTheme.typography.labelSmall,
                color = if (isPendingShipment) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}
