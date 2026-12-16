package com.example

import com.example.data.importer.CatalogFileImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CatalogFileImporterTest {

    @Test
    fun parseBytes_jsonArrayAndWrapperObject_parsesWarehouseAndMlUrls() {
        val jsonArray = """
            [
              {
                "titulo": "Pastillas de Freno Delanteras",
                "sku": "BRK-101",
                "ubicacion": "Estante B-04",
                "precio": 34.50,
                "stock": 8,
                "url": "https://articulo.mercadolibre.com.ve/MLV-789456123-pastillas-_JM"
              },
              {
                "title": "Sensor Óptico M12",
                "warehouseLocation": "Pasillo A · Caja 3",
                "salePriceUsd": "21,75",
                "cantidad": 4
              }
            ]
        """.trimIndent()

        val rows = CatalogFileImporter.parseBytes(
            bytes = jsonArray.toByteArray(StandardCharsets.UTF_8),
            fileName = "catalogo.json"
        )
        assertEquals(2, rows.size)
        assertEquals("Pastillas de Freno Delanteras", rows[0].title)
        assertEquals("BRK-101", rows[0].sku)
        assertEquals("Estante B-04", rows[0].warehouseLocation)
        assertEquals(34.50, rows[0].salePriceUsd ?: 0.0, 0.01)
        assertEquals(8L, rows[0].stock)
        assertEquals("https://articulo.mercadolibre.com.ve/MLV-789456123-pastillas-_JM", rows[0].mlUrl)

        assertEquals("Sensor Óptico M12", rows[1].title)
        assertEquals("Pasillo A · Caja 3", rows[1].warehouseLocation)
        assertEquals(21.75, rows[1].salePriceUsd ?: 0.0, 0.01)
        assertEquals(4L, rows[1].stock)

        val wrappedJson = """
            {
              "productos": [
                "https://meli.la/2xAbCdE",
                {
                  "nombre": "Relé Estado Sólido",
                  "estante": "C-12",
                  "venta": 19.0
                }
              ]
            }
        """.trimIndent()
        val wrappedRows = CatalogFileImporter.parseBytes(
            bytes = wrappedJson.toByteArray(StandardCharsets.UTF_8),
            fileName = "export.json"
        )
        assertEquals(2, wrappedRows.size)
        assertEquals("https://meli.la/2xAbCdE", wrappedRows[0].mlUrl)
        assertEquals("Relé Estado Sólido", wrappedRows[1].title)
        assertEquals("C-12", wrappedRows[1].warehouseLocation)
    }

    @Test
    fun parseBytes_csvWithSemicolonBomAndQuotes_parsesRowsCorrectly() {
        val csv = "\uFEFFTítulo;Precio;Stock;Ubicación en almacén;Enlace ML\n" +
            "\"Filtro de Aceite, Corolla\";\"12,50\";10;\"Pasillo 1, Nivel 2\";https://articulo.mercadolibre.com.ve/MLV-112233445-filtro-_JM\n" +
            "\"Bujía Iridium\";9.99;25;Estante A-01;\n"

        val rows = CatalogFileImporter.parseBytes(
            bytes = csv.toByteArray(StandardCharsets.UTF_8),
            fileName = "inventario.csv"
        )
        assertEquals(2, rows.size)
        assertEquals("Filtro de Aceite, Corolla", rows[0].title)
        assertEquals(12.50, rows[0].salePriceUsd ?: 0.0, 0.01)
        assertEquals(10L, rows[0].stock)
        assertEquals("Pasillo 1, Nivel 2", rows[0].warehouseLocation)
        assertEquals("https://articulo.mercadolibre.com.ve/MLV-112233445-filtro-_JM", rows[0].mlUrl)

        assertEquals("Bujía Iridium", rows[1].title)
        assertEquals("Estante A-01", rows[1].warehouseLocation)
        assertEquals(25L, rows[1].stock)
    }

    @Test
    fun parseBytes_xlsxMinimalWorkbook_parsesSharedStringsAndLocations() {
        val sharedStrings = """
            <?xml version="1.0" encoding="UTF-8"?>
            <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="6" uniqueCount="6">
              <si><t>Enlace</t></si>
              <si><t>Ubicación</t></si>
              <si><t>Titulo</t></si>
              <si><t>https://articulo.mercadolibre.com.ve/MLV-556677889-bomba-_JM</t></si>
              <si><t>Rack D-08</t></si>
              <si><t>Bomba de Agua 24V</t></si>
            </sst>
        """.trimIndent()

        val sheet1 = """
            <?xml version="1.0" encoding="UTF-8"?>
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <sheetData>
                <row r="1">
                  <c r="A1" t="s"><v>0</v></c>
                  <c r="B1" t="s"><v>1</v></c>
                  <c r="C1" t="s"><v>2</v></c>
                  <c r="D1" t="inlineStr"><is><t>Precio</t></is></c>
                </row>
                <row r="2">
                  <c r="A2" t="s"><v>3</v></c>
                  <c r="B2" t="s"><v>4</v></c>
                  <c r="C2" t="s"><v>5</v></c>
                  <c r="D2"><v>48.5</v></c>
                </row>
              </sheetData>
            </worksheet>
        """.trimIndent()

        val xlsxBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zip ->
                zip.putNextEntry(ZipEntry("xl/sharedStrings.xml"))
                zip.write(sharedStrings.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()

                zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
                zip.write(sheet1.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }
            baos.toByteArray()
        }

        val rows = CatalogFileImporter.parseBytes(
            bytes = xlsxBytes,
            fileName = "productos.xlsx"
        )
        assertEquals(1, rows.size)
        assertEquals("https://articulo.mercadolibre.com.ve/MLV-556677889-bomba-_JM", rows[0].mlUrl)
        assertEquals("Rack D-08", rows[0].warehouseLocation)
        assertEquals("Bomba de Agua 24V", rows[0].title)
        assertEquals(48.5, rows[0].salePriceUsd ?: 0.0, 0.01)
    }

    @Test
    fun parseBytes_legacyBinaryXls_throwsClearErrorMessage() {
        val oleHeader = byteArrayOf(
            0xD0.toByte(), 0xCF.toByte(), 0x11.toByte(), 0xE0.toByte(),
            0xA1.toByte(), 0xB1.toByte(), 0x1A.toByte(), 0xE1.toByte()
        )
        val result = runCatching {
            CatalogFileImporter.parseBytes(bytes = oleHeader, fileName = "viejo.xls")
        }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains(".xlsx") == true)
    }
}
