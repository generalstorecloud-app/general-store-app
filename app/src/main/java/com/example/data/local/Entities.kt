package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "store_profile")
data class StoreEntity(
    @PrimaryKey val userId: String,
    val storeName: String,
    val ownerName: String,
    val country: String = "Pakistan",
    val city: String = "",
    val currency: String = "PKR",
    val language: String = "en",
    val address: String = "",
    val phone: String = "",
    val taxPercent: Double = 0.0,
    val receiptFooter: String = "Thank you for your business!",
    val logoUri: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "products",
    indices = [Index("userId"), Index("barcode"), Index("category")]
)
data class ProductEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val barcode: String = "",
    val sku: String = "",
    val category: String = "General",
    val brand: String = "",
    val purchasePrice: Double,
    val sellingPrice: Double,
    val wholesalePrice: Double = 0.0,
    val unit: String = "Piece",
    val currentStock: Double = 0.0,
    val minStock: Double = 5.0,
    val expiryDate: String = "",
    val description: String = "",
    val imageUri: String = "",
    val status: String = "ACTIVE",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sales",
    indices = [Index("userId"), Index("createdAt"), Index("customerId")]
)
data class SaleEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val invoiceNumber: String,
    val customerId: String = "",
    val customerName: String = "Walk-in Customer",
    val subtotal: Double,
    val discountAmount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val grandTotal: Double,
    val costOfGoodsSold: Double,
    val grossProfit: Double,
    val paidAmount: Double,
    val remainingBalance: Double,
    val paymentMethod: String, // CASH, BANK, DIGITAL, CREDIT
    val status: String = "COMPLETED", // COMPLETED, RETURNED, CANCELLED
    val itemsSummary: String = "",
    val itemCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sale_items",
    indices = [Index("saleId"), Index("productId")]
)
data class SaleItemEntity(
    @PrimaryKey val id: String,
    val saleId: String,
    val productId: String,
    val productName: String,
    val unit: String,
    val quantity: Double,
    val unitPrice: Double,
    val purchasePrice: Double,
    val itemDiscount: Double = 0.0,
    val lineTotal: Double
)

@Entity(
    tableName = "purchases",
    indices = [Index("userId"), Index("createdAt"), Index("supplierId")]
)
data class PurchaseEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val invoiceNumber: String,
    val supplierId: String = "",
    val supplierName: String = "General Supplier",
    val subtotal: Double,
    val discountAmount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val totalAmount: Double,
    val paidAmount: Double,
    val remainingPayable: Double,
    val status: String = "COMPLETED", // COMPLETED, RETURNED
    val itemCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "purchase_items",
    indices = [Index("purchaseId"), Index("productId")]
)
data class PurchaseItemEntity(
    @PrimaryKey val id: String,
    val purchaseId: String,
    val productId: String,
    val productName: String,
    val quantity: Double,
    val purchasePrice: Double,
    val lineTotal: Double
)

@Entity(
    tableName = "customers",
    indices = [Index("userId"), Index("name")]
)
data class CustomerEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val phone: String = "",
    val whatsapp: String = "",
    val address: String = "",
    val openingBalance: Double = 0.0,
    val totalPurchases: Double = 0.0,
    val totalPayments: Double = 0.0,
    val outstandingBalance: Double = 0.0,
    val dueDate: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "suppliers",
    indices = [Index("userId"), Index("name")]
)
data class SupplierEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val phone: String = "",
    val address: String = "",
    val openingBalance: Double = 0.0,
    val totalPurchases: Double = 0.0,
    val totalPayments: Double = 0.0,
    val remainingPayable: Double = 0.0,
    val dueDate: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "expenses",
    indices = [Index("userId"), Index("createdAt")]
)
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val category: String,
    val amount: Double,
    val paymentMethod: String = "CASH",
    val description: String = "",
    val expenseDate: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "payments",
    indices = [Index("userId"), Index("partyId"), Index("createdAt")]
)
data class PaymentEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val partyType: String, // CUSTOMER, SUPPLIER
    val partyId: String,
    val partyName: String = "",
    val direction: String, // IN, OUT
    val amount: Double,
    val paymentMethod: String = "CASH",
    val referenceNote: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "stock_movements",
    indices = [Index("userId"), Index("productId"), Index("createdAt")]
)
data class StockMovementEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val productId: String,
    val productName: String,
    val movementType: String, // STOCK_IN, STOCK_OUT, ADJUSTMENT, DAMAGED, EXPIRED, RETURN_IN, RETURN_OUT
    val quantityDelta: Double,
    val reason: String,
    val referenceId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "account_entries",
    indices = [Index("userId"), Index("createdAt"), Index("accountType")]
)
data class AccountEntryEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val accountType: String, // CASH, BANK, DIGITAL, REVENUE, COGS, EXPENSE, RECEIVABLE, PAYABLE
    val entryType: String, // DEBIT, CREDIT
    val amount: Double,
    val description: String,
    val referenceId: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sync_queue",
    indices = [Index("userId"), Index("status")]
)
data class SyncQueueEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val entityType: String, // store, products, sales, purchases, customers, suppliers, expenses, payments, inventory, settings
    val entityId: String,
    val operation: String, // UPSERT, UPDATE, DELETE
    val payloadJson: String,
    val status: String = "PENDING", // PENDING, FAILED
    val retryCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "custom_options",
    indices = [Index("userId"), Index("optionType")]
)
data class CustomOptionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val optionType: String, // UNIT, CATEGORY, EXPENSE_CATEGORY, PAYMENT_METHOD
    val label: String
)
