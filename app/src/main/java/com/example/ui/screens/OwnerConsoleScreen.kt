package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DocumentInspector
import com.example.data.OrderStatus
import com.example.data.PaymentStatus
import com.example.data.PrintOrder
import com.example.data.PrintPriceCalculator
import com.example.data.ShopConfig
import com.example.ui.theme.VelEmeraldTrust
import com.example.ui.theme.VelWhatsAppGreen
import com.example.viewmodel.UiState
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerConsoleScreen(
    shopConfig: ShopConfig,
    ownerOrdersState: UiState<List<PrintOrder>>,
    onUpdateOrder: (String, OrderStatus, PaymentStatus, String, String, String, () -> Unit) -> Unit,
    onSaveShopConfig: (ShopConfig) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var managingOrder by remember { mutableStateOf<PrintOrder?>(null) }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TabRow(
            selectedTabIndex = selectedTab,
            modifier = Modifier.widthIn(max = 760.dp)
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Customer Orders") },
                modifier = Modifier.testTag("owner_tab_orders")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Rate Card & UPI") },
                modifier = Modifier.testTag("owner_tab_pricing")
            )
        }

        if (selectedTab == 0) {
            OwnerOrdersTab(
                ordersState = ownerOrdersState,
                onSelectOrder = { managingOrder = it }
            )
        } else {
            OwnerPricingTab(
                shopConfig = shopConfig,
                onSaveConfig = onSaveShopConfig
            )
        }
    }

    val activeOrder = managingOrder
    if (activeOrder != null) {
        OwnerOrderFulfillmentSheet(
            order = activeOrder,
            onDismiss = { managingOrder = null },
            onSave = { status, payStatus, courier, tracking, note ->
                onUpdateOrder(activeOrder.id, status, payStatus, courier, tracking, note) {
                    managingOrder = null
                }
            }
        )
    }
}

@Composable
private fun OwnerOrdersTab(
    ordersState: UiState<List<PrintOrder>>,
    onSelectOrder: (PrintOrder) -> Unit
) {
    when (ordersState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(ordersState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val orders = ordersState.data
            val pendingCount = orders.count { OrderStatus.fromWire(it.orderStatus) == OrderStatus.PLACED }
            val activeCount = orders.count {
                val s = OrderStatus.fromWire(it.orderStatus)
                s == OrderStatus.PRINTING || s == OrderStatus.READY || s == OrderStatus.DISPATCHED
            }
            val totalRevenue = orders
                .filter { OrderStatus.fromWire(it.orderStatus) != OrderStatus.CANCELLED }
                .sumOf { it.totalAmountPaise }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard("New", pendingCount.toString(), Modifier.weight(1f))
                        KpiMetricCard("In Progress", activeCount.toString(), Modifier.weight(1f))
                        KpiMetricCard("Order Value", PrintPriceCalculator.formatInr(totalRevenue), Modifier.weight(1.2f))
                    }
                }

                if (orders.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = "No customer print orders received yet. New orders from across Tamil Nadu will appear here in real time.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(orders, key = { it.id }) { order ->
                        val status = OrderStatus.fromWire(order.orderStatus)
                        val payStatus = PaymentStatus.fromWire(order.paymentStatus)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectOrder(order) }
                                .testTag("owner_order_card_${order.orderCode}"),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${order.orderCode} • ${order.customerName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    StatusBadge(status = status)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${order.fileName} (${order.effectivePages} pg × ${order.copies}, ${order.colorMode}, ${order.printSide}, ${order.paperSize}, ${order.bindingOption})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${order.district} - ${order.pinCode} • ${payStatus.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = PrintPriceCalculator.formatInr(order.totalAmountPaise),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (order.upiTransactionRef.isNotBlank()) {
                                    Text(
                                        text = "UPI UTR: ${order.upiTransactionRef}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VelEmeraldTrust
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OwnerOrderFulfillmentSheet(
    order: PrintOrder,
    onDismiss: () -> Unit,
    onSave: (OrderStatus, PaymentStatus, String, String, String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedStatus by remember(order.id) { mutableStateOf(OrderStatus.fromWire(order.orderStatus)) }
    var selectedPayment by remember(order.id) { mutableStateOf(PaymentStatus.fromWire(order.paymentStatus)) }
    var courierName by remember(order.id) { mutableStateOf(order.courierName) }
    var trackingNumber by remember(order.id) { mutableStateOf(order.trackingNumber) }
    var ownerNote by remember(order.id) { mutableStateOf(order.ownerNote) }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Manage ${order.orderCode}",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "${order.customerName} • +91 ${order.customerPhone}\n${order.deliveryAddress}, ${order.district} - ${order.pinCode}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        runCatching { context.startActivity(DocumentInspector.buildDialShopIntent(order.customerPhone)) }
                    },
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Call Customer")
                }
                Button(
                    onClick = {
                        val msg = "Vanakkam ${order.customerName}, update from VEL XEROX for Order ${order.orderCode}: Status is ${selectedStatus.label}."
                        runCatching {
                            context.startActivity(
                                DocumentInspector.buildWhatsAppChatIntent("91${order.customerPhone}", msg)
                            )
                        }
                    },
                    modifier = Modifier.weight(1f).height(46.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VelWhatsAppGreen)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("WhatsApp")
                }
            }

            Text("Order Status", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OrderStatus.entries.forEach { st ->
                    FilterChip(
                        selected = selectedStatus == st,
                        onClick = { selectedStatus = st },
                        label = { Text(st.label) }
                    )
                }
            }

            Text("Payment Status", style = MaterialTheme.typography.labelLarge)
            if (order.upiTransactionRef.isNotBlank()) {
                Text(
                    text = "Submitted UTR: ${order.upiTransactionRef}",
                    style = MaterialTheme.typography.bodySmall,
                    color = VelEmeraldTrust,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaymentStatus.entries.forEach { ps ->
                    FilterChip(
                        selected = selectedPayment == ps,
                        onClick = { selectedPayment = ps },
                        label = { Text(ps.label) }
                    )
                }
            }

            OutlinedTextField(
                value = courierName,
                onValueChange = { courierName = it.take(80) },
                label = { Text("Courier Partner (e.g. ST Courier / India Post / DTDC)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = trackingNumber,
                onValueChange = { trackingNumber = it.take(80) },
                label = { Text("Tracking AWB Number") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = ownerNote,
                onValueChange = { ownerNote = it.take(300) },
                label = { Text("Note to Customer") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { onSave(selectedStatus, selectedPayment, courierName, trackingNumber, ownerNote) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("owner_save_order_status_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Order Update")
            }
        }
    }
}

@Composable
private fun OwnerPricingTab(
    shopConfig: ShopConfig,
    onSaveConfig: (ShopConfig) -> Unit
) {
    var upiId by remember(shopConfig.upiId) { mutableStateOf(shopConfig.upiId) }
    var bwSingle by remember(shopConfig.bwSingleA4Paise) { mutableStateOf(PrintPriceCalculator.formatInrDecimal(shopConfig.bwSingleA4Paise)) }
    var bwDouble by remember(shopConfig.bwDoubleA4Paise) { mutableStateOf(PrintPriceCalculator.formatInrDecimal(shopConfig.bwDoubleA4Paise)) }
    var colorSingle by remember(shopConfig.colorSingleA4Paise) { mutableStateOf(PrintPriceCalculator.formatInrDecimal(shopConfig.colorSingleA4Paise)) }
    var colorDouble by remember(shopConfig.colorDoubleA4Paise) { mutableStateOf(PrintPriceCalculator.formatInrDecimal(shopConfig.colorDoubleA4Paise)) }
    var stapleFee by remember(shopConfig.stapleFeePaise) { mutableStateOf(PrintPriceCalculator.formatInrDecimal(shopConfig.stapleFeePaise)) }
    var spiralFee by remember(shopConfig.spiralFeePaise) { mutableStateOf(PrintPriceCalculator.formatInrDecimal(shopConfig.spiralFeePaise)) }
    var softBindFee by remember(shopConfig.softBindFeePaise) { mutableStateOf(PrintPriceCalculator.formatInrDecimal(shopConfig.softBindFeePaise)) }
    var hardBindFee by remember(shopConfig.hardBindFeePaise) { mutableStateOf(PrintPriceCalculator.formatInrDecimal(shopConfig.hardBindFeePaise)) }
    var laminationFee by remember(shopConfig.laminationPerPagePaise) { mutableStateOf(PrintPriceCalculator.formatInrDecimal(shopConfig.laminationPerPagePaise)) }
    var deliveryFee by remember(shopConfig.deliveryFeePaise) { mutableStateOf(PrintPriceCalculator.formatInrDecimal(shopConfig.deliveryFeePaise)) }
    var freeDeliveryMin by remember(shopConfig.freeDeliveryMinPaise) { mutableStateOf(PrintPriceCalculator.formatInrDecimal(shopConfig.freeDeliveryMinPaise)) }

    fun rupeesToPaise(input: String, fallback: Long): Long {
        val parsed = input.trim().toDoubleOrNull() ?: return fallback
        return (parsed * 100.0).roundToLong().coerceAtLeast(0L)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("UPI Payment Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = { upiId = it.take(100) },
                        label = { Text("VEL XEROX Merchant UPI ID (VPA)") },
                        placeholder = { Text("e.g. 7825878523@ybl or velxerox@okaxis") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_upi_id_input")
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("A4 Print Rates (₹ per page)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RupeeField("B&W Single", bwSingle, { bwSingle = it }, Modifier.weight(1f))
                        RupeeField("B&W Double", bwDouble, { bwDouble = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RupeeField("Colour Single", colorSingle, { colorSingle = it }, Modifier.weight(1f))
                        RupeeField("Colour Double", colorDouble, { colorDouble = it }, Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Binding, Lamination & TN Delivery (₹)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RupeeField("Stapling", stapleFee, { stapleFee = it }, Modifier.weight(1f))
                        RupeeField("Spiral Bind", spiralFee, { spiralFee = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RupeeField("Soft Bind", softBindFee, { softBindFee = it }, Modifier.weight(1f))
                        RupeeField("Hardcover", hardBindFee, { hardBindFee = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RupeeField("Lamination/sh", laminationFee, { laminationFee = it }, Modifier.weight(1f))
                        RupeeField("TN Delivery", deliveryFee, { deliveryFee = it }, Modifier.weight(1f))
                    }
                    RupeeField("Free Delivery Above", freeDeliveryMin, { freeDeliveryMin = it }, Modifier.fillMaxWidth())
                }
            }
        }

        item {
            Button(
                onClick = {
                    onSaveConfig(
                        shopConfig.copy(
                            upiId = upiId.trim(),
                            bwSingleA4Paise = rupeesToPaise(bwSingle, shopConfig.bwSingleA4Paise),
                            bwDoubleA4Paise = rupeesToPaise(bwDouble, shopConfig.bwDoubleA4Paise),
                            colorSingleA4Paise = rupeesToPaise(colorSingle, shopConfig.colorSingleA4Paise),
                            colorDoubleA4Paise = rupeesToPaise(colorDouble, shopConfig.colorDoubleA4Paise),
                            stapleFeePaise = rupeesToPaise(stapleFee, shopConfig.stapleFeePaise),
                            spiralFeePaise = rupeesToPaise(spiralFee, shopConfig.spiralFeePaise),
                            softBindFeePaise = rupeesToPaise(softBindFee, shopConfig.softBindFeePaise),
                            hardBindFeePaise = rupeesToPaise(hardBindFee, shopConfig.hardBindFeePaise),
                            laminationPerPagePaise = rupeesToPaise(laminationFee, shopConfig.laminationPerPagePaise),
                            deliveryFeePaise = rupeesToPaise(deliveryFee, shopConfig.deliveryFeePaise),
                            freeDeliveryMinPaise = rupeesToPaise(freeDeliveryMin, shopConfig.freeDeliveryMinPaise)
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("owner_publish_pricing_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Publish Live Pricing & UPI Settings")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun KpiMetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RupeeField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        prefix = { Text("₹") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier
    )
}
