package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.local.AccountEntryEntity
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.local.CustomOptionEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.ProductEntity
import com.example.data.local.PurchaseEntity
import com.example.data.local.PurchaseItemEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SaleItemEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.StoreEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.SyncQueueEntity
import com.example.data.remote.FirestoreSyncClient
import com.example.sync.SyncScheduler
import com.example.utils.BackupCryptoUtils
import com.example.utils.CurrencyUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class CartLine(
    val product: ProductEntity,
    val quantity: Double,
    val itemDiscount: Double = 0.0
) {
    val lineTotal: Double
        get() = CurrencyUtils.roundMoney((product.sellingPrice * quantity - itemDiscount).coerceAtLeast(0.0))
}

data class PurchaseCartLine(
    val product: ProductEntity,
    val quantity: Double,
    val purchasePrice: Double
) {
    val lineTotal: Double
        get() = CurrencyUtils.roundMoney((purchasePrice * quantity).coerceAtLeast(0.0))
}

class StoreRepository(
    private val context: Context,
    private val database: AppDatabase,
    private val syncClient: FirestoreSyncClient,
    val preferences: AppPreferences
) {
    private val dao = database.storeDao()

    fun observeStore(userId: String): Flow<StoreEntity?> = dao.observeStore(userId)
    fun observeProducts(userId: String): Flow<List<ProductEntity>> = dao.observeProducts(userId)
    fun observeSales(userId: String): Flow<List<SaleEntity>> = dao.observeSales(userId)
    fun observeCompletedSaleItems(userId: String): Flow<List<SaleItemEntity>> = dao.observeCompletedSaleItems(userId)
    fun observePurchases(userId: String): Flow<List<PurchaseEntity>> = dao.observePurchases(userId)
    fun observeCustomers(userId: String): Flow<List<CustomerEntity>> = dao.observeCustomers(userId)
    fun observeSuppliers(userId: String): Flow<List<SupplierEntity>> = dao.observeSuppliers(userId)
    fun observeExpenses(userId: String): Flow<List<ExpenseEntity>> = dao.observeExpenses(userId)
    fun observePayments(userId: String): Flow<List<PaymentEntity>> = dao.observePayments(userId)
    fun observeStockMovements(userId: String): Flow<List<StockMovementEntity>> = dao.observeStockMovements(userId)
    fun observeAccountEntries(userId: String): Flow<List<AccountEntryEntity>> = dao.observeAccountEntries(userId)
    fun observePendingSyncCount(userId: String): Flow<Int> = dao.observePendingSyncCount(userId)
    fun observeCustomOptions(userId: String): Flow<List<CustomOptionEntity>> = dao.observeCustomOptions(userId)

    suspend fun getSaleItems(saleId: String): List<SaleItemEntity> = dao.getSaleItems(saleId)

    private suspend fun queueSync(userId: String, entityType: String, entityId: String, operation: String, payload: JSONObject) {
        val now = System.currentTimeMillis()
        dao.enqueueSync(
            SyncQueueEntity(
                id = "${entityType}_$entityId",
                userId = userId,
                entityType = entityType,
                entityId = entityId,
                operation = operation,
                payloadJson = payload.toString(),
                status = "PENDING",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    fun triggerBackgroundSync() {
        SyncScheduler.enqueueImmediate(context)
    }

    suspend fun saveStore(store: StoreEntity): Result<Unit> = runCatchingSafe {
        val now = System.currentTimeMillis()
        val updated = store.copy(updatedAt = now)
        dao.upsertStore(updated)
        queueSync(
            updated.userId, "store", "profile", "UPSERT",
            JSONObject().apply {
                put("storeName", updated.storeName)
                put("ownerName", updated.ownerName)
                put("country", updated.country)
                put("city", updated.city)
                put("currency", updated.currency)
                put("language", updated.language)
                put("address", updated.address)
                put("phone", updated.phone)
                put("taxPercent", updated.taxPercent)
                put("receiptFooter", updated.receiptFooter)
            }
        )
        preferences.setCurrency(updated.currency)
        preferences.setLanguage(updated.language)
        triggerBackgroundSync()
    }

    suspend fun hydrateStoreFromCloudIfMissing(userId: String) {
        if (dao.getStoreOnce(userId) != null) return
        val remote = syncClient.fetchRemoteStore(userId).getOrNull() ?: return
        val storeName = remote.getString("storeName") ?: return
        val now = System.currentTimeMillis()
        val store = StoreEntity(
            userId = userId,
            storeName = storeName,
            ownerName = remote.getString("ownerName") ?: "Owner",
            country = remote.getString("country") ?: "Pakistan",
            city = remote.getString("city").orEmpty(),
            currency = remote.getString("currency") ?: "PKR",
            language = remote.getString("language") ?: "en",
            address = remote.getString("address").orEmpty(),
            phone = remote.getString("phone").orEmpty(),
            taxPercent = remote.getDouble("taxPercent") ?: 0.0,
            receiptFooter = remote.getString("receiptFooter") ?: "Thank you for your business!",
            createdAt = now,
            updatedAt = now
        )
        dao.upsertStore(store)
        preferences.setCurrency(store.currency)
        preferences.setLanguage(store.language)
    }

    suspend fun saveProduct(product: ProductEntity, stockReason: String = "Initial/Updated Product"): Result<Unit> = runCatchingSafe {
        require(product.name.isNotBlank()) { "Product name is required" }
        val now = System.currentTimeMillis()
        database.withTransaction {
            val existing = dao.getProductById(product.id, product.userId)
            val saved = product.copy(updatedAt = now)
            dao.upsertProduct(saved)

            val delta = CurrencyUtils.roundMoney(saved.currentStock - (existing?.currentStock ?: 0.0))
            if (delta != 0.0) {
                val mov = StockMovementEntity(
                    id = UUID.randomUUID().toString(),
                    userId = saved.userId,
                    productId = saved.id,
                    productName = saved.name,
                    movementType = if (delta > 0) "STOCK_IN" else "ADJUSTMENT",
                    quantityDelta = delta,
                    reason = stockReason,
                    referenceId = saved.id,
                    createdAt = now,
                    updatedAt = now
                )
                dao.insertStockMovement(mov)
                queueSync(saved.userId, "inventory", mov.id, "UPSERT", stockMovementJson(mov))
            }
            queueSync(saved.userId, "products", saved.id, "UPSERT", productJson(saved))
        }
        triggerBackgroundSync()
    }

    suspend fun importProductsBulk(products: List<ProductEntity>): Result<Int> = runCatchingSafe {
        var count = 0
        database.withTransaction {
            products.forEach { p ->
                dao.upsertProduct(p)
                if (p.currentStock != 0.0) {
                    val mov = StockMovementEntity(
                        id = UUID.randomUUID().toString(),
                        userId = p.userId,
                        productId = p.id,
                        productName = p.name,
                        movementType = "STOCK_IN",
                        quantityDelta = p.currentStock,
                        reason = "CSV Bulk Import",
                        referenceId = p.id
                    )
                    dao.insertStockMovement(mov)
                    queueSync(p.userId, "inventory", mov.id, "UPSERT", stockMovementJson(mov))
                }
                queueSync(p.userId, "products", p.id, "UPSERT", productJson(p))
                count++
            }
        }
        triggerBackgroundSync()
        count
    }

    suspend fun deleteProduct(product: ProductEntity): Result<Unit> = runCatchingSafe {
        database.withTransaction {
            dao.deleteProduct(product)
            queueSync(product.userId, "products", product.id, "DELETE", JSONObject())
        }
        triggerBackgroundSync()
    }

    suspend fun adjustStock(
        userId: String,
        product: ProductEntity,
        movementType: String, // STOCK_IN, STOCK_OUT, ADJUSTMENT, DAMAGED, EXPIRED
        quantity: Double,
        reason: String
    ): Result<Unit> = runCatchingSafe {
        require(quantity > 0.0) { "Quantity must be greater than zero" }
        require(reason.isNotBlank()) { "Reason is required for stock change" }
        val now = System.currentTimeMillis()
        val delta = when (movementType) {
            "STOCK_IN", "RETURN_IN" -> quantity
            "STOCK_OUT", "DAMAGED", "EXPIRED", "RETURN_OUT" -> -quantity
            else -> quantity
        }
        database.withTransaction {
            val fresh = dao.getProductById(product.id, userId) ?: product
            val newStock = CurrencyUtils.roundMoney((fresh.currentStock + delta).coerceAtLeast(0.0))
            val updated = fresh.copy(currentStock = newStock, updatedAt = now)
            dao.upsertProduct(updated)
            val mov = StockMovementEntity(
                id = UUID.randomUUID().toString(),
                userId = userId,
                productId = updated.id,
                productName = updated.name,
                movementType = movementType,
                quantityDelta = CurrencyUtils.roundMoney(newStock - fresh.currentStock),
                reason = reason.trim(),
                referenceId = "MANUAL",
                createdAt = now,
                updatedAt = now
            )
            dao.insertStockMovement(mov)
            queueSync(userId, "products", updated.id, "UPSERT", productJson(updated))
            queueSync(userId, "inventory", mov.id, "UPSERT", stockMovementJson(mov))
        }
        triggerBackgroundSync()
    }

    suspend fun completeSale(
        userId: String,
        cart: List<CartLine>,
        billDiscount: Double,
        taxPercent: Double,
        paymentMethod: String,
        amountReceived: Double,
        customer: CustomerEntity?
    ): Result<SaleEntity> = runCatchingSafe {
        require(cart.isNotEmpty()) { "Cart is empty" }
        val now = System.currentTimeMillis()
        val saleId = UUID.randomUUID().toString()
        val invNum = "INV-${(now / 1000) % 1_000_000}"

        val subtotal = CurrencyUtils.roundMoney(cart.sumOf { it.lineTotal })
        val safeDiscount = CurrencyUtils.roundMoney(billDiscount.coerceIn(0.0, subtotal))
        val taxable = (subtotal - safeDiscount).coerceAtLeast(0.0)
        val taxAmount = CurrencyUtils.roundMoney(taxable * (taxPercent.coerceAtLeast(0.0) / 100.0))
        val grandTotal = CurrencyUtils.roundMoney(taxable + taxAmount)
        val cogs = CurrencyUtils.roundMoney(cart.sumOf { it.product.purchasePrice * it.quantity })
        val grossProfit = CurrencyUtils.roundMoney((taxable) - cogs)

        val paid = when (paymentMethod) {
            "CREDIT" -> CurrencyUtils.roundMoney(amountReceived.coerceIn(0.0, grandTotal))
            else -> CurrencyUtils.roundMoney(amountReceived.coerceAtLeast(0.0).coerceAtMost(grandTotal))
        }
        val remaining = CurrencyUtils.roundMoney((grandTotal - paid).coerceAtLeast(0.0))
        if (remaining > 0.0 && customer == null) {
            error("Please select a customer for credit / partial balance.")
        }

        val itemsSummary = cart.joinToString(", ") { "${it.product.name} x${CurrencyUtils.formatQty(it.quantity)}" }.take(580)
        val sale = SaleEntity(
            id = saleId,
            userId = userId,
            invoiceNumber = invNum,
            customerId = customer?.id.orEmpty(),
            customerName = customer?.name ?: "Walk-in Customer",
            subtotal = subtotal,
            discountAmount = safeDiscount,
            taxAmount = taxAmount,
            grandTotal = grandTotal,
            costOfGoodsSold = cogs,
            grossProfit = grossProfit,
            paidAmount = paid,
            remainingBalance = remaining,
            paymentMethod = paymentMethod,
            status = "COMPLETED",
            itemsSummary = itemsSummary,
            itemCount = cart.size,
            createdAt = now,
            updatedAt = now
        )

        database.withTransaction {
            // Check and decrement inventory with full ledger trail
            val saleItems = mutableListOf<SaleItemEntity>()
            for (line in cart) {
                val dbProd = dao.getProductById(line.product.id, userId)
                    ?: error("Product not found: ${line.product.name}")
                require(dbProd.currentStock >= line.quantity) {
                    "Insufficient stock for ${dbProd.name} (${CurrencyUtils.formatQty(dbProd.currentStock)} left)"
                }
                val newStock = CurrencyUtils.roundMoney(dbProd.currentStock - line.quantity)
                val updatedProd = dbProd.copy(currentStock = newStock, updatedAt = now)
                dao.upsertProduct(updatedProd)
                queueSync(userId, "products", updatedProd.id, "UPSERT", productJson(updatedProd))

                val mov = StockMovementEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    productId = dbProd.id,
                    productName = dbProd.name,
                    movementType = "STOCK_OUT",
                    quantityDelta = -line.quantity,
                    reason = "POS Sale $invNum",
                    referenceId = saleId,
                    createdAt = now,
                    updatedAt = now
                )
                dao.insertStockMovement(mov)
                queueSync(userId, "inventory", mov.id, "UPSERT", stockMovementJson(mov))

                saleItems.add(
                    SaleItemEntity(
                        id = UUID.randomUUID().toString(),
                        saleId = saleId,
                        productId = dbProd.id,
                        productName = dbProd.name,
                        unit = dbProd.unit,
                        quantity = line.quantity,
                        unitPrice = line.product.sellingPrice,
                        purchasePrice = dbProd.purchasePrice,
                        itemDiscount = line.itemDiscount,
                        lineTotal = line.lineTotal
                    )
                )
            }

            dao.upsertSale(sale)
            dao.insertSaleItems(saleItems)
            queueSync(userId, "sales", sale.id, "UPSERT", saleJson(sale))

            // Update Customer Udhaar if applicable
            if (customer != null) {
                val freshCust = dao.getCustomerById(customer.id, userId) ?: customer
                val updCust = freshCust.copy(
                    totalPurchases = CurrencyUtils.roundMoney(freshCust.totalPurchases + grandTotal),
                    totalPayments = CurrencyUtils.roundMoney(freshCust.totalPayments + paid),
                    outstandingBalance = CurrencyUtils.roundMoney(freshCust.outstandingBalance + remaining),
                    updatedAt = now
                )
                dao.upsertCustomer(updCust)
                queueSync(userId, "customers", updCust.id, "UPSERT", customerJson(updCust))
            }

            // Double-entry accounting entries
            val entries = mutableListOf<AccountEntryEntity>()
            if (paid > 0.0) {
                val acct = when (paymentMethod) {
                    "BANK" -> "BANK"
                    "DIGITAL" -> "DIGITAL"
                    else -> "CASH"
                }
                entries.add(AccountEntryEntity(UUID.randomUUID().toString(), userId, acct, "DEBIT", paid, "Sale $invNum", saleId, now))
            }
            if (remaining > 0.0) {
                entries.add(AccountEntryEntity(UUID.randomUUID().toString(), userId, "RECEIVABLE", "DEBIT", remaining, "Credit Sale $invNum", saleId, now))
            }
            entries.add(AccountEntryEntity(UUID.randomUUID().toString(), userId, "REVENUE", "CREDIT", grandTotal, "Sale Revenue $invNum", saleId, now))
            if (cogs > 0.0) {
                entries.add(AccountEntryEntity(UUID.randomUUID().toString(), userId, "COGS", "DEBIT", cogs, "COGS $invNum", saleId, now))
            }
            dao.insertAccountEntries(entries)
        }
        triggerBackgroundSync()
        sale
    }

    suspend fun returnSale(userId: String, sale: SaleEntity): Result<Unit> = runCatchingSafe {
        require(sale.status == "COMPLETED") { "Only completed sales can be returned" }
        val now = System.currentTimeMillis()
        database.withTransaction {
            val items = dao.getSaleItems(sale.id)
            for (item in items) {
                val prod = dao.getProductById(item.productId, userId)
                if (prod != null) {
                    val updated = prod.copy(
                        currentStock = CurrencyUtils.roundMoney(prod.currentStock + item.quantity),
                        updatedAt = now
                    )
                    dao.upsertProduct(updated)
                    queueSync(userId, "products", updated.id, "UPSERT", productJson(updated))
                }
                val mov = StockMovementEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    productId = item.productId,
                    productName = item.productName,
                    movementType = "RETURN_IN",
                    quantityDelta = item.quantity,
                    reason = "Sale Return ${sale.invoiceNumber}",
                    referenceId = sale.id,
                    createdAt = now,
                    updatedAt = now
                )
                dao.insertStockMovement(mov)
                queueSync(userId, "inventory", mov.id, "UPSERT", stockMovementJson(mov))
            }

            val returnedSale = sale.copy(status = "RETURNED", updatedAt = now)
            dao.upsertSale(returnedSale)
            queueSync(userId, "sales", returnedSale.id, "UPSERT", saleJson(returnedSale))

            if (sale.customerId.isNotBlank()) {
                val cust = dao.getCustomerById(sale.customerId, userId)
                if (cust != null) {
                    val upd = cust.copy(
                        totalPurchases = CurrencyUtils.roundMoney((cust.totalPurchases - sale.grandTotal).coerceAtLeast(0.0)),
                        outstandingBalance = CurrencyUtils.roundMoney((cust.outstandingBalance - sale.remainingBalance).coerceAtLeast(0.0)),
                        updatedAt = now
                    )
                    dao.upsertCustomer(upd)
                    queueSync(userId, "customers", upd.id, "UPSERT", customerJson(upd))
                }
            }

            val revEntries = mutableListOf(
                AccountEntryEntity(UUID.randomUUID().toString(), userId, "REVENUE", "DEBIT", sale.grandTotal, "Return ${sale.invoiceNumber}", sale.id, now)
            )
            if (sale.paidAmount > 0.0) {
                val acct = if (sale.paymentMethod == "BANK") "BANK" else if (sale.paymentMethod == "DIGITAL") "DIGITAL" else "CASH"
                revEntries.add(AccountEntryEntity(UUID.randomUUID().toString(), userId, acct, "CREDIT", sale.paidAmount, "Refund ${sale.invoiceNumber}", sale.id, now))
            }
            if (sale.costOfGoodsSold > 0.0) {
                revEntries.add(AccountEntryEntity(UUID.randomUUID().toString(), userId, "COGS", "CREDIT", sale.costOfGoodsSold, "Reverse COGS ${sale.invoiceNumber}", sale.id, now))
            }
            dao.insertAccountEntries(revEntries)
        }
        triggerBackgroundSync()
    }

    suspend fun completePurchase(
        userId: String,
        lines: List<PurchaseCartLine>,
        discount: Double,
        taxPercent: Double,
        paidAmount: Double,
        supplier: SupplierEntity?
    ): Result<PurchaseEntity> = runCatchingSafe {
        require(lines.isNotEmpty()) { "Add at least one item" }
        val now = System.currentTimeMillis()
        val purchaseId = UUID.randomUUID().toString()
        val invNum = "PUR-${(now / 1000) % 1_000_000}"

        val subtotal = CurrencyUtils.roundMoney(lines.sumOf { it.lineTotal })
        val safeDisc = CurrencyUtils.roundMoney(discount.coerceIn(0.0, subtotal))
        val taxable = (subtotal - safeDisc).coerceAtLeast(0.0)
        val taxAmt = CurrencyUtils.roundMoney(taxable * (taxPercent.coerceAtLeast(0.0) / 100.0))
        val total = CurrencyUtils.roundMoney(taxable + taxAmt)
        val paid = CurrencyUtils.roundMoney(paidAmount.coerceIn(0.0, total))
        val remaining = CurrencyUtils.roundMoney((total - paid).coerceAtLeast(0.0))

        val purchase = PurchaseEntity(
            id = purchaseId,
            userId = userId,
            invoiceNumber = invNum,
            supplierId = supplier?.id.orEmpty(),
            supplierName = supplier?.name ?: "General Supplier",
            subtotal = subtotal,
            discountAmount = safeDisc,
            taxAmount = taxAmt,
            totalAmount = total,
            paidAmount = paid,
            remainingPayable = remaining,
            status = "COMPLETED",
            itemCount = lines.size,
            createdAt = now,
            updatedAt = now
        )

        database.withTransaction {
            val items = mutableListOf<PurchaseItemEntity>()
            for (line in lines) {
                val prod = dao.getProductById(line.product.id, userId) ?: continue
                val updated = prod.copy(
                    currentStock = CurrencyUtils.roundMoney(prod.currentStock + line.quantity),
                    purchasePrice = if (line.purchasePrice > 0) line.purchasePrice else prod.purchasePrice,
                    updatedAt = now
                )
                dao.upsertProduct(updated)
                queueSync(userId, "products", updated.id, "UPSERT", productJson(updated))

                val mov = StockMovementEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    productId = prod.id,
                    productName = prod.name,
                    movementType = "STOCK_IN",
                    quantityDelta = line.quantity,
                    reason = "Purchase $invNum",
                    referenceId = purchaseId,
                    createdAt = now,
                    updatedAt = now
                )
                dao.insertStockMovement(mov)
                queueSync(userId, "inventory", mov.id, "UPSERT", stockMovementJson(mov))

                items.add(
                    PurchaseItemEntity(
                        id = UUID.randomUUID().toString(),
                        purchaseId = purchaseId,
                        productId = prod.id,
                        productName = prod.name,
                        quantity = line.quantity,
                        purchasePrice = line.purchasePrice,
                        lineTotal = line.lineTotal
                    )
                )
            }
            dao.upsertPurchase(purchase)
            dao.insertPurchaseItems(items)
            queueSync(userId, "purchases", purchase.id, "UPSERT", purchaseJson(purchase))

            if (supplier != null) {
                val freshSup = dao.getSupplierById(supplier.id, userId) ?: supplier
                val updSup = freshSup.copy(
                    totalPurchases = CurrencyUtils.roundMoney(freshSup.totalPurchases + total),
                    totalPayments = CurrencyUtils.roundMoney(freshSup.totalPayments + paid),
                    remainingPayable = CurrencyUtils.roundMoney(freshSup.remainingPayable + remaining),
                    updatedAt = now
                )
                dao.upsertSupplier(updSup)
                queueSync(userId, "suppliers", updSup.id, "UPSERT", supplierJson(updSup))
            }

            val acctEntries = mutableListOf<AccountEntryEntity>()
            if (paid > 0.0) {
                acctEntries.add(AccountEntryEntity(UUID.randomUUID().toString(), userId, "CASH", "CREDIT", paid, "Purchase Paid $invNum", purchaseId, now))
            }
            if (remaining > 0.0) {
                acctEntries.add(AccountEntryEntity(UUID.randomUUID().toString(), userId, "PAYABLE", "CREDIT", remaining, "Purchase Payable $invNum", purchaseId, now))
            }
            dao.insertAccountEntries(acctEntries)
        }
        triggerBackgroundSync()
        purchase
    }

    suspend fun saveCustomer(customer: CustomerEntity): Result<Unit> = runCatchingSafe {
        require(customer.name.isNotBlank()) { "Customer name is required" }
        val now = System.currentTimeMillis()
        val updated = customer.copy(updatedAt = now)
        dao.upsertCustomer(updated)
        queueSync(updated.userId, "customers", updated.id, "UPSERT", customerJson(updated))
        triggerBackgroundSync()
    }

    suspend fun saveSupplier(supplier: SupplierEntity): Result<Unit> = runCatchingSafe {
        require(supplier.name.isNotBlank()) { "Supplier name is required" }
        val now = System.currentTimeMillis()
        val updated = supplier.copy(updatedAt = now)
        dao.upsertSupplier(updated)
        queueSync(updated.userId, "suppliers", updated.id, "UPSERT", supplierJson(updated))
        triggerBackgroundSync()
    }

    suspend fun recordCustomerPayment(
        userId: String,
        customer: CustomerEntity,
        amount: Double,
        paymentMethod: String,
        note: String
    ): Result<Unit> = runCatchingSafe {
        require(amount > 0.0) { "Amount must be positive" }
        val now = System.currentTimeMillis()
        database.withTransaction {
            val fresh = dao.getCustomerById(customer.id, userId) ?: customer
            val upd = fresh.copy(
                totalPayments = CurrencyUtils.roundMoney(fresh.totalPayments + amount),
                outstandingBalance = CurrencyUtils.roundMoney((fresh.outstandingBalance - amount).coerceAtLeast(0.0)),
                updatedAt = now
            )
            dao.upsertCustomer(upd)
            val pay = PaymentEntity(
                id = UUID.randomUUID().toString(),
                userId = userId,
                partyType = "CUSTOMER",
                partyId = upd.id,
                partyName = upd.name,
                direction = "IN",
                amount = CurrencyUtils.roundMoney(amount),
                paymentMethod = paymentMethod,
                referenceNote = note.trim(),
                createdAt = now,
                updatedAt = now
            )
            dao.insertPayment(pay)
            val acct = if (paymentMethod == "BANK") "BANK" else if (paymentMethod == "DIGITAL") "DIGITAL" else "CASH"
            dao.insertAccountEntries(
                listOf(
                    AccountEntryEntity(UUID.randomUUID().toString(), userId, acct, "DEBIT", amount, "Udhaar Recovery: ${upd.name}", pay.id, now),
                    AccountEntryEntity(UUID.randomUUID().toString(), userId, "RECEIVABLE", "CREDIT", amount, "Udhaar Recovery: ${upd.name}", pay.id, now)
                )
            )
            queueSync(userId, "customers", upd.id, "UPSERT", customerJson(upd))
            queueSync(userId, "payments", pay.id, "UPSERT", paymentJson(pay))
        }
        triggerBackgroundSync()
    }

    suspend fun recordSupplierPayment(
        userId: String,
        supplier: SupplierEntity,
        amount: Double,
        paymentMethod: String,
        note: String
    ): Result<Unit> = runCatchingSafe {
        require(amount > 0.0) { "Amount must be positive" }
        val now = System.currentTimeMillis()
        database.withTransaction {
            val fresh = dao.getSupplierById(supplier.id, userId) ?: supplier
            val upd = fresh.copy(
                totalPayments = CurrencyUtils.roundMoney(fresh.totalPayments + amount),
                remainingPayable = CurrencyUtils.roundMoney((fresh.remainingPayable - amount).coerceAtLeast(0.0)),
                updatedAt = now
            )
            dao.upsertSupplier(upd)
            val pay = PaymentEntity(
                id = UUID.randomUUID().toString(),
                userId = userId,
                partyType = "SUPPLIER",
                partyId = upd.id,
                partyName = upd.name,
                direction = "OUT",
                amount = CurrencyUtils.roundMoney(amount),
                paymentMethod = paymentMethod,
                referenceNote = note.trim(),
                createdAt = now,
                updatedAt = now
            )
            dao.insertPayment(pay)
            val acct = if (paymentMethod == "BANK") "BANK" else if (paymentMethod == "DIGITAL") "DIGITAL" else "CASH"
            dao.insertAccountEntries(
                listOf(
                    AccountEntryEntity(UUID.randomUUID().toString(), userId, acct, "CREDIT", amount, "Supplier Paid: ${upd.name}", pay.id, now),
                    AccountEntryEntity(UUID.randomUUID().toString(), userId, "PAYABLE", "DEBIT", amount, "Supplier Paid: ${upd.name}", pay.id, now)
                )
            )
            queueSync(userId, "suppliers", upd.id, "UPSERT", supplierJson(upd))
            queueSync(userId, "payments", pay.id, "UPSERT", paymentJson(pay))
        }
        triggerBackgroundSync()
    }

    suspend fun saveExpense(expense: ExpenseEntity): Result<Unit> = runCatchingSafe {
        require(expense.amount > 0.0) { "Expense amount must be positive" }
        val now = System.currentTimeMillis()
        val saved = expense.copy(updatedAt = now)
        database.withTransaction {
            dao.upsertExpense(saved)
            val acct = if (saved.paymentMethod == "BANK") "BANK" else if (saved.paymentMethod == "DIGITAL") "DIGITAL" else "CASH"
            dao.insertAccountEntries(
                listOf(
                    AccountEntryEntity(UUID.randomUUID().toString(), saved.userId, "EXPENSE", "DEBIT", saved.amount, "${saved.category}: ${saved.description}", saved.id, now),
                    AccountEntryEntity(UUID.randomUUID().toString(), saved.userId, acct, "CREDIT", saved.amount, "Expense: ${saved.category}", saved.id, now)
                )
            )
            queueSync(saved.userId, "expenses", saved.id, "UPSERT", expenseJson(saved))
        }
        triggerBackgroundSync()
    }

    suspend fun deleteExpense(expense: ExpenseEntity): Result<Unit> = runCatchingSafe {
        database.withTransaction {
            dao.deleteExpense(expense)
            queueSync(expense.userId, "expenses", expense.id, "DELETE", JSONObject())
        }
        triggerBackgroundSync()
    }

    suspend fun createEncryptedBackup(userId: String, passphrase: String): Result<File> = runCatchingSafe {
        require(passphrase.length >= 4) { "Use a backup PIN/passphrase of at least 4 characters" }
        val root = JSONObject().apply {
            put("version", 1)
            put("userId", userId)
            put("exportedAt", System.currentTimeMillis())
            dao.getStoreOnce(userId)?.let { s ->
                put("store", JSONObject().apply {
                    put("storeName", s.storeName)
                    put("ownerName", s.ownerName)
                    put("country", s.country)
                    put("city", s.city)
                    put("currency", s.currency)
                    put("language", s.language)
                    put("address", s.address)
                    put("phone", s.phone)
                    put("taxPercent", s.taxPercent)
                    put("receiptFooter", s.receiptFooter)
                })
            }
            put("products", JSONArray().apply {
                dao.getProductsOnce(userId).forEach { put(productJson(it).apply { put("id", it.id) }) }
            })
            put("customers", JSONArray().apply {
                dao.getCustomersOnce(userId).forEach { put(customerJson(it).apply { put("id", it.id) }) }
            })
            put("suppliers", JSONArray().apply {
                dao.getSuppliersOnce(userId).forEach { put(supplierJson(it).apply { put("id", it.id) }) }
            })
            put("expenses", JSONArray().apply {
                dao.getExpensesOnce(userId).forEach { put(expenseJson(it).apply { put("id", it.id) }) }
            })
        }
        val encrypted = BackupCryptoUtils.encrypt(root.toString(), passphrase)
        val fileName = "generalstore_backup_${CurrencyUtils.formatDate(System.currentTimeMillis())}.gsbak"
        val file = BackupCryptoUtils.saveEncryptedBackupFile(context, encrypted, fileName)
        preferences.setLastBackupAt(System.currentTimeMillis())
        file
    }

    suspend fun restoreEncryptedBackup(userId: String, file: File, passphrase: String): Result<Int> = runCatchingSafe {
        val raw = BackupCryptoUtils.decrypt(file.readText(Charsets.UTF_8), passphrase)
        val root = JSONObject(raw)
        var restored = 0
        database.withTransaction {
            root.optJSONArray("products")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val p = ProductEntity(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        userId = userId,
                        name = o.optString("name"),
                        barcode = o.optString("barcode"),
                        sku = o.optString("sku"),
                        category = o.optString("category", "General"),
                        brand = o.optString("brand"),
                        purchasePrice = o.optDouble("purchasePrice", 0.0),
                        sellingPrice = o.optDouble("sellingPrice", 0.0),
                        wholesalePrice = o.optDouble("wholesalePrice", 0.0),
                        unit = o.optString("unit", "Piece"),
                        currentStock = o.optDouble("currentStock", 0.0),
                        minStock = o.optDouble("minStock", 5.0),
                        expiryDate = o.optString("expiryDate"),
                        description = o.optString("description"),
                        status = o.optString("status", "ACTIVE")
                    )
                    if (p.name.isNotBlank()) {
                        dao.upsertProduct(p)
                        queueSync(userId, "products", p.id, "UPSERT", productJson(p))
                        restored++
                    }
                }
            }
            root.optJSONArray("customers")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val c = CustomerEntity(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        userId = userId,
                        name = o.optString("name"),
                        phone = o.optString("phone"),
                        whatsapp = o.optString("whatsapp"),
                        address = o.optString("address"),
                        openingBalance = o.optDouble("openingBalance", 0.0),
                        totalPurchases = o.optDouble("totalPurchases", 0.0),
                        totalPayments = o.optDouble("totalPayments", 0.0),
                        outstandingBalance = o.optDouble("outstandingBalance", 0.0),
                        dueDate = o.optString("dueDate")
                    )
                    if (c.name.isNotBlank()) {
                        dao.upsertCustomer(c)
                        restored++
                    }
                }
            }
            root.optJSONArray("suppliers")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val s = SupplierEntity(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        userId = userId,
                        name = o.optString("name"),
                        phone = o.optString("phone"),
                        address = o.optString("address"),
                        openingBalance = o.optDouble("openingBalance", 0.0),
                        totalPurchases = o.optDouble("totalPurchases", 0.0),
                        totalPayments = o.optDouble("totalPayments", 0.0),
                        remainingPayable = o.optDouble("remainingPayable", 0.0),
                        dueDate = o.optString("dueDate")
                    )
                    if (s.name.isNotBlank()) {
                        dao.upsertSupplier(s)
                        restored++
                    }
                }
            }
        }
        triggerBackgroundSync()
        restored
    }

    suspend fun deleteCloudProfile(userId: String): Result<Unit> = syncClient.deleteCloudStoreProfile(userId)

    suspend fun addCustomOption(userId: String, optionType: String, label: String): Result<Unit> = runCatchingSafe {
        require(label.isNotBlank())
        dao.upsertCustomOption(CustomOptionEntity(UUID.randomUUID().toString(), userId, optionType, label.trim()))
    }

    private suspend inline fun <T> runCatchingSafe(crossinline block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun productJson(p: ProductEntity) = JSONObject().apply {
        put("name", p.name)
        put("barcode", p.barcode)
        put("sku", p.sku)
        put("category", p.category)
        put("brand", p.brand)
        put("purchasePrice", p.purchasePrice)
        put("sellingPrice", p.sellingPrice)
        put("wholesalePrice", p.wholesalePrice)
        put("unit", p.unit)
        put("currentStock", p.currentStock)
        put("minStock", p.minStock)
        put("expiryDate", p.expiryDate)
        put("description", p.description)
        put("status", p.status)
    }

    private fun saleJson(s: SaleEntity) = JSONObject().apply {
        put("invoiceNumber", s.invoiceNumber)
        put("customerId", s.customerId)
        put("customerName", s.customerName)
        put("subtotal", s.subtotal)
        put("discountAmount", s.discountAmount)
        put("taxAmount", s.taxAmount)
        put("grandTotal", s.grandTotal)
        put("costOfGoodsSold", s.costOfGoodsSold)
        put("grossProfit", s.grossProfit)
        put("paidAmount", s.paidAmount)
        put("remainingBalance", s.remainingBalance)
        put("paymentMethod", s.paymentMethod)
        put("status", s.status)
        put("itemsSummary", s.itemsSummary)
        put("itemCount", s.itemCount)
    }

    private fun purchaseJson(p: PurchaseEntity) = JSONObject().apply {
        put("invoiceNumber", p.invoiceNumber)
        put("supplierId", p.supplierId)
        put("supplierName", p.supplierName)
        put("subtotal", p.subtotal)
        put("discountAmount", p.discountAmount)
        put("taxAmount", p.taxAmount)
        put("totalAmount", p.totalAmount)
        put("paidAmount", p.paidAmount)
        put("remainingPayable", p.remainingPayable)
        put("status", p.status)
        put("itemCount", p.itemCount)
    }

    private fun customerJson(c: CustomerEntity) = JSONObject().apply {
        put("name", c.name)
        put("phone", c.phone)
        put("whatsapp", c.whatsapp)
        put("address", c.address)
        put("openingBalance", c.openingBalance)
        put("totalPurchases", c.totalPurchases)
        put("totalPayments", c.totalPayments)
        put("outstandingBalance", c.outstandingBalance)
        put("dueDate", c.dueDate)
    }

    private fun supplierJson(s: SupplierEntity) = JSONObject().apply {
        put("name", s.name)
        put("phone", s.phone)
        put("address", s.address)
        put("openingBalance", s.openingBalance)
        put("totalPurchases", s.totalPurchases)
        put("totalPayments", s.totalPayments)
        put("remainingPayable", s.remainingPayable)
        put("dueDate", s.dueDate)
    }

    private fun expenseJson(e: ExpenseEntity) = JSONObject().apply {
        put("category", e.category)
        put("amount", e.amount)
        put("paymentMethod", e.paymentMethod)
        put("description", e.description)
        put("expenseDate", e.expenseDate)
    }

    private fun paymentJson(p: PaymentEntity) = JSONObject().apply {
        put("partyType", p.partyType)
        put("partyId", p.partyId)
        put("partyName", p.partyName)
        put("direction", p.direction)
        put("amount", p.amount)
        put("paymentMethod", p.paymentMethod)
        put("referenceNote", p.referenceNote)
    }

    private fun stockMovementJson(m: StockMovementEntity) = JSONObject().apply {
        put("productId", m.productId)
        put("productName", m.productName)
        put("movementType", m.movementType)
        put("quantityDelta", m.quantityDelta)
        put("reason", m.reason)
        put("referenceId", m.referenceId)
    }
}
