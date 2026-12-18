package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.RepuestoDataSource
import com.example.data.firebase.RepuestoRepository
import com.example.data.model.BusinessDocumentRecord
import com.example.data.model.BusinessProfile
import com.example.data.model.CustomerSummary
import com.example.data.model.ExpenseRecord
import com.example.data.model.OrderLineEditInput
import com.example.data.model.Product
import com.example.data.model.ProductProfitRank
import com.example.data.model.SaleChannel
import com.example.data.model.SaleRecord
import com.example.data.model.StagnantProductInfo
import com.example.data.model.UiState
import com.example.data.share.ShareListingHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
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
    LAST_MONTH("Mes pasado"),
    ALL("Todo"),
    CUSTOM("Fechas")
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
    val dailyBreakdown: List<DailyProfitBucket> = emptyList(),
    val collectedRevenueUsd: Double = 0.0,
    val pendingRevenueUsd: Double = 0.0,
    val unpaidOrdersCount: Int = 0,
    val expensesTotalUsd: Double = 0.0,
    val realNetProfitUsd: Double = totalProfitUsd - expensesTotalUsd,
    val topProducts: List<ProductProfitRank> = emptyList(),
    val uniformMlCommissionPercent: Double? = null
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
    val totalUnits: Long,
    val isPaid: Boolean = false,
    val totalProfitUsd: Double = 0.0,
    val isPendingShipment: Boolean = true,
    val wasShipped: Boolean = false,
    val paidAmountUsd: Double = if (isPaid) totalRevenueUsd else 0.0,
    val pendingAmountUsd: Double = (totalRevenueUsd - (if (isPaid) totalRevenueUsd else 0.0)).coerceAtLeast(0.0),
    val isPartiallyPaid: Boolean = false,
    val paymentMethod: String? = null,
    val shippingCarrier: String? = null,
    val trackingNumber: String? = null,
    val dispatchProofBase64: String? = null,
    val commissionRate: Double? = null,
    val bsRateType: String? = null,
    val bsRateValue: Double? = null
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

    val documents: StateFlow<List<BusinessDocumentRecord>> = repository.observeDocuments(currentUserId)
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing documents", error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val expenses: StateFlow<List<ExpenseRecord>> = repository.observeExpenses(currentUserId)
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing expenses", error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val businessProfile: StateFlow<BusinessProfile> = repository.observeBusinessProfile(currentUserId)
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing business profile", error)
            emit(BusinessProfile.DEFAULT)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = BusinessProfile.DEFAULT
        )

    private val _selectedPeriod = MutableStateFlow(SalesPeriod.TODAY)
    val selectedPeriod: StateFlow<SalesPeriod> = _selectedPeriod.asStateFlow()

    private val _customDateRange = MutableStateFlow<Pair<String, String>?>(null)
    val customDateRange: StateFlow<Pair<String, String>?> = _customDateRange.asStateFlow()

    private val _selectedChannel = MutableStateFlow<SaleChannel?>(null)
    val selectedChannel: StateFlow<SaleChannel?> = _selectedChannel.asStateFlow()

    private val _isUpdatingOrder = MutableStateFlow(false)
    val isUpdatingOrder: StateFlow<Boolean> = _isUpdatingOrder.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val todaySummary: StateFlow<ProfitSummary> = salesState.map { state ->
        val allSales = (state as? UiState.Success)?.data ?: emptyList()
        val todayKey = RepuestoRepository.currentVenezuelaDayKey()
        computeSummary(allSales.filter { it.dayKey == todayKey })
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = ProfitSummary()
        )

    val filteredSales: StateFlow<List<SaleRecord>> = combine(
        salesState,
        _selectedPeriod,
        _selectedChannel,
        _customDateRange
    ) { state, period, channel, customRange ->
        val allSales = (state as? UiState.Success)?.data ?: emptyList()
        allSales.filter { sale ->
            matchesPeriod(sale.dayKey, period, customRange = customRange) &&
                (channel == null || sale.saleChannel == channel)
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val filteredExpenses: StateFlow<List<ExpenseRecord>> = combine(
        expenses,
        _selectedPeriod,
        _customDateRange
    ) { allExpenses, period, customRange ->
        allExpenses.filter { expense ->
            matchesPeriod(expense.dayKey, period, customRange = customRange)
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val profitSummary: StateFlow<ProfitSummary> = combine(
        filteredSales,
        filteredExpenses
    ) { sales, periodExpenses ->
        computeSummary(sales, periodExpenses)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = ProfitSummary()
        )

    val allSaleOrders: StateFlow<List<PendingShipmentOrder>> = salesState.map { state ->
        val allSales = (state as? UiState.Success)?.data ?: emptyList()
        groupSaleOrders(allSales)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val customers: StateFlow<List<CustomerSummary>> = combine(
        salesState,
        documents
    ) { state, docs ->
        val allSales = (state as? UiState.Success)?.data ?: emptyList()
        buildCustomerDirectory(allSales, docs)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val pendingShipmentOrders: StateFlow<List<PendingShipmentOrder>> = salesState.map { state ->
        val allSales = (state as? UiState.Success)?.data ?: emptyList()
        groupPendingShipmentOrders(allSales)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val pendingShipmentsCount: StateFlow<Int> = pendingShipmentOrders
        .map { it.size }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = 0
        )

    val completedSaleOrders: StateFlow<List<PendingShipmentOrder>> = salesState.map { state ->
        val allSales = (state as? UiState.Success)?.data ?: emptyList()
        groupSaleOrders(allSales.filter { !it.isPendingShipment })
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val soldUnitsByProduct: StateFlow<Map<String, Long>> = salesState.map { state ->
        val allSales = (state as? UiState.Success)?.data ?: return@map emptyMap()
        if (allSales.isEmpty()) return@map emptyMap()
        val totals = HashMap<String, Long>(allSales.size)
        for (sale in allSales) {
            if (sale.productId.isNotBlank() && sale.quantity > 0L) {
                totals[sale.productId] = (totals[sale.productId] ?: 0L) + sale.quantity
            }
        }
        totals
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyMap()
        )

    fun setPeriod(period: SalesPeriod) {
        _selectedPeriod.value = period
    }

    fun setCustomDateRange(startDayKey: String, endDayKey: String) {
        val ordered = if (startDayKey <= endDayKey) {
            startDayKey to endDayKey
        } else {
            endDayKey to startDayKey
        }
        _customDateRange.value = ordered
        _selectedPeriod.value = SalesPeriod.CUSTOM
    }

    fun setChannelFilter(channel: SaleChannel?) {
        _selectedChannel.value = channel
    }

    fun nextDocumentSequence(type: String): Long =
        (documents.value.filter { it.type == type }.maxOfOrNull { it.sequenceNumber } ?: 0L) + 1L

    fun saveDocument(
        document: BusinessDocumentRecord,
        onDone: (Result<String>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.saveDocument(currentUserId, document)
            result.onFailure { err ->
                _snackbarEvents.tryEmit(err.message ?: "No se pudo guardar el documento.")
            }
            onDone(result)
        }
    }

    fun markDocumentConverted(documentId: String) {
        if (documentId.isBlank()) return
        viewModelScope.launch {
            repository.updateDocumentStatus(
                currentUserId,
                documentId,
                BusinessDocumentRecord.STATUS_CONVERTED
            )
        }
    }

    fun deleteDocument(
        document: BusinessDocumentRecord,
        onDone: (Result<Unit>) -> Unit = {}
    ) {
        if (document.id.isBlank()) return
        viewModelScope.launch {
            val result = repository.deleteDocument(currentUserId, document.id)
            result.fold(
                onSuccess = { _snackbarEvents.tryEmit("Documento eliminado.") },
                onFailure = { err -> _snackbarEvents.tryEmit(err.message ?: "No se pudo eliminar el documento.") }
            )
            onDone(result)
        }
    }

    fun saveExpense(
        expense: ExpenseRecord,
        onDone: (Result<String>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val withDay = if (expense.dayKey.isBlank()) {
                expense.copy(dayKey = RepuestoRepository.currentVenezuelaDayKey())
            } else {
                expense
            }
            val result = repository.saveExpense(currentUserId, withDay)
            result.fold(
                onSuccess = { _snackbarEvents.tryEmit("Gasto registrado.") },
                onFailure = { err -> _snackbarEvents.tryEmit(err.message ?: "No se pudo guardar el gasto.") }
            )
            onDone(result)
        }
    }

    fun deleteExpense(expense: ExpenseRecord) {
        if (expense.id.isBlank()) return
        viewModelScope.launch {
            repository.deleteExpense(currentUserId, expense.id).fold(
                onSuccess = { _snackbarEvents.tryEmit("Gasto eliminado.") },
                onFailure = { err -> _snackbarEvents.tryEmit(err.message ?: "No se pudo eliminar el gasto.") }
            )
        }
    }

    fun saveBusinessProfile(
        profile: BusinessProfile,
        onDone: (Result<Unit>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.saveBusinessProfile(currentUserId, profile)
            onDone(result)
        }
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

    fun markOrderShipped(
        saleIds: List<String>,
        shippingCarrier: String? = null,
        trackingNumber: String? = null,
        dispatchProofBase64: String? = null,
        onDone: () -> Unit = {}
    ) {
        if (saleIds.isEmpty()) return
        val hasDetails = shippingCarrier != null || trackingNumber != null || dispatchProofBase64 != null
        viewModelScope.launch {
            repository.updateSalesPendingShipment(
                workspaceOwnerId = currentUserId,
                saleIds = saleIds,
                isPendingShipment = false,
                wasShipped = true,
                shippingCarrier = shippingCarrier,
                trackingNumber = trackingNumber,
                dispatchProofBase64 = dispatchProofBase64,
                updateShipmentDetails = hasDetails
            ).fold(
                onSuccess = {
                    _snackbarEvents.tryEmit("Pedido enviado. Pasó a Ventas concretadas.")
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

    fun returnOrderToPendingShipment(saleIds: List<String>, onDone: () -> Unit = {}) {
        if (saleIds.isEmpty()) return
        viewModelScope.launch {
            repository.updateSalesPendingShipment(
                workspaceOwnerId = currentUserId,
                saleIds = saleIds,
                isPendingShipment = true,
                wasShipped = false
            ).fold(
                onSuccess = {
                    _snackbarEvents.tryEmit("Pedido devuelto a Pedidos por enviar.")
                    onDone()
                },
                onFailure = { err ->
                    _snackbarEvents.tryEmit(
                        err.message ?: "No se pudo devolver el pedido a Pedidos por enviar."
                    )
                }
            )
        }
    }

    fun toggleOrderPaid(saleIds: List<String>, nextPaid: Boolean) {
        if (saleIds.isEmpty()) return
        viewModelScope.launch {
            repository.updateSalesPaidStatus(
                workspaceOwnerId = currentUserId,
                saleIds = saleIds,
                isPaid = nextPaid
            ).fold(
                onSuccess = {
                    _snackbarEvents.tryEmit(
                        if (nextPaid) "Marcado como pagado." else "Marcado como por pagar."
                    )
                },
                onFailure = { err ->
                    _snackbarEvents.tryEmit(
                        err.message ?: "No se pudo actualizar el estado de pago."
                    )
                }
            )
        }
    }

    fun recordOrderPayment(
        order: PendingShipmentOrder,
        isPaid: Boolean,
        totalPaidAmountUsd: Double?,
        paymentMethod: String?,
        onDone: (Result<Unit>) -> Unit = {}
    ) {
        if (order.sales.isEmpty()) return
        viewModelScope.launch {
            val result = repository.updateSalesPaymentDetails(
                workspaceOwnerId = currentUserId,
                originalSales = order.sales,
                isPaid = isPaid,
                totalPaidAmountUsd = totalPaidAmountUsd,
                paymentMethod = paymentMethod
            )
            result.fold(
                onSuccess = {
                    val msg = when {
                        isPaid -> "Pago completo registrado."
                        (totalPaidAmountUsd ?: 0.0) > 0.005 ->
                            "Abono registrado (${ShareListingHelper.formatUsd(totalPaidAmountUsd ?: 0.0)})."
                        else -> "Marcado como por pagar."
                    }
                    _snackbarEvents.tryEmit(msg)
                },
                onFailure = { err ->
                    _snackbarEvents.tryEmit(err.message ?: "No se pudo registrar el pago.")
                }
            )
            onDone(result)
        }
    }

    fun updateOrder(
        order: PendingShipmentOrder,
        updatedItems: List<OrderLineEditInput>,
        channel: SaleChannel,
        customerName: String?,
        customerPhone: String?,
        extraNote: String?,
        isPaid: Boolean,
        isPendingShipment: Boolean,
        shippingCarrier: String? = order.shippingCarrier,
        trackingNumber: String? = order.trackingNumber,
        paymentMethod: String? = order.paymentMethod,
        totalPaidAmountUsd: Double? = if (isPaid) null else order.paidAmountUsd.takeIf { it > 0.005 },
        commissionRate: Double? = order.commissionRate,
        bsRateType: String? = order.bsRateType,
        bsRateValue: Double? = order.bsRateValue,
        onSuccess: () -> Unit
    ) {
        if (_isUpdatingOrder.value) return
        val nextWasShipped = if (isPendingShipment) false else order.wasShipped
        viewModelScope.launch {
            _isUpdatingOrder.value = true
            try {
                repository.updateSaleOrder(
                    workspaceOwnerId = currentUserId,
                    originalSales = order.sales,
                    updatedItems = updatedItems,
                    channel = channel,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    extraNote = extraNote,
                    isPaid = isPaid,
                    isPendingShipment = isPendingShipment,
                    wasShipped = nextWasShipped,
                    shippingCarrier = shippingCarrier,
                    trackingNumber = trackingNumber,
                    paymentMethod = paymentMethod,
                    totalPaidAmountUsd = totalPaidAmountUsd,
                    commissionRate = commissionRate,
                    bsRateType = bsRateType,
                    bsRateValue = bsRateValue
                ).fold(
                    onSuccess = {
                        val message = when {
                            !order.isPendingShipment && isPendingShipment ->
                                "Devuelto a Pedidos por enviar."
                            order.isPendingShipment && !isPendingShipment ->
                                "Movido a Ventas concretadas."
                            isPendingShipment -> "Pedido actualizado."
                            else -> "Venta actualizada."
                        }
                        _snackbarEvents.tryEmit(message)
                        onSuccess()
                    },
                    onFailure = { err ->
                        _snackbarEvents.tryEmit(
                            err.message ?: "No se pudo actualizar la venta."
                        )
                    }
                )
            } finally {
                _isUpdatingOrder.value = false
            }
        }
    }

    fun cancelPendingOrder(order: PendingShipmentOrder, onSuccess: () -> Unit) {
        if (_isUpdatingOrder.value || order.sales.isEmpty()) return
        viewModelScope.launch {
            _isUpdatingOrder.value = true
            try {
                var removedCount = 0
                var firstError: String? = null
                for (sale in order.sales) {
                    repository.voidSale(currentUserId, sale).fold(
                        onSuccess = { removedCount++ },
                        onFailure = { err ->
                            if (firstError == null) {
                                firstError = err.message ?: "Error al anular un artículo."
                            }
                        }
                    )
                }
                val removedNoun = if (order.isPendingShipment) "Pedido anulado" else "Venta anulada"
                if (removedCount == order.sales.size) {
                    _snackbarEvents.tryEmit("$removedNoun. Stock restaurado.")
                    onSuccess()
                } else if (removedCount > 0) {
                    _snackbarEvents.tryEmit("Se anularon $removedCount de ${order.sales.size} artículos. ${firstError.orEmpty()}")
                    onSuccess()
                } else {
                    _snackbarEvents.tryEmit(firstError ?: "No se pudo anular el registro.")
                }
            } finally {
                _isUpdatingOrder.value = false
            }
        }
    }

    private fun computeSummary(
        sales: List<SaleRecord>,
        periodExpenses: List<ExpenseRecord> = emptyList()
    ): ProfitSummary {
        val revenue = sales.sumOf { it.totalRevenueUsd }
        val profit = sales.sumOf { it.totalProfitUsd }
        val cost = sales.sumOf { it.unitCostUsd * it.quantity }
        val margin = if (revenue > 0.0) (profit / revenue) * 100.0 else 0.0
        val units = sales.sumOf { it.quantity }
        val collected = sales.sumOf { it.effectivePaidAmountUsd }.coerceAtMost(revenue)
        val pending = (revenue - collected).coerceAtLeast(0.0)
        val unpaidOrders = groupSaleOrders(sales).count { !it.isPaid }
        val expensesTotal = periodExpenses.sumOf { it.amountUsd.coerceAtLeast(0.0) }

        val mlSales = sales.filter { it.saleChannel == SaleChannel.ML }
        val fbSales = sales.filter { it.saleChannel == SaleChannel.FB }
        val directSales = sales.filter { it.saleChannel == SaleChannel.DIRECT }
        val mlCommission = mlSales.sumOf { it.inferredCommissionUsd }
        val uniformMlPct = if (mlSales.isEmpty()) {
            null
        } else {
            val pcts = mlSales.map { (it.commissionRate ?: SaleChannel.ML_COMMISSION_RATE) * 100.0 }
            val min = pcts.min()
            val max = pcts.max()
            if (max - min < 0.01) pcts.first() else null
        }

        val topProducts = sales
            .groupBy { it.productId.ifBlank { it.productTitle.trim().lowercase(Locale.ROOT) } }
            .values
            .map { group ->
                val sample = group.first()
                ProductProfitRank(
                    productId = sample.productId,
                    productTitle = sample.productTitle.ifBlank { "Repuesto" },
                    unitsSold = group.sumOf { it.quantity },
                    revenueUsd = group.sumOf { it.totalRevenueUsd },
                    profitUsd = group.sumOf { it.totalProfitUsd }
                )
            }
            .sortedByDescending { it.profitUsd }
            .take(5)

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
                    salesCount = countDistinctOrders(daySales)
                )
            }

        return ProfitSummary(
            totalRevenueUsd = revenue,
            totalCostUsd = cost,
            mlCommissionUsd = mlCommission,
            totalProfitUsd = profit,
            marginPercent = margin,
            unitsSold = units,
            salesCount = countDistinctOrders(sales),
            mlProfitUsd = mlSales.sumOf { it.totalProfitUsd },
            mlRevenueUsd = mlSales.sumOf { it.totalRevenueUsd },
            fbProfitUsd = fbSales.sumOf { it.totalProfitUsd },
            fbRevenueUsd = fbSales.sumOf { it.totalRevenueUsd },
            directProfitUsd = directSales.sumOf { it.totalProfitUsd },
            directRevenueUsd = directSales.sumOf { it.totalRevenueUsd },
            dailyBreakdown = groupedByDay,
            collectedRevenueUsd = collected,
            pendingRevenueUsd = pending,
            unpaidOrdersCount = unpaidOrders,
            expensesTotalUsd = expensesTotal,
            realNetProfitUsd = profit - expensesTotal,
            topProducts = topProducts,
            uniformMlCommissionPercent = uniformMlPct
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

        fun orderKeyFor(sale: SaleRecord): String {
            val groupId = sale.orderGroupId?.trim()?.takeIf { it.isNotEmpty() }
            if (groupId != null) return "grp:$groupId"

            val phoneKey = sale.customerPhone
                ?.let { ShareListingHelper.normalizeWhatsAppPhone(it) }
                ?.takeIf { it.isNotEmpty() }
                ?: sale.customerPhone
                    ?.filter { it.isDigit() }
                    ?.takeIf { it.length >= 7 }
            if (phoneKey != null) return "cust:${sale.dayKey}:${sale.channel}:p:$phoneKey"

            val nameKey = sale.customerName
                ?.trim()
                ?.lowercase(Locale.ROOT)
                ?.takeIf { it.isNotEmpty() }
            if (nameKey != null) return "cust:${sale.dayKey}:${sale.channel}:n:$nameKey"

            val notePhoneKey = sale.customerNote
                ?.split(" · ")
                ?.asSequence()
                ?.map { it.trim() }
                ?.filter { PHONE_SEGMENT_REGEX.matches(it) }
                ?.map { ShareListingHelper.normalizeWhatsAppPhone(it) }
                ?.firstOrNull { it.isNotEmpty() }
            if (notePhoneKey != null) return "cust:${sale.dayKey}:${sale.channel}:p:$notePhoneKey"

            return "sale:${sale.id}"
        }

        fun countDistinctOrders(sales: List<SaleRecord>): Int {
            if (sales.isEmpty()) return 0
            return sales.asSequence().map { orderKeyFor(it) }.distinct().count()
        }

        fun formatUtcMillisToDayKey(utcMillis: Long): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            return fmt.format(java.util.Date(utcMillis))
        }

        fun formatDayKeyShort(dayKey: String): String {
            val parts = dayKey.split("-")
            return if (parts.size == 3) "${parts[2]}/${parts[1]}" else dayKey
        }

        fun matchesPeriod(
            dayKey: String,
            period: SalesPeriod,
            nowMillis: Long = System.currentTimeMillis(),
            customRange: Pair<String, String>? = null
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
                SalesPeriod.LAST_MONTH -> {
                    cal.set(Calendar.DAY_OF_MONTH, 1)
                    cal.add(Calendar.MONTH, -1)
                    val lastMonthPrefix = fmt.format(cal.time).substring(0, 7)
                    dayKey.startsWith(lastMonthPrefix)
                }
                SalesPeriod.CUSTOM -> {
                    if (customRange == null) true
                    else dayKey >= customRange.first && dayKey <= customRange.second
                }
                SalesPeriod.ALL -> true
            }
        }

        fun groupPendingShipmentOrders(sales: List<SaleRecord>): List<PendingShipmentOrder> =
            groupSaleOrders(sales.filter { it.isPendingShipment })

        fun groupSaleOrders(sales: List<SaleRecord>): List<PendingShipmentOrder> {
            if (sales.isEmpty()) return emptyList()

            return sales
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
                    val pending = group.any { it.isPendingShipment }
                    val totalRev = group.sumOf { it.totalRevenueUsd }
                    val allPaid = group.all { it.isPaid }
                    val paidSum = if (allPaid) {
                        totalRev
                    } else {
                        group.sumOf { it.effectivePaidAmountUsd }.coerceIn(0.0, totalRev)
                    }
                    val pendingSum = (totalRev - paidSum).coerceAtLeast(0.0)
                    val partial = !allPaid && paidSum > 0.005 && pendingSum > 0.005
                    val order = PendingShipmentOrder(
                        orderId = orderId,
                        sales = orderedSales,
                        customerName = rawName,
                        customerPhone = rawPhone,
                        extraNote = cleanExtraNote,
                        channel = group.first().saleChannel,
                        soldAtMillis = soldAtMillis,
                        totalRevenueUsd = totalRev,
                        totalUnits = group.sumOf { it.quantity },
                        isPaid = allPaid,
                        totalProfitUsd = group.sumOf { it.totalProfitUsd },
                        isPendingShipment = pending,
                        wasShipped = !pending && group.any { it.wasShipped },
                        paidAmountUsd = paidSum,
                        pendingAmountUsd = pendingSum,
                        isPartiallyPaid = partial,
                        paymentMethod = group.firstNotNullOfOrNull { it.paymentMethod?.trim()?.takeIf(String::isNotEmpty) },
                        shippingCarrier = group.firstNotNullOfOrNull { it.shippingCarrier?.trim()?.takeIf(String::isNotEmpty) },
                        trackingNumber = group.firstNotNullOfOrNull { it.trackingNumber?.trim()?.takeIf(String::isNotEmpty) },
                        dispatchProofBase64 = group.firstNotNullOfOrNull { it.dispatchProofBase64?.trim()?.takeIf(String::isNotEmpty) },
                        commissionRate = group.firstNotNullOfOrNull { it.commissionRate },
                        bsRateType = group.firstNotNullOfOrNull { it.bsRateType?.trim()?.takeIf(String::isNotEmpty) },
                        bsRateValue = group.firstNotNullOfOrNull { it.bsRateValue?.takeIf { v -> v.isFinite() && v > 0.0 } }
                    )
                    Triple(soldAtMillis, latestDayKey, order)
                }
                .sortedWith(
                    compareByDescending<Triple<Long, String, PendingShipmentOrder>> { it.first }
                        .thenByDescending { it.second }
                )
                .map { it.third }
        }

        fun customerKeyFor(name: String?, phone: String?): String? {
            val normPhone = phone?.let { ShareListingHelper.normalizeWhatsAppPhone(it) }
                ?.takeIf { it.isNotEmpty() }
            if (normPhone != null) return "p:$normPhone"
            val normName = name?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
            return normName?.let { "n:$it" }
        }

        fun buildCustomerDirectory(
            sales: List<SaleRecord>,
            documents: List<BusinessDocumentRecord> = emptyList()
        ): List<CustomerSummary> {
            class MutableCustomer(
                val key: String,
                var name: String = "",
                var phone: String? = null,
                var address: String? = null,
                var taxId: String? = null,
                var ordersCount: Int = 0,
                var totalSpentUsd: Double = 0.0,
                var pendingBalanceUsd: Double = 0.0,
                var unpaidOrdersCount: Int = 0,
                var lastOrderAtMillis: Long = 0L,
                var documentsCount: Int = 0
            )

            val map = LinkedHashMap<String, MutableCustomer>()
            for (order in groupSaleOrders(sales)) {
                val key = customerKeyFor(order.customerName, order.customerPhone) ?: continue
                val entry = map.getOrPut(key) { MutableCustomer(key) }
                if (entry.name.isBlank() && !order.customerName.isNullOrBlank()) {
                    entry.name = order.customerName.trim()
                }
                if (entry.phone.isNullOrBlank() && !order.customerPhone.isNullOrBlank()) {
                    entry.phone = order.customerPhone.trim()
                }
                entry.ordersCount++
                entry.totalSpentUsd += order.totalRevenueUsd
                if (!order.isPaid) {
                    entry.unpaidOrdersCount++
                    entry.pendingBalanceUsd += order.pendingAmountUsd
                }
                if (order.soldAtMillis > entry.lastOrderAtMillis) {
                    entry.lastOrderAtMillis = order.soldAtMillis
                }
            }

            for (doc in documents) {
                val key = customerKeyFor(doc.customerName, doc.customerPhone) ?: continue
                val entry = map.getOrPut(key) { MutableCustomer(key) }
                if (entry.name.isBlank() && doc.customerName.isNotBlank()) {
                    entry.name = doc.customerName.trim()
                }
                if (entry.phone.isNullOrBlank() && doc.customerPhone.isNotBlank()) {
                    entry.phone = doc.customerPhone.trim()
                }
                if (entry.address.isNullOrBlank() && doc.customerAddress.isNotBlank()) {
                    entry.address = doc.customerAddress.trim()
                }
                if (entry.taxId.isNullOrBlank() && doc.customerTaxId.isNotBlank()) {
                    entry.taxId = doc.customerTaxId.trim()
                }
                entry.documentsCount++
            }

            return map.values
                .map { c ->
                    CustomerSummary(
                        key = c.key,
                        name = c.name.ifBlank { c.phone ?: "Cliente" },
                        phone = c.phone,
                        address = c.address,
                        taxId = c.taxId,
                        ordersCount = c.ordersCount,
                        totalSpentUsd = c.totalSpentUsd,
                        pendingBalanceUsd = c.pendingBalanceUsd,
                        unpaidOrdersCount = c.unpaidOrdersCount,
                        lastOrderAtMillis = c.lastOrderAtMillis,
                        documentsCount = c.documentsCount
                    )
                }
                .sortedWith(
                    compareByDescending<CustomerSummary> { it.lastOrderAtMillis }
                        .thenByDescending { it.ordersCount }
                        .thenBy { it.name.lowercase(Locale.ROOT) }
                )
        }

        fun computeStagnantProducts(
            products: List<Product>,
            allSales: List<SaleRecord>,
            nowMillis: Long = System.currentTimeMillis(),
            thresholdDays: Int = 30
        ): List<StagnantProductInfo> {
            val utcFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val caracasFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("America/Caracas")
            }
            val todayUtcMillis = utcFmt.parse(caracasFmt.format(java.util.Date(nowMillis)))?.time
                ?: nowMillis

            val lastSaleDayByProduct = HashMap<String, String>()
            for (sale in allSales) {
                if (sale.productId.isBlank() || sale.dayKey.isBlank()) continue
                val prev = lastSaleDayByProduct[sale.productId]
                if (prev == null || sale.dayKey > prev) {
                    lastSaleDayByProduct[sale.productId] = sale.dayKey
                }
            }

            val dayMs = 86_400_000L
            return products
                .asSequence()
                .filter { it.stock > 0L }
                .mapNotNull { product ->
                    val lastDayKey = lastSaleDayByProduct[product.id]
                    val daysSince: Int? = if (lastDayKey != null) {
                        val lastMs = runCatching { utcFmt.parse(lastDayKey)?.time }.getOrNull()
                        if (lastMs != null) ((todayUtcMillis - lastMs) / dayMs).toInt().coerceAtLeast(0) else null
                    } else {
                        null
                    }
                    val isStagnant = if (daysSince != null) {
                        daysSince >= thresholdDays
                    } else {
                        val createdMs = product.createdAt?.toDate()?.time
                        createdMs == null || (nowMillis - createdMs) >= thresholdDays * dayMs
                    }
                    if (!isStagnant) return@mapNotNull null
                    val unitCapital = if (product.costUsd > 0.0) product.costUsd else product.salePriceUsd
                    StagnantProductInfo(
                        product = product,
                        stock = product.stock,
                        capitalUsd = unitCapital * product.stock,
                        daysSinceLastSale = daysSince
                    )
                }
                .sortedWith(
                    compareByDescending<StagnantProductInfo> { it.capitalUsd }
                        .thenByDescending { it.stock }
                )
                .toList()
        }
    }
}
