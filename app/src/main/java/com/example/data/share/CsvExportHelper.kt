package com.example.data.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.model.ExpenseRecord
import com.example.data.model.Product
import com.example.data.model.SaleRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object CsvExportHelper {

    private const val UTF8_BOM = "\uFEFF"

    private fun csvCell(raw: String?): String {
        val value = raw.orEmpty()
        val needsQuotes = value.contains(',') || value.contains('"') ||
            value.contains('\n') || value.contains('\r')
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun num(value: Double): String = String.format(Locale.US, "%.2f", value)

    fun buildSalesAndExpensesCsv(
        sales: List<SaleRecord>,
        expenses: List<ExpenseRecord> = emptyList()
    ): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.append(
            "Tipo,Fecha,Producto/Concepto,Canal/Categoría,Cantidad,Precio Unit. USD," +
                "Total USD,Comisión USD,Ganancia Neta USD,Estado Pago,Abonado USD," +
                "Método Pago,Estado Envío,Agencia,Guía,Cliente,Teléfono,Nota\n"
        )
        for (sale in sales) {
            val payState = when {
                sale.isPaid -> "Pagado"
                sale.isPartiallyPaid -> "Abono parcial"
                else -> "Por pagar"
            }
            val shipState = when {
                sale.isPendingShipment -> "Por enviar"
                sale.wasShipped -> "Enviado"
                else -> "Entregado"
            }
            sb.append(
                listOf(
                    csvCell("Venta"),
                    csvCell(sale.dayKey),
                    csvCell(sale.productTitle),
                    csvCell(sale.saleChannel.label),
                    sale.quantity.toString(),
                    num(sale.unitSalePriceUsd),
                    num(sale.totalRevenueUsd),
                    num(sale.inferredCommissionUsd),
                    num(sale.totalProfitUsd),
                    csvCell(payState),
                    num(sale.effectivePaidAmountUsd),
                    csvCell(sale.paymentMethod),
                    csvCell(shipState),
                    csvCell(sale.shippingCarrier),
                    csvCell(sale.trackingNumber),
                    csvCell(sale.customerName),
                    csvCell(sale.customerPhone),
                    csvCell(sale.customerNote)
                ).joinToString(",")
            ).append('\n')
        }
        for (expense in expenses) {
            sb.append(
                listOf(
                    csvCell("Gasto"),
                    csvCell(expense.dayKey),
                    csvCell(expense.title),
                    csvCell(expense.category),
                    "1",
                    num(-expense.amountUsd),
                    num(-expense.amountUsd),
                    "0.00",
                    num(-expense.amountUsd),
                    csvCell("Pagado"),
                    num(expense.amountUsd),
                    csvCell(""),
                    csvCell(""),
                    csvCell(""),
                    csvCell(""),
                    csvCell(""),
                    csvCell(""),
                    csvCell(expense.note)
                ).joinToString(",")
            ).append('\n')
        }
        return sb.toString()
    }

    fun buildInventoryCsv(products: List<Product>): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.append(
            "SKU,Título,Stock,Stock Mínimo,Costo USD,Precio Venta USD," +
                "Capital Costo USD,Valor Venta USD,Ubicación,Compatibilidad\n"
        )
        for (product in products) {
            val stock = product.stock.coerceAtLeast(0L)
            sb.append(
                listOf(
                    csvCell(product.sku),
                    csvCell(product.title),
                    stock.toString(),
                    product.lowStockThreshold.toString(),
                    num(product.costUsd),
                    num(product.salePriceUsd),
                    num(product.costUsd * stock),
                    num(product.salePriceUsd * stock),
                    csvCell(product.warehouseLocation),
                    csvCell(product.vehicleCompatibility)
                ).joinToString(",")
            ).append('\n')
        }
        return sb.toString()
    }

    suspend fun exportSalesAndExpensesCsv(
        context: Context,
        periodLabel: String,
        sales: List<SaleRecord>,
        expenses: List<ExpenseRecord> = emptyList()
    ): Result<Unit> {
        val safeLabel = sanitizeFilePart(periodLabel).ifEmpty { "general" }
        val stamp = dateStamp()
        val fileName = "OneStock_Ventas_${safeLabel}_$stamp.csv"
        val content = buildSalesAndExpensesCsv(sales, expenses)
        return shareCsvFile(context, fileName, content, "Exportar ventas ($periodLabel)")
    }

    suspend fun exportInventoryCsv(
        context: Context,
        products: List<Product>
    ): Result<Unit> {
        val fileName = "OneStock_Inventario_${dateStamp()}.csv"
        val content = buildInventoryCsv(products)
        return shareCsvFile(context, fileName, content, "Exportar inventario CSV")
    }

    private suspend fun shareCsvFile(
        context: Context,
        fileName: String,
        csvContent: String,
        chooserTitle: String
    ): Result<Unit> = try {
        val uri = withContext(Dispatchers.IO) {
            val outDir = File(context.cacheDir, "shared_listings").apply {
                if (!exists()) mkdirs()
            }
            val cutoff = System.currentTimeMillis() - 86_400_000L
            outDir.listFiles()?.forEach { file ->
                if (file.extension.equals("csv", ignoreCase = true) && file.lastModified() < cutoff) {
                    file.delete()
                }
            }
            val file = File(outDir, fileName)
            FileOutputStream(file).use { stream ->
                stream.write(csvContent.toByteArray(StandardCharsets.UTF_8))
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            clipData = ClipData.newUri(context.contentResolver, fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun dateStamp(): String = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("America/Caracas")
    }.format(Date())

    private fun sanitizeFilePart(raw: String): String =
        Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
            .take(24)
}
