package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BindingOption
import com.example.data.CustomerProfile
import com.example.data.DocumentInspector
import com.example.data.OWNER_BOOTSTRAP_EMAIL
import com.example.data.OrderStatus
import com.example.data.PageRangeResult
import com.example.data.PaperSize
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.PriceBreakdown
import com.example.data.PrintColorMode
import com.example.data.PrintOrder
import com.example.data.PrintPriceCalculator
import com.example.data.PrintSide
import com.example.data.SelectedDocumentInfo
import com.example.data.ShopConfig
import com.example.data.VelXeroxRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class OrderDraftState(
    val document: SelectedDocumentInfo? = null,
    val totalPagesInput: String = "1",
    val pageRangeInput: String = "ALL",
    val colorMode: PrintColorMode = PrintColorMode.BW,
    val printSide: PrintSide = PrintSide.SINGLE,
    val paperSize: PaperSize = PaperSize.A4,
    val copies: Int = 1,
    val bindingOption: BindingOption = BindingOption.NONE,
    val laminated: Boolean = false,
    val specialNotes: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val deliveryAddress: String = "",
    val district: String = "Chennai",
    val pinCode: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.UPI,
    val upiTransactionRef: String = "",
    val isInspectingFile: Boolean = false,
    val isSubmitting: Boolean = false,
    val fileError: String? = null,
    val formError: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class VelXeroxViewModel(
    private val repository: VelXeroxRepository,
    val currentUserId: String,
    val userEmail: String?,
    val isEmailVerified: Boolean,
    val userDisplayName: String?
) : ViewModel() {

    private val _isOwnerAdmin = MutableStateFlow(
        userEmail.equals(OWNER_BOOTSTRAP_EMAIL, ignoreCase = true) && isEmailVerified
    )
    val isOwnerAdmin: StateFlow<Boolean> = _isOwnerAdmin.asStateFlow()

    val shopConfig: StateFlow<ShopConfig> = repository.observeShopConfig()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Falling back to default ShopConfig", firestoreError ?: error)
            emit(ShopConfig())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = ShopConfig()
        )

    val customerOrdersState: StateFlow<UiState<List<PrintOrder>>> = repository
        .observeCustomerOrders(currentUserId)
        .map<List<PrintOrder>, UiState<List<PrintOrder>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing customer orders", root)
            emit(UiState.Error(root.message ?: "Unable to load your orders."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val ownerOrdersState: StateFlow<UiState<List<PrintOrder>>> = _isOwnerAdmin
        .flatMapLatest { isAdmin ->
            if (!isAdmin) {
                flowOf<UiState<List<PrintOrder>>>(UiState.Success(emptyList()))
            } else {
                repository.observeAllOrdersForOwner()
                    .map<List<PrintOrder>, UiState<List<PrintOrder>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        Log.w(TAG, "Error observing owner orders", root)
                        emit(UiState.Error(root.message ?: "Unable to load shop orders."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    private val _savedProfile = MutableStateFlow<CustomerProfile?>(null)
    val savedProfile: StateFlow<CustomerProfile?> = _savedProfile.asStateFlow()

    private val _draft = MutableStateFlow(
        OrderDraftState(customerName = userDisplayName.orEmpty())
    )
    val draft: StateFlow<OrderDraftState> = _draft.asStateFlow()

    private val _lastConfirmedOrder = MutableStateFlow<PrintOrder?>(null)
    val lastConfirmedOrder: StateFlow<PrintOrder?> = _lastConfirmedOrder.asStateFlow()

    private val _lastDocumentUriByOrderId = MutableStateFlow<Map<String, Pair<String, String>>>(emptyMap())
    val lastDocumentUriByOrderId: StateFlow<Map<String, Pair<String, String>>> = _lastDocumentUriByOrderId.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    val pageRangeResult: StateFlow<PageRangeResult> = _draft
        .map { state ->
            val total = state.totalPagesInput.toIntOrNull()?.coerceIn(1, 5000)
                ?: state.document?.detectedPages
                ?: 1
            PrintPriceCalculator.parsePageRange(state.pageRangeInput, total)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = PageRangeResult(true, 1, "ALL")
        )

    val livePriceBreakdown: StateFlow<PriceBreakdown> = combine(
        shopConfig,
        _draft,
        pageRangeResult
    ) { config, draftState, range ->
        val pages = if (range.valid) range.pageCount else 1
        PrintPriceCalculator.calculate(
            config = config,
            effectivePages = pages,
            colorMode = draftState.colorMode,
            printSide = draftState.printSide,
            paperSize = draftState.paperSize,
            copies = draftState.copies,
            bindingOption = draftState.bindingOption,
            laminated = draftState.laminated
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = PrintPriceCalculator.calculate(
            ShopConfig(), 1, PrintColorMode.BW, PrintSide.SINGLE, PaperSize.A4, 1, BindingOption.NONE, false
        )
    )

    init {
        viewModelScope.launch {
            if (!_isOwnerAdmin.value) {
                val hasMarker = repository.checkAdminMarker(currentUserId)
                if (hasMarker) {
                    _isOwnerAdmin.value = true
                }
            }
        }
        viewModelScope.launch {
            repository.observeCustomerProfile(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Profile observe skipped", firestoreError ?: error)
                }
                .collect { profile ->
                    _savedProfile.value = profile
                    if (profile != null) {
                        _draft.update { cur ->
                            cur.copy(
                                customerName = cur.customerName.ifBlank { profile.fullName },
                                customerPhone = cur.customerPhone.ifBlank { profile.mobileNumber },
                                deliveryAddress = cur.deliveryAddress.ifBlank { profile.deliveryAddress },
                                district = if (cur.deliveryAddress.isBlank()) profile.district else cur.district,
                                pinCode = cur.pinCode.ifBlank { profile.pinCode }
                            )
                        }
                    }
                }
        }
    }

    fun inspectSelectedDocument(context: Context, uri: Uri) {
        viewModelScope.launch {
            _draft.update { it.copy(isInspectingFile = true, fileError = null, formError = null) }
            val result = DocumentInspector.inspectUri(context, uri)
            result.fold(
                onSuccess = { info ->
                    _draft.update {
                        it.copy(
                            document = info,
                            totalPagesInput = info.detectedPages.toString(),
                            pageRangeInput = "ALL",
                            isInspectingFile = false,
                            fileError = null
                        )
                    }
                },
                onFailure = { err ->
                    _draft.update {
                        it.copy(
                            isInspectingFile = false,
                            fileError = err.message ?: "Unable to read document."
                        )
                    }
                }
            )
        }
    }

    fun clearSelectedDocument() {
        _draft.update { it.copy(document = null, totalPagesInput = "1", pageRangeInput = "ALL", fileError = null) }
    }

    fun updateTotalPages(value: String) {
        val digits = value.filter { it.isDigit() }.take(4)
        _draft.update { it.copy(totalPagesInput = digits, formError = null) }
    }

    fun updatePageRange(value: String) {
        _draft.update { it.copy(pageRangeInput = value.take(80), formError = null) }
    }

    fun updateColorMode(mode: PrintColorMode) {
        _draft.update { it.copy(colorMode = mode) }
    }

    fun updatePrintSide(side: PrintSide) {
        _draft.update { it.copy(printSide = side) }
    }

    fun updatePaperSize(size: PaperSize) {
        _draft.update { it.copy(paperSize = size) }
    }

    fun updateCopies(copies: Int) {
        _draft.update { it.copy(copies = copies.coerceIn(1, 500)) }
    }

    fun updateBinding(option: BindingOption) {
        _draft.update { it.copy(bindingOption = option) }
    }

    fun updateLaminated(enabled: Boolean) {
        _draft.update { it.copy(laminated = enabled) }
    }

    fun applyQuickPreset(
        colorMode: PrintColorMode,
        printSide: PrintSide,
        paperSize: PaperSize,
        bindingOption: BindingOption,
        laminated: Boolean
    ) {
        _draft.update {
            it.copy(
                colorMode = colorMode,
                printSide = printSide,
                paperSize = paperSize,
                bindingOption = bindingOption,
                laminated = laminated,
                formError = null
            )
        }
    }

    fun updateSpecialNotes(notes: String) {
        _draft.update { it.copy(specialNotes = notes.take(300)) }
    }

    fun updateCustomerName(name: String) {
        _draft.update { it.copy(customerName = name.take(80), formError = null) }
    }

    fun updateCustomerPhone(phone: String) {
        _draft.update { it.copy(customerPhone = phone.filter { c -> c.isDigit() }.take(10), formError = null) }
    }

    fun updateDeliveryAddress(address: String) {
        _draft.update { it.copy(deliveryAddress = address.take(300), formError = null) }
    }

    fun updateDistrict(district: String) {
        _draft.update { it.copy(district = district, formError = null) }
    }

    fun updatePinCode(pin: String) {
        _draft.update { it.copy(pinCode = pin.filter { c -> c.isDigit() }.take(6), formError = null) }
    }

    fun updatePaymentMethod(method: PaymentMethod) {
        _draft.update { it.copy(paymentMethod = method, formError = null) }
    }

    fun updateUpiRef(ref: String) {
        _draft.update { it.copy(upiTransactionRef = ref.take(64), formError = null) }
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun dismissConfirmation() {
        _lastConfirmedOrder.value = null
    }

    fun submitOrder(onSuccess: (PrintOrder) -> Unit) {
        val state = _draft.value
        val doc = state.document
        if (doc == null) {
            _draft.update { it.copy(formError = "Please upload a PDF, JPG, PNG, or Word document first.") }
            return
        }
        val range = pageRangeResult.value
        if (!range.valid) {
            _draft.update { it.copy(formError = range.errorMessage ?: "Invalid page range.") }
            return
        }
        if (state.customerName.trim().length < 2) {
            _draft.update { it.copy(formError = "Please enter the recipient's full name.") }
            return
        }
        if (!PrintPriceCalculator.isValidIndianMobile(state.customerPhone)) {
            _draft.update { it.copy(formError = "Enter a valid 10-digit Indian mobile number.") }
            return
        }
        if (state.deliveryAddress.trim().length < 5) {
            _draft.update { it.copy(formError = "Enter complete delivery street / door address.") }
            return
        }
        if (!PrintPriceCalculator.isValidTamilNaduPin(state.pinCode)) {
            _draft.update { it.copy(formError = "Enter a valid 6-digit Tamil Nadu PIN code (starts with 60–64).") }
            return
        }

        val totalPages = state.totalPagesInput.toIntOrNull()?.coerceIn(1, 5000) ?: doc.detectedPages
        val updatedDoc = doc.copy(detectedPages = totalPages)
        val breakdown = livePriceBreakdown.value

        viewModelScope.launch {
            _draft.update { it.copy(isSubmitting = true, formError = null) }
            val result = repository.placeOrder(
                docInfo = updatedDoc,
                pageRangeSpec = range.normalizedSpec,
                effectivePages = range.pageCount,
                colorMode = state.colorMode,
                printSide = state.printSide,
                paperSize = state.paperSize,
                copies = state.copies,
                bindingOption = state.bindingOption,
                laminated = state.laminated,
                specialNotes = state.specialNotes,
                breakdown = breakdown,
                customerName = state.customerName,
                customerPhone = state.customerPhone,
                deliveryAddress = state.deliveryAddress,
                district = state.district,
                pinCode = state.pinCode,
                paymentMethod = state.paymentMethod,
                upiTransactionRef = state.upiTransactionRef
            )
            result.fold(
                onSuccess = { order ->
                    _lastConfirmedOrder.value = order
                    _lastDocumentUriByOrderId.update { map ->
                        map + (order.id to (doc.uriString to doc.mimeType))
                    }
                    _draft.update {
                        it.copy(
                            document = null,
                            totalPagesInput = "1",
                            pageRangeInput = "ALL",
                            copies = 1,
                            bindingOption = BindingOption.NONE,
                            laminated = false,
                            specialNotes = "",
                            upiTransactionRef = "",
                            isSubmitting = false,
                            formError = null
                        )
                    }
                    onSuccess(order)
                },
                onFailure = { err ->
                    _draft.update {
                        it.copy(
                            isSubmitting = false,
                            formError = err.message ?: "Failed to place order. Please check your connection."
                        )
                    }
                }
            )
        }
    }

    fun submitUpiUtrForOrder(orderId: String, utr: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.submitUpiReference(orderId, utr)
            result.fold(
                onSuccess = {
                    _bannerMessage.value = "UPI UTR reference saved. Vel Xerox will verify your payment shortly."
                    onDone()
                },
                onFailure = { err ->
                    _bannerMessage.value = err.message ?: "Could not save UPI reference."
                }
            )
        }
    }

    fun cancelCustomerOrder(orderId: String) {
        viewModelScope.launch {
            val result = repository.cancelOrder(orderId)
            result.fold(
                onSuccess = { _bannerMessage.value = "Order cancelled." },
                onFailure = { err -> _bannerMessage.value = err.message ?: "Could not cancel order." }
            )
        }
    }

    fun ownerUpdateOrder(
        orderId: String,
        orderStatus: OrderStatus,
        paymentStatus: PaymentStatus,
        courierName: String,
        trackingNumber: String,
        ownerNote: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.ownerUpdateOrder(
                orderId, orderStatus, paymentStatus, courierName, trackingNumber, ownerNote
            )
            result.fold(
                onSuccess = {
                    _bannerMessage.value = "Order status updated."
                    onDone()
                },
                onFailure = { err -> _bannerMessage.value = err.message ?: "Failed to update order." }
            )
        }
    }

    fun ownerSaveShopConfig(config: ShopConfig) {
        viewModelScope.launch {
            val result = repository.ownerSaveShopConfig(config)
            result.fold(
                onSuccess = { _bannerMessage.value = "Shop pricing and UPI settings published live." },
                onFailure = { err -> _bannerMessage.value = err.message ?: "Failed to save pricing." }
            )
        }
    }

    private companion object {
        const val TAG = "VelXeroxVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
