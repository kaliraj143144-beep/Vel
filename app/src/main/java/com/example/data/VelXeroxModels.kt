package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val OWNER_BOOTSTRAP_EMAIL = "kaliraj143144@gmail.com"
const val DEFAULT_SHOP_NAME = "VEL XEROX"
const val DEFAULT_OWNER_NAME = "KALIRAJ"
const val DEFAULT_CONTACT_PHONE = "7825878523"
const val DEFAULT_WHATSAPP_NUMBER = "917825878523"
const val DEFAULT_LOCATION = "Tamil Nadu, India"

val TAMIL_NADU_DISTRICTS: List<String> = listOf(
    "Ariyalur",
    "Chengalpattu",
    "Chennai",
    "Coimbatore",
    "Cuddalore",
    "Dharmapuri",
    "Dindigul",
    "Erode",
    "Kallakurichi",
    "Kanchipuram",
    "Kanniyakumari",
    "Karur",
    "Krishnagiri",
    "Madurai",
    "Mayiladuthurai",
    "Nagapattinam",
    "Namakkal",
    "Nilgiris",
    "Perambalur",
    "Pudukkottai",
    "Ramanathapuram",
    "Ranipet",
    "Salem",
    "Sivaganga",
    "Tenkasi",
    "Thanjavur",
    "Theni",
    "Thoothukudi",
    "Tiruchirappalli",
    "Tirunelveli",
    "Tirupathur",
    "Tiruppur",
    "Tiruvallur",
    "Tiruvannamalai",
    "Tiruvarur",
    "Vellore",
    "Viluppuram",
    "Virudhunagar"
)

enum class PrintColorMode(val wireValue: String, val label: String, val shortLabel: String) {
    BW("BW", "Black & White", "B&W"),
    COLOR("COLOR", "Full Colour", "Colour");

    companion object {
        fun fromWire(raw: String): PrintColorMode =
            entries.firstOrNull { it.wireValue == raw } ?: BW
    }
}

enum class PrintSide(val wireValue: String, val label: String, val shortLabel: String) {
    SINGLE("SINGLE", "Single-Sided (1 Side)", "Single"),
    DOUBLE("DOUBLE", "Double-Sided (Front & Back)", "Double");

    companion object {
        fun fromWire(raw: String): PrintSide =
            entries.firstOrNull { it.wireValue == raw } ?: SINGLE
    }
}

enum class PaperSize(val wireValue: String, val label: String, val subtitle: String) {
    A4("A4", "A4 Standard", "210 × 297 mm • 75 GSM"),
    A3("A3", "A3 Large", "297 × 420 mm • Drawings/Charts"),
    LEGAL("LEGAL", "Legal / Foolscap", "216 × 356 mm • Agreements"),
    A5("A5", "A5 Booklet", "148 × 210 mm • Compact Notes"),
    BOND("BOND", "Executive Bond", "100 GSM • Certificates/Resumes");

    companion object {
        fun fromWire(raw: String): PaperSize =
            entries.firstOrNull { it.wireValue == raw } ?: A4
    }
}

enum class BindingOption(val wireValue: String, val label: String, val description: String) {
    NONE("NONE", "Loose Sheets", "No binding, neatly stacked"),
    STAPLE("STAPLE", "Corner Stapling", "Heavy-duty staple per copy"),
    SPIRAL("SPIRAL", "Spiral Binding", "Clear PVC cover + coil"),
    SOFT_BIND("SOFT_BIND", "Soft / Thermal Bind", "Glue-bound book finish"),
    HARD_BIND("HARD_BIND", "Hardcover / Thesis", "Gold-foil project binding");

    companion object {
        fun fromWire(raw: String): BindingOption =
            entries.firstOrNull { it.wireValue == raw } ?: NONE
    }
}

enum class PaymentMethod(val wireValue: String, val label: String) {
    UPI("UPI", "UPI App (GPay / PhonePe / Paytm)"),
    COD("COD", "Pay on Delivery (Cash / UPI at door)");

    companion object {
        fun fromWire(raw: String): PaymentMethod =
            entries.firstOrNull { it.wireValue == raw } ?: COD
    }
}

enum class PaymentStatus(val wireValue: String, val label: String) {
    PAY_ON_DELIVERY("PAY_ON_DELIVERY", "Pay on Delivery"),
    UPI_PENDING_VERIFICATION("UPI_PENDING_VERIFICATION", "UPI Verification Pending"),
    VERIFIED("VERIFIED", "Payment Verified"),
    FAILED("FAILED", "Payment Issue");

    companion object {
        fun fromWire(raw: String): PaymentStatus =
            entries.firstOrNull { it.wireValue == raw } ?: PAY_ON_DELIVERY
    }
}

enum class OrderStatus(val wireValue: String, val label: String, val stepIndex: Int) {
    PLACED("PLACED", "Order Placed", 0),
    PRINTING("PRINTING", "Printing in Progress", 1),
    READY("READY", "Bound & Packed", 2),
    DISPATCHED("DISPATCHED", "Out for TN Delivery", 3),
    DELIVERED("DELIVERED", "Delivered", 4),
    CANCELLED("CANCELLED", "Cancelled", -1);

    companion object {
        fun fromWire(raw: String): OrderStatus =
            entries.firstOrNull { it.wireValue == raw } ?: PLACED
    }
}

@Keep
@IgnoreExtraProperties
data class ShopConfig(
    @DocumentId val id: String = "pricing",
    val shopName: String = DEFAULT_SHOP_NAME,
    val ownerName: String = DEFAULT_OWNER_NAME,
    val contactPhone: String = DEFAULT_CONTACT_PHONE,
    val whatsappNumber: String = DEFAULT_WHATSAPP_NUMBER,
    val shopLocation: String = DEFAULT_LOCATION,
    val upiId: String = "",
    val bwSingleA4Paise: Long = 200L,      // Rs. 2.00 / page
    val bwDoubleA4Paise: Long = 150L,      // Rs. 1.50 / page (Rs. 3.00 / sheet)
    val colorSingleA4Paise: Long = 1000L,  // Rs. 10.00 / page
    val colorDoubleA4Paise: Long = 900L,   // Rs. 9.00 / page
    val a3MultiplierPercent: Long = 200L,
    val legalMultiplierPercent: Long = 125L,
    val a5MultiplierPercent: Long = 80L,
    val bondMultiplierPercent: Long = 150L,
    val stapleFeePaise: Long = 1000L,      // Rs. 10
    val spiralFeePaise: Long = 4000L,      // Rs. 40
    val softBindFeePaise: Long = 8000L,    // Rs. 80
    val hardBindFeePaise: Long = 20000L,   // Rs. 200
    val laminationPerPagePaise: Long = 2500L, // Rs. 25 / sheet
    val deliveryFeePaise: Long = 5000L,    // Rs. 50 TN courier
    val freeDeliveryMinPaise: Long = 50000L, // Free above Rs. 500
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val mobileNumber: String = "",
    val deliveryAddress: String = "",
    val district: String = "Chennai",
    val pinCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrintOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderCode: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val deliveryAddress: String = "",
    val district: String = "",
    val pinCode: String = "",
    val fileName: String = "",
    val fileMimeType: String = "",
    val fileSizeBytes: Long = 0L,
    val fileSha256: String = "",
    val totalPagesInDoc: Long = 1L,
    val pageRangeSpec: String = "ALL",
    val effectivePages: Long = 1L,
    val colorMode: String = "BW",
    val printSide: String = "SINGLE",
    val paperSize: String = "A4",
    val copies: Long = 1L,
    val bindingOption: String = "NONE",
    val laminated: Boolean = false,
    val specialNotes: String = "",
    val printCostPaise: Long = 0L,
    val finishingCostPaise: Long = 0L,
    val deliveryCostPaise: Long = 0L,
    val totalAmountPaise: Long = 0L,
    val paymentMethod: String = "COD",
    val paymentStatus: String = "PAY_ON_DELIVERY",
    val upiTransactionRef: String = "",
    val orderStatus: String = "PLACED",
    val courierName: String = "",
    val trackingNumber: String = "",
    val ownerNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SelectedDocumentInfo(
    val uriString: String,
    val localCachedPath: String? = null,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sha256: String,
    val detectedPages: Int,
    val pagesAutoDetected: Boolean
)
