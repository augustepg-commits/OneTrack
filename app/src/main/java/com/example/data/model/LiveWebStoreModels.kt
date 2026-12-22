package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.Normalizer
import java.util.Locale

@Immutable
@Keep
@IgnoreExtraProperties
data class WebOrderItem(
    val productId: String = "",
    val title: String = "",
    val quantity: Long = 1L,
    val unitPriceUsd: Double = 0.0
)

@Immutable
@Keep
@IgnoreExtraProperties
data class WebOrderRecord(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val storeSlug: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerNote: String = "",
    val items: List<WebOrderItem> = emptyList(),
    val itemsSummary: String = "",
    val estimatedTotalUsd: Double = 0.0,
    val status: String = STATUS_NEW,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val shortRef: String
        get() = id.takeLast(6).uppercase(Locale.US)

    @get:Exclude
    val isNew: Boolean
        get() = status == STATUS_NEW

    @get:Exclude
    val isConfirmed: Boolean
        get() = status == STATUS_CONFIRMED

    @get:Exclude
    val isConverted: Boolean
        get() = status == STATUS_CONVERTED

    @get:Exclude
    val isCancelled: Boolean
        get() = status == STATUS_CANCELLED

    @get:Exclude
    val statusLabel: String
        get() = when (status) {
            STATUS_NEW -> "Nuevo"
            STATUS_CONFIRMED -> "Confirmado"
            STATUS_CONVERTED -> "Vendido"
            STATUS_CANCELLED -> "Cancelado"
            else -> status
        }

    companion object {
        const val STATUS_NEW = "NEW"
        const val STATUS_CONFIRMED = "CONFIRMED"
        const val STATUS_CONVERTED = "CONVERTED"
        const val STATUS_CANCELLED = "CANCELLED"
    }
}

@Immutable
@Keep
@IgnoreExtraProperties
data class PublicCatalogConfig(
    val ownerUid: String = "",
    val storeName: String = "",
    val phone: String = "",
    val city: String = "",
    val logoBase64: String? = null,
    val enabled: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

object LiveStoreSlugHelper {
    private const val FALLBACK_HOSTING_BASE_URL = "https://tu-usuario.github.io/tu-repo/"

    val configuredGitHubPagesUrl: String
        get() = com.example.BuildConfig.GITHUB_PAGES_URL.trim()

    val hasAutoGitHubPagesUrl: Boolean
        get() = configuredGitHubPagesUrl.startsWith("https://") && configuredGitHubPagesUrl.contains(".github.io")

    val DEFAULT_HOSTING_BASE_URL: String
        get() = configuredGitHubPagesUrl.ifBlank { FALLBACK_HOSTING_BASE_URL }

    fun resolveInitialBaseUrl(savedUrl: String?): String {
        val trimmed = savedUrl?.trim().orEmpty()
        if (hasAutoGitHubPagesUrl && (
                trimmed.isEmpty() ||
                    trimmed.contains("web.app/portal") ||
                    trimmed.contains("tu-usuario.github.io")
                )
        ) {
            return configuredGitHubPagesUrl
        }
        return trimmed.ifBlank { DEFAULT_HOSTING_BASE_URL }
    }

    fun buildSlug(companyName: String, ownerUid: String): String {
        val rawName = companyName.trim().ifBlank { "tienda" }
        val normalized = Normalizer.normalize(rawName, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(36)
            .ifBlank { "tienda" }

        val suffix = ownerUid
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "")
            .take(6)
            .ifBlank { "store" }

        val combined = "$normalized-$suffix"
            .replace(Regex("-+"), "-")
            .trim('-')
            .take(64)

        return if (combined.length >= 3) combined else "tienda-onestock"
    }

    fun isValidSlug(slug: String): Boolean =
        Regex("^[a-z0-9-]{3,64}$").matches(slug.trim())

    fun buildPortalUrl(baseUrl: String, storeSlug: String): String {
        val cleanBase = baseUrl.trim()
            .ifBlank { DEFAULT_HOSTING_BASE_URL }
            .let { if (it.startsWith("https://") || it.startsWith("http://")) it else "https://$it" }
            .let {
                if (it.contains("?")) it.substringBefore("?") else it
            }
            .trimEnd('/') + "/"
        val cleanSlug = storeSlug.trim().lowercase(Locale.US)
        return "${cleanBase}?store=$cleanSlug"
    }
}
