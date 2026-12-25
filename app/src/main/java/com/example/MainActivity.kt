package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.signOut
import com.example.data.local.AppPreferences
import com.example.data.local.UserPrefsState
import com.example.presentation.AccountingScreen
import com.example.presentation.AuthScreen
import com.example.presentation.BackupScreen
import com.example.presentation.BarcodeToolScreen
import com.example.presentation.CustomersScreen
import com.example.presentation.DashboardScreen
import com.example.presentation.ExpensesScreen
import com.example.presentation.InventoryScreen
import com.example.presentation.MainViewModel
import com.example.presentation.MoreScreen
import com.example.presentation.NotificationsScreen
import com.example.presentation.ProductsScreen
import com.example.presentation.PurchasesScreen
import com.example.presentation.ReportsScreen
import com.example.presentation.SalesPosScreen
import com.example.presentation.SettingsScreen
import com.example.presentation.StoreSetupScreen
import com.example.presentation.SuppliersScreen
import com.example.presentation.UdhaarScreen
import com.example.ui.theme.GeneralStoreTheme
import com.example.utils.LocaleHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private data class BottomNavTab(val route: String, val labelRes: Int, val icon: ImageVector)

private val MAIN_TABS = listOf(
    BottomNavTab("home", R.string.nav_home, Icons.Default.Dashboard),
    BottomNavTab("sales", R.string.nav_sales, Icons.Default.PointOfSale),
    BottomNavTab("products", R.string.nav_products, Icons.Default.Inventory2),
    BottomNavTab("reports", R.string.nav_reports, Icons.Default.BarChart),
    BottomNavTab("more", R.string.nav_more, Icons.Default.GridView)
)

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val preferences = AppPreferences(applicationContext)
        setContent {
            val prefs by preferences.prefsFlow.collectAsStateWithLifecycle(initialValue = UserPrefsState())
            val darkTheme = when (prefs.themeMode) {
                "DARK" -> true
                "LIGHT" -> false
                else -> isSystemInDarkTheme()
            }
            val scope = rememberCoroutineScope()
            val activity = this@MainActivity
            val localizedConfig = remember(activity, prefs.language) {
                LocaleHelper.configurationFor(activity, prefs.language)
            }
            val localizedContext = remember(activity, prefs.language) {
                LocaleHelper.wrapContext(activity, prefs.language)
            }
            val layoutDir = LocaleHelper.layoutDirectionFor(prefs.language)

            CompositionLocalProvider(
                androidx.compose.ui.platform.LocalConfiguration provides localizedConfig,
                LocalContext provides localizedContext,
                LocalLayoutDirection provides layoutDir
            ) {
                GeneralStoreTheme(darkTheme = darkTheme) {
                    AppRoot(
                        activity = activity,
                        prefs = prefs,
                        onSelectLanguage = { lang ->
                            scope.launch { preferences.setLanguage(lang) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppRoot(
    activity: android.app.Activity,
    prefs: UserPrefsState,
    onSelectLanguage: (String) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            currentLanguage = prefs.language,
            onSelectLanguage = onSelectLanguage,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            hostActivity = activity
        )
    } else {
        key(user.uid) {
            val vm: MainViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) as GeneralStoreApp
                        MainViewModel(app.repository, user.uid)
                    }
                }
            )
            AuthenticatedStoreApp(
                viewModel = vm,
                ownerFallbackName = user.displayName ?: user.email?.substringBefore("@") ?: "Owner",
                prefs = prefs
            )
        }
    }
}

@Composable
private fun AuthenticatedStoreApp(
    viewModel: MainViewModel,
    ownerFallbackName: String,
    prefs: UserPrefsState
) {
    val store by viewModel.store.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val completedSaleItems by viewModel.completedSaleItems.collectAsStateWithLifecycle()
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val movements by viewModel.stockMovements.collectAsStateWithLifecycle()
    val accountEntries by viewModel.accountEntries.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val lastSale by viewModel.lastCompletedSale.collectAsStateWithLifecycle()
    val lastSaleItems by viewModel.lastCompletedSaleItems.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    if (store == null) {
        StoreSetupScreen(
            initialOwnerName = ownerFallbackName,
            currentLanguage = prefs.language,
            onSelectLanguage = viewModel::setLanguage,
            onSave = { name, owner, country, city, currency, lang, addr, phone, tax, footer ->
                viewModel.saveStoreProfile(name, owner, country, city, currency, lang, addr, phone, tax, footer)
            }
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"
    val showBottomBar = MAIN_TABS.any { it.route == currentRoute }

    val navigateTo: (String) -> Unit = { route ->
        if (MAIN_TABS.any { it.route == route }) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route) { launchSingleTop = true }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    MAIN_TABS.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { navigateTo(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                            label = { Text(stringResource(tab.labelRes), maxLines = 1) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            NavHost(navController = navController, startDestination = "home") {
                composable("home") {
                    DashboardScreen(
                        store = store,
                        metrics = metrics,
                        products = products,
                        sales = sales,
                        customers = customers,
                        currencyCode = prefs.currency,
                        pendingSyncCount = pendingSyncCount,
                        onSyncClick = viewModel::triggerSyncNow,
                        onOpenRoute = navigateTo
                    )
                }
                composable("sales") {
                    SalesPosScreen(
                        store = store,
                        products = products,
                        sales = sales,
                        customers = customers,
                        currencyCode = prefs.currency,
                        defaultTaxPercent = store?.taxPercent ?: 0.0,
                        lastCompletedSale = lastSale,
                        lastCompletedSaleItems = lastSaleItems,
                        onDismissCompletedSale = viewModel::dismissCompletedSale,
                        onCompleteSale = viewModel::completeSale,
                        onReturnSale = viewModel::returnSale,
                        onLoadSaleItems = viewModel::loadSaleItemsForShare
                    )
                }
                composable("products") {
                    ProductsScreen(
                        userId = viewModel.currentUserId,
                        products = products,
                        currencyCode = prefs.currency,
                        onSaveProduct = viewModel::saveProduct,
                        onDeleteProduct = viewModel::deleteProduct,
                        onImportProducts = viewModel::importProductsBulk
                    )
                }
                composable("reports") {
                    ReportsScreen(
                        sales = sales,
                        completedSaleItems = completedSaleItems,
                        purchases = purchases,
                        expenses = expenses,
                        products = products,
                        currencyCode = prefs.currency
                    )
                }
                composable("more") {
                    MoreScreen(onOpenRoute = navigateTo)
                }
                composable("purchases") {
                    PurchasesScreen(
                        purchases = purchases,
                        products = products,
                        suppliers = suppliers,
                        currencyCode = prefs.currency,
                        onCompletePurchase = viewModel::completePurchase,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("inventory") {
                    InventoryScreen(
                        products = products,
                        movements = movements,
                        currencyCode = prefs.currency,
                        onAdjustStock = viewModel::adjustStock,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("customers") {
                    CustomersScreen(
                        store = store,
                        customers = customers,
                        currencyCode = prefs.currency,
                        onAddCustomer = viewModel::saveCustomer,
                        onRecordPayment = viewModel::recordCustomerPayment,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("suppliers") {
                    SuppliersScreen(
                        suppliers = suppliers,
                        currencyCode = prefs.currency,
                        onAddSupplier = viewModel::saveSupplier,
                        onRecordPayment = viewModel::recordSupplierPayment,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("udhaar") {
                    UdhaarScreen(
                        store = store,
                        customers = customers,
                        suppliers = suppliers,
                        payments = payments,
                        currencyCode = prefs.currency,
                        onCustomerPay = viewModel::recordCustomerPayment,
                        onSupplierPay = viewModel::recordSupplierPayment,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("expenses") {
                    ExpensesScreen(
                        expenses = expenses,
                        currencyCode = prefs.currency,
                        onSaveExpense = viewModel::saveExpense,
                        onDeleteExpense = viewModel::deleteExpense,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("accounting") {
                    AccountingScreen(
                        entries = accountEntries,
                        currencyCode = prefs.currency,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("barcodes") {
                    BarcodeToolScreen(onBack = { navController.popBackStack() })
                }
                composable("notifications") {
                    NotificationsScreen(products = products, onBack = { navController.popBackStack() })
                }
                composable("backup") {
                    BackupScreen(
                        prefs = prefs,
                        onCreateBackup = viewModel::createBackup,
                        onRestoreBackup = viewModel::restoreBackup,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable("settings") {
                    SettingsScreen(
                        store = store,
                        prefs = prefs,
                        onSaveStore = viewModel::saveStoreProfile,
                        onThemeChange = viewModel::setThemeMode,
                        onLanguageChange = viewModel::setLanguage,
                        onCurrencyChange = viewModel::setCurrency,
                        onAppLockChange = viewModel::setAppLock,
                        onSignOut = { signOut(credentialManager, scope) },
                        onDeleteCloudAccount = {
                            viewModel.deleteCloudAccountData {
                                signOut(credentialManager, scope)
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
