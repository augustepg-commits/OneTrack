package com.example.data.importer

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.model.ImportedMlProduct
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import kotlin.coroutines.resume

sealed interface MlWebViewOutcome {
    data class Success(val imported: ImportedMlProduct) : MlWebViewOutcome
    data class NeedsInteraction(val resolvedUrl: String, val message: String) : MlWebViewOutcome
    data class Failed(val resolvedUrl: String, val message: String) : MlWebViewOutcome
}

data class MlDomExtraction(
    val url: String,
    val title: String,
    val priceAmount: Double?,
    val currencyId: String,
    val images: List<String>,
    val description: String,
    val sku: String,
    val brand: String,
    val vehicleCompatibility: String,
    val challengeDetected: Boolean,
    val ready: Boolean
) {
    fun toImportedMlProduct(fallbackId: String = ""): ImportedMlProduct {
        val cleanUrl = url.ifBlank { "" }
        val mlvId = Regex("MLV-?(\\d{6,14})", RegexOption.IGNORE_CASE)
            .find(cleanUrl)
            ?.let { "MLV${it.groupValues[1]}" }
            ?: fallbackId

        val isUsd = currencyId.equals("USD", ignoreCase = true)
        val salePriceUsd = if (isUsd && (priceAmount ?: 0.0) > 0.0) priceAmount else null
        val currencyNote = if (!isUsd && (priceAmount ?: 0.0) > 0.0) {
            "Precio detectado en $currencyId ($priceAmount). Ajusta el precio en USD."
        } else null

        val cleanCompat = vehicleCompatibility.ifBlank { brand }
        val cleanSku = sku.ifBlank { mlvId }

        return ImportedMlProduct(
            mlItemId = mlvId,
            mlUrl = cleanUrl,
            title = title,
            description = description,
            salePriceUsd = salePriceUsd,
            currencyNote = currencyNote,
            sku = cleanSku,
            vehicleCompatibility = cleanCompat,
            stock = 1L,
            photoUrls = images
        )
    }
}

object MlWebViewExtractor {

    const val CHROME_MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 14; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    fun isAuthOrChallengeUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase()
        return "/lgz/" in lower ||
            "/login" in lower ||
            "signin" in lower ||
            "account-verification" in lower ||
            "verification" in lower ||
            "two-factor" in lower ||
            "captcha" in lower ||
            "security" in lower ||
            "auth" in lower ||
            "validate" in lower
    }

    val EXTRACTION_JS: String = """
        (function() {
          try {
            var href = window.location.href || '';
            var lowerHref = href.toLowerCase();
            var bodyText = ((document.body && document.body.innerText) ? document.body.innerText : '').toLowerCase();

            var ldProduct = null;
            var ldScripts = document.querySelectorAll('script[type="application/ld+json"]');
            for (var i = 0; i < ldScripts.length; i++) {
              try {
                var raw = JSON.parse(ldScripts[i].textContent || '{}');
                var queue = Array.isArray(raw) ? raw : (Array.isArray(raw['@graph']) ? raw['@graph'] : [raw]);
                for (var j = 0; j < queue.length; j++) {
                  var node = queue[j];
                  if (node && String(node['@type'] || '').toLowerCase() === 'product') {
                    ldProduct = node;
                    break;
                  }
                }
                if (ldProduct) break;
              } catch (e) {
                /* Skip malformed JSON-LD blocks and continue scanning remaining scripts. */
              }
            }

            var pdpH1El = document.querySelector('h1.ui-pdp-title');
            var h1Title = (pdpH1El && pdpH1El.innerText) ? pdpH1El.innerText.trim() : '';
            var ogTitleEl = document.querySelector('meta[property="og:title"]');
            var ogTitle = ogTitleEl ? (ogTitleEl.getAttribute('content') || '').replace(/\s*[\|\-]\s*Mercado\s*Libre.*$/i, '').trim() : '';
            var ldTitle = (ldProduct && ldProduct.name) ? String(ldProduct.name).trim() : '';

            var isAuthUrl = lowerHref.indexOf('/lgz/') !== -1 ||
              lowerHref.indexOf('/login') !== -1 ||
              lowerHref.indexOf('signin') !== -1 ||
              lowerHref.indexOf('account-verification') !== -1 ||
              lowerHref.indexOf('verification') !== -1 ||
              lowerHref.indexOf('two-factor') !== -1 ||
              lowerHref.indexOf('captcha') !== -1 ||
              lowerHref.indexOf('/security') !== -1 ||
              lowerHref.indexOf('validate') !== -1;

            var looksLikeProductUrl = /MLV-?\d{5,}/i.test(href) || lowerHref.indexOf('/p/') !== -1;
            var title = h1Title || ldTitle || (looksLikeProductUrl && !isAuthUrl ? ogTitle : '') || '';
            var lowerTitle = title.toLowerCase();
            var isChallengeTitle = !title ||
              lowerTitle.indexOf('ingresa') !== -1 ||
              lowerTitle.indexOf('soy humano') !== -1 ||
              lowerTitle.indexOf('captcha') !== -1 ||
              lowerTitle.indexOf('verific') !== -1 ||
              lowerTitle.indexOf('validando') !== -1 ||
              lowerTitle.indexOf('código') !== -1 ||
              lowerTitle.indexOf('codigo') !== -1 ||
              lowerTitle.indexOf('te enviamos') !== -1 ||
              lowerTitle.indexOf('revisa tu correo') !== -1 ||
              lowerTitle.indexOf('elige cómo') !== -1 ||
              lowerTitle.indexOf('elige como') !== -1 ||
              lowerTitle.indexOf('espera') !== -1 ||
              lowerTitle.indexOf('iniciar sesión') !== -1 ||
              lowerTitle.indexOf('iniciar sesion') !== -1 ||
              lowerTitle.indexOf('mercado libre') === 0 ||
              lowerTitle === 'mercadolibre';

            var hasCaptchaDom = Boolean(
              document.querySelector('#px-captcha, .g-recaptcha, iframe[src*="captcha"], iframe[src*="recaptcha"]')
            );
            var hasLoginGate = isAuthUrl ||
              bodyText.indexOf('para seguir, ingresa a tu cuenta') !== -1 ||
              bodyText.indexOf('¡hola! para seguir') !== -1 ||
              bodyText.indexOf('código de verificación') !== -1 ||
              bodyText.indexOf('codigo de verificacion') !== -1 ||
              bodyText.indexOf('te enviamos un código') !== -1 ||
              bodyText.indexOf('te enviamos un codigo') !== -1 ||
              bodyText.indexOf('estamos verificando') !== -1 ||
              bodyText.indexOf('soy humano') !== -1 ||
              bodyText.indexOf('verify you are human') !== -1 ||
              bodyText.indexOf('pardon our interruption') !== -1;

            var hasProductHeading = Boolean(pdpH1El && h1Title) || Boolean(ldProduct && ldTitle);
            if ((isChallengeTitle || hasLoginGate || hasCaptchaDom) && !hasProductHeading) {
              title = '';
            }
            var challenge = !hasProductHeading && (hasCaptchaDom || hasLoginGate || isChallengeTitle);

            // Price extraction (prefer current price container, skip crossed-out original price)
            var priceAmount = null;
            var currencyId = '';
            var priceContainer = document.querySelector('.ui-pdp-price__second-line') ||
              document.querySelector('.ui-pdp-price__main-container') ||
              document.querySelector('.ui-pdp-price');
            if (priceContainer) {
              var symEl = priceContainer.querySelector('.andes-money-amount__currency-symbol');
              var fracEl = priceContainer.querySelector('.andes-money-amount__fraction');
              var centsEl = priceContainer.querySelector('.andes-money-amount__cents');
              var symText = symEl ? (symEl.innerText || '').trim().toUpperCase() : '';
              if (symText.indexOf('US') !== -1 || symText === '$') {
                currencyId = 'USD';
              } else if (symText.indexOf('BS') !== -1) {
                currencyId = 'VES';
              }
              if (fracEl && fracEl.innerText) {
                var cleanFrac = fracEl.innerText.replace(/[^\d]/g, '');
                var cleanCents = centsEl && centsEl.innerText ? centsEl.innerText.replace(/[^\d]/g, '') : '';
                var combined = cleanCents ? (cleanFrac + '.' + cleanCents) : cleanFrac;
                var parsed = parseFloat(combined);
                if (!isNaN(parsed) && parsed > 0) {
                  priceAmount = parsed;
                }
              }
            }
            if (!priceAmount) {
              var metaPrice = document.querySelector('meta[itemprop="price"]');
              var metaCur = document.querySelector('meta[itemprop="priceCurrency"]');
              if (metaPrice) {
                var mp = parseFloat((metaPrice.getAttribute('content') || '').replace(',', '.'));
                if (!isNaN(mp) && mp > 0) priceAmount = mp;
              }
              if (metaCur && !currencyId) {
                currencyId = (metaCur.getAttribute('content') || '').trim().toUpperCase();
              }
            }
            if (!priceAmount && ldProduct && ldProduct.offers) {
              var offers = Array.isArray(ldProduct.offers) ? ldProduct.offers[0] : ldProduct.offers;
              if (offers) {
                var lp = parseFloat(offers.price);
                if (!isNaN(lp) && lp > 0) priceAmount = lp;
                if (!currencyId && offers.priceCurrency) currencyId = String(offers.priceCurrency).toUpperCase();
              }
            }
            if (!currencyId) currencyId = 'USD';

            // Images from product gallery only (avoid recommended-items carousels)
            var images = [];
            var seen = {};
            function addImg(rawUrl) {
              if (!rawUrl || typeof rawUrl !== 'string') return;
              var firstUrl = rawUrl.trim().split(/[\s,]+/)[0] || '';
              var u = firstUrl.replace(/^http:\/\//i, 'https://');
              if (u.indexOf('https://') !== 0) return;
              if (u.indexOf('data:image') === 0 || u.indexOf('frontend-assets') !== -1 || u.indexOf('placeholder') !== -1) return;
              u = u.replace(/-[IVSF]\.(jpg|jpeg|webp)$/i, '-O.$1');
              if (!seen[u]) {
                seen[u] = true;
                images.push(u);
              }
            }
            var galleryImgs = document.querySelectorAll('.ui-pdp-gallery__figure img, .ui-pdp-gallery__wrapper img, .ui-pdp-carousel img, img.ui-pdp-image, img[data-zoom]');
            for (var g = 0; g < galleryImgs.length; g++) {
              var im = galleryImgs[g];
              addImg(
                im.getAttribute('data-zoom') ||
                im.getAttribute('data-src') ||
                im.getAttribute('src') ||
                im.getAttribute('srcset')
              );
            }
            if (ldProduct && ldProduct.image) {
              if (Array.isArray(ldProduct.image)) {
                for (var li = 0; li < ldProduct.image.length; li++) addImg(ldProduct.image[li]);
              } else {
                addImg(ldProduct.image);
              }
            }
            var ogImgEl = document.querySelector('meta[property="og:image"]');
            if (ogImgEl && hasProductHeading) addImg(ogImgEl.getAttribute('content'));

            // Description
            var desc = '';
            var descEl = document.querySelector('.ui-pdp-description__content');
            if (descEl && descEl.innerText) desc = descEl.innerText.trim();
            if (!desc && ldProduct && ldProduct.description) desc = String(ldProduct.description).trim();

            // Specs
            var brand = (ldProduct && ldProduct.brand && ldProduct.brand.name) ? String(ldProduct.brand.name).trim() : '';
            var model = '';
            var sku = (ldProduct && ldProduct.sku) ? String(ldProduct.sku).trim() : '';
            var specRows = document.querySelectorAll('.andes-table__row');
            for (var s = 0; s < specRows.length; s++) {
              var th = specRows[s].querySelector('th');
              var td = specRows[s].querySelector('td');
              if (!th || !td) continue;
              var k = (th.innerText || '').trim().toLowerCase();
              var v = (td.innerText || '').trim();
              if (!v) continue;
              if (k.indexOf('marca') !== -1 && !brand) brand = v;
              if (k.indexOf('modelo') !== -1 && !model) model = v;
              if ((k.indexOf('número de pieza') !== -1 || k.indexOf('numero de pieza') !== -1 || k.indexOf('oem') !== -1 || k === 'sku') && !sku) {
                sku = v;
              }
            }
            var compat = [brand, model].filter(Boolean).join(' • ');
            var hasProductSignals = Boolean(priceAmount && priceAmount > 0) || images.length > 0 || Boolean(document.querySelector('.ui-pdp-price, .ui-pdp-gallery'));
            var ready = Boolean(!isAuthUrl && !hasCaptchaDom && hasProductHeading && !isChallengeTitle && hasProductSignals);

            return JSON.stringify({
              url: href,
              title: title,
              priceAmount: priceAmount,
              currencyId: currencyId,
              images: images,
              description: desc,
              sku: sku,
              brand: brand,
              vehicleCompatibility: compat,
              challenge: challenge,
              ready: ready
            });
          } catch (err) {
            return JSON.stringify({ error: String(err), ready: false, challenge: false });
          }
        })();
    """.trimIndent()

    @SuppressLint("SetJavaScriptEnabled")
    fun configureWebView(webView: WebView) {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            loadsImagesAutomatically = true
            userAgentString = CHROME_MOBILE_UA
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            useWideViewPort = true
            loadWithOverviewMode = true
        }
    }

    fun handleCustomSchemeOverride(view: WebView?, request: WebResourceRequest?): Boolean {
        val uri = request?.url ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme == "http" || scheme == "https") {
            return false
        }
        if (scheme == "intent") {
            val fallback = extractBrowserFallbackFromIntentUrl(uri.toString())
            if (fallback != null && view != null) {
                view.post { view.loadUrl(fallback) }
            }
        }
        return true
    }

    internal fun extractBrowserFallbackFromIntentUrl(intentUrl: String): String? {
        val match = Regex("S\\.browser_fallback_url=([^;]+)", RegexOption.IGNORE_CASE).find(intentUrl)
            ?: return null
        return runCatching {
            val decoded = URLDecoder.decode(match.groupValues[1], "UTF-8").trim()
            if (decoded.startsWith("https://", ignoreCase = true) ||
                decoded.startsWith("http://", ignoreCase = true)
            ) {
                decoded
            } else {
                null
            }
        }.getOrNull()
    }

    fun parseExtractedJson(rawEvalResult: String?, fallbackUrl: String): MlDomExtraction {
        val unquoted = decodeEvaluateJavascriptString(rawEvalResult)
        if (unquoted.isNullOrBlank()) {
            return emptyExtraction(fallbackUrl)
        }
        return try {
            val json = JSONObject(unquoted)
            val url = json.optString("url", "").trim().ifBlank { fallbackUrl }
            val title = json.optString("title", "").trim()
            val price = if (json.has("priceAmount") && !json.isNull("priceAmount")) {
                json.optDouble("priceAmount", -1.0).takeIf { it > 0.0 }
            } else null
            val currencyId = json.optString("currencyId", "USD").trim().ifBlank { "USD" }
            val imgsJson = json.optJSONArray("images") ?: JSONArray()
            val images = buildList {
                for (i in 0 until imgsJson.length()) {
                    val u = imgsJson.optString(i, "").trim()
                    if (u.startsWith("https://") && u !in this) add(u)
                }
            }
            MlDomExtraction(
                url = url,
                title = title,
                priceAmount = price,
                currencyId = currencyId,
                images = images,
                description = json.optString("description", "").trim(),
                sku = json.optString("sku", "").trim(),
                brand = json.optString("brand", "").trim(),
                vehicleCompatibility = json.optString("vehicleCompatibility", "").trim(),
                challengeDetected = json.optBoolean("challenge", false),
                ready = json.optBoolean("ready", false) && title.isNotBlank()
            )
        } catch (_: Exception) {
            emptyExtraction(fallbackUrl)
        }
    }

    private fun decodeEvaluateJavascriptString(raw: String?): String? {
        if (raw.isNullOrBlank() || raw == "null") return null
        return try {
            if (raw.startsWith("\"") && raw.endsWith("\"")) {
                JSONObject("{\"v\":$raw}").getString("v")
            } else {
                raw
            }
        } catch (_: Exception) {
            raw
        }
    }

    private fun emptyExtraction(url: String) = MlDomExtraction(
        url = url,
        title = "",
        priceAmount = null,
        currencyId = "USD",
        images = emptyList(),
        description = "",
        sku = "",
        brand = "",
        vehicleCompatibility = "",
        challengeDetected = false,
        ready = false
    )

    suspend fun evaluateExtraction(webView: WebView, fallbackUrl: String): MlDomExtraction =
        withContext(Dispatchers.Main) {
            val raw = suspendCancellableCoroutine<String?> { cont ->
                try {
                    webView.evaluateJavascript(EXTRACTION_JS) { value ->
                        if (cont.isActive) cont.resume(value)
                    }
                } catch (_: Throwable) {
                    if (cont.isActive) cont.resume(null)
                }
            }
            parseExtractedJson(raw, webView.url ?: fallbackUrl)
        }

    suspend fun loadAndExtractHeadless(
        context: Context,
        url: String,
        timeoutMs: Long = 13_000L
    ): MlWebViewOutcome = withContext(Dispatchers.Main) {
        var webView: WebView? = null
        try {
            webView = WebView(context.applicationContext)
            configureWebView(webView)
            var currentUrl = url
            var pageFinishedOnce = false

            webView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    return handleCustomSchemeOverride(view, request)
                }

                override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                    if (!finishedUrl.isNullOrBlank()) {
                        currentUrl = finishedUrl
                    }
                    pageFinishedOnce = true
                    runCatching { CookieManager.getInstance().flush() }
                }
            }

            webView.loadUrl(url)

            val result = withTimeoutOrNull(timeoutMs) {
                val start = System.currentTimeMillis()
                var challengeSince: Long? = null
                var bestPartial: MlDomExtraction? = null

                while (true) {
                    delay(450L)
                    val elapsed = System.currentTimeMillis() - start
                    if (!pageFinishedOnce && elapsed < 1800L) continue

                    val extracted = evaluateExtraction(webView, currentUrl)
                    if (extracted.url.isNotBlank()) {
                        currentUrl = extracted.url
                    }

                    if (extracted.ready) {
                        bestPartial = extracted
                        val hasRichDetails = extracted.images.isNotEmpty() || extracted.priceAmount != null
                        if (hasRichDetails || elapsed > 4500L) {
                            return@withTimeoutOrNull MlWebViewOutcome.Success(extracted.toImportedMlProduct())
                        }
                    } else if (extracted.challengeDetected || isAuthOrChallengeUrl(currentUrl)) {
                        if (challengeSince == null) {
                            challengeSince = System.currentTimeMillis()
                        } else if (System.currentTimeMillis() - challengeSince > 1500L) {
                            return@withTimeoutOrNull MlWebViewOutcome.NeedsInteraction(
                                resolvedUrl = currentUrl,
                                message = "Mercado Libre solicitó verificación o inicio de sesión en esta página."
                            )
                        }
                    } else {
                        challengeSince = null
                    }
                }
                @Suppress("UNREACHABLE_CODE")
                bestPartial?.let { MlWebViewOutcome.Success(it.toImportedMlProduct()) }
            }

            result ?: run {
                val lastTry = evaluateExtraction(webView, currentUrl)
                if (lastTry.ready) {
                    MlWebViewOutcome.Success(lastTry.toImportedMlProduct())
                } else if (lastTry.challengeDetected || currentUrl.contains("mercadolibre", ignoreCase = true) || currentUrl.contains("meli.la", ignoreCase = true)) {
                    MlWebViewOutcome.NeedsInteraction(
                        resolvedUrl = currentUrl,
                        message = "Mercado Libre requiere completar la verificación en el navegador interno."
                    )
                } else {
                    MlWebViewOutcome.Failed(
                        resolvedUrl = currentUrl,
                        message = "No se pudo leer la publicación de Mercado Libre automáticamente."
                    )
                }
            }
        } catch (e: Throwable) {
            MlWebViewOutcome.Failed(
                resolvedUrl = url,
                message = "Error cargando el navegador interno: ${e.localizedMessage ?: "desconocido"}"
            )
        } finally {
            runCatching { CookieManager.getInstance().flush() }
            runCatching {
                webView?.stopLoading()
                webView?.loadUrl("about:blank")
                webView?.destroy()
            }
        }
    }
}
