package com.example.utils

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.local.ProductEntity
import com.example.data.local.SaleEntity
import java.io.File
import java.util.UUID

object CsvUtils {
    private fun escape(value: String): String {
        val clean = value.replace("\"", "\"\"")
        return "\"$clean\""
    }

    fun exportProductsCsv(context: Context, products: List<ProductEntity>): File {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(dir, "products_export_${CurrencyUtils.formatDate(System.currentTimeMillis())}.csv")
        val sb = StringBuilder()
        sb.appendLine("Name,Barcode,SKU,Category,Brand,PurchasePrice,SellingPrice,WholesalePrice,Unit,CurrentStock,MinStock,ExpiryDate")
        products.forEach { p ->
            sb.appendLine(
                listOf(
                    escape(p.name), escape(p.barcode), escape(p.sku), escape(p.category),
                    escape(p.brand), p.purchasePrice, p.sellingPrice, p.wholesalePrice,
                    escape(p.unit), p.currentStock, p.minStock, escape(p.expiryDate)
                ).joinToString(",")
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun exportSalesCsv(context: Context, sales: List<SaleEntity>): File {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(dir, "sales_report_${CurrencyUtils.formatDate(System.currentTimeMillis())}.csv")
        val sb = StringBuilder()
        sb.appendLine("Invoice,Customer,Date,Subtotal,Discount,Tax,GrandTotal,COGS,GrossProfit,Paid,Balance,Method,Status")
        sales.forEach { s ->
            sb.appendLine(
                listOf(
                    escape(s.invoiceNumber), escape(s.customerName), escape(CurrencyUtils.formatDateTime(s.createdAt)),
                    s.subtotal, s.discountAmount, s.taxAmount, s.grandTotal, s.costOfGoodsSold,
                    s.grossProfit, s.paidAmount, s.remainingBalance, escape(s.paymentMethod), escape(s.status)
                ).joinToString(",")
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file
    }

    fun parseProductsCsv(csvText: String, userId: String): List<ProductEntity> {
        val lines = csvText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()
        val dataLines = if (lines.first().lowercase().contains("name")) lines.drop(1) else lines
        val now = System.currentTimeMillis()
        return dataLines.mapNotNull { line ->
            val cols = splitCsvLine(line)
            val name = cols.getOrNull(0)?.trim().orEmpty()
            if (name.isEmpty()) return@mapNotNull null
            ProductEntity(
                id = UUID.randomUUID().toString(),
                userId = userId,
                name = name,
                barcode = cols.getOrNull(1)?.trim().orEmpty(),
                sku = cols.getOrNull(2)?.trim().orEmpty().ifBlank { BarcodeUtils.sanitizeSku(name) },
                category = cols.getOrNull(3)?.trim().orEmpty().ifBlank { "General" },
                brand = cols.getOrNull(4)?.trim().orEmpty(),
                purchasePrice = cols.getOrNull(5)?.toDoubleOrNull() ?: 0.0,
                sellingPrice = cols.getOrNull(6)?.toDoubleOrNull() ?: 0.0,
                wholesalePrice = cols.getOrNull(7)?.toDoubleOrNull() ?: 0.0,
                unit = cols.getOrNull(8)?.trim().orEmpty().ifBlank { "Piece" },
                currentStock = cols.getOrNull(9)?.toDoubleOrNull() ?: 0.0,
                minStock = cols.getOrNull(10)?.toDoubleOrNull() ?: 5.0,
                expiryDate = cols.getOrNull(11)?.trim().orEmpty(),
                createdAt = now,
                updatedAt = now
            )
        }
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }
}
