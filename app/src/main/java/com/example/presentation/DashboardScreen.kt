package com.example.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ads.AdBannerSlot
import com.example.data.local.CustomerEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SaleEntity
import com.example.data.local.StoreEntity
import com.example.presentation.components.KpiCard
import com.example.presentation.components.SearchFieldBar
import com.example.presentation.components.SyncStatusBadge
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.SkyAccent
import com.example.utils.CurrencyUtils

@Composable
fun DashboardScreen(
    store: StoreEntity?,
    metrics: DashboardMetrics,
    products: List<ProductEntity>,
    sales: List<SaleEntity>,
    customers: List<CustomerEntity>,
    currencyCode: String,
    pendingSyncCount: Int,
    onSyncClick: () -> Unit,
    onOpenRoute: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val alertCount = metrics.lowStockCount + metrics.expiringCount

    val searchResults = remember(searchQuery, products, sales, customers) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else buildList {
            products.filter { it.name.lowercase().contains(q) || it.barcode.contains(q) }.take(4).forEach {
                add(Triple("Product", it.name, "${CurrencyUtils.format(it.sellingPrice, currencyCode)} • ${CurrencyUtils.formatQty(it.currentStock)} ${it.unit}") to "products")
            }
            customers.filter { it.name.lowercase().contains(q) || it.phone.contains(q) }.take(3).forEach {
                add(Triple("Customer", it.name, "Balance: ${CurrencyUtils.format(it.outstandingBalance, currencyCode)}") to "customers")
            }
            sales.filter { it.invoiceNumber.lowercase().contains(q) || it.customerName.lowercase().contains(q) }.take(3).forEach {
                add(Triple("Bill", "${it.invoiceNumber} - ${it.customerName}", CurrencyUtils.format(it.grandTotal, currencyCode)) to "sales")
            }
        }
    }

    // 7-day sales trend array
    val weeklySales = remember(sales) {
        (6 downTo 0).map { daysAgo ->
            val start = CurrencyUtils.daysAgoMillis(daysAgo)
            val end = if (daysAgo == 0) Long.MAX_VALUE else CurrencyUtils.daysAgoMillis(daysAgo - 1)
            sales.filter { it.status == "COMPLETED" && it.createdAt in start until end }.sumOf { it.grandTotal }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Store Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).clickable { onOpenRoute("settings") }
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Storefront,
                            contentDescription = "Store",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = store?.storeName ?: stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = store?.city?.ifBlank { store.country } ?: stringResource(R.string.app_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SyncStatusBadge(pendingCount = pendingSyncCount, onClick = onSyncClick)
                    IconButton(
                        onClick = { onOpenRoute("notifications") },
                        modifier = Modifier.testTag("dashboard_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (alertCount > 0) {
                                    Badge { Text(alertCount.toString()) }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = stringResource(R.string.module_notifications))
                        }
                    }
                }
            }
        }

        // Global Search Bar
        item {
            SearchFieldBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = stringResource(R.string.global_search_hint),
                modifier = Modifier.testTag("dashboard_global_search")
            )
            if (searchResults.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        searchResults.forEach { (info, route) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { searchQuery = ""; onOpenRoute(route) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(info.second, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                    Text(info.third, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        info.first,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Hero Gradient Summary (Today's Sales & Profit)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(RoyalBlueDeep, RoyalBlue, Color(0xFF1565A6))
                        )
                    )
                    .clickable { onOpenRoute("sales") }
                    .padding(20.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.today_sales),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = CurrencyUtils.format(metrics.todaySales, currencyCode),
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                        Surface(
                            color = EmeraldBright.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.clickable { onOpenRoute("reports") }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = stringResource(R.string.today_profit),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = CurrencyUtils.format(metrics.todayProfit, currencyCode),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (metrics.todayProfit >= 0) EmeraldBright else Color(0xFFFCA5A5)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    // Mini 7-day sparkline chart
                    SalesSparkline(values = weeklySales, modifier = Modifier.fillMaxWidth().height(52.dp))
                }
            }
        }

        // Quick Actions Strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    QuickActionPill(stringResource(R.string.new_sale), Icons.Default.PointOfSale, RoyalBlue) {
                        onOpenRoute("sales")
                    }
                }
                item {
                    QuickActionPill(stringResource(R.string.add_product), Icons.Default.Inventory2, EmeraldProfit) {
                        onOpenRoute("products")
                    }
                }
                item {
                    QuickActionPill(stringResource(R.string.new_purchase), Icons.Default.ShoppingCart, Color(0xFF6366F1)) {
                        onOpenRoute("purchases")
                    }
                }
                item {
                    QuickActionPill(stringResource(R.string.add_expense), Icons.Default.Payments, CoralDanger) {
                        onOpenRoute("expenses")
                    }
                }
            }
        }

        // Remaining 11 separate clickable KPI cards in crisp 2-column rows
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(
                    label = stringResource(R.string.today_purchases),
                    value = CurrencyUtils.format(metrics.todayPurchases, currencyCode),
                    icon = Icons.Default.ShoppingCart,
                    accentColor = Color(0xFF6366F1),
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenRoute("purchases") }
                )
                KpiCard(
                    label = stringResource(R.string.today_expenses),
                    value = CurrencyUtils.format(metrics.todayExpenses, currencyCode),
                    icon = Icons.Default.Payments,
                    accentColor = CoralDanger,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenRoute("expenses") }
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(
                    label = stringResource(R.string.cash_in_hand),
                    value = CurrencyUtils.format(metrics.cashInHand, currencyCode),
                    icon = Icons.Default.AccountBalanceWallet,
                    accentColor = EmeraldProfit,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenRoute("accounting") }
                )
                KpiCard(
                    label = stringResource(R.string.total_stock_value),
                    value = CurrencyUtils.format(metrics.totalStockValue, currencyCode),
                    icon = Icons.Default.Inventory2,
                    accentColor = RoyalBlue,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenRoute("inventory") }
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(
                    label = stringResource(R.string.customer_outstanding),
                    value = CurrencyUtils.format(metrics.customerOutstanding, currencyCode),
                    icon = Icons.Default.Badge,
                    accentColor = AmberWarning,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenRoute("udhaar") }
                )
                KpiCard(
                    label = stringResource(R.string.supplier_outstanding),
                    value = CurrencyUtils.format(metrics.supplierOutstanding, currencyCode),
                    icon = Icons.Default.LocalShipping,
                    accentColor = Color(0xFF0284C7),
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenRoute("udhaar") }
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(
                    label = stringResource(R.string.total_customers),
                    value = metrics.totalCustomers.toString(),
                    icon = Icons.Default.Group,
                    accentColor = RoyalBlue,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenRoute("customers") }
                )
                KpiCard(
                    label = stringResource(R.string.total_suppliers),
                    value = metrics.totalSuppliers.toString(),
                    icon = Icons.Default.AddBusiness,
                    accentColor = Color(0xFF7C3AED),
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenRoute("suppliers") }
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(
                    label = stringResource(R.string.low_stock_products),
                    value = metrics.lowStockCount.toString(),
                    icon = Icons.Default.Warning,
                    accentColor = AmberWarning,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenRoute("inventory") }
                )
                KpiCard(
                    label = stringResource(R.string.expiring_products),
                    value = metrics.expiringCount.toString(),
                    icon = Icons.Default.EventBusy,
                    accentColor = CoralDanger,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenRoute("inventory") }
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(
                    label = stringResource(R.string.total_transactions),
                    value = metrics.totalTransactions.toString(),
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    accentColor = RoyalBlue,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenRoute("sales") }
                )
                KpiCard(
                    label = stringResource(R.string.today_profit),
                    value = CurrencyUtils.format(metrics.todayProfit, currencyCode),
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    accentColor = EmeraldProfit,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenRoute("reports") }
                )
            }
        }

        // Unobtrusive AdMob Test Banner (Dashboard only — never inside POS billing!)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.ad_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                AdBannerSlot()
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun SalesSparkline(values: List<Double>, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (values.isEmpty()) return@Canvas
        val maxVal = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
        val stepX = if (values.size > 1) size.width / (values.size - 1) else size.width
        val path = Path()
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val y = size.height - ((v / maxVal).toFloat() * (size.height - 10f)) - 5f
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            drawCircle(color = SkyAccent, radius = 4f, center = Offset(x, y))
        }
        drawPath(
            path = path,
            color = Color.White.copy(alpha = 0.9f),
            style = Stroke(width = 3.5f, cap = StrokeCap.Round)
        )
    }
}
