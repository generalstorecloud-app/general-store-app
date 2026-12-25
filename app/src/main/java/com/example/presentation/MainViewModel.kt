package com.example.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AccountEntryEntity
import com.example.data.local.CustomOptionEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.ProductEntity
import com.example.data.local.PurchaseEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SaleItemEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.StoreEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.UserPrefsState
import com.example.data.repository.CartLine
import com.example.data.repository.PurchaseCartLine
import com.example.data.repository.StoreRepository
import com.example.utils.CurrencyUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class DashboardMetrics(
    val todaySales: Double = 0.0,
    val todayPurchases: Double = 0.0,
    val todayExpenses: Double = 0.0,
    val todayProfit: Double = 0.0,
    val totalStockValue: Double = 0.0,
    val totalCustomers: Int = 0,
    val totalSuppliers: Int = 0,
    val customerOutstanding: Double = 0.0,
    val supplierOutstanding: Double = 0.0,
    val lowStockCount: Int = 0,
    val expiringCount: Int = 0,
    val cashInHand: Double = 0.0,
    val totalTransactions: Int = 0
)

class MainViewModel(
    val repository: StoreRepository,
    val currentUserId: String
) : ViewModel() {

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _lastCompletedSale = MutableStateFlow<SaleEntity?>(null)
    val lastCompletedSale: StateFlow<SaleEntity?> = _lastCompletedSale.asStateFlow()

    private val _lastCompletedSaleItems = MutableStateFlow<List<SaleItemEntity>>(emptyList())
    val lastCompletedSaleItems: StateFlow<List<SaleItemEntity>> = _lastCompletedSaleItems.asStateFlow()

    val prefs: StateFlow<UserPrefsState> = repository.preferences.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPrefsState())

    val store: StateFlow<StoreEntity?> = repository.observeStore(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val products: StateFlow<List<ProductEntity>> = repository.observeProducts(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sales: StateFlow<List<SaleEntity>> = repository.observeSales(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val completedSaleItems: StateFlow<List<SaleItemEntity>> = repository.observeCompletedSaleItems(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val purchases: StateFlow<List<PurchaseEntity>> = repository.observePurchases(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customers: StateFlow<List<CustomerEntity>> = repository.observeCustomers(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val suppliers: StateFlow<List<SupplierEntity>> = repository.observeSuppliers(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = repository.observeExpenses(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val payments: StateFlow<List<PaymentEntity>> = repository.observePayments(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stockMovements: StateFlow<List<StockMovementEntity>> = repository.observeStockMovements(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val accountEntries: StateFlow<List<AccountEntryEntity>> = repository.observeAccountEntries(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingSyncCount: StateFlow<Int> = repository.observePendingSyncCount(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val customOptions: StateFlow<List<CustomOptionEntity>> = repository.observeCustomOptions(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @Suppress("UNCHECKED_CAST")
    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        listOf(products, sales, purchases, expenses, customers, suppliers, accountEntries)
    ) { arr ->
        val prodList = arr[0] as List<ProductEntity>
        val saleList = arr[1] as List<SaleEntity>
        val purList = arr[2] as List<PurchaseEntity>
        val expList = arr[3] as List<ExpenseEntity>
        val custList = arr[4] as List<CustomerEntity>
        val supList = arr[5] as List<SupplierEntity>
        val acctList = arr[6] as List<AccountEntryEntity>

        val todayStart = CurrencyUtils.startOfTodayMillis()
        val todaySalesList = saleList.filter { it.status == "COMPLETED" && it.createdAt >= todayStart }
        val todayPurList = purList.filter { it.status == "COMPLETED" && it.createdAt >= todayStart }
        val todayExpList = expList.filter { it.createdAt >= todayStart }

        val tSales = CurrencyUtils.roundMoney(todaySalesList.sumOf { it.grandTotal })
        val tPur = CurrencyUtils.roundMoney(todayPurList.sumOf { it.totalAmount })
        val tExp = CurrencyUtils.roundMoney(todayExpList.sumOf { it.amount })
        val tGross = CurrencyUtils.roundMoney(todaySalesList.sumOf { it.grossProfit })
        val tNet = CurrencyUtils.roundMoney(tGross - tExp)

        val stockVal = CurrencyUtils.roundMoney(prodList.sumOf { it.currentStock * it.purchasePrice })
        val lowStock = prodList.count { it.currentStock <= it.minStock }
        val expiring = prodList.count { CurrencyUtils.isExpiringWithinDays(it.expiryDate, 30) }
        val custOut = CurrencyUtils.roundMoney(custList.sumOf { it.outstandingBalance })
        val supOut = CurrencyUtils.roundMoney(supList.sumOf { it.remainingPayable })

        val cashIn = acctList.filter { it.accountType == "CASH" && it.entryType == "DEBIT" }.sumOf { it.amount }
        val cashOut = acctList.filter { it.accountType == "CASH" && it.entryType == "CREDIT" }.sumOf { it.amount }

        DashboardMetrics(
            todaySales = tSales,
            todayPurchases = tPur,
            todayExpenses = tExp,
            todayProfit = tNet,
            totalStockValue = stockVal,
            totalCustomers = custList.size,
            totalSuppliers = supList.size,
            customerOutstanding = custOut,
            supplierOutstanding = supOut,
            lowStockCount = lowStock,
            expiringCount = expiring,
            cashInHand = CurrencyUtils.roundMoney(cashIn - cashOut),
            totalTransactions = saleList.size + purList.size + expList.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardMetrics())

    init {
        viewModelScope.launch {
            repository.hydrateStoreFromCloudIfMissing(currentUserId)
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    fun dismissCompletedSale() {
        _lastCompletedSale.value = null
        _lastCompletedSaleItems.value = emptyList()
    }

    fun triggerSyncNow() {
        repository.triggerBackgroundSync()
        _message.value = "Cloud sync triggered"
    }

    fun saveStoreProfile(
        storeName: String,
        ownerName: String,
        country: String,
        city: String,
        currency: String,
        language: String,
        address: String,
        phone: String,
        taxPercent: Double,
        receiptFooter: String
    ) {
        viewModelScope.launch {
            val existing = store.value
            val entity = StoreEntity(
                userId = currentUserId,
                storeName = storeName.trim(),
                ownerName = ownerName.trim(),
                country = country.trim(),
                city = city.trim(),
                currency = currency.trim().uppercase(),
                language = language,
                address = address.trim(),
                phone = phone.trim(),
                taxPercent = taxPercent.coerceIn(0.0, 50.0),
                receiptFooter = receiptFooter.trim().ifBlank { "Thank you for your business!" },
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
            repository.saveStore(entity)
                .onSuccess { _message.value = "Store profile saved" }
                .onFailure { _message.value = it.localizedMessage ?: "Failed to save store profile" }
        }
    }

    fun saveProduct(product: ProductEntity, reason: String = "Product saved") {
        viewModelScope.launch {
            repository.saveProduct(product.copy(userId = currentUserId), reason)
                .onSuccess { _message.value = "Product saved" }
                .onFailure { _message.value = it.localizedMessage ?: "Failed to save product" }
        }
    }

    fun importProductsBulk(productsToImport: List<ProductEntity>) {
        viewModelScope.launch {
            repository.importProductsBulk(productsToImport)
                .onSuccess { count -> _message.value = "Imported $count products" }
                .onFailure { _message.value = it.localizedMessage ?: "Import failed" }
        }
    }

    fun deleteProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.deleteProduct(product)
                .onSuccess { _message.value = "Product deleted" }
                .onFailure { _message.value = it.localizedMessage ?: "Failed to delete product" }
        }
    }

    fun adjustStock(product: ProductEntity, movementType: String, quantity: Double, reason: String) {
        viewModelScope.launch {
            repository.adjustStock(currentUserId, product, movementType, quantity, reason)
                .onSuccess { _message.value = "Stock updated & recorded in ledger" }
                .onFailure { _message.value = it.localizedMessage ?: "Stock update failed" }
        }
    }

    fun completeSale(
        cart: List<CartLine>,
        billDiscount: Double,
        taxPercent: Double,
        paymentMethod: String,
        amountReceived: Double,
        customer: CustomerEntity?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.completeSale(currentUserId, cart, billDiscount, taxPercent, paymentMethod, amountReceived, customer)
                .onSuccess { sale ->
                    val items = repository.getSaleItems(sale.id)
                    _lastCompletedSale.value = sale
                    _lastCompletedSaleItems.value = items
                    onSuccess()
                }
                .onFailure { _message.value = it.localizedMessage ?: "Could not complete sale" }
        }
    }

    fun loadSaleItemsForShare(sale: SaleEntity, onLoaded: (List<SaleItemEntity>) -> Unit) {
        viewModelScope.launch {
            onLoaded(repository.getSaleItems(sale.id))
        }
    }

    fun returnSale(sale: SaleEntity) {
        viewModelScope.launch {
            repository.returnSale(currentUserId, sale)
                .onSuccess { _message.value = "Sale returned & stock/accounts reversed" }
                .onFailure { _message.value = it.localizedMessage ?: "Return failed" }
        }
    }

    fun completePurchase(
        lines: List<PurchaseCartLine>,
        discount: Double,
        taxPercent: Double,
        paidAmount: Double,
        supplier: SupplierEntity?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.completePurchase(currentUserId, lines, discount, taxPercent, paidAmount, supplier)
                .onSuccess {
                    _message.value = "Purchase recorded & stock increased"
                    onSuccess()
                }
                .onFailure { _message.value = it.localizedMessage ?: "Purchase failed" }
        }
    }

    fun saveCustomer(name: String, phone: String, whatsapp: String, address: String, openingBalance: Double, dueDate: String) {
        viewModelScope.launch {
            val c = CustomerEntity(
                id = UUID.randomUUID().toString(),
                userId = currentUserId,
                name = name.trim(),
                phone = phone.trim(),
                whatsapp = whatsapp.trim().ifBlank { phone.trim() },
                address = address.trim(),
                openingBalance = openingBalance,
                outstandingBalance = openingBalance,
                dueDate = dueDate.trim()
            )
            repository.saveCustomer(c)
                .onSuccess { _message.value = "Customer saved" }
                .onFailure { _message.value = it.localizedMessage ?: "Failed to save customer" }
        }
    }

    fun saveSupplier(name: String, phone: String, address: String, openingBalance: Double, dueDate: String) {
        viewModelScope.launch {
            val s = SupplierEntity(
                id = UUID.randomUUID().toString(),
                userId = currentUserId,
                name = name.trim(),
                phone = phone.trim(),
                address = address.trim(),
                openingBalance = openingBalance,
                remainingPayable = openingBalance,
                dueDate = dueDate.trim()
            )
            repository.saveSupplier(s)
                .onSuccess { _message.value = "Supplier saved" }
                .onFailure { _message.value = it.localizedMessage ?: "Failed to save supplier" }
        }
    }

    fun recordCustomerPayment(customer: CustomerEntity, amount: Double, method: String, note: String) {
        viewModelScope.launch {
            repository.recordCustomerPayment(currentUserId, customer, amount, method, note)
                .onSuccess { _message.value = "Payment received & ledger updated" }
                .onFailure { _message.value = it.localizedMessage ?: "Payment failed" }
        }
    }

    fun recordSupplierPayment(supplier: SupplierEntity, amount: Double, method: String, note: String) {
        viewModelScope.launch {
            repository.recordSupplierPayment(currentUserId, supplier, amount, method, note)
                .onSuccess { _message.value = "Supplier payment recorded" }
                .onFailure { _message.value = it.localizedMessage ?: "Payment failed" }
        }
    }

    fun saveExpense(category: String, amount: Double, method: String, description: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val exp = ExpenseEntity(
                id = UUID.randomUUID().toString(),
                userId = currentUserId,
                category = category.trim().ifBlank { "Other" },
                amount = amount,
                paymentMethod = method,
                description = description.trim(),
                expenseDate = CurrencyUtils.formatDate(now),
                createdAt = now,
                updatedAt = now
            )
            repository.saveExpense(exp)
                .onSuccess { _message.value = "Expense recorded" }
                .onFailure { _message.value = it.localizedMessage ?: "Expense failed" }
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
                .onSuccess { _message.value = "Expense deleted" }
                .onFailure { _message.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch { repository.preferences.setThemeMode(mode) }
    }

    fun setLanguage(lang: String) {
        viewModelScope.launch {
            repository.preferences.setLanguage(lang)
            store.value?.let { repository.saveStore(it.copy(language = lang)) }
        }
    }

    fun setCurrency(currency: String) {
        viewModelScope.launch {
            repository.preferences.setCurrency(currency)
            store.value?.let { repository.saveStore(it.copy(currency = currency)) }
        }
    }

    fun setAppLock(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setAppLockEnabled(enabled) }
    }

    fun addCustomOption(type: String, label: String) {
        viewModelScope.launch {
            repository.addCustomOption(currentUserId, type, label)
                .onSuccess { _message.value = "Added $label" }
        }
    }

    fun createBackup(passphrase: String, onDone: (File) -> Unit) {
        viewModelScope.launch {
            repository.createEncryptedBackup(currentUserId, passphrase)
                .onSuccess {
                    _message.value = "Encrypted backup created"
                    onDone(it)
                }
                .onFailure { _message.value = it.localizedMessage ?: "Backup failed" }
        }
    }

    fun restoreBackup(file: File, passphrase: String) {
        viewModelScope.launch {
            repository.restoreEncryptedBackup(currentUserId, file, passphrase)
                .onSuccess { count -> _message.value = "Restored $count records" }
                .onFailure { _message.value = it.localizedMessage ?: "Restore failed — check passphrase" }
        }
    }

    fun deleteCloudAccountData(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteCloudProfile(currentUserId)
                .onSuccess {
                    _message.value = "Cloud profile removed. Local records preserved."
                    onDone()
                }
                .onFailure { _message.value = it.localizedMessage ?: "Could not delete cloud profile" }
        }
    }
}
