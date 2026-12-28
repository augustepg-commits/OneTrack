package com.example.data.share

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.Product
import com.example.data.model.ProductPhoto
import com.google.firebase.Firebase
import com.google.firebase.app
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class PortableCatalogItem(
    val id: String,
    val title: String,
    val salePriceUsd: Double,
    val imageSources: List<String>,
    val mlUrl: String? = null
)

object PortableCatalogGenerator {

    fun buildSanitizedItems(
        products: List<Product>,
        localPhotosByProduct: Map<String, List<ProductPhoto>>
    ): List<PortableCatalogItem> {
        return products
            .asSequence()
            .filter { it.stock > 0L && it.title.isNotBlank() }
            .map { product ->
                val remoteUrls = product.photoUrls
                    .asSequence()
                    .map { it.trim() }
                    .filter { it.startsWith("https://") || it.startsWith("http://") }
                    .toList()
                val localDataUrls = localPhotosByProduct[product.id]
                    .orEmpty()
                    .sortedBy { it.orderIndex }
                    .mapNotNull { photo ->
                        val b64 = photo.imageBase64.trim()
                        if (b64.isNotEmpty()) "data:image/jpeg;base64,$b64" else null
                    }
                val cleanMlUrl = product.mlUrl
                    ?.trim()
                    ?.takeIf { it.length <= 600 && (it.startsWith("https://") || it.startsWith("http://")) }
                PortableCatalogItem(
                    id = product.id,
                    title = product.title.trim(),
                    salePriceUsd = product.salePriceUsd.coerceAtLeast(0.0),
                    imageSources = (remoteUrls + localDataUrls).distinct(),
                    mlUrl = cleanMlUrl
                )
            }
            .toList()
    }

    fun buildMiniWebHtml(
        catalogTitle: String,
        items: List<PortableCatalogItem>,
        updatedDateLabel: String = currentVenezuelaDateTimeLabel(),
        mlLogoDataUrl: String? = null
    ): String {
        val safeTitleHtml = escapeHtml(catalogTitle.ifBlank { "Catálogo de Repuestos" })
        val safeDateHtml = escapeHtml(updatedDateLabel)
        val safeMlLogoJs = toJsJsonString(mlLogoDataUrl.orEmpty())

        val itemsJson = buildString {
            append('[')
            items.forEachIndexed { index, item ->
                if (index > 0) append(',')
                append('{')
                append("\"t\":").append(toJsJsonString(item.title)).append(',')
                append("\"p\":").append(toJsJsonString(ShareListingHelper.formatUsd(item.salePriceUsd))).append(',')
                append("\"ml\":").append(toJsJsonString(item.mlUrl.orEmpty())).append(',')
                append("\"imgs\":[")
                item.imageSources.forEachIndexed { imgIdx, src ->
                    if (imgIdx > 0) append(',')
                    append(toJsJsonString(src))
                }
                append("]}")
            }
            append(']')
        }

        return """
<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=5.0" />
  <title>$safeTitleHtml • Disponible</title>
  <style>
    :root {
      --bg: #0E1014;
      --surface: #171A21;
      --border: #2B313D;
      --text: #E8EAED;
      --muted: #9AA0A6;
      --cobalt: #8AB4F8;
      --cobalt-soft: #152A4A;
      --emerald: #6DD58C;
      --emerald-soft: #103221;
    }
    * { box-sizing: border-box; margin: 0; padding: 0; }
    body {
      font-family: "Instrument Sans", -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      background: var(--bg);
      color: var(--text);
      -webkit-font-smoothing: antialiased;
      padding-bottom: 40px;
    }
    header {
      position: sticky;
      top: 0;
      z-index: 20;
      background: rgba(23, 26, 33, 0.94);
      backdrop-filter: blur(10px);
      border-bottom: 1px solid var(--border);
      padding: 14px 16px;
    }
    .wrap {
      max-width: 960px;
      margin: 0 auto;
    }
    .brand-row {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 10px;
      margin-bottom: 10px;
    }
    .title {
      font-size: 1.2rem;
      font-weight: 800;
      letter-spacing: -0.02em;
    }
    .subtitle {
      font-size: 0.78rem;
      color: var(--muted);
      margin-top: 2px;
    }
    .pill {
      background: var(--emerald-soft);
      color: var(--emerald);
      border: 1px solid rgba(109, 213, 140, 0.35);
      font-family: "Instrument Sans", -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      font-variant-numeric: tabular-nums;
      font-size: 0.75rem;
      font-weight: 700;
      padding: 5px 10px;
      border-radius: 999px;
      white-space: nowrap;
    }
    .search-box {
      width: 100%;
      padding: 11px 14px;
      border-radius: 12px;
      border: 1px solid var(--border);
      background: var(--bg);
      font-family: inherit;
      font-size: 0.95rem;
      color: var(--text);
      outline: none;
    }
    .search-box:focus {
      border-color: var(--cobalt);
      background: var(--surface);
    }
    main {
      padding: 16px;
    }
    .grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(165px, 1fr));
      gap: 12px;
    }
    .card {
      background: var(--surface);
      border: 1px solid var(--border);
      border-radius: 16px;
      overflow: hidden;
      display: flex;
      flex-direction: column;
      cursor: pointer;
      transition: transform 0.15s ease, box-shadow 0.15s ease;
    }
    .card:active {
      transform: scale(0.985);
    }
    .thumb-wrap {
      position: relative;
      width: 100%;
      aspect-ratio: 1 / 1;
      background: #1F242E;
      display: flex;
      align-items: center;
      justify-content: center;
      overflow: hidden;
    }
    .thumb-wrap img {
      width: 100%;
      height: 100%;
      object-fit: cover;
      display: block;
    }
    .photo-badge {
      position: absolute;
      right: 8px;
      bottom: 8px;
      background: rgba(15, 23, 42, 0.72);
      color: #fff;
      font-family: "Instrument Sans", -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      font-variant-numeric: tabular-nums;
      font-size: 0.7rem;
      font-weight: 600;
      padding: 3px 7px;
      border-radius: 8px;
    }
    .ml-badge {
      position: absolute;
      top: 8px;
      right: 8px;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      padding: 4px 6px;
      border-radius: 999px;
      background: rgba(255, 255, 255, 0.94);
      border: 1px solid rgba(45, 50, 119, 0.25);
      box-shadow: 0 2px 8px rgba(0, 0, 0, 0.2);
      text-decoration: none;
    }
    .ml-badge img {
      width: 22px;
      height: 15px;
      object-fit: contain;
      display: block;
    }
    .no-img {
      color: var(--muted);
      font-size: 0.8rem;
      text-align: center;
      padding: 12px;
    }
    .card-body {
      padding: 11px 12px 13px;
      display: flex;
      flex-direction: column;
      gap: 8px;
      flex: 1;
      justify-content: space-between;
    }
    .item-title {
      font-size: 0.9rem;
      font-weight: 600;
      line-height: 1.3;
      color: var(--text);
      display: -webkit-box;
      -webkit-line-clamp: 3;
      -webkit-box-orient: vertical;
      overflow: hidden;
    }
    .item-price {
      font-family: "Instrument Sans", -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      font-size: 1.08rem;
      font-weight: 800;
      color: var(--cobalt);
      font-variant-numeric: tabular-nums;
    }
    .empty {
      background: var(--surface);
      border: 1px solid var(--border);
      border-radius: 16px;
      padding: 32px 20px;
      text-align: center;
      color: var(--muted);
    }
    .modal-backdrop {
      position: fixed;
      inset: 0;
      background: rgba(15, 23, 42, 0.78);
      display: none;
      align-items: center;
      justify-content: center;
      padding: 16px;
      z-index: 50;
    }
    .modal-backdrop.open { display: flex; }
    .modal-card {
      width: 100%;
      max-width: 460px;
      background: var(--surface);
      border-radius: 20px;
      overflow: hidden;
      box-shadow: 0 24px 48px rgba(0, 0, 0, 0.25);
    }
    .modal-img-box {
      position: relative;
      width: 100%;
      aspect-ratio: 1 / 1;
      background: #FFFFFF;
      display: flex;
      align-items: center;
      justify-content: center;
    }
    .modal-img-box img {
      width: 100%;
      height: 100%;
      object-fit: contain;
    }
    .nav-btn {
      position: absolute;
      top: 50%;
      transform: translateY(-50%);
      background: rgba(15, 23, 42, 0.65);
      color: #fff;
      border: none;
      width: 38px;
      height: 38px;
      border-radius: 50%;
      font-size: 1.1rem;
      cursor: pointer;
    }
    .nav-prev { left: 10px; }
    .nav-next { right: 10px; }
    .modal-info {
      padding: 16px;
    }
    .modal-title {
      font-size: 1.05rem;
      font-weight: 700;
      line-height: 1.35;
      margin-bottom: 8px;
    }
    .modal-price {
      font-family: "Instrument Sans", -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      font-size: 1.25rem;
      font-weight: 800;
      color: var(--cobalt);
      font-variant-numeric: tabular-nums;
    }
    .modal-actions {
      display: flex;
      justify-content: flex-end;
      margin-top: 14px;
    }
    .close-btn {
      background: var(--cobalt-soft);
      color: var(--cobalt);
      border: none;
      border-radius: 10px;
      padding: 10px 18px;
      font-family: inherit;
      font-weight: 700;
      font-size: 0.9rem;
      cursor: pointer;
    }
  </style>
</head>
<body>
  <header>
    <div class="wrap">
      <div class="brand-row">
        <div>
          <div class="title">$safeTitleHtml</div>
          <div class="subtitle">Solo artículos disponibles • Actualizado $safeDateHtml</div>
        </div>
        <div class="pill" id="countBadge">${items.size} disponibles</div>
      </div>
      <input id="searchInput" class="search-box" type="search" placeholder="Buscar repuesto por nombre..." aria-label="Buscar repuesto" />
    </div>
  </header>

  <main class="wrap">
    <div id="grid" class="grid"></div>
    <div id="emptyState" class="empty" style="display:none;">No hay artículos disponibles que coincidan con tu búsqueda.</div>
  </main>

  <div id="modalBackdrop" class="modal-backdrop" role="dialog" aria-modal="true">
    <div class="modal-card">
      <div class="modal-img-box">
        <img id="modalImg" alt="" />
        <div id="modalNoImg" class="no-img" style="display:none;">Sin foto</div>
        <button id="prevPhoto" class="nav-btn nav-prev" type="button" aria-label="Anterior">&#8249;</button>
        <button id="nextPhoto" class="nav-btn nav-next" type="button" aria-label="Siguiente">&#8250;</button>
      </div>
      <div class="modal-info">
        <div id="modalTitle" class="modal-title"></div>
        <div id="modalPrice" class="modal-price"></div>
        <div class="modal-actions">
          <button id="closeModalBtn" class="close-btn" type="button">Cerrar</button>
        </div>
      </div>
    </div>
  </div>

  <script>
    const ITEMS = $itemsJson;
    const grid = document.getElementById('grid');
    const emptyState = document.getElementById('emptyState');
    const searchInput = document.getElementById('searchInput');
    const countBadge = document.getElementById('countBadge');

    const modalBackdrop = document.getElementById('modalBackdrop');
    const modalImg = document.getElementById('modalImg');
    const modalNoImg = document.getElementById('modalNoImg');
    const modalTitle = document.getElementById('modalTitle');
    const modalPrice = document.getElementById('modalPrice');
    const prevPhoto = document.getElementById('prevPhoto');
    const nextPhoto = document.getElementById('nextPhoto');
    const closeModalBtn = document.getElementById('closeModalBtn');

    let modalItem = null;
    let modalIdx = 0;

    function isSafeImageSrc(src) {
      return typeof src === 'string' && (
        src.startsWith('https://') ||
        src.startsWith('http://') ||
        src.startsWith('data:image/')
      );
    }

    function openModal(item) {
      modalItem = item;
      modalIdx = 0;
      modalTitle.textContent = item.t;
      modalPrice.textContent = item.p + ' USD';
      renderModalPhoto();
      modalBackdrop.classList.add('open');
    }

    function renderModalPhoto() {
      const imgs = (modalItem && Array.isArray(modalItem.imgs)) ? modalItem.imgs.filter(isSafeImageSrc) : [];
      if (imgs.length === 0) {
        modalImg.style.display = 'none';
        modalNoImg.style.display = 'block';
        prevPhoto.style.display = 'none';
        nextPhoto.style.display = 'none';
        return;
      }
      modalNoImg.style.display = 'none';
      modalImg.style.display = 'block';
      modalImg.src = imgs[modalIdx];
      modalImg.alt = modalItem.t;
      const multi = imgs.length > 1;
      prevPhoto.style.display = multi ? 'block' : 'none';
      nextPhoto.style.display = multi ? 'block' : 'none';
    }

    prevPhoto.addEventListener('click', () => {
      const imgs = modalItem ? modalItem.imgs.filter(isSafeImageSrc) : [];
      if (imgs.length > 1) {
        modalIdx = (modalIdx - 1 + imgs.length) % imgs.length;
        renderModalPhoto();
      }
    });

    nextPhoto.addEventListener('click', () => {
      const imgs = modalItem ? modalItem.imgs.filter(isSafeImageSrc) : [];
      if (imgs.length > 1) {
        modalIdx = (modalIdx + 1) % imgs.length;
        renderModalPhoto();
      }
    });

    closeModalBtn.addEventListener('click', () => modalBackdrop.classList.remove('open'));
    modalBackdrop.addEventListener('click', (e) => {
      if (e.target === modalBackdrop) modalBackdrop.classList.remove('open');
    });

    function renderGrid(query) {
      const q = (query || '').trim().toLowerCase();
      const filtered = q ? ITEMS.filter(it => it.t.toLowerCase().includes(q)) : ITEMS;
      countBadge.textContent = filtered.length + (filtered.length === 1 ? ' disponible' : ' disponibles');
      grid.replaceChildren();

      if (filtered.length === 0) {
        emptyState.style.display = 'block';
        return;
      }
      emptyState.style.display = 'none';

      const frag = document.createDocumentFragment();
      for (const item of filtered) {
        const card = document.createElement('div');
        card.className = 'card';
        card.addEventListener('click', () => openModal(item));

        const thumbWrap = document.createElement('div');
        thumbWrap.className = 'thumb-wrap';
        const safeImgs = Array.isArray(item.imgs) ? item.imgs.filter(isSafeImageSrc) : [];
        if (safeImgs.length > 0) {
          const img = document.createElement('img');
          img.loading = 'lazy';
          img.src = safeImgs[0];
          img.alt = item.t;
          img.onerror = () => {
            img.style.display = 'none';
            const fb = document.createElement('div');
            fb.className = 'no-img';
            fb.textContent = 'Foto no disponible offline';
            thumbWrap.appendChild(fb);
          };
          thumbWrap.appendChild(img);
          if (safeImgs.length > 1) {
            const badge = document.createElement('div');
            badge.className = 'photo-badge';
            badge.textContent = safeImgs.length + ' fotos';
            thumbWrap.appendChild(badge);
          }
        } else {
          const noImg = document.createElement('div');
          noImg.className = 'no-img';
          noImg.textContent = 'Sin foto';
          thumbWrap.appendChild(noImg);
        }

        const mlRaw = typeof item.ml === 'string' ? item.ml.trim() : '';
        const mlSafe = (mlRaw.startsWith('https://') || mlRaw.startsWith('http://')) ? mlRaw : '';
        const mlLogo = $safeMlLogoJs;
        if (mlSafe && mlLogo) {
          const mlLink = document.createElement('a');
          mlLink.className = 'ml-badge';
          mlLink.href = mlSafe;
          mlLink.target = '_blank';
          mlLink.rel = 'noopener noreferrer';
          mlLink.title = 'Disponible en Mercado Libre';
          const mlImg = document.createElement('img');
          mlImg.src = mlLogo;
          mlImg.alt = 'Mercado Libre';
          mlLink.appendChild(mlImg);
          thumbWrap.appendChild(mlLink);
        }

        const body = document.createElement('div');
        body.className = 'card-body';

        const titleEl = document.createElement('div');
        titleEl.className = 'item-title';
        titleEl.textContent = item.t;

        const priceEl = document.createElement('div');
        priceEl.className = 'item-price';
        priceEl.textContent = item.p + ' USD';

        body.appendChild(titleEl);
        body.appendChild(priceEl);
        card.appendChild(thumbWrap);
        card.appendChild(body);
        frag.appendChild(card);
      }
      grid.appendChild(frag);
    }

    searchInput.addEventListener('input', () => renderGrid(searchInput.value));
    renderGrid('');
  </script>
</body>
</html>
        """.trimIndent()
    }

    @SuppressLint("ResourceType")
    suspend fun exportMiniWebToFileUri(
        context: Context,
        catalogTitle: String,
        items: List<PortableCatalogItem>
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val mlLogoDataUrl = runCatching {
                context.resources.openRawResource(R.drawable.ic_mercadolibre_logo).use { input ->
                    "data:image/png;base64," + Base64.encodeToString(input.readBytes(), Base64.NO_WRAP)
                }
            }.getOrNull()
            val html = buildMiniWebHtml(catalogTitle, items, mlLogoDataUrl = mlLogoDataUrl)
            val shareDir = File(context.cacheDir, "shared_listings").apply {
                if (!exists()) mkdirs()
            }
            val file = File(shareDir, "Catalogo_Disponible_OneStock.html")
            file.writeText(html, Charsets.UTF_8)
            val authority = "${context.packageName}.fileprovider"
            FileProvider.getUriForFile(context, authority, file)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun shareMiniWebCatalog(
        context: Context,
        catalogTitle: String,
        items: List<PortableCatalogItem>
    ): Result<Unit> {
        return try {
            val uri = exportMiniWebToFileUri(context, catalogTitle, items)
                ?: return Result.failure(IllegalStateException("No se pudo generar el archivo del catálogo."))

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/html"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Catálogo de Repuestos Disponibles")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Te comparto nuestro catálogo interactivo (${items.size} repuestos disponibles). Abre el archivo adjunto en tu navegador para ver fotos y precios."
                )
                clipData = ClipData.newUri(context.contentResolver, "Catálogo Disponible", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Compartir Mini Web del Catálogo").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun previewMiniWebInBrowser(
        context: Context,
        catalogTitle: String,
        items: List<PortableCatalogItem>
    ): Result<Unit> {
        return try {
            val uri = exportMiniWebToFileUri(context, catalogTitle, items)
                ?: return Result.failure(IllegalStateException("No se pudo generar la vista previa."))

            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "text/html")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(viewIntent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildLivePortalHtml(
        context: Context,
        storeSlug: String,
        catalogTitle: String
    ): String {
        val options = Firebase.app.options
        val apiKey = options.apiKey.orEmpty()
        val projectId = options.projectId.orEmpty()
        val appId = options.applicationId.orEmpty()
        val authDomain = if (projectId.isNotBlank()) "$projectId.firebaseapp.com" else ""
        val databaseId = context.getString(R.string.firestore_database_id)

        val template = context.assets.open("live_portal.html")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }

        val configScript = buildString {
            append("<script>window.__PORTAL_CONFIG__ = {")
            append("\"storeSlug\":").append(toJsJsonString(storeSlug.trim().lowercase(Locale.US))).append(',')
            append("\"catalogTitle\":").append(toJsJsonString(catalogTitle.trim().ifBlank { "Catálogo en vivo" })).append(',')
            append("\"databaseId\":").append(toJsJsonString(databaseId)).append(',')
            append("\"firebaseConfig\":{")
            append("\"apiKey\":").append(toJsJsonString(apiKey)).append(',')
            append("\"projectId\":").append(toJsJsonString(projectId)).append(',')
            append("\"appId\":").append(toJsJsonString(appId)).append(',')
            append("\"authDomain\":").append(toJsJsonString(authDomain))
            append("}};</script>\n  ")
        }

        val marker = "<script type=\"module\">"
        return if (template.contains(marker)) {
            template.replaceFirst(marker, "$configScript$marker")
        } else {
            "$configScript$template"
        }
    }

    suspend fun exportLivePortalToFileUri(
        context: Context,
        storeSlug: String,
        catalogTitle: String
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val html = buildLivePortalHtml(context, storeSlug, catalogTitle)
            val shareDir = File(context.cacheDir, "shared_listings").apply {
                if (!exists()) mkdirs()
            }
            val safeFileSlug = storeSlug.replace(Regex("[^a-zA-Z0-9_-]"), "").take(32).ifBlank { "tienda" }
            val file = File(shareDir, "Portal_En_Vivo_$safeFileSlug.html")
            file.writeText(html, Charsets.UTF_8)
            val authority = "${context.packageName}.fileprovider"
            FileProvider.getUriForFile(context, authority, file)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun shareLivePortalHtml(
        context: Context,
        storeSlug: String,
        catalogTitle: String
    ): Result<Unit> {
        return try {
            val uri = exportLivePortalToFileUri(context, storeSlug, catalogTitle)
                ?: return Result.failure(IllegalStateException("No se pudo generar el portal en vivo."))

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/html"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Catálogo en vivo • $catalogTitle")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Te comparto nuestro catálogo en vivo de $catalogTitle. Ábrelo en tu navegador para ver el stock actualizado al momento, armar tu carrito y enviar tu pedido."
                )
                clipData = ClipData.newUri(context.contentResolver, "Portal en vivo", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Compartir portal en vivo").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun escapeHtml(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(ch)
            }
        }
    }

    private fun toJsJsonString(raw: String): String = buildString(raw.length + 2) {
        append('"')
        for (ch in raw) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '<' -> append("\\u003C")
                '>' -> append("\\u003E")
                '&' -> append("\\u0026")
                '\u2028' -> append("\\u2028")
                '\u2029' -> append("\\u2029")
                else -> {
                    if (ch < ' ') {
                        append(String.format(Locale.US, "\\u%04x", ch.code))
                    } else {
                        append(ch)
                    }
                }
            }
        }
        append('"')
    }

    private fun currentVenezuelaDateTimeLabel(): String {
        val formatter = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US)
        formatter.timeZone = TimeZone.getTimeZone("America/Caracas")
        return formatter.format(Date())
    }
}
