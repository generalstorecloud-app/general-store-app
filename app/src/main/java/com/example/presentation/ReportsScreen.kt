package com.example.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ExpenseEntity
import com.example.data.local.ProductEntity
import com.example.data.local.PurchaseEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SaleItemEntity
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.RoyalBlue
import com.example.utils.CsvUtils
import com.example.utils.CurrencyUtils

@Composable
fun ReportsScreen(
    sales: List<SaleEntity>,
    completedSaleItems: List<SaleItemEntity>,
    purchases: List<PurchaseEntity>,
    expenses: List<ExpenseEntity>,
    products: List<ProductEntity>,
    currencyCode: String
) {
    val context = LocalContext.current
    var periodDays by remember { mutableIntStateOf(0) } // 0=Today, 7, 30, 365

    val cutoff = remember(periodDays) {
        if (periodDays == 0) CurrencyUtils.startOfTodayMillis() else CurrencyUtils.daysAgoMillis(periodDays)
    }

    val filteredSales = remember(sales, cutoff) {
        sales.filter { it.status == "COMPLETED" && it.createdAt >= cutoff }
    }
    val filteredPurchases = remember(purchases, cutoff) {
        purchases.filter { it.status == "COMPLETED" && it.createdAt >= cutoff }
    }
    val filteredExpenses = remember(expenses, cutoff) {
        expenses.filter { it.createdAt >= cutoff }
    }

    val revenue = CurrencyUtils.roundMoney(filteredSales.sumOf { it.grandTotal })
    val cogs = CurrencyUtils.roundMoney(filteredSales.sumOf { it.costOfGoodsSold })
    val grossProfit = CurrencyUtils.roundMoney(filteredSales.sumOf { it.grossProfit })
    val totalExpenses = CurrencyUtils.roundMoney(filteredExpenses.sumOf { it.amount })
    val netProfit = CurrencyUtils.roundMoney(grossProfit - totalExpenses)
    val totalPurchases = CurrencyUtils.roundMoney(filteredPurchases.sumOf { it.totalAmount })

    val topProducts = remember(completedSaleItems) {
        completedSaleItems
            .groupBy { it.productName }
            .map { (name, list) -> name to list.sumOf { it.quantity } }
            .sortedByDescending { it.second }
            .take(5)
    }
    val lowStockList = remember(products) { products.filter { it.currentStock <= it.minStock }.take(6) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.nav_reports), style = MaterialTheme.typography.headlineSmall)
                Button(
                    onClick = {
                        val file = CsvUtils.exportSalesCsv(context, filteredSales)
                        CsvUtils.shareFile(context, file, "text/csv", "Export Sales Report CSV")
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.export_csv))
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    0 to stringResource(R.string.period_today),
                    7 to stringResource(R.string.period_week),
                    30 to stringResource(R.string.period_month),
                    365 to stringResource(R.string.period_year)
                ).forEach { (days, label) ->
                    FilterChip(
                        selected = periodDays == days,
                        onClick = { periodDays = days },
                        label = { Text(label) }
                    )
                }
            }
        }

        // Visual comparison bar chart
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.sales_trend), style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(12.dp))
                    val barData = listOf(
                        Triple("Sales", revenue, RoyalBlue),
                        Triple("COGS", cogs, MaterialTheme.colorScheme.tertiary),
                        Triple("Purchases", totalPurchases, MaterialTheme.colorScheme.primary),
                        Triple("Expenses", totalExpenses, CoralDanger),
                        Triple("Net Profit", netProfit.coerceAtLeast(0.0), EmeraldProfit)
                    )
                    val maxVal = (barData.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)
                    Canvas(modifier = Modifier.fillMaxWidth().height(130.dp)) {
                        val slot = size.width / barData.size
                        val barWidth = slot * 0.56f
                        barData.forEachIndexed { idx, (_, value, color) ->
                            val heightRatio = (value / maxVal).toFloat().coerceIn(0f, 1f)
                            val h = (size.height - 16f) * heightRatio
                            val x = idx * slot + (slot - barWidth) / 2f
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(x, size.height - h),
                                size = Size(barWidth, h.coerceAtLeast(6f)),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        barData.forEach { (label, _, _) ->
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Strict Financial Profit & Loss Breakdown
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.net_profit) + " Statement", style = MaterialTheme.typography.titleMedium)
                    ReportRow(stringResource(R.string.revenue), CurrencyUtils.format(revenue, currencyCode), RoyalBlue)
                    ReportRow(stringResource(R.string.cogs), "-${CurrencyUtils.format(cogs, currencyCode)}", MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider()
                    ReportRow(stringResource(R.string.gross_profit), CurrencyUtils.format(grossProfit, currencyCode), EmeraldProfit, bold = true)
                    ReportRow(stringResource(R.string.operating_expenses), "-${CurrencyUtils.format(totalExpenses, currencyCode)}", CoralDanger)
                    HorizontalDivider()
                    ReportRow(
                        stringResource(R.string.net_profit),
                        CurrencyUtils.format(netProfit, currencyCode),
                        if (netProfit >= 0) EmeraldProfit else CoralDanger,
                        bold = true
                    )
                }
            }
        }

        if (topProducts.isNotEmpty()) {
            item { Text(stringResource(R.string.best_selling), style = MaterialTheme.typography.titleMedium) }
            items(topProducts) { (name, qty) ->
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name, style = MaterialTheme.typography.bodyLarge)
                        Text("${CurrencyUtils.formatQty(qty)} sold", style = MaterialTheme.typography.labelLarge, color = RoyalBlue)
                    }
                }
            }
        }

        if (lowStockList.isNotEmpty()) {
            item { Text(stringResource(R.string.slow_moving), style = MaterialTheme.typography.titleMedium) }
            items(lowStockList) { prod ->
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(prod.name, style = MaterialTheme.typography.bodyLarge)
                        Text("${CurrencyUtils.formatQty(prod.currentStock)} ${prod.unit}", style = MaterialTheme.typography.labelLarge, color = CoralDanger)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (bold) MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium)
        Text(value, style = if (bold) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium, color = valueColor)
    }
}
