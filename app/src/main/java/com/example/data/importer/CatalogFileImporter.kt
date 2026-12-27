package com.example.data.importer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.text.Normalizer
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

data class ImportedCatalogRow(
    val title: String = "",
    val sku: String = "",
    val vehicleCompatibility: String = "",
    val warehouseLocation: String = "",
    val costUsd: Double? = null,
    val salePriceUsd: Double? = null,
    val stock: Long = 1L,
    val lowStockThreshold: Long = 2L,
    val description: String = "",
    val photoUrls: List<String> = emptyList(),
    val mlUrl: String? = null
)

data class CatalogFileImportResult(
    val fileName: String,
    val rows: List<ImportedCatalogRow>
)

object CatalogFileImporter {

    private const val MAX_FILE_BYTES = 12 * 1024 * 1024 // 12 MB safety cap

    fun parseFromUri(context: Context, uri: Uri): Result<CatalogFileImportResult> {
        return try {
            val fileName = resolveFileName(context, uri)
            val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val raw = stream.readBytes()
                if (raw.size > MAX_FILE_BYTES) {
                    throw IllegalArgumentException("El archivo supera el límite de 12 MB.")
                }
                raw
            } ?: return Result.failure(IllegalArgumentException("No se pudo abrir el archivo seleccionado."))

            val mime = context.contentResolver.getType(uri).orEmpty().lowercase(Locale.US)
            val rows = parseBytes(bytes = bytes, fileName = fileName, mimeType = mime)
            if (rows.isEmpty()) {
                Result.failure(
                    IllegalArgumentException("No se encontraron productos ni enlaces válidos en \"$fileName\".")
                )
            } else {
                Result.success(CatalogFileImportResult(fileName = fileName, rows = rows))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseBytes(
        bytes: ByteArray,
        fileName: String = "",
        mimeType: String = ""
    ): List<ImportedCatalogRow> {
        if (bytes.isEmpty()) return emptyList()

        // Legacy binary .xls (OLE2 compound file signature: D0 CF 11 E0 A1 B1 1A E1)
        if (bytes.size >= 4 &&
            bytes[0] == 0xD0.toByte() &&
            bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() &&
            bytes[3] == 0xE0.toByte()
        ) {
            throw IllegalArgumentException(
                "El formato Excel antiguo (.xls) no es compatible. Guárdalo como .xlsx, .csv o .json."
            )
        }

        val lowerName = fileName.lowercase(Locale.US)
        val isZipSignature = bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()

        if (isZipSignature ||
            lowerName.endsWith(".xlsx") ||
            mimeType.contains("spreadsheetml")
        ) {
            return parseXlsx(ByteArrayInputStream(bytes))
        }

        val text = decodeUtf8StrippingBom(bytes).trim()
        if (text.isEmpty()) return emptyList()

        val looksLikeJson = lowerName.endsWith(".json") ||
            mimeType.contains("json") ||
            text.startsWith("[") ||
            text.startsWith("{")

        return if (looksLikeJson) {
            parseJson(text)
        } else {
            parseCsv(text)
        }
    }

    fun parseJson(rawText: String): List<ImportedCatalogRow> {
        val cleaned = rawText.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) return emptyList()
        val parsed = SimpleJsonParser(cleaned).parseValue()
        val results = mutableListOf<ImportedCatalogRow>()

        when (parsed) {
            is List<*> -> collectFromJsonList(parsed, results)
            is Map<*, *> -> {
                val arrayKeys = listOf(
                    "items", "products", "publications", "publicaciones",
                    "productos", "repuestos", "inventory", "inventario", "data", "rows"
                )
                val matchedList = arrayKeys.firstNotNullOfOrNull { key ->
                    parsed[key] as? List<*>
                } ?: parsed.values.firstOrNull { it is List<*> } as? List<*>

                if (matchedList != null) {
                    collectFromJsonList(matchedList, results)
                } else {
                    rowFromJsonMap(parsed)?.let { results.add(it) }
                }
            }
            is String -> {
                val url = MercadoLibreImporter.extractAllUrlsStatic(parsed).firstOrNull()
                if (url != null) {
                    results.add(ImportedCatalogRow(mlUrl = url))
                }
            }
        }
        return results
    }

    fun parseCsv(rawText: String): List<ImportedCatalogRow> {
        val text = rawText.removePrefix("\uFEFF")
        val lines = text.lineSequence().map { it.trimEnd('\r') }.filter { it.isNotBlank() }.toList()
        if (lines.isEmpty()) return emptyList()

        val delimiter = detectCsvDelimiter(lines.first())
        val parsedRows = parseDelimitedRecords(text, delimiter)
        return rowsFromTable(parsedRows)
    }

    fun parseXlsx(inputStream: InputStream): List<ImportedCatalogRow> {
        var sharedStringsXml: ByteArray? = null
        val sheetEntries = mutableListOf<Pair<String, ByteArray>>()

        ZipInputStream(inputStream).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.lowercase(Locale.US)
                if (!entry.isDirectory) {
                    when {
                        name == "xl/sharedstrings.xml" -> sharedStringsXml = zip.readBytes()
                        name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml") -> {
                            sheetEntries.add(name to zip.readBytes())
                        }
                    }
                }
                zip.closeEntry()
            }
        }

        if (sheetEntries.isEmpty()) {
            throw IllegalArgumentException("El archivo Excel (.xlsx) no contiene hojas de cálculo.")
        }

        val sharedStrings = sharedStringsXml?.let { parseSharedStringsXml(it) } ?: emptyList()
        val primarySheet = sheetEntries.firstOrNull { it.first == "xl/worksheets/sheet1.xml" }?.second
            ?: sheetEntries.minByOrNull { it.first }?.second
            ?: throw IllegalArgumentException("El archivo Excel (.xlsx) no contiene hojas válidas.")

        val table = parseWorksheetXml(primarySheet, sharedStrings)
        return rowsFromTable(table)
    }

    private fun parseSharedStringsXml(bytes: ByteArray): List<String> {
        val doc = newXmlDocument(bytes)
        val siNodes = doc.getElementsByTagName("*")
        val strings = mutableListOf<String>()
        for (i in 0 until siNodes.length) {
            val node = siNodes.item(i)
            if (node is Element && localTagName(node) == "si") {
                val textBuilder = StringBuilder()
                collectTextTags(node, textBuilder)
                strings.add(textBuilder.toString())
            }
        }
        return strings
    }

    private fun collectTextTags(element: Element, out: StringBuilder) {
        val children = element.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child.nodeType == Node.ELEMENT_NODE && child is Element) {
                if (localTagName(child) == "t") {
                    out.append(child.textContent.orEmpty())
                } else {
                    collectTextTags(child, out)
                }
            }
        }
    }

    private fun parseWorksheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val doc = newXmlDocument(bytes)
        val allElements = doc.getElementsByTagName("*")
        val rows = mutableListOf<List<String>>()

        for (i in 0 until allElements.length) {
            val rowNode = allElements.item(i)
            if (rowNode !is Element || localTagName(rowNode) != "row") continue

            val currentRow = mutableMapOf<Int, String>()
            val rowChildren = rowNode.childNodes
            for (j in 0 until rowChildren.length) {
                val cellNode = rowChildren.item(j)
                if (cellNode !is Element || localTagName(cellNode) != "c") continue

                val ref = cellNode.getAttribute("r")
                val colIdx = columnIndexFromCellRef(ref) ?: (currentRow.keys.maxOrNull()?.plus(1) ?: 0)
                val cellType = cellNode.getAttribute("t")

                var valueText = ""
                val cellChildren = cellNode.childNodes
                for (k in 0 until cellChildren.length) {
                    val child = cellChildren.item(k)
                    if (child !is Element) continue
                    when (localTagName(child)) {
                        "v" -> {
                            val rawVal = child.textContent.orEmpty().trim()
                            valueText = if (cellType == "s") {
                                rawVal.toIntOrNull()?.let { idx -> sharedStrings.getOrNull(idx) }.orEmpty()
                            } else {
                                rawVal
                            }
                        }
                        "is" -> {
                            val inlineBuilder = StringBuilder()
                            collectTextTags(child, inlineBuilder)
                            valueText = inlineBuilder.toString()
                        }
                        "t" -> {
                            valueText += child.textContent.orEmpty()
                        }
                    }
                }
                if (valueText.isNotBlank()) {
                    currentRow[colIdx] = valueText.trim()
                }
            }

            if (currentRow.isNotEmpty()) {
                val maxCol = currentRow.keys.maxOrNull() ?: 0
                rows.add((0..maxCol).map { currentRow[it].orEmpty() })
            }
        }
        return rows
    }

    private fun newXmlDocument(bytes: ByteArray) = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = false
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
    }.newDocumentBuilder().parse(ByteArrayInputStream(bytes))

    private fun localTagName(element: Element): String {
        val raw = element.tagName
        val colon = raw.indexOf(':')
        return if (colon >= 0) raw.substring(colon + 1) else raw
    }

    private fun columnIndexFromCellRef(ref: String?): Int? {
        if (ref.isNullOrBlank()) return null
        var idx = 0
        var hasLetters = false
        for (ch in ref) {
            if (ch in 'A'..'Z' || ch in 'a'..'z') {
                hasLetters = true
                idx = idx * 26 + (ch.uppercaseChar() - 'A' + 1)
            } else {
                break
            }
        }
        return if (hasLetters) idx - 1 else null
    }

    private fun rowsFromTable(table: List<List<String>>): List<ImportedCatalogRow> {
        val nonEmpty = table.filter { row -> row.any { it.isNotBlank() } }
        if (nonEmpty.isEmpty()) return emptyList()

        val firstRow = nonEmpty.first()
        val normalizedFirst = firstRow.map(::normalizeKey)
        val hasRecognizedHeader = normalizedFirst.any { key ->
            key in KNOWN_HEADER_KEYS
        }

        // If no header row is recognized, check if rows contain ML URLs directly (1-column URL spreadsheet)
        if (!hasRecognizedHeader) {
            return nonEmpty.mapNotNull { row ->
                val joined = row.joinToString(" ").trim()
                val url = MercadoLibreImporter.extractAllUrlsStatic(joined).firstOrNull()
                if (url != null) {
                    val maybeLoc = row.getOrNull(1)?.trim().orEmpty()
                    ImportedCatalogRow(
                        warehouseLocation = maybeLoc.take(120),
                        mlUrl = url
                    )
                } else if (row.firstOrNull()?.isNotBlank() == true) {
                    ImportedCatalogRow(
                        title = row.first().trim().take(160),
                        salePriceUsd = parsePriceOrNull(row.getOrNull(1)),
                        stock = parseStock(row.getOrNull(2)),
                        warehouseLocation = row.getOrNull(3)?.trim().orEmpty().take(120)
                    )
                } else {
                    null
                }
            }
        }

        val headers = normalizedFirst
        return nonEmpty.drop(1).mapNotNull { cells ->
            val map = linkedMapOf<String, String>()
            headers.forEachIndexed { idx, header ->
                if (header.isNotBlank()) {
                    val value = cells.getOrNull(idx)?.trim().orEmpty()
                    if (value.isNotBlank()) {
                        map[header] = value
                    }
                }
            }
            rowFromNormalizedMap(map)
        }
    }

    private fun collectFromJsonList(list: List<*>, out: MutableList<ImportedCatalogRow>) {
        for (elem in list) {
            when (elem) {
                is Map<*, *> -> rowFromJsonMap(elem)?.let { out.add(it) }
                is String -> {
                    val url = MercadoLibreImporter.extractAllUrlsStatic(elem).firstOrNull()
                    if (url != null) {
                        out.add(ImportedCatalogRow(mlUrl = url))
                    } else if (elem.isNotBlank()) {
                        out.add(ImportedCatalogRow(title = elem.trim().take(160)))
                    }
                }
            }
        }
    }

    private fun rowFromJsonMap(obj: Map<*, *>): ImportedCatalogRow? {
        val normalized = linkedMapOf<String, String>()
        val photoCandidates = mutableListOf<String>()
        for ((rawKeyAny, rawValue) in obj) {
            val rawKey = rawKeyAny?.toString() ?: continue
            if (rawValue == null) continue
            val normKey = normalizeKey(rawKey)
            if (rawValue is List<*> && normKey in PHOTO_KEYS) {
                for (item in rawValue) {
                    val u = item?.toString()?.trim().orEmpty()
                    if (u.startsWith("http", ignoreCase = true)) {
                        photoCandidates.add(u)
                    }
                }
            } else {
                val textVal = rawValue.toString().trim()
                if (textVal.isNotBlank()) {
                    normalized[normKey] = textVal
                }
            }
        }
        return rowFromNormalizedMap(normalized, extraPhotos = photoCandidates)
    }

    private fun rowFromNormalizedMap(
        map: Map<String, String>,
        extraPhotos: List<String> = emptyList()
    ): ImportedCatalogRow? {
        fun firstOf(keys: Set<String>): String? =
            keys.firstNotNullOfOrNull { k -> map[k]?.takeIf { it.isNotBlank() } }

        val rawUrl = firstOf(ML_URL_KEYS)
        val mlUrl = rawUrl?.let { MercadoLibreImporter.extractAllUrlsStatic(it).firstOrNull() ?: it.takeIf { s -> s.startsWith("http", true) } }
        val title = firstOf(TITLE_KEYS).orEmpty().take(160)
        val sku = firstOf(SKU_KEYS).orEmpty().take(60)
        val vehicle = firstOf(VEHICLE_KEYS).orEmpty().take(200)
        val warehouseLocation = firstOf(WAREHOUSE_KEYS).orEmpty().take(120)
        val description = firstOf(DESCRIPTION_KEYS).orEmpty().take(5000)
        val costUsd = parsePriceOrNull(firstOf(COST_KEYS))
        val salePriceUsd = parsePriceOrNull(firstOf(SALE_PRICE_KEYS))
        val stock = parseStock(firstOf(STOCK_KEYS))
        val lowStock = parseStock(firstOf(LOW_STOCK_KEYS), defaultVal = 2L).coerceIn(0L, 1000L)

        val inlinePhotos = firstOf(PHOTO_KEYS)
            ?.let { MercadoLibreImporter.extractAllPhotoUrlsStatic(it) }
            .orEmpty()
        val allPhotos = (extraPhotos + inlinePhotos).distinct()

        if (title.isBlank() && mlUrl.isNullOrBlank()) {
            return null
        }

        return ImportedCatalogRow(
            title = title,
            sku = sku,
            vehicleCompatibility = vehicle,
            warehouseLocation = warehouseLocation,
            costUsd = costUsd,
            salePriceUsd = salePriceUsd,
            stock = stock,
            lowStockThreshold = lowStock,
            description = description,
            photoUrls = allPhotos,
            mlUrl = mlUrl
        )
    }

    private fun parsePriceOrNull(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.replace(Regex("[^0-9.,-]"), "").trim()
        if (cleaned.isEmpty()) return null
        val normalized = if (cleaned.contains(',') && cleaned.contains('.')) {
            if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
                cleaned.replace(".", "").replace(',', '.')
            } else {
                cleaned.replace(",", "")
            }
        } else if (cleaned.contains(',')) {
            val parts = cleaned.split(',')
            if (parts.size == 2 && parts[1].length <= 2) {
                "${parts[0]}.${parts[1]}"
            } else {
                cleaned.replace(",", "")
            }
        } else {
            cleaned
        }
        return normalized.toDoubleOrNull()?.coerceIn(0.0, 1_000_000.0)
    }

    private fun parseStock(raw: String?, defaultVal: Long = 1L): Long {
        if (raw.isNullOrBlank()) return defaultVal
        val digits = raw.trim().replace(",", ".").toDoubleOrNull()?.toLong()
            ?: raw.filter { it.isDigit() }.toLongOrNull()
        return (digits ?: defaultVal).coerceIn(0L, 1_000_000L)
    }

    private fun detectCsvDelimiter(headerLine: String): Char {
        val candidates = listOf(',', ';', '\t')
        return candidates.maxByOrNull { delim -> headerLine.count { it == delim } } ?: ','
    }

    private fun parseDelimitedRecords(text: String, delimiter: Char): List<List<String>> {
        val records = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val currentField = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < text.length && text[i + 1] == '"') {
                            currentField.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        currentField.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == delimiter -> {
                    currentRow.add(currentField.toString().trim())
                    currentField.clear()
                }
                ch == '\n' -> {
                    currentRow.add(currentField.toString().trim())
                    currentField.clear()
                    if (currentRow.any { it.isNotBlank() }) {
                        records.add(currentRow.toList())
                    }
                    currentRow.clear()
                }
                ch == '\r' -> Unit
                else -> currentField.append(ch)
            }
            i++
        }
        if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentField.toString().trim())
            if (currentRow.any { it.isNotBlank() }) {
                records.add(currentRow.toList())
            }
        }
        return records
    }

    private fun decodeUtf8StrippingBom(bytes: ByteArray): String {
        val start = if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) 3 else 0
        return String(bytes, start, bytes.size - start, StandardCharsets.UTF_8)
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) return@runCatching cursor.getString(idx)
                    }
                    null
                }
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment
            ?: "archivo"
    }

    private fun normalizeKey(raw: String): String {
        val decomposed = Normalizer.normalize(raw.trim().lowercase(Locale.US), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9]"), "")
    }

    private val TITLE_KEYS = setOf(
        "title", "titulo", "name", "nombre", "producto", "repuesto", "pieza", "articulo", "item"
    )
    private val SKU_KEYS = setOf(
        "sku", "codigo", "code", "partnumber", "numeroparte", "codigoparte", "referencia", "ref"
    )
    private val VEHICLE_KEYS = setOf(
        "vehiclecompatibility", "vehiculo", "vehiculos", "compatibilidad", "aplica", "modelo", "marca"
    )
    private val WAREHOUSE_KEYS = setOf(
        "warehouselocation", "ubicacion", "ubicacionenalmacen", "ubicacionalmacen",
        "estante", "almacen", "bodega", "pasillo", "location", "shelf", "bin", "rack"
    )
    private val COST_KEYS = setOf(
        "costusd", "costo", "cost", "preciocompra", "costousd"
    )
    private val SALE_PRICE_KEYS = setOf(
        "salepriceusd", "price", "precio", "precioventa", "preciousd", "venta", "saleprice", "valor"
    )
    private val STOCK_KEYS = setOf(
        "stock", "cantidad", "qty", "quantity", "unidades", "existencia", "availablequantity"
    )
    private val LOW_STOCK_KEYS = setOf(
        "lowstockthreshold", "stockminimo", "minimo", "alerta"
    )
    private val DESCRIPTION_KEYS = setOf(
        "description", "descripcion", "detalle", "detalles", "notas", "nota"
    )
    private val PHOTO_KEYS = setOf(
        "photourls", "photos", "fotos", "foto", "imagen", "imagenes", "image", "thumbnail", "thumbnailurl"
    )
    private val ML_URL_KEYS = setOf(
        "mlurl", "url", "enlace", "enlaceml", "link", "permalink", "mercadolibre"
    )

    private val KNOWN_HEADER_KEYS = TITLE_KEYS + SKU_KEYS + VEHICLE_KEYS + WAREHOUSE_KEYS +
        COST_KEYS + SALE_PRICE_KEYS + STOCK_KEYS + LOW_STOCK_KEYS +
        DESCRIPTION_KEYS + PHOTO_KEYS + ML_URL_KEYS
}

private class SimpleJsonParser(private val src: String) {
    private var pos = 0

    fun parseValue(): Any? {
        skipWhitespace()
        if (pos >= src.length) return null
        return when (val ch = src[pos]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't', 'f' -> parseBoolean()
            'n' -> parseNull()
            '-', in '0'..'9' -> parseNumber()
            else -> throw IllegalArgumentException("JSON inválido cerca de '$ch' en posición $pos")
        }
    }

    private fun parseObject(): Map<String, Any?> {
        pos++ // '{'
        val map = linkedMapOf<String, Any?>()
        skipWhitespace()
        if (pos < src.length && src[pos] == '}') {
            pos++
            return map
        }
        while (pos < src.length) {
            skipWhitespace()
            if (pos >= src.length || src[pos] != '"') {
                throw IllegalArgumentException("Se esperaba clave JSON en posición $pos")
            }
            val key = parseString()
            skipWhitespace()
            if (pos >= src.length || src[pos] != ':') {
                throw IllegalArgumentException("Se esperaba ':' en posición $pos")
            }
            pos++
            val value = parseValue()
            map[key] = value
            skipWhitespace()
            if (pos < src.length && src[pos] == ',') {
                pos++
            } else if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            } else {
                throw IllegalArgumentException("Se esperaba ',' o '}' en posición $pos")
            }
        }
        return map
    }

    private fun parseArray(): List<Any?> {
        pos++ // '['
        val list = mutableListOf<Any?>()
        skipWhitespace()
        if (pos < src.length && src[pos] == ']') {
            pos++
            return list
        }
        while (pos < src.length) {
            list.add(parseValue())
            skipWhitespace()
            if (pos < src.length && src[pos] == ',') {
                pos++
            } else if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            } else {
                throw IllegalArgumentException("Se esperaba ',' o ']' en posición $pos")
            }
        }
        return list
    }

    private fun parseString(): String {
        pos++ // '"'
        val sb = StringBuilder()
        while (pos < src.length) {
            val ch = src[pos++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= src.length) break
                    when (val esc = src[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 <= src.length) {
                                val hex = src.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                        }
                        else -> sb.append(esc)
                    }
                }
                else -> sb.append(ch)
            }
        }
        throw IllegalArgumentException("Cadena JSON sin cerrar")
    }

    private fun parseBoolean(): Boolean {
        return if (src.startsWith("true", pos)) {
            pos += 4
            true
        } else if (src.startsWith("false", pos)) {
            pos += 5
            false
        } else {
            throw IllegalArgumentException("Booleano JSON inválido en posición $pos")
        }
    }

    private fun parseNull(): Any? {
        if (src.startsWith("null", pos)) {
            pos += 4
            return null
        }
        throw IllegalArgumentException("Valor JSON inválido en posición $pos")
    }

    private fun parseNumber(): String {
        val start = pos
        while (pos < src.length) {
            val ch = src[pos]
            if (ch in '0'..'9' || ch == '-' || ch == '+' || ch == '.' || ch == 'e' || ch == 'E') {
                pos++
            } else {
                break
            }
        }
        return src.substring(start, pos)
    }

    private fun skipWhitespace() {
        while (pos < src.length && src[pos].isWhitespace()) {
            pos++
        }
    }
}
