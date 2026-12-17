package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.RepuestoDataSource
import com.example.data.firebase.RepuestoRepository
import com.example.data.model.SaleChannel
import com.example.data.model.SaleRecord
import com.example.data.model.UiState
import com.example.data.share.ShareListingHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class SalesPeriod(val label: String) {
    TODAY("Hoy"),
    YESTERDAY("Ayer"),
    LAST_7_DAYS("7 días"),
    THIS_MONTH("Este mes"),
    ALL("Todo")
}

data class DailyProfitBucket(
    val dayKey: String,
    val displayLabel: String,
    val revenueUsd: Double,
    val profitUsd: Double,
    val unitsSold: Long,
    val salesCount: Int
)

data class ProfitSummary(
    val totalRevenueUsd: Double = 0.0,
    val totalCostUsd: Double = 0.0,
    val mlCommissionUsd: Double = 0.0,
    val totalProfitUsd: Double = 0.0,
    val marginPercent: Double = 0.0,
    val unitsSold: Long = 0L,
    val salesCount: Int = 0,
    val mlProfitUsd: Double = 0.0,
    val mlRevenueUsd: Double = 0.0,
    val fbProfitUsd: Double = 0.0,
    val fbRevenueUsd: Double = 0.0,
    val directProfitUsd: Double = 0.0,
    val directRevenueUsd: Double = 0.0,
    val dailyBreakdown: List<DailyProfitBucket> = emptyList()
)

data class PendingShipmentOrder(
    val orderId: String,
    val sales: List<SaleRecord>,
    val customerName: String?,
    val customerPhone: String?,
    val extraNote: String?,
    val channel: SaleChannel,
    val soldAtMillis: Long,
    val totalRevenueUsd: Double,
    val totalUnits: Long
)

class SalesViewModel(
    private val repository: RepuestoDataSource,
    val currentUserId: String
) : ViewModel() {

    val salesState: StateFlow<UiState<List<SaleRecord>>> = repository.observeSales(currentUserId)
        .map<List<SaleRecord>, UiState<List<SaleRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing sales", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "No se pudo cargar el historial de ventas."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _selectedPeriod = MutableStateFlow(SalesPeriod.TODAY)
    val selectedPeriod: StateFlow<SalesPeriod> = _selectedPeriod.asStateFlow()

    private val _selectedChannel = MutableStateFlow<SaleChannel?>(null)
    val selectedChannel: StateFlow<SaleChannel?> = _selectedChannel.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val todaySummary: StateFlow<ProfitSummary> = salesState.map { state ->
        val allSales = (state as? UiState.Success)?.data ?: emptyList()
        val todayKey = RepuestoRepository.currentVenezuelaDayKey()
        computeSummary(allSales.filter { it.dayKey == todayKey })
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ProfitSummary()
    )

    val filteredSales: StateFlow<List<SaleRecord>> = combine(
        salesState,
        _selectedPeriod,
        _selectedChannel
    ) { state, period, channel ->
        val allSales = (state as? UiState.Success)?.data ?: emptyList()
        allSales.filter { sale ->
            matchesPeriod(sale.dayKey, period) && (channel == null || sale.saleChannel == channel)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    val profitSummary: StateFlow<ProfitSummary> = filteredSales.map { sales ->
        computeSummary(sales)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ProfitSummary()
    )

    val pendingShipmentOrders: StateFlow<List<PendingShipmentOrder>> = salesState.map { state ->
        val allSales = (state as? UiState.Success)?.data ?: emptyList()
        groupPendingShipmentOrders(allSales)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    fun setPeriod(period: SalesPeriod) {
        _selectedPeriod.value = period
    }

    fun setChannelFilter(channel: SaleChannel?) {
        _selectedChannel.value = channel
    }

    fun voidSale(sale: SaleRecord) {
        viewModelScope.launch {
            repository.voidSale(currentUserId, sale).fold(
                onSuccess = {
                    _snackbarEvents.tryEmit(
                        "Venta anulada (${ShareListingHelper.formatUsd(sale.totalRevenueUsd)}). Stock restaurado."
                    )
                },
                onFailure = { err ->
                    _snackbarEvents.tryEmit(err.message ?: "No se pudo anular la venta.")
                }
            )
        }
    }

    fun markOrderShipped(saleIds: List<String>, onDone: () -> Unit = {}) {
        if (saleIds.isEmpty()) return
        viewModelScope.launch {
            repository.updateSalesPendingShipment(
                workspaceOwnerId = currentUserId,
                saleIds = saleIds,
                isPendingShipment = false
            ).fold(
                onSuccess = {
                    _snackbarEvents.tryEmit("Pedido marcado como enviado.")
                    onDone()
                },
                onFailure = { err ->
                    _snackbarEvents.tryEmit(
                        err.message ?: "No se pudo marcar el pedido como enviado."
                    )
                }
            )
        }
    }

    private fun computeSummary(sales: List<SaleRecord>): ProfitSummary {
        val revenue = sales.sumOf { it.totalRevenueUsd }
        val profit = sales.sumOf { it.totalProfitUsd }
        val cost = sales.sumOf { it.unitCostUsd * it.quantity }
        val margin = if (revenue > 0.0) (profit / revenue) * 100.0 else 0.0
        val units = sales.sumOf { it.quantity }

        val mlSales = sales.filter { it.saleChannel == SaleChannel.ML }
        val fbSales = sales.filter { it.saleChannel == SaleChannel.FB }
        val directSales = sales.filter { it.saleChannel == SaleChannel.DIRECT }
        val mlCommission = mlSales.sumOf { it.inferredCommissionUsd }

        val groupedByDay = sales.groupBy { it.dayKey }
            .entries
            .sortedByDescending { it.key }
            .map { (dayKey, daySales) ->
                DailyProfitBucket(
                    dayKey = dayKey,
                    displayLabel = formatDayLabel(dayKey),
                    revenueUsd = daySales.sumOf { it.totalRevenueUsd },
                    profitUsd = daySales.sumOf { it.totalProfitUsd },
                    unitsSold = daySales.sumOf { it.quantity },
                    salesCount = daySales.size
                )
            }

        return ProfitSummary(
            totalRevenueUsd = revenue,
            totalCostUsd = cost,
            mlCommissionUsd = mlCommission,
            totalProfitUsd = profit,
            marginPercent = margin,
            unitsSold = units,
            salesCount = sales.size,
            mlProfitUsd = mlSales.sumOf { it.totalProfitUsd },
            mlRevenueUsd = mlSales.sumOf { it.totalRevenueUsd },
            fbProfitUsd = fbSales.sumOf { it.totalProfitUsd },
            fbRevenueUsd = fbSales.sumOf { it.totalRevenueUsd },
            directProfitUsd = directSales.sumOf { it.totalProfitUsd },
            directRevenueUsd = directSales.sumOf { it.totalRevenueUsd },
            dailyBreakdown = groupedByDay
        )
    }

    private fun formatDayLabel(dayKey: String): String {
        val today = RepuestoRepository.currentVenezuelaDayKey()
        val tz = TimeZone.getTimeZone("America/Caracas")
        val cal = Calendar.getInstance(tz).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterday = RepuestoRepository.currentVenezuelaDayKey(cal.time)
        return when (dayKey) {
            today -> "Hoy"
            yesterday -> "Ayer"
            else -> {
                val parts = dayKey.split("-")
                if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else dayKey
            }
        }
    }

    companion object {
        private const val TAG = "SalesVM"
        private val PHONE_SEGMENT_REGEX = Regex("^[+0-9()\\s-]{7,25}$")

        fun matchesPeriod(
            dayKey: String,
            period: SalesPeriod,
            nowMillis: Long = System.currentTimeMillis()
        ): Boolean {
            if (period == SalesPeriod.ALL) return true
            val tz = TimeZone.getTimeZone("America/Caracas")
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
            val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
            val todayKey = fmt.format(cal.time)
            return when (period) {
                SalesPeriod.TODAY -> dayKey == todayKey
                SalesPeriod.YESTERDAY -> {
                    cal.add(Calendar.DAY_OF_YEAR, -1)
                    dayKey == fmt.format(cal.time)
                }
                SalesPeriod.LAST_7_DAYS -> {
                    cal.add(Calendar.DAY_OF_YEAR, -6)
                    val cutoff = fmt.format(cal.time)
                    dayKey >= cutoff && dayKey <= todayKey
                }
                SalesPeriod.THIS_MONTH -> {
                    val monthPrefix = todayKey.substring(0, 7)
                    dayKey.startsWith(monthPrefix)
                }
                SalesPeriod.ALL -> true
            }
        }

        fun groupPendingShipmentOrders(sales: List<SaleRecord>): List<PendingShipmentOrder> {
            val pending = sales.filter { it.isPendingShipment }
            if (pending.isEmpty()) return emptyList()

            return pending
                .groupBy { it.orderGroupId?.trim()?.takeIf { id -> id.isNotEmpty() } ?: it.id }
                .entries
                .map { (orderId, group) ->
                    val orderedSales = group.sortedBy { it.productTitle.lowercase(Locale.ROOT) }
                    val rawName = group.firstNotNullOfOrNull {
                        it.customerName?.trim()?.takeIf { s -> s.isNotEmpty() }
                    }
                    var rawPhone = group.firstNotNullOfOrNull {
                        it.customerPhone?.trim()?.takeIf { s -> s.isNotEmpty() }
                    }
                    val rawNote = group.firstNotNullOfOrNull {
                        it.customerNote?.trim()?.takeIf { s -> s.isNotEmpty() }
                    }

                    val noteParts = rawNote
                        ?.split(" · ")
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        .orEmpty()

                    if (rawPhone == null) {
                        rawPhone = noteParts.firstOrNull { segment ->
                            PHONE_SEGMENT_REGEX.matches(segment) &&
                                ShareListingHelper.normalizeWhatsAppPhone(segment).isNotEmpty()
                        }
                    }

                    val cleanExtraNote = noteParts
                        .filterNot { part ->
                            (rawName != null && part.equals(rawName, ignoreCase = true)) ||
                                (rawPhone != null && part.equals(rawPhone, ignoreCase = true))
                        }
                        .joinToString(" · ")
                        .takeIf { it.isNotEmpty() }

                    val soldAtMillis = group.mapNotNull { it.soldAt?.toDate()?.time }.maxOrNull() ?: 0L
                    val latestDayKey = group.mapNotNull { it.dayKey.takeIf { k -> k.isNotBlank() } }.maxOrNull() ?: ""
                    val order = PendingShipmentOrder(
                        orderId = orderId,
                        sales = orderedSales,
                        customerName = rawName,
                        customerPhone = rawPhone,
                        extraNote = cleanExtraNote,
                        channel = group.first().saleChannel,
                        soldAtMillis = soldAtMillis,
                        totalRevenueUsd = group.sumOf { it.totalRevenueUsd },
                        totalUnits = group.sumOf { it.quantity }
                    )
                    Triple(soldAtMillis, latestDayKey, order)
                }
                .sortedWith(
                    compareByDescending<Triple<Long, String, PendingShipmentOrder>> { it.first }
                        .thenByDescending { it.second }
                )
                .map { it.third }
        }
    }
}
