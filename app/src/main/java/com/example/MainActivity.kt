package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.DocumentInspector
import com.example.data.PrintOrder
import com.example.data.VelXeroxRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OrderDetailBottomSheet
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.OwnerConsoleScreen
import com.example.ui.screens.PrintOrderScreen
import com.example.ui.theme.VelWhatsAppGreen
import com.example.ui.theme.VelXeroxTheme
import com.example.viewmodel.UiState
import com.example.viewmodel.VelXeroxViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VelXeroxTheme {
                VelXeroxRoot()
            }
        }
    }
}

private enum class AppDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    ORDER("order", "Order Print", Icons.Filled.Print, Icons.Outlined.Print),
    ORDERS("orders", "Track Orders", Icons.Filled.LocalShipping, Icons.Outlined.LocalShipping),
    OWNER("owner", "Owner", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
}

@Composable
private fun VelXeroxRoot() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { /* AuthStateListener updates currentUser reactively */ })
    } else {
        key(user.uid) {
            AuthenticatedVelXeroxShell(user = user)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedVelXeroxShell(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: VelXeroxViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                VelXeroxViewModel(
                    repository = VelXeroxRepository(db),
                    currentUserId = user.uid,
                    userEmail = user.email,
                    isEmailVerified = user.isEmailVerified,
                    userDisplayName = user.displayName
                )
            }
        }
    )

    val shopConfig by viewModel.shopConfig.collectAsStateWithLifecycle()
    val isOwnerAdmin by viewModel.isOwnerAdmin.collectAsStateWithLifecycle()
    val customerOrdersState by viewModel.customerOrdersState.collectAsStateWithLifecycle()
    val ownerOrdersState by viewModel.ownerOrdersState.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val pageRangeResult by viewModel.pageRangeResult.collectAsStateWithLifecycle()
    val priceBreakdown by viewModel.livePriceBreakdown.collectAsStateWithLifecycle()
    val lastConfirmedOrder by viewModel.lastConfirmedOrder.collectAsStateWithLifecycle()
    val sessionDocs by viewModel.lastDocumentUriByOrderId.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()

    var currentDestination by remember { mutableStateOf(AppDestination.ORDER) }
    var selectedOrderForDetail by remember { mutableStateOf<PrintOrder?>(null) }

    val destinations = remember(isOwnerAdmin) {
        if (isOwnerAdmin) {
            listOf(AppDestination.ORDER, AppDestination.HOME, AppDestination.ORDERS, AppDestination.OWNER)
        } else {
            listOf(AppDestination.ORDER, AppDestination.HOME, AppDestination.ORDERS)
        }
    }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    // BackHandler returns secondary tabs cleanly to the Order page
    BackHandler(enabled = currentDestination != AppDestination.ORDER) {
        currentDestination = AppDestination.ORDER
    }

    val recentOrders = (customerOrdersState as? UiState.Success)?.data.orEmpty()

    // Keep open detail sheet synced with live Firestore updates
    val liveDetailOrder = remember(selectedOrderForDetail, recentOrders, lastConfirmedOrder) {
        val target = selectedOrderForDetail ?: lastConfirmedOrder
        if (target == null) null
        else recentOrders.firstOrNull { it.id == target.id } ?: target
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_vel_xerox_logo),
                                contentDescription = "Vel Xerox Logo",
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Fit
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = when (currentDestination) {
                                    AppDestination.HOME -> shopConfig.shopName
                                    AppDestination.ORDER -> "Order Print"
                                    AppDestination.ORDERS -> "Track & History"
                                    AppDestination.OWNER -> "Owner Console"
                                },
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        DocumentInspector.buildWhatsAppChatIntent(
                                            shopConfig.whatsappNumber,
                                            "Vanakkam VEL XEROX! I have a question about my print order."
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.testTag("topbar_whatsapp_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = "WhatsApp Customer Support",
                                tint = VelWhatsAppGreen
                            )
                        }
                        IconButton(
                            onClick = { signOutUser(credentialManager, scope) },
                            modifier = Modifier.testTag("topbar_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign Out"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        destinations.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Soft natural landscape background photograph with clean readability veil
                Image(
                    painter = painterResource(id = R.drawable.img_natural_sky_bg_1796752570200),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.80f))
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            destinations.forEach { dest ->
                                val selected = currentDestination == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentDestination = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("rail_${dest.route}")
                                )
                            }
                        }
                    }

                    when (currentDestination) {
                        AppDestination.HOME -> HomeScreen(
                            shopConfig = shopConfig,
                            recentOrders = recentOrders,
                            onStartOrder = { currentDestination = AppDestination.ORDER },
                            onViewOrders = { currentDestination = AppDestination.ORDERS },
                            onOpenOrderDetail = { selectedOrderForDetail = it }
                        )
                        AppDestination.ORDER -> PrintOrderScreen(
                            viewModel = viewModel,
                            shopConfig = shopConfig,
                            draft = draft,
                            pageRangeResult = pageRangeResult,
                            priceBreakdown = priceBreakdown,
                            onOrderPlaced = { currentDestination = AppDestination.ORDERS }
                        )
                        AppDestination.ORDERS -> OrdersScreen(
                            ordersState = customerOrdersState,
                            onOrderClick = { selectedOrderForDetail = it },
                            onCreateNewOrder = { currentDestination = AppDestination.ORDER }
                        )
                        AppDestination.OWNER -> OwnerConsoleScreen(
                            shopConfig = shopConfig,
                            ownerOrdersState = ownerOrdersState,
                            onUpdateOrder = viewModel::ownerUpdateOrder,
                            onSaveShopConfig = viewModel::ownerSaveShopConfig
                        )
                    }
                }
            }
        }
    }

    if (liveDetailOrder != null) {
        val isConfirmation = lastConfirmedOrder?.id == liveDetailOrder.id && selectedOrderForDetail == null
        OrderDetailBottomSheet(
            order = liveDetailOrder,
            shopConfig = shopConfig,
            sessionDocumentUri = sessionDocs[liveDetailOrder.id],
            isConfirmationBanner = isConfirmation,
            onDismiss = {
                selectedOrderForDetail = null
                viewModel.dismissConfirmation()
            },
            onSubmitUpiUtr = { utr ->
                viewModel.submitUpiUtrForOrder(liveDetailOrder.id, utr)
            },
            onCancelOrder = {
                viewModel.cancelCustomerOrder(liveDetailOrder.id)
                selectedOrderForDetail = null
                viewModel.dismissConfirmation()
            }
        )
    }
}
