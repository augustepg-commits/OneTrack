package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.net.URI
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class GpsFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val providerLabel: String,
    val timestampMs: Long
) {
    val mapsUrl: String
        get() = GpsLocationHelper.buildMapsUrl(latitude, longitude)

    val formattedCoords: String
        get() = String.format(Locale.US, "%.6f, %.6f", latitude, longitude)

    val accuracyLabel: String?
        get() = accuracyMeters
            ?.takeIf { it > 0f && it.isFinite() }
            ?.let { "±${it.roundToInt()} m" }
}

class LocationDisabledException : IllegalStateException("La ubicación del dispositivo está desactivada.")
class LocationPermissionException : SecurityException("Se requiere permiso de ubicación.")

object GpsLocationHelper {

    fun hasFinePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun hasCoarsePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun hasAnyLocationPermission(context: Context): Boolean =
        hasFinePermission(context) || hasCoarsePermission(context)

    fun isLocationEnabled(context: Context): Boolean {
        val manager = context.getSystemService(LocationManager::class.java) ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            manager.isLocationEnabled
        } else {
            runCatching {
                manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }.getOrDefault(false)
        }
    }

    fun buildMapsUrl(latitude: Double, longitude: Double): String {
        val lat = String.format(Locale.US, "%.6f", latitude)
        val lng = String.format(Locale.US, "%.6f", longitude)
        return "https://www.google.com/maps?q=$lat,$lng"
    }

    /**
     * Normalizes user-entered Google Maps links and rejects non-HTTP(S) schemes.
     */
    fun normalizeAndValidateMapsUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val withScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            trimmed.contains("://") -> return null
            trimmed.startsWith("maps.", ignoreCase = true) ||
                trimmed.startsWith("www.google.", ignoreCase = true) ||
                trimmed.startsWith("google.", ignoreCase = true) ||
                trimmed.startsWith("goo.gl/", ignoreCase = true) -> "https://$trimmed"
            else -> return null
        }
        return try {
            val uri = URI(withScheme)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            val host = uri.host?.lowercase(Locale.ROOT)
            if ((scheme == "https" || scheme == "http") && !host.isNullOrBlank() && withScheme.length <= 500) {
                withScheme
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(context: Context): Result<GpsFix> {
        if (!hasAnyLocationPermission(context)) {
            return Result.failure(LocationPermissionException())
        }
        val manager = context.getSystemService(LocationManager::class.java)
            ?: return Result.failure(IllegalStateException("El servicio de ubicación no está disponible."))
        if (!isLocationEnabled(context)) {
            return Result.failure(LocationDisabledException())
        }

        val allowFine = hasFinePermission(context)
        val candidateProviders = buildList {
            if (allowFine && runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                runCatching { manager.isProviderEnabled(LocationManager.FUSED_PROVIDER) }.getOrDefault(false)
            ) {
                add(0, LocationManager.FUSED_PROVIDER)
            }
        }.distinct()

        if (candidateProviders.isEmpty()) {
            return Result.failure(LocationDisabledException())
        }

        // Prefer live fix from best available provider
        for (provider in candidateProviders) {
            val timeoutMs = if (provider == LocationManager.GPS_PROVIDER) 10_000L else 6_000L
            val location = requestFreshFix(context, manager, provider, timeoutMs)
            if (location != null) {
                return Result.success(location.toGpsFix())
            }
        }

        // Fallback to recent last known location (max 5 min old) if live fix timed out indoors
        val now = System.currentTimeMillis()
        val bestLastKnown = candidateProviders
            .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
            .filter { loc -> (now - loc.time) in 0L..300_000L }
            .minByOrNull { loc -> if (loc.hasAccuracy()) loc.accuracy else Float.MAX_VALUE }

        if (bestLastKnown != null) {
            return Result.success(bestLastKnown.toGpsFix())
        }

        return Result.failure(
            IllegalStateException("No se pudo obtener la señal GPS. Verifica tu conexión o muévete a un lugar abierto.")
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFreshFix(
        context: Context,
        manager: LocationManager,
        provider: String,
        timeoutMs: Long
    ): Location? = withTimeoutOrNull(timeoutMs) {
        suspendCancellableCoroutine { continuation ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val cancellationSignal = CancellationSignal()
                continuation.invokeOnCancellation { cancellationSignal.cancel() }
                try {
                    manager.getCurrentLocation(
                        provider,
                        cancellationSignal,
                        ContextCompat.getMainExecutor(context)
                    ) { location ->
                        if (continuation.isActive) {
                            continuation.resume(location)
                        }
                    }
                } catch (_: Exception) {
                    if (continuation.isActive) continuation.resume(null)
                }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        runCatching { manager.removeUpdates(this) }
                        if (continuation.isActive) {
                            continuation.resume(location)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

                    override fun onProviderEnabled(provider: String) = Unit

                    override fun onProviderDisabled(provider: String) {
                        runCatching { manager.removeUpdates(this) }
                        if (continuation.isActive) continuation.resume(null)
                    }
                }
                continuation.invokeOnCancellation {
                    runCatching { manager.removeUpdates(listener) }
                }
                try {
                    @Suppress("DEPRECATION")
                    manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                } catch (_: Exception) {
                    runCatching { manager.removeUpdates(listener) }
                    if (continuation.isActive) continuation.resume(null)
                }
            }
        }
    }

    private fun Location.toGpsFix(): GpsFix {
        val label = when (provider) {
            LocationManager.GPS_PROVIDER -> "GPS"
            LocationManager.NETWORK_PROVIDER -> "Red"
            else -> "Ubicación"
        }
        return GpsFix(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = if (hasAccuracy()) accuracy else null,
            providerLabel = label,
            timestampMs = if (time > 0L) time else System.currentTimeMillis()
        )
    }

    fun openLocationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .onFailure {
                Toast.makeText(context, "Abre Ajustes > Ubicación para activarla.", Toast.LENGTH_SHORT).show()
            }
    }

    fun shareMapsLink(
        context: Context,
        heading: String,
        mapsUrl: String,
        note: String = ""
    ) {
        val safeUrl = normalizeAndValidateMapsUrl(mapsUrl)
        if (safeUrl == null) {
            Toast.makeText(context, "Enlace de Google Maps inválido.", Toast.LENGTH_SHORT).show()
            return
        }
        val body = buildString {
            if (heading.isNotBlank()) {
                append(heading.trim())
                append("\n")
            }
            if (note.isNotBlank()) {
                append(note.trim())
                append("\n")
            }
            append(safeUrl)
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val chooser = Intent.createChooser(sendIntent, "Compartir ubicación").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
            .onFailure {
                Toast.makeText(context, "No se encontró una app para compartir.", Toast.LENGTH_SHORT).show()
            }
    }

    fun openMapsUrl(context: Context, rawUrl: String) {
        val safeUrl = normalizeAndValidateMapsUrl(rawUrl)
        if (safeUrl == null) {
            Toast.makeText(context, "Enlace de Google Maps inválido.", Toast.LENGTH_SHORT).show()
            return
        }
        val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(viewIntent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No hay una app disponible para abrir el enlace.", Toast.LENGTH_SHORT).show()
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String, toastMessage: String = "Enlace copiado.") {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
    }

    fun readClipboardText(context: Context): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val clip = clipboard.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0).coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    }
}
