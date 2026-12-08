package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import kotlin.random.Random

class VelXeroxRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google to continue.")
        }
        return uid
    }

    fun observeShopConfig(): Flow<ShopConfig> = flow {
        requireUserId()
        val path = "shop_config/pricing"
        emitAll(
            db.collection("shop_config").document("pricing")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            ShopConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: ShopConfig()
                    } else {
                        ShopConfig()
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser != null) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeCustomerProfile(userId: String): Flow<CustomerProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            CustomerProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeCustomerOrders(userId: String): Flow<List<PrintOrder>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session user mismatch." }
        val path = "orders"
        emitAll(
            db.collection("orders")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PrintOrder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllOrdersForOwner(): Flow<List<PrintOrder>> = flow {
        requireUserId()
        val path = "orders"
        emitAll(
            db.collection("orders")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PrintOrder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser != null) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun checkAdminMarker(userId: String): Boolean {
        return try {
            val uid = requireUserId()
            if (uid != userId) return false
            val doc = db.collection("admins").document(uid).get().await()
            doc.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun saveCustomerProfile(
        fullName: String,
        mobileNumber: String,
        deliveryAddress: String,
        district: String,
        pinCode: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim().take(80)
            val cleanPhone = mobileNumber.filter { it.isDigit() }.take(15)
            val cleanAddress = deliveryAddress.trim().take(300)
            val cleanDistrict = district.trim().take(60)
            val cleanPin = pinCode.filter { it.isDigit() }.take(6)

            require(cleanName.length >= 2) { "Enter your full name (at least 2 characters)." }
            require(PrintPriceCalculator.isValidIndianMobile(cleanPhone)) { "Enter a valid 10-digit mobile number." }
            require(cleanAddress.length >= 5) { "Enter your full delivery address." }
            require(cleanDistrict.length >= 2) { "Select a Tamil Nadu district." }
            require(PrintPriceCalculator.isValidTamilNaduPin(cleanPin)) { "Enter a valid 6-digit Tamil Nadu PIN code (600001–649999)." }

            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "fullName" to cleanName,
                        "mobileNumber" to cleanPhone,
                        "deliveryAddress" to cleanAddress,
                        "district" to cleanDistrict,
                        "pinCode" to cleanPin,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "fullName" to cleanName,
                        "mobileNumber" to cleanPhone,
                        "deliveryAddress" to cleanAddress,
                        "district" to cleanDistrict,
                        "pinCode" to cleanPin,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun placeOrder(
        docInfo: SelectedDocumentInfo,
        pageRangeSpec: String,
        effectivePages: Int,
        colorMode: PrintColorMode,
        printSide: PrintSide,
        paperSize: PaperSize,
        copies: Int,
        bindingOption: BindingOption,
        laminated: Boolean,
        specialNotes: String,
        breakdown: PriceBreakdown,
        customerName: String,
        customerPhone: String,
        deliveryAddress: String,
        district: String,
        pinCode: String,
        paymentMethod: PaymentMethod,
        upiTransactionRef: String
    ): Result<PrintOrder> {
        var path = "orders"
        return try {
            val uid = requireUserId()
            val cleanName = customerName.trim().take(80)
            val cleanPhone = customerPhone.filter { it.isDigit() }.take(15)
            val cleanAddress = deliveryAddress.trim().take(300)
            val cleanDistrict = district.trim().take(60)
            val cleanPin = pinCode.filter { it.isDigit() }.take(6)
            val cleanNotes = specialNotes.trim().take(300)
            val cleanUtr = upiTransactionRef.trim().take(64)

            require(cleanName.length >= 2) { "Customer name must be at least 2 characters." }
            require(PrintPriceCalculator.isValidIndianMobile(cleanPhone)) { "Enter a valid 10-digit mobile number." }
            require(cleanAddress.length >= 5) { "Delivery address must be at least 5 characters." }
            require(cleanDistrict in TAMIL_NADU_DISTRICTS) { "Select a valid Tamil Nadu district." }
            require(PrintPriceCalculator.isValidTamilNaduPin(cleanPin)) { "Enter a valid Tamil Nadu PIN code (600001–649999)." }
            require(docInfo.fileName.isNotBlank()) { "Please upload a document first." }
            require(docInfo.sizeBytes in 1L..DocumentInspector.MAX_FILE_SIZE_BYTES) { "Document size is invalid." }
            require(copies in 1..500) { "Copies must be between 1 and 500." }
            require(effectivePages in 1..5000) { "Effective pages must be between 1 and 5000." }

            val year = Calendar.getInstance().get(Calendar.YEAR)
            val orderCode = "VX-$year-${Random.nextInt(1000, 9999)}"
            val initialPaymentStatus = when (paymentMethod) {
                PaymentMethod.COD -> PaymentStatus.PAY_ON_DELIVERY
                PaymentMethod.UPI -> PaymentStatus.UPI_PENDING_VERIFICATION
            }

            val docRef = db.collection("orders").document()
            path = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "orderCode" to orderCode,
                "customerName" to cleanName,
                "customerPhone" to cleanPhone,
                "deliveryAddress" to cleanAddress,
                "district" to cleanDistrict,
                "pinCode" to cleanPin,
                "fileName" to docInfo.fileName.take(180),
                "fileMimeType" to docInfo.mimeType.take(120),
                "fileSizeBytes" to docInfo.sizeBytes,
                "fileSha256" to docInfo.sha256.take(64),
                "totalPagesInDoc" to docInfo.detectedPages.toLong().coerceIn(1L, 5000L),
                "pageRangeSpec" to pageRangeSpec.trim().ifBlank { "ALL" }.take(80),
                "effectivePages" to effectivePages.toLong().coerceIn(1L, 5000L),
                "colorMode" to colorMode.wireValue,
                "printSide" to printSide.wireValue,
                "paperSize" to paperSize.wireValue,
                "copies" to copies.toLong().coerceIn(1L, 500L),
                "bindingOption" to bindingOption.wireValue,
                "laminated" to laminated,
                "specialNotes" to cleanNotes,
                "printCostPaise" to breakdown.printCostPaise,
                "finishingCostPaise" to breakdown.finishingCostPaise,
                "deliveryCostPaise" to breakdown.deliveryCostPaise,
                "totalAmountPaise" to breakdown.totalAmountPaise,
                "paymentMethod" to paymentMethod.wireValue,
                "paymentStatus" to initialPaymentStatus.wireValue,
                "upiTransactionRef" to cleanUtr,
                "orderStatus" to OrderStatus.PLACED.wireValue,
                "courierName" to "",
                "trackingNumber" to "",
                "ownerNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            docRef.set(payload).await()

            // Also save customer profile for faster future checkouts (non-blocking if fails)
            saveCustomerProfile(cleanName, cleanPhone, cleanAddress, cleanDistrict, cleanPin)

            val created = PrintOrder(
                id = docRef.id,
                userId = uid,
                orderCode = orderCode,
                customerName = cleanName,
                customerPhone = cleanPhone,
                deliveryAddress = cleanAddress,
                district = cleanDistrict,
                pinCode = cleanPin,
                fileName = docInfo.fileName.take(180),
                fileMimeType = docInfo.mimeType.take(120),
                fileSizeBytes = docInfo.sizeBytes,
                fileSha256 = docInfo.sha256.take(64),
                totalPagesInDoc = docInfo.detectedPages.toLong(),
                pageRangeSpec = pageRangeSpec.trim().ifBlank { "ALL" }.take(80),
                effectivePages = effectivePages.toLong(),
                colorMode = colorMode.wireValue,
                printSide = printSide.wireValue,
                paperSize = paperSize.wireValue,
                copies = copies.toLong(),
                bindingOption = bindingOption.wireValue,
                laminated = laminated,
                specialNotes = cleanNotes,
                printCostPaise = breakdown.printCostPaise,
                finishingCostPaise = breakdown.finishingCostPaise,
                deliveryCostPaise = breakdown.deliveryCostPaise,
                totalAmountPaise = breakdown.totalAmountPaise,
                paymentMethod = paymentMethod.wireValue,
                paymentStatus = initialPaymentStatus.wireValue,
                upiTransactionRef = cleanUtr,
                orderStatus = OrderStatus.PLACED.wireValue
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitUpiReference(orderId: String, utrRef: String): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            val cleanRef = utrRef.trim().take(64)
            require(cleanRef.length >= 6) { "Enter a valid UPI UTR / Reference number (at least 6 characters)." }

            db.collection("orders").document(orderId).update(
                mapOf(
                    "upiTransactionRef" to cleanRef,
                    "paymentStatus" to PaymentStatus.UPI_PENDING_VERIFICATION.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelOrder(orderId: String): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            db.collection("orders").document(orderId).update(
                mapOf(
                    "orderStatus" to OrderStatus.CANCELLED.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerUpdateOrder(
        orderId: String,
        orderStatus: OrderStatus,
        paymentStatus: PaymentStatus,
        courierName: String,
        trackingNumber: String,
        ownerNote: String
    ): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            db.collection("orders").document(orderId).update(
                mapOf(
                    "orderStatus" to orderStatus.wireValue,
                    "paymentStatus" to paymentStatus.wireValue,
                    "courierName" to courierName.trim().take(80),
                    "trackingNumber" to trackingNumber.trim().take(80),
                    "ownerNote" to ownerNote.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun ownerSaveShopConfig(config: ShopConfig): Result<Unit> {
        val path = "shop_config/pricing"
        return try {
            requireUserId()
            val payload = mapOf(
                "shopName" to config.shopName.trim().ifBlank { DEFAULT_SHOP_NAME }.take(80),
                "ownerName" to config.ownerName.trim().ifBlank { DEFAULT_OWNER_NAME }.take(80),
                "contactPhone" to config.contactPhone.trim().ifBlank { DEFAULT_CONTACT_PHONE }.take(20),
                "whatsappNumber" to config.whatsappNumber.trim().ifBlank { DEFAULT_WHATSAPP_NUMBER }.take(20),
                "shopLocation" to config.shopLocation.trim().ifBlank { DEFAULT_LOCATION }.take(160),
                "upiId" to config.upiId.trim().take(100),
                "bwSingleA4Paise" to config.bwSingleA4Paise.coerceIn(50L, 50000L),
                "bwDoubleA4Paise" to config.bwDoubleA4Paise.coerceIn(50L, 50000L),
                "colorSingleA4Paise" to config.colorSingleA4Paise.coerceIn(100L, 100000L),
                "colorDoubleA4Paise" to config.colorDoubleA4Paise.coerceIn(100L, 100000L),
                "a3MultiplierPercent" to config.a3MultiplierPercent.coerceIn(100L, 500L),
                "legalMultiplierPercent" to config.legalMultiplierPercent.coerceIn(100L, 500L),
                "a5MultiplierPercent" to config.a5MultiplierPercent.coerceIn(50L, 300L),
                "bondMultiplierPercent" to config.bondMultiplierPercent.coerceIn(100L, 500L),
                "stapleFeePaise" to config.stapleFeePaise.coerceIn(0L, 50000L),
                "spiralFeePaise" to config.spiralFeePaise.coerceIn(0L, 100000L),
                "softBindFeePaise" to config.softBindFeePaise.coerceIn(0L, 200000L),
                "hardBindFeePaise" to config.hardBindFeePaise.coerceIn(0L, 500000L),
                "laminationPerPagePaise" to config.laminationPerPagePaise.coerceIn(0L, 50000L),
                "deliveryFeePaise" to config.deliveryFeePaise.coerceIn(0L, 100000L),
                "freeDeliveryMinPaise" to config.freeDeliveryMinPaise.coerceIn(0L, 1000000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("shop_config").document("pricing").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
