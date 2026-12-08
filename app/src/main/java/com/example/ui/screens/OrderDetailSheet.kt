package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BindingOption
import com.example.data.DocumentInspector
import com.example.data.OrderStatus
import com.example.data.PaperSize
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.PrintColorMode
import com.example.data.PrintOrder
import com.example.data.PrintPriceCalculator
import com.example.data.PrintSide
import com.example.data.ShopConfig
import com.example.ui.theme.VelAmberPending
import com.example.ui.theme.VelDangerRed
import com.example.ui.theme.VelEmeraldTrust
import com.example.ui.theme.VelWhatsAppGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderDetailBottomSheet(
    order: PrintOrder,
    shopConfig: ShopConfig,
    sessionDocumentUri: Pair<String, String>?,
    isConfirmationBanner: Boolean,
    onDismiss: () -> Unit,
    onSubmitUpiUtr: (String) -> Unit,
    onCancelOrder: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var utrInput by remember(order.id, order.upiTransactionRef) { mutableStateOf(order.upiTransactionRef) }

    val status = OrderStatus.fromWire(order.orderStatus)
    val payStatus = PaymentStatus.fromWire(order.paymentStatus)
    val payMethod = PaymentMethod.fromWire(order.paymentMethod)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isConfirmationBanner) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VelEmeraldTrust.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = "Order Confirmed",
                            tint = VelEmeraldTrust,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Order Confirmed!",
                                style = MaterialTheme.typography.titleMedium,
                                color = VelEmeraldTrust,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Saved to VEL XEROX cloud backend. Use the button below to share your document file directly on WhatsApp.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = order.orderCode,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = order.fileName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(status = status)
            }

            // Order Tracking Timeline
            if (status != OrderStatus.CANCELLED) {
                val stages = listOf(
                    OrderStatus.PLACED,
                    OrderStatus.PRINTING,
                    OrderStatus.READY,
                    OrderStatus.DISPATCHED,
                    OrderStatus.DELIVERED
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "LIVE ORDER TRACKING",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        stages.forEachIndexed { idx, stage ->
                            val reached = status.stepIndex >= stage.stepIndex
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .background(
                                            color = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stage.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (reached) FontWeight.Bold else FontWeight.Normal,
                                    color = if (reached) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Courier Details if dispatched
            if (order.courierName.isNotBlank() || order.trackingNumber.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.LocalShipping,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Courier: ${order.courierName.ifBlank { "Assigned" }}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            if (order.trackingNumber.isNotBlank()) {
                                Text(
                                    text = "Tracking AWB: ${order.trackingNumber}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            if (order.ownerNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Note from ${shopConfig.ownerName}: ${order.ownerNote}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Print Spec Summary
            Surface(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("PRINT SPECIFICATIONS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    DetailLine("Mode", "${PrintColorMode.fromWire(order.colorMode).label} • ${PrintSide.fromWire(order.printSide).label}")
                    DetailLine("Paper & Pages", "${PaperSize.fromWire(order.paperSize).label} • Range: ${order.pageRangeSpec} (${order.effectivePages} pg)")
                    DetailLine("Copies & Binding", "${order.copies} copy(ies) • ${BindingOption.fromWire(order.bindingOption).label}${if (order.laminated) " + Laminated" else ""}")
                    DetailLine("Delivery To", "${order.customerName}, ${order.deliveryAddress}, ${order.district} - ${order.pinCode}")
                    DetailLine("Customer Mobile", "+91 ${order.customerPhone}")
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    DetailLine("Print + Finishing", "${PrintPriceCalculator.formatInr(order.printCostPaise)} + ${PrintPriceCalculator.formatInr(order.finishingCostPaise)}")
                    DetailLine("Delivery", PrintPriceCalculator.formatInr(order.deliveryCostPaise))
                    DetailLine("Total Payable", PrintPriceCalculator.formatInr(order.totalAmountPaise), boldValue = true)
                    DetailLine("Payment", "${payMethod.label} (${payStatus.label})")
                    if (order.upiTransactionRef.isNotBlank()) {
                        DetailLine("UPI UTR", order.upiTransactionRef)
                    }
                }
            }

            // UPI Payment / UTR submission if pending
            if (payMethod == PaymentMethod.UPI &&
                payStatus != PaymentStatus.VERIFIED &&
                status != OrderStatus.CANCELLED &&
                status != OrderStatus.DELIVERED
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = VelAmberPending.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, VelAmberPending.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Complete / Confirm UPI Payment",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (shopConfig.upiId.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            DocumentInspector.buildUpiPaymentIntent(
                                                upiId = shopConfig.upiId,
                                                payeeName = shopConfig.shopName,
                                                amountPaise = order.totalAmountPaise,
                                                orderCode = order.orderCode
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("detail_pay_upi_button")
                            ) {
                                Icon(Icons.Filled.QrCode2, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Open UPI App (${PrintPriceCalculator.formatInr(order.totalAmountPaise)})")
                            }
                        }
                        OutlinedTextField(
                            value = utrInput,
                            onValueChange = { utrInput = it.take(64) },
                            label = { Text("Enter 12-Digit UPI UTR Reference") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("detail_utr_input")
                        )
                        Button(
                            onClick = { onSubmitUpiUtr(utrInput) },
                            enabled = utrInput.trim().length >= 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("detail_save_utr_button")
                        ) {
                            Text("Submit UTR for Shop Verification")
                        }
                    }
                }
            }

            // Document Transfer & WhatsApp Actions
            if (sessionDocumentUri != null) {
                Button(
                    onClick = {
                        val summary = "VEL XEROX Order ${order.orderCode}\n" +
                            "Customer: ${order.customerName} (${order.customerPhone})\n" +
                            "Specs: ${order.colorMode}, ${order.printSide}, ${order.paperSize}, ${order.copies} copies, Range: ${order.pageRangeSpec}, Binding: ${order.bindingOption}\n" +
                            "Total: ${PrintPriceCalculator.formatInr(order.totalAmountPaise)}"
                        runCatching {
                            context.startActivity(
                                DocumentInspector.buildShareDocumentIntent(
                                    uriString = sessionDocumentUri.first,
                                    mimeType = sessionDocumentUri.second,
                                    orderCode = order.orderCode,
                                    summaryText = summary
                                )
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("share_file_to_shop_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Send Document File to Vel Xerox")
                }
            }

            Button(
                onClick = {
                    val msg = "Vanakkam VEL XEROX! Regarding Order ${order.orderCode} (${order.fileName}), " +
                        "Total ${PrintPriceCalculator.formatInr(order.totalAmountPaise)}, Delivery to ${order.district} (${order.pinCode})."
                    runCatching {
                        context.startActivity(
                            DocumentInspector.buildWhatsAppChatIntent(shopConfig.whatsappNumber, msg)
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("detail_whatsapp_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VelWhatsAppGreen)
            ) {
                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("WhatsApp VEL XEROX (${shopConfig.contactPhone})")
            }

            if (status == OrderStatus.PLACED) {
                OutlinedButton(
                    onClick = onCancelOrder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cancel_order_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, VelDangerRed),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = VelDangerRed)
                ) {
                    Icon(Icons.Filled.Cancel, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Cancel Order")
                }
            }
        }
    }
}

@Composable
fun StatusBadge(status: OrderStatus) {
    val (bg, fg) = when (status) {
        OrderStatus.PLACED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        OrderStatus.PRINTING -> VelAmberPending.copy(alpha = 0.16f) to VelAmberPending
        OrderStatus.READY -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
        OrderStatus.DISPATCHED -> MaterialTheme.colorScheme.primary to Color.White
        OrderStatus.DELIVERED -> VelEmeraldTrust.copy(alpha = 0.16f) to VelEmeraldTrust
        OrderStatus.CANCELLED -> VelDangerRed.copy(alpha = 0.14f) to VelDangerRed
    }
    Surface(shape = RoundedCornerShape(50), color = bg) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String, boldValue: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.38f)
        )
        Text(
            text = value,
            style = if (boldValue) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (boldValue) FontWeight.Bold else FontWeight.Medium,
            color = if (boldValue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.62f)
        )
    }
}
