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
        assertEquals(
            "Pastillas De Freno Corolla",
            importer.extractTitleSlugFromUrl("https://articulo.mercadolibre.com.ve/MLV-789456123-pastillas-de-freno-corolla-_JM")
        )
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

    @Test
    fun userGeminiKeyStore_maskKey_hidesMiddleCharacters() {
        assertNull(com.example.data.ai.UserGeminiKeyStore.maskKey(null))
        assertNull(com.example.data.ai.UserGeminiKeyStore.maskKey("   "))
        assertEquals(
            "AIzaSy••••1234",
            com.example.data.ai.UserGeminiKeyStore.maskKey("AIzaSyDummyExampleKeyValue1234")
        )
        assertEquals(
            "••••tkey",
            com.example.data.ai.UserGeminiKeyStore.maskKey("shortkey")
        )
    }

    @Test
    fun buildCustomerShareText_excludesSkuAndDescription() {
        val product = Product(
            id = "p1",
            title = "Pastillas de Freno Delanteras",
            sku = "OEM-987654",
            vehicleCompatibility = "Toyota Corolla 2015-2020",
            description = "Descripción interna secreta con margen o notas",
            salePriceUsd = 28.5,
            mlUrl = "https://articulo.mercadolibre.com.ve/MLV-123"
        )
        val plain = com.example.data.share.ShareListingHelper.buildCustomerShareText(product, includeLinks = false)
        assertEquals(
            "*Pastillas de Freno Delanteras*\nPrecio: $28.50 USD\nAplica para: Toyota Corolla 2015-2020",
            plain
        )
        assertEquals(false, plain.contains("OEM-987654"))
        assertEquals(false, plain.contains("Descripción interna"))

        val withLink = com.example.data.share.ShareListingHelper.buildCustomerShareText(product, includeLinks = true)
        assertEquals(true, withLink.contains("https://articulo.mercadolibre.com.ve/MLV-123"))
        assertEquals(false, withLink.contains("OEM-987654"))
        assertEquals(false, withLink.contains("Descripción interna"))
    }

    @Test
    fun mlWebViewExtractor_extractsBrowserFallbackFromIntentUrl() {
        val fallback = com.example.data.importer.MlWebViewExtractor.extractBrowserFallbackFromIntentUrl(
            "intent://articulo.mercadolibre.com.ve/MLV-789456123#Intent;scheme=https;S.browser_fallback_url=https%3A%2F%2Farticulo.mercadolibre.com.ve%2FMLV-789456123-caliper-_JM;end"
        )
        assertEquals(
            "https://articulo.mercadolibre.com.ve/MLV-789456123-caliper-_JM",
            fallback
        )
        assertNull(
            com.example.data.importer.MlWebViewExtractor.extractBrowserFallbackFromIntentUrl(
                "intent://articulo.mercadolibre.com.ve/MLV-789456123#Intent;scheme=meli;end"
            )
        )
        assertEquals(
            true,
            com.example.data.importer.MlWebViewExtractor.isAuthOrChallengeUrl(
                "https://www.mercadolibre.com.ve/jms/mlv/lgz/login?platform_id=ML"
            )
        )
        assertEquals(
            true,
            com.example.data.importer.MlWebViewExtractor.isAuthOrChallengeUrl(
                "https://www.mercadolibre.com.ve/security/account-verification"
            )
        )
        assertEquals(
            false,
            com.example.data.importer.MlWebViewExtractor.isAuthOrChallengeUrl(
                "https://articulo.mercadolibre.com.ve/MLV-789456123-kit-caliper-_JM"
            )
        )
    }
}
