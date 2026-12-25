package com.example.utils

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.local.SaleEntity
import com.example.data.local.SaleItemEntity
import com.example.data.local.StoreEntity
import java.io.File
import java.io.FileOutputStream

object ReceiptPdfUtils {
    fun generateInvoicePdf(
        context: Context,
        store: StoreEntity?,
        sale: SaleEntity,
        items: List<SaleItemEntity>,
        currencyCode: String
    ): File {
        val pdf = PdfDocument()
        val pageHeight = (460 + items.size * 28).coerceAtLeast(520)
        val pageInfo = PdfDocument.PageInfo.Builder(380, pageHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.parseColor("#0F4C81")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 11f
        }
        val boldPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rightPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        var y = 36f
        canvas.drawText(store?.storeName?.ifBlank { "General Store" } ?: "General Store", 190f, y, titlePaint)
        y += 18f
        val subPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER; color = Color.parseColor("#475569") }
        if (!store?.address.isNullOrBlank()) {
            canvas.drawText(store?.address.orEmpty(), 190f, y, subPaint)
            y += 15f
        }
        if (!store?.phone.isNullOrBlank()) {
            canvas.drawText("Tel: ${store?.phone.orEmpty()}", 190f, y, subPaint)
            y += 16f
        }
        canvas.drawLine(20f, y, 360f, y, linePaint)
        y += 18f
        canvas.drawText("Invoice: ${sale.invoiceNumber}", 20f, y, boldPaint)
        canvas.drawText(CurrencyUtils.formatDateTime(sale.createdAt), 360f, y, rightPaint)
        y += 16f
        canvas.drawText("Customer: ${sale.customerName}", 20f, y, bodyPaint)
        canvas.drawText("Method: ${sale.paymentMethod}", 360f, y, rightPaint)
        y += 14f
        canvas.drawLine(20f, y, 360f, y, linePaint)
        y += 18f

        canvas.drawText("Item", 20f, y, boldPaint)
        canvas.drawText("Qty", 215f, y, boldPaint)
        canvas.drawText("Total", 360f, y, Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT })
        y += 10f
        canvas.drawLine(20f, y, 360f, y, linePaint)
        y += 18f

        items.forEach { item ->
            canvas.drawText(item.productName.take(26), 20f, y, bodyPaint)
            canvas.drawText("${CurrencyUtils.formatQty(item.quantity)} ${item.unit}", 215f, y, bodyPaint)
            canvas.drawText(CurrencyUtils.format(item.lineTotal, currencyCode), 360f, y, rightPaint)
            y += 22f
        }

        canvas.drawLine(20f, y, 360f, y, linePaint)
        y += 18f
        canvas.drawText("Subtotal", 20f, y, bodyPaint)
        canvas.drawText(CurrencyUtils.format(sale.subtotal, currencyCode), 360f, y, rightPaint)
        y += 16f
        if (sale.discountAmount > 0.0) {
            canvas.drawText("Discount", 20f, y, bodyPaint)
            canvas.drawText("-${CurrencyUtils.format(sale.discountAmount, currencyCode)}", 360f, y, rightPaint)
            y += 16f
        }
        if (sale.taxAmount > 0.0) {
            canvas.drawText("Tax", 20f, y, bodyPaint)
            canvas.drawText(CurrencyUtils.format(sale.taxAmount, currencyCode), 360f, y, rightPaint)
            y += 16f
        }
        canvas.drawText("GRAND TOTAL", 20f, y, boldPaint)
        canvas.drawText(
            CurrencyUtils.format(sale.grandTotal, currencyCode),
            360f,
            y,
            Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT; color = Color.parseColor("#0F4C81") }
        )
        y += 18f
        canvas.drawText("Paid", 20f, y, bodyPaint)
        canvas.drawText(CurrencyUtils.format(sale.paidAmount, currencyCode), 360f, y, rightPaint)
        y += 16f
        if (sale.remainingBalance > 0.0) {
            canvas.drawText("Balance Due", 20f, y, boldPaint)
            canvas.drawText(CurrencyUtils.format(sale.remainingBalance, currencyCode), 360f, y, rightPaint)
            y += 18f
        }
        y += 12f
        canvas.drawLine(20f, y, 360f, y, linePaint)
        y += 22f
        canvas.drawText(store?.receiptFooter?.ifBlank { "Thank you for shopping!" } ?: "Thank you for shopping!", 190f, y, subPaint)

        pdf.finishPage(page)
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(dir, "${sale.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun sharePdf(context: Context, pdfFile: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share PDF Invoice"))
    }

    fun shareReceiptText(
        context: Context,
        store: StoreEntity?,
        sale: SaleEntity,
        items: List<SaleItemEntity>,
        currencyCode: String
    ) {
        val sb = StringBuilder()
        sb.appendLine("*${store?.storeName?.ifBlank { "General Store" } ?: "General Store"}*")
        if (!store?.phone.isNullOrBlank()) sb.appendLine("Tel: ${store?.phone}")
        sb.appendLine("Invoice: ${sale.invoiceNumber}")
        sb.appendLine("Date: ${CurrencyUtils.formatDateTime(sale.createdAt)}")
        sb.appendLine("Customer: ${sale.customerName}")
        sb.appendLine("------------------------")
        items.forEach {
            sb.appendLine("${it.productName} x${CurrencyUtils.formatQty(it.quantity)} = ${CurrencyUtils.format(it.lineTotal, currencyCode)}")
        }
        sb.appendLine("------------------------")
        sb.appendLine("*Total: ${CurrencyUtils.format(sale.grandTotal, currencyCode)}*")
        sb.appendLine("Paid: ${CurrencyUtils.format(sale.paidAmount, currencyCode)}")
        if (sale.remainingBalance > 0.0) {
            sb.appendLine("Balance Due: ${CurrencyUtils.format(sale.remainingBalance, currencyCode)}")
        }
        sb.appendLine()
        sb.appendLine(store?.receiptFooter?.ifBlank { "Thank you for your business!" } ?: "Thank you for your business!")

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, sb.toString())
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share Receipt"))
    }

    fun shareUdhaarReminder(context: Context, storeName: String, partyName: String, balance: Double, currencyCode: String) {
        val msg = "Assalam-o-Alaikum $partyName,\nThis is a friendly reminder from $storeName that your pending balance is ${CurrencyUtils.format(balance, currencyCode)}. Thank you!"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, msg)
        }
        context.startActivity(Intent.createChooser(intent, "Send Payment Reminder"))
    }
}
