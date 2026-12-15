package com.example.ui.components

import android.graphics.BitmapFactory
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.data.model.SaleChannel
import com.example.data.share.ShareListingHelper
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

@Composable
fun ProductThumbnailImage(
    remoteUrl: String?,
    localBase64: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val bgColor = MaterialTheme.colorScheme.surfaceVariant
    when {
        !remoteUrl.isNullOrBlank() -> {
            SubcomposeAsyncImage(
                model = remoteUrl,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier.background(bgColor),
                loading = {
                    PlaceholderPartBox(modifier = Modifier.fillMaxSize())
                },
                error = {
                    if (!localBase64.isNullOrBlank()) {
                        Base64Image(localBase64, contentDescription, modifier.fillMaxSize(), contentScale)
                    } else {
                        PlaceholderPartBox(modifier = Modifier.fillMaxSize())
                    }
                }
            )
        }
        !localBase64.isNullOrBlank() -> {
            Base64Image(localBase64, contentDescription, modifier, contentScale)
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
    contentScale: ContentScale = ContentScale.Crop
) {
    val imageBitmap = remember(base64) {
        ShareListingHelper.decodeBase64Bytes(base64)?.let { bytes ->
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }
    }
    if (imageBitmap != null) {
        Image(
            bitmap = imageBitmap,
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
