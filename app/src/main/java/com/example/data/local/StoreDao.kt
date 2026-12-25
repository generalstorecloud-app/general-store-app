package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StoreDao {
    // Store Profile
    @Query("SELECT * FROM store_profile WHERE userId = :userId LIMIT 1")
    fun observeStore(userId: String): Flow<StoreEntity?>

    @Query("SELECT * FROM store_profile WHERE userId = :userId LIMIT 1")
    suspend fun getStoreOnce(userId: String): StoreEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStore(store: StoreEntity)

    // Products
    @Query("SELECT * FROM products WHERE userId = :userId ORDER BY name ASC")
    fun observeProducts(userId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE userId = :userId")
    suspend fun getProductsOnce(userId: String): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getProductById(id: String, userId: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProducts(products: List<ProductEntity>)

    @Delete
    suspend fun deleteProduct(product: ProductEntity)

    // Sales & Items
    @Query("SELECT * FROM sales WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeSales(userId: String): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales WHERE userId = :userId")
    suspend fun getSalesOnce(userId: String): List<SaleEntity>

    @Query("SELECT * FROM sales WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getSaleById(id: String, userId: String): SaleEntity?

    @Query("SELECT * FROM sale_items WHERE saleId = :saleId")
    suspend fun getSaleItems(saleId: String): List<SaleItemEntity>

    @Query("SELECT * FROM sale_items WHERE saleId IN (SELECT id FROM sales WHERE userId = :userId AND status = 'COMPLETED')")
    fun observeCompletedSaleItems(userId: String): Flow<List<SaleItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSale(sale: SaleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSaleItems(items: List<SaleItemEntity>)

    // Purchases & Items
    @Query("SELECT * FROM purchases WHERE userId = :userId ORDER BY createdAt DESC")
    fun observePurchases(userId: String): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases WHERE userId = :userId")
    suspend fun getPurchasesOnce(userId: String): List<PurchaseEntity>

    @Query("SELECT * FROM purchases WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getPurchaseById(id: String, userId: String): PurchaseEntity?

    @Query("SELECT * FROM purchase_items WHERE purchaseId = :purchaseId")
    suspend fun getPurchaseItems(purchaseId: String): List<PurchaseItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPurchase(purchase: PurchaseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseItems(items: List<PurchaseItemEntity>)

    // Customers
    @Query("SELECT * FROM customers WHERE userId = :userId ORDER BY name ASC")
    fun observeCustomers(userId: String): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE userId = :userId")
    suspend fun getCustomersOnce(userId: String): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getCustomerById(id: String, userId: String): CustomerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomer(customer: CustomerEntity)

    @Delete
    suspend fun deleteCustomer(customer: CustomerEntity)

    // Suppliers
    @Query("SELECT * FROM suppliers WHERE userId = :userId ORDER BY name ASC")
    fun observeSuppliers(userId: String): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers WHERE userId = :userId")
    suspend fun getSuppliersOnce(userId: String): List<SupplierEntity>

    @Query("SELECT * FROM suppliers WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getSupplierById(id: String, userId: String): SupplierEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSupplier(supplier: SupplierEntity)

    @Delete
    suspend fun deleteSupplier(supplier: SupplierEntity)

    // Expenses
    @Query("SELECT * FROM expenses WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeExpenses(userId: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE userId = :userId")
    suspend fun getExpensesOnce(userId: String): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(expense: ExpenseEntity)

    @Delete
    suspend fun deleteExpense(expense: ExpenseEntity)

    // Payments (immutable ledger)
    @Query("SELECT * FROM payments WHERE userId = :userId ORDER BY createdAt DESC")
    fun observePayments(userId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE userId = :userId")
    suspend fun getPaymentsOnce(userId: String): List<PaymentEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPayment(payment: PaymentEntity)

    // Stock Movements (immutable audit ledger)
    @Query("SELECT * FROM stock_movements WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeStockMovements(userId: String): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements WHERE userId = :userId")
    suspend fun getStockMovementsOnce(userId: String): List<StockMovementEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStockMovement(movement: StockMovementEntity)

    // Double-entry Accounting Ledger
    @Query("SELECT * FROM account_entries WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeAccountEntries(userId: String): Flow<List<AccountEntryEntity>>

    @Query("SELECT * FROM account_entries WHERE userId = :userId")
    suspend fun getAccountEntriesOnce(userId: String): List<AccountEntryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAccountEntries(entries: List<AccountEntryEntity>)

    // Sync Queue
    @Query("SELECT COUNT(*) FROM sync_queue WHERE userId = :userId AND status != 'DONE'")
    fun observePendingSyncCount(userId: String): Flow<Int>

    @Query("SELECT * FROM sync_queue WHERE userId = :userId AND status != 'DONE' ORDER BY createdAt ASC LIMIT 50")
    suspend fun getPendingSyncItems(userId: String): List<SyncQueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueSync(item: SyncQueueEntity)

    @Query("DELETE FROM sync_queue WHERE id = :id")
    suspend fun deleteSyncItem(id: String)

    @Update
    suspend fun updateSyncItem(item: SyncQueueEntity)

    // Custom options
    @Query("SELECT * FROM custom_options WHERE userId = :userId ORDER BY label ASC")
    fun observeCustomOptions(userId: String): Flow<List<CustomOptionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomOption(option: CustomOptionEntity)
}
