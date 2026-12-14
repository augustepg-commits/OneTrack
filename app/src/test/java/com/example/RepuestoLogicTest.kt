package com.example

import com.example.data.importer.MercadoLibreImporter
import com.example.data.model.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RepuestoLogicTest {

    @Test
    fun extractMlvId_parsesStandardAndDashUrls() {
        val importer = MercadoLibreImporter()
        assertEquals(
            "MLV789456123",
            importer.extractMlvId("https://articulo.mercadolibre.com.ve/MLV-789456123-pastillas-freno-_JM")
        )
        assertEquals(
            "MLV123456789",
            importer.extractMlvId("https://www.mercadolibre.com.ve/bujia/p/MLV123456789")
        )
        assertNull(importer.extractMlvId("https://facebook.com/marketplace/item/999999"))
    }

    @Test
    fun normalizeUrl_handlesMeliLaAndShareText() {
        val importer = MercadoLibreImporter()
        assertEquals(
            "https://meli.la/2xAbCdE",
            importer.normalizeUrl("Mira este repuesto en Mercado Libre https://meli.la/2xAbCdE.")
        )
        assertEquals(
            "https://articulo.mercadolibre.com.ve/MLV-789456123-bujia-_JM",
            importer.normalizeUrl("articulo.mercadolibre.com.ve/MLV-789456123-bujia-_JM")
        )
        assertNull(importer.normalizeUrl("https://google.com/search?q=bujia"))
    }

    @Test
    fun productProfitAndStockHelpers_computeCorrectly() {
        val p = Product(
            id = "p1",
            costUsd = 15.0,
            salePriceUsd = 25.0,
            stock = 2L,
            lowStockThreshold = 2L
        )
        assertEquals(10.0, p.unitProfitUsd, 0.001)
        assertEquals(40.0, p.marginPercent, 0.001)
        assertEquals(true, p.isLowStock)
        assertEquals(false, p.isOutOfStock)
    }
}
