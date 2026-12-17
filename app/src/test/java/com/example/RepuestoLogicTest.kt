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
    fun extractAllUrls_and_extractAllPhotoUrls_handleUnlimitedBatchInputs() {
        val mlInput = buildString {
            appendLine("Mira este: https://meli.la/2xAbCdE, y este otro:")
            appendLine("articulo.mercadolibre.com.ve/MLV-789456123-pastillas-freno-_JM")
            for (i in 1..25) {
                appendLine("https://articulo.mercadolibre.com.ve/MLV-900000$i-repuesto-$i-_JM")
            }
            // Duplicate should be deduped without truncating the 27 unique URLs
            appendLine("https://meli.la/2xAbCdE")
        }
        val parsedMlUrls = MercadoLibreImporter.extractAllUrlsStatic(mlInput)
        assertEquals(27, parsedMlUrls.size)
        assertEquals("https://meli.la/2xAbCdE", parsedMlUrls.first())

        val photoInput = (1..22).joinToString(separator = "\n") { idx ->
            if (idx % 2 == 0) "http://http2.mlstatic.com/D_NQ_NP_${idx}-O.jpg,"
            else "https://http2.mlstatic.com/D_NQ_NP_${idx}-O.webp"
        }
        val parsedPhotos = MercadoLibreImporter.extractAllPhotoUrlsStatic(photoInput)
        assertEquals(22, parsedPhotos.size)
        assertEquals("https://http2.mlstatic.com/D_NQ_NP_2-O.jpg", parsedPhotos[1])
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

    @Test
    fun portableCatalogGenerator_excludesOutOfStockCostAndStockQuantities() {
        val available = Product(
            id = "p_avail",
            title = "Bomba de Agua <Corolla> \"2018\"",
            sku = "SECRET-SKU-777",
            description = "Costo secreto 11.45",
            costUsd = 11.45,
            salePriceUsd = 29.99,
            stock = 43219L,
            photoUrls = listOf("https://http2.mlstatic.com/D_NQ_NP_123-MLV.jpg")
        )
        val outOfStock = Product(
            id = "p_zero",
            title = "Alternador Agotado Invisible",
            costUsd = 45.0,
            salePriceUsd = 89.0,
            stock = 0L
        )
        val items = com.example.data.share.PortableCatalogGenerator.buildSanitizedItems(
            products = listOf(available, outOfStock),
            localPhotosByProduct = emptyMap()
        )
        assertEquals(1, items.size)
        assertEquals("p_avail", items[0].id)

        val html = com.example.data.share.PortableCatalogGenerator.buildMiniWebHtml(
            catalogTitle = "Repuestos Demo",
            items = items,
            updatedDateLabel = "15/12/2026 10:00"
        )
        assertEquals(true, html.contains("$29.99"))
        assertEquals(true, html.contains("\\u003CCorolla\\u003E"))
        assertEquals(false, html.contains("Alternador Agotado Invisible"))
        assertEquals(false, html.contains("11.45"))
        assertEquals(false, html.contains("43219"))
        assertEquals(false, html.contains("SECRET-SKU-777"))
        assertEquals(false, html.contains("Costo secreto"))
    }

    @Test
    fun generateInviteCode_matchesRuleRegex() {
        val code = com.example.data.firebase.RepuestoRepository.generateInviteCode()
        assertEquals(true, code.matches(Regex("^RT-[A-Z0-9]{6}$")))
    }

    @Test
    fun saleChannelMl_deducts16PercentCommissionFromNetProfit() {
        val channelMl = com.example.data.model.SaleChannel.ML
        val channelFb = com.example.data.model.SaleChannel.FB
        val channelWa = com.example.data.model.SaleChannel.DIRECT

        // Gross: 2 * $100 = $200, Cost: 2 * $50 = $100
        // ML 16% fee: $32 -> Net profit = $200 - $32 - $100 = $68
        assertEquals(32.0, channelMl.calculateCommissionUsd(100.0, 2), 0.001)
        assertEquals(68.0, channelMl.calculateNetProfitUsd(50.0, 100.0, 2), 0.001)

        // FB & WhatsApp: 0% fee -> Net profit = $100
        assertEquals(0.0, channelFb.calculateCommissionUsd(100.0, 2), 0.001)
        assertEquals(100.0, channelFb.calculateNetProfitUsd(50.0, 100.0, 2), 0.001)
        assertEquals(100.0, channelWa.calculateNetProfitUsd(50.0, 100.0, 2), 0.001)

        val mlRecord = com.example.data.model.SaleRecord(
            quantity = 2L,
            unitCostUsd = 50.0,
            unitSalePriceUsd = 100.0,
            totalRevenueUsd = 200.0,
            totalProfitUsd = 68.0,
            channel = com.example.data.model.SaleChannel.ML.code
        )
        assertEquals(32.0, mlRecord.inferredCommissionUsd, 0.001)
    }

    @Test
    fun whatsAppReceiptAndPhoneNormalization_formatProperly() {
        assertEquals("584141234567", com.example.data.share.ShareListingHelper.normalizeWhatsAppPhone("0414-123 4567"))
        assertEquals("584121234567", com.example.data.share.ShareListingHelper.normalizeWhatsAppPhone("+58 412 1234567"))
        assertEquals("", com.example.data.share.ShareListingHelper.normalizeWhatsAppPhone("123"))

        val receipt = com.example.data.share.ShareListingHelper.buildWhatsAppReceiptText(
            items = listOf(
                com.example.data.share.ShareListingHelper.ReceiptLineItem("Sensor M12", 2, 25.0),
                com.example.data.share.ShareListingHelper.ReceiptLineItem("Relé 24V", 1, 15.0)
            ),
            channel = com.example.data.model.SaleChannel.DIRECT,
            customerName = "Carlos",
            customerPhone = "04141234567",
            note = "Envío MRW",
            dateTimeText = "16/12/2026 05:00"
        )
        assertEquals(true, receipt.contains("RECIBO DE COMPRA"))
        assertEquals(true, receipt.contains("Cliente: Carlos"))
        assertEquals(true, receipt.contains("2x Sensor M12 — $50.00"))
        assertEquals(true, receipt.contains("1x Relé 24V — $15.00"))
        assertEquals(true, receipt.contains("*Total: $65.00 USD*"))
        assertEquals(true, receipt.contains("Canal: WhatsApp"))
    }

    @Test
    fun businessDocumentDefaultsAndFormatting_omitBcvAndPreserveDate() {
        val quotationType = com.example.data.share.BusinessDocumentType.QUOTATION
        val deliveryType = com.example.data.share.BusinessDocumentType.DELIVERY_NOTE
        assertEquals("La cotización es válida por 7 días.", quotationType.defaultNote)
        assertEquals(false, quotationType.defaultNote.contains("BCV", ignoreCase = true))
        assertEquals("", deliveryType.defaultNote)

        val gen = com.example.data.share.BusinessDocumentPdfGenerator
        assertEquals("35$", gen.formatDocumentAmount(35.0))
        assertEquals("35.50$", gen.formatDocumentAmount(35.5))
        assertEquals("0$", gen.formatDocumentAmount(0.0))
        assertEquals("0$", gen.formatDocumentAmount(-0.001))
        assertEquals("130", gen.formatDocumentAmount(130.0, includeDollarSign = false))

        // UTC midnight for 2026-12-17 must NOT shift back to Dec 16 in Caracas (UTC-4)
        val utcCal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(2026, java.util.Calendar.DECEMBER, 17, 0, 0, 0)
        }
        assertEquals(
            "San Diego, 17 de Diciembre 2026",
            gen.formatDateFromUtcMillis(utcCal.timeInMillis, "")
        )
        assertEquals(
            "Valencia, 17 de Diciembre 2026",
            gen.formatDateFromUtcMillis(utcCal.timeInMillis, "Valencia, 1 de Enero 2026")
        )

        val draft = com.example.data.share.BusinessDocumentDraft(
            type = quotationType,
            dateText = "San Diego, 17 de Diciembre 2026",
            customerName = "CONSORCIO JA-NA, C.Á.",
            customerAddress = "Guacara",
            customerPhone = "0412-6869053",
            customerTaxId = "J502663061",
            items = listOf(
                com.example.data.share.BusinessDocumentLineItem("Mica Stop Nkr LH", 1, 35.0),
                com.example.data.share.BusinessDocumentLineItem("Mica Stop Nkr RH", 2, 17.5)
            ),
            discountUsd = 10.0
        )
        assertEquals(70.0, draft.subtotalUsd, 0.001)
        assertEquals(60.0, draft.totalUsd, 0.001)
        assertEquals(
            "Cotizacion_Marauno_Parts_CONSORCIO_JA_NA_C_A_12345.pdf",
            gen.buildSafeFileName(draft, timestamp = 12345L)
        )

        val overDiscounted = draft.copy(discountUsd = 500.0)
        assertEquals(0.0, overDiscounted.totalUsd, 0.001)
    }

    @Test
    fun pendingShipmentGrouping_and_dispatchMessage_behaveCorrectly() {
        val t1 = com.google.firebase.Timestamp(1_765_900_000L, 0)
        val t2 = com.google.firebase.Timestamp(1_765_950_000L, 0)
        val sales = listOf(
            com.example.data.model.SaleRecord(
                id = "s1",
                productTitle = "Mica Stop LH",
                quantity = 1L,
                unitSalePriceUsd = 35.0,
                totalRevenueUsd = 35.0,
                channel = com.example.data.model.SaleChannel.ML.code,
                dayKey = "2026-12-17",
                customerName = "Carlos Pérez",
                customerPhone = "0414-1234567",
                customerNote = "Carlos Pérez · 0414-1234567 · Envío MRW",
                orderGroupId = "grp_1",
                isPendingShipment = true,
                soldAt = t2
            ),
            com.example.data.model.SaleRecord(
                id = "s2",
                productTitle = "Mica Stop RH",
                quantity = 2L,
                unitSalePriceUsd = 35.0,
                totalRevenueUsd = 70.0,
                channel = com.example.data.model.SaleChannel.ML.code,
                dayKey = "2026-12-17",
                customerName = "Carlos Pérez",
                customerPhone = "0414-1234567",
                customerNote = "Carlos Pérez · 0414-1234567 · Envío MRW",
                orderGroupId = "grp_1",
                isPendingShipment = true,
                soldAt = t2
            ),
            com.example.data.model.SaleRecord(
                id = "s_shipped",
                productTitle = "Filtro Aceite",
                quantity = 1L,
                unitSalePriceUsd = 10.0,
                totalRevenueUsd = 10.0,
                isPendingShipment = false,
                soldAt = t2
            ),
            com.example.data.model.SaleRecord(
                id = "s_legacy",
                productTitle = "Vidrio FVR",
                quantity = 1L,
                unitSalePriceUsd = 130.0,
                totalRevenueUsd = 130.0,
                customerNote = "0412-5556677 · Zoom",
                orderGroupId = null,
                isPendingShipment = true,
                soldAt = t1
            )
        )

        val grouped = com.example.ui.viewmodel.SalesViewModel.groupPendingShipmentOrders(sales)
        assertEquals(2, grouped.size)

        val first = grouped[0]
        assertEquals("grp_1", first.orderId)
        assertEquals(2, first.sales.size)
        assertEquals(3L, first.totalUnits)
        assertEquals(105.0, first.totalRevenueUsd, 0.001)
        assertEquals("Carlos Pérez", first.customerName)
        assertEquals("0414-1234567", first.customerPhone)
        assertEquals("Envío MRW", first.extraNote)

        val second = grouped[1]
        assertEquals("s_legacy", second.orderId)
        assertEquals("0412-5556677", second.customerPhone)
        assertEquals("Zoom", second.extraNote)

        val msgNamed = com.example.data.share.ShipmentReceiptGenerator.buildWhatsAppDispatchMessage(
            customerName = "Carlos",
            totalUsd = 105.0,
            itemCount = 3
        )
        assertEquals(true, msgNamed.contains("Carlos"))
        assertEquals(true, msgNamed.contains("Marauno Parts C.A"))
        assertEquals(true, msgNamed.contains("105$"))
        assertEquals(true, msgNamed.contains("3 unidades"))
        assertEquals(false, msgNamed.contains("BCV", ignoreCase = true))

        val msgAnon = com.example.data.share.ShipmentReceiptGenerator.buildWhatsAppDispatchMessage(
            customerName = null,
            totalUsd = 35.5,
            itemCount = 1
        )
        assertEquals(true, msgAnon.startsWith("¡Hola!"))
        assertEquals(true, msgAnon.contains("1 unidad"))
        assertEquals(true, msgAnon.contains("35.50$"))
    }

    @Test
    fun pieSlicesAndPeriodMatcher_computeExpectedResults() {
        val summary = com.example.ui.viewmodel.ProfitSummary(
            totalRevenueUsd = 200.0,
            totalCostUsd = 100.0,
            mlCommissionUsd = 16.0,
            totalProfitUsd = 84.0,
            mlRevenueUsd = 100.0,
            mlProfitUsd = 34.0,
            fbRevenueUsd = 60.0,
            fbProfitUsd = 30.0,
            directRevenueUsd = 40.0,
            directProfitUsd = 20.0
        )

        val breakdown = com.example.ui.screens.computePieSlices(
            mode = com.example.ui.screens.PieChartMode.BREAKDOWN,
            summary = summary,
            sales = emptyList()
        )
        assertEquals(listOf("profit", "cost", "ml_commission"), breakdown.map { it.id })
        assertEquals(84.0, breakdown[0].magnitude, 0.001)

        val lossBreakdown = com.example.ui.screens.computePieSlices(
            mode = com.example.ui.screens.PieChartMode.BREAKDOWN,
            summary = summary.copy(totalProfitUsd = -12.0),
            sales = emptyList()
        )
        assertEquals("loss", lossBreakdown[0].id)
        assertEquals(12.0, lossBreakdown[0].magnitude, 0.001)
        assertEquals(-12.0, lossBreakdown[0].displayAmountUsd, 0.001)

        val channels = com.example.ui.screens.computePieSlices(
            mode = com.example.ui.screens.PieChartMode.CHANNEL,
            summary = summary,
            sales = emptyList()
        )
        assertEquals(listOf("ch_ml", "ch_fb", "ch_direct"), channels.map { it.id })

        val manySales = (1..7).map { i ->
            com.example.data.model.SaleRecord(
                id = "p$i",
                productTitle = "Repuesto $i",
                quantity = 1L,
                totalRevenueUsd = i * 10.0
            )
        }
        val productSlices = com.example.ui.screens.computePieSlices(
            mode = com.example.ui.screens.PieChartMode.PRODUCT,
            summary = summary,
            sales = manySales
        )
        assertEquals(6, productSlices.size) // top 5 + Otros (2)
        assertEquals("Repuesto 7", productSlices.first().label)
        assertEquals("Otros (2)", productSlices.last().label)
        assertEquals(30.0, productSlices.last().magnitude, 0.001)

        assertEquals(
            0,
            com.example.ui.screens.computePieSlices(
                mode = com.example.ui.screens.PieChartMode.BREAKDOWN,
                summary = com.example.ui.viewmodel.ProfitSummary(),
                sales = emptyList()
            ).size
        )

        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("America/Caracas")).apply {
            clear()
            set(2026, java.util.Calendar.DECEMBER, 17, 12, 0, 0)
        }
        val now = cal.timeInMillis
        assertEquals(true, com.example.ui.viewmodel.SalesViewModel.matchesPeriod("2026-12-17", com.example.ui.viewmodel.SalesPeriod.TODAY, now))
        assertEquals(true, com.example.ui.viewmodel.SalesViewModel.matchesPeriod("2026-12-16", com.example.ui.viewmodel.SalesPeriod.YESTERDAY, now))
        assertEquals(true, com.example.ui.viewmodel.SalesViewModel.matchesPeriod("2026-12-11", com.example.ui.viewmodel.SalesPeriod.LAST_7_DAYS, now))
        assertEquals(false, com.example.ui.viewmodel.SalesViewModel.matchesPeriod("2026-12-10", com.example.ui.viewmodel.SalesPeriod.LAST_7_DAYS, now))
        assertEquals(true, com.example.ui.viewmodel.SalesViewModel.matchesPeriod("2026-12-01", com.example.ui.viewmodel.SalesPeriod.THIS_MONTH, now))
        assertEquals(true, com.example.ui.viewmodel.SalesViewModel.matchesPeriod("2024-01-01", com.example.ui.viewmodel.SalesPeriod.ALL, now))
    }
}
