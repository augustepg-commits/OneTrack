package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Product
import com.example.data.model.SaleChannel
import com.example.data.share.ShareListingHelper
import com.example.ui.components.studioOutlinedFieldColors
import com.example.ui.theme.InstrumentSansFontFamily
import com.example.ui.theme.LocalOneStockColors
import com.example.ui.theme.OneStockMonoSmall

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterSaleSheet(
    product: Product,
    isSaving: Boolean,
    onConfirmSale: (quantity: Int, finalUnitPriceUsd: Double, channel: SaleChannel, customerNote: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalOneStockColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val maxQty = product.stock.toInt().coerceAtLeast(1)

    var quantity by remember(product.id) { mutableIntStateOf(1) }
    var unitPriceText by remember(product.id) {
        mutableStateOf(
            if (product.salePriceUsd > 0.0) String.format(java.util.Locale.US, "%.2f", product.salePriceUsd)
            else ""
        )
    }
    var customerNote by remember { mutableStateOf("") }

    val parsedPrice = unitPriceText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val totalRevenue = parsedPrice * quantity
    val totalProfit = (parsedPrice - product.costUsd) * quantity

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.topBarSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Registrar venta",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = product.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Cantidad",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Stock: ${product.stock}",
                        style = OneStockMonoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = { if (quantity > 1) quantity-- },
                        enabled = quantity > 1,
                        shape = CircleShape,
                        color = ext.surfaceInput,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Disminuir")
                        }
                    }
                    Text(
                        text = "$quantity",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = InstrumentSansFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    Surface(
                        onClick = { if (quantity < maxQty) quantity++ },
                        enabled = quantity < maxQty,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Add, contentDescription = "Aumentar")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = unitPriceText,
                onValueChange = { unitPriceText = it },
                label = { Text("Precio USD") },
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = InstrumentSansFontFamily,
                    fontFeatureSettings = "tnum"
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = studioOutlinedFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sale_unit_price_input")
            )

            OutlinedTextField(
                value = customerNote,
                onValueChange = { customerNote = it },
                label = { Text("Nota (opcional)") },
                placeholder = { Text("Cliente o envío...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = studioOutlinedFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ext.successContainer,
                border = BorderStroke(1.dp, ext.success.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Total",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.onSuccessContainer
                        )
                        Text(
                            text = ShareListingHelper.formatUsd(totalRevenue),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = InstrumentSansFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = ext.onSuccessContainer
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Ganancia",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.onSuccessContainer
                        )
                        Text(
                            text = "${if (totalProfit >= 0) "+" else ""}${ShareListingHelper.formatUsd(totalProfit)}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = InstrumentSansFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (totalProfit >= 0) ext.success else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Button(
                onClick = {
                    onConfirmSale(
                        quantity,
                        parsedPrice,
                        SaleChannel.DIRECT,
                        customerNote.trim().takeIf { it.isNotEmpty() }
                    )
                },
                enabled = !isSaving && parsedPrice >= 0.0 && product.stock >= quantity,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.success,
                    contentColor = ext.onSuccess
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_sale_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = ext.onSuccess,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Registrando...")
                } else {
                    Icon(Icons.Rounded.PointOfSale, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Confirmar (+${ShareListingHelper.formatUsd(totalProfit)})")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
