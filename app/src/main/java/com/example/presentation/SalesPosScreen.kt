package com.example.presentation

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CustomerEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SaleItemEntity
import com.example.data.local.StoreEntity
import com.example.data.repository.CartLine
import com.example.presentation.components.EmptyModuleState
import com.example.presentation.components.SearchFieldBar
import com.example.utils.CurrencyUtils
import com.example.utils.ReceiptPdfUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesPosScreen(
    store: StoreEntity?,
    products: List<ProductEntity>,
    sales: List<SaleEntity>,
    customers: List<CustomerEntity>,
    currencyCode: String,
    defaultTaxPercent: Double,
    lastCompletedSale: SaleEntity?,
    lastCompletedSaleItems: List<SaleItemEntity>,
    onDismissCompletedSale: () -> Unit,
    onCompleteSale: (
        cart: List<CartLine>,
        discount: Double,
        taxPercent: Double,
        method: String,
        received: Double,
        customer: CustomerEntity?,
        onSuccess: () -> Unit
    ) -> Unit,
    onReturnSale: (SaleEntity) -> Unit,
    onLoadSaleItems: (SaleEntity, (List<SaleItemEntity>) -> Unit) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    val cart = remember { mutableStateListOf<CartLine>() }
    var billDiscountStr by remember { mutableStateOf("") }
    var taxStr by remember { mutableStateOf(if (defaultTaxPercent > 0) defaultTaxPercent.toString() else "0") }
    var paymentMethod by remember { mutableStateOf("CASH") }
    var selectedCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var customerMenuExpanded by remember { mutableStateOf(false) }
    var receivedStr by remember { mutableStateOf("") }
    var showCheckoutDialog by remember { mutableStateOf(false) }

    val subtotal = CurrencyUtils.roundMoney(cart.sumOf { it.lineTotal })
    val discount = billDiscountStr.toDoubleOrNull()?.coerceIn(0.0, subtotal) ?: 0.0
    val taxPercent = taxStr.toDoubleOrNull()?.coerceIn(0.0, 50.0) ?: 0.0
    val taxAmount = CurrencyUtils.roundMoney((subtotal - discount).coerceAtLeast(0.0) * (taxPercent / 100.0))
    val grandTotal = CurrencyUtils.roundMoney((subtotal - discount).coerceAtLeast(0.0) + taxAmount)

    val filteredProducts = remember(products, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) products
        else products.filter {
            it.name.lowercase().contains(q) || it.barcode.lowercase().contains(q) || it.sku.lowercase().contains(q)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(stringResource(R.string.pos_title)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(stringResource(R.string.sales_history)) }
            )
        }

        if (selectedTab == 0) {
            Column(modifier = Modifier.weight(1f)) {
                SearchFieldBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = stringResource(R.string.global_search_hint),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )

                if (filteredProducts.isEmpty()) {
                    EmptyModuleState(
                        title = stringResource(R.string.no_records),
                        subtitle = stringResource(R.string.empty_products_tip)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredProducts, key = { it.id }) { prod ->
                            val inCart = cart.firstOrNull { it.product.id == prod.id }
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = prod.currentStock > 0.0) {
                                        val idx = cart.indexOfFirst { it.product.id == prod.id }
                                        if (idx >= 0) {
                                            val curr = cart[idx]
                                            if (curr.quantity + 1.0 <= prod.currentStock) {
                                                cart[idx] = curr.copy(quantity = curr.quantity + 1.0)
                                            }
                                        } else {
                                            cart.add(CartLine(prod, 1.0))
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(prod.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${CurrencyUtils.format(prod.sellingPrice, currencyCode)} / ${prod.unit} • Stock: ${CurrencyUtils.formatQty(prod.currentStock)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (prod.currentStock <= prod.minStock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (inCart != null) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = {
                                                val idx = cart.indexOfFirst { it.product.id == prod.id }
                                                if (idx >= 0) {
                                                    if (cart[idx].quantity <= 1.0) cart.removeAt(idx)
                                                    else cart[idx] = cart[idx].copy(quantity = cart[idx].quantity - 1.0)
                                                }
                                            }) {
                                                Icon(Icons.Default.Remove, contentDescription = "Decrease")
                                            }
                                            Text(
                                                CurrencyUtils.formatQty(inCart.quantity),
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                            )
                                            IconButton(onClick = {
                                                val idx = cart.indexOfFirst { it.product.id == prod.id }
                                                if (idx >= 0 && cart[idx].quantity + 1.0 <= prod.currentStock) {
                                                    cart[idx] = cart[idx].copy(quantity = cart[idx].quantity + 1.0)
                                                }
                                            }) {
                                                Icon(Icons.Default.Add, contentDescription = "Increase")
                                            }
                                        }
                                    } else {
                                        Surface(
                                            color = if (prod.currentStock > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                if (prod.currentStock > 0) "+ Add" else stringResource(R.string.out_of_stock_badge),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (prod.currentStock > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Checkout Summary Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                "${cart.size} items • ${stringResource(R.string.grand_total)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                CurrencyUtils.format(grandTotal, currencyCode),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Button(
                            onClick = {
                                receivedStr = if (paymentMethod == "CREDIT") "0" else grandTotal.toString()
                                showCheckoutDialog = true
                            },
                            enabled = cart.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(50.dp).testTag("pos_checkout_button")
                        ) {
                            Text(stringResource(R.string.complete_sale))
                        }
                    }
                }
            }
        } else {
            // Sales History Tab
            if (sales.isEmpty()) {
                EmptyModuleState(
                    title = stringResource(R.string.no_records),
                    subtitle = stringResource(R.string.empty_cart)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(sales, key = { it.id }) { sale ->
                        val isReturned = sale.status == "RETURNED"
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(sale.invoiceNumber, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                    Surface(
                                        color = if (isReturned) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            sale.status,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isReturned) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("${sale.customerName} • ${sale.paymentMethod} • ${CurrencyUtils.formatDateTime(sale.createdAt)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (sale.itemsSummary.isNotBlank()) {
                                    Text(sale.itemsSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(CurrencyUtils.format(sale.grandTotal, currencyCode), style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                                        if (sale.remainingBalance > 0) {
                                            Text("Due: ${CurrencyUtils.format(sale.remainingBalance, currencyCode)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            onLoadSaleItems(sale) { items ->
                                                val pdf = ReceiptPdfUtils.generateInvoicePdf(context, store, sale, items, currencyCode)
                                                ReceiptPdfUtils.sharePdf(context, pdf)
                                            }
                                        }) {
                                            Icon(Icons.Default.PictureAsPdf, contentDescription = stringResource(R.string.export_pdf))
                                        }
                                        IconButton(onClick = {
                                            onLoadSaleItems(sale) { items ->
                                                ReceiptPdfUtils.shareReceiptText(context, store, sale, items, currencyCode)
                                            }
                                        }) {
                                            Icon(Icons.Default.Share, contentDescription = stringResource(R.string.share_whatsapp))
                                        }
                                        if (!isReturned) {
                                            IconButton(onClick = { onReturnSale(sale) }) {
                                                Icon(Icons.Default.Undo, contentDescription = stringResource(R.string.return_sale), tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Checkout Modal Dialog
    if (showCheckoutDialog) {
        val received = receivedStr.toDoubleOrNull() ?: 0.0
        val balanceDue = CurrencyUtils.roundMoney((grandTotal - received).coerceAtLeast(0.0))
        val change = CurrencyUtils.roundMoney((received - grandTotal).coerceAtLeast(0.0))

        AlertDialog(
            onDismissRequest = { showCheckoutDialog = false },
            title = { Text(stringResource(R.string.complete_sale)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("${stringResource(R.string.subtotal)}: ${CurrencyUtils.format(subtotal, currencyCode)}", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = billDiscountStr,
                            onValueChange = { billDiscountStr = it },
                            label = { Text(stringResource(R.string.discount)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = taxStr,
                            onValueChange = { taxStr = it },
                            label = { Text("${stringResource(R.string.tax)} %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        "${stringResource(R.string.grand_total)}: ${CurrencyUtils.format(grandTotal, currencyCode)}",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CASH", "BANK", "DIGITAL", "CREDIT").forEach { m ->
                            FilterChip(
                                selected = paymentMethod == m,
                                onClick = {
                                    paymentMethod = m
                                    receivedStr = if (m == "CREDIT") "0" else grandTotal.toString()
                                },
                                label = { Text(m, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = customerMenuExpanded,
                        onExpandedChange = { customerMenuExpanded = !customerMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedCustomer?.name ?: stringResource(R.string.walk_in_customer),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.module_customers)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerMenuExpanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = customerMenuExpanded,
                            onDismissRequest = { customerMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.walk_in_customer)) },
                                onClick = { selectedCustomer = null; customerMenuExpanded = false }
                            )
                            customers.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text("${c.name} (${CurrencyUtils.format(c.outstandingBalance, currencyCode)})") },
                                    onClick = { selectedCustomer = c; customerMenuExpanded = false }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = receivedStr,
                        onValueChange = { receivedStr = it },
                        label = { Text(stringResource(R.string.amount_received)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (balanceDue > 0) {
                        Text("${stringResource(R.string.remaining_balance)}: ${CurrencyUtils.format(balanceDue, currencyCode)}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
                    } else if (change > 0) {
                        Text("${stringResource(R.string.change_to_return)}: ${CurrencyUtils.format(change, currencyCode)}", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelLarge)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCompleteSale(
                            cart.toList(),
                            discount,
                            taxPercent,
                            paymentMethod,
                            received,
                            selectedCustomer
                        ) {
                            cart.clear()
                            billDiscountStr = ""
                            showCheckoutDialog = false
                        }
                    }
                ) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showCheckoutDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    // Sale Completed Receipt Dialog
    if (lastCompletedSale != null) {
        AlertDialog(
            onDismissRequest = onDismissCompletedSale,
            icon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(36.dp)) },
            title = { Text(stringResource(R.string.sale_completed)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${lastCompletedSale.invoiceNumber} — ${lastCompletedSale.customerName}", style = MaterialTheme.typography.titleMedium)
                    Text("${stringResource(R.string.grand_total)}: ${CurrencyUtils.format(lastCompletedSale.grandTotal, currencyCode)}", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                    Text("${stringResource(R.string.amount_received)}: ${CurrencyUtils.format(lastCompletedSale.paidAmount, currencyCode)}", style = MaterialTheme.typography.bodyMedium)
                    if (lastCompletedSale.remainingBalance > 0) {
                        Text("${stringResource(R.string.remaining_balance)}: ${CurrencyUtils.format(lastCompletedSale.remainingBalance, currencyCode)}", color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val pdf = ReceiptPdfUtils.generateInvoicePdf(context, store, lastCompletedSale, lastCompletedSaleItems, currencyCode)
                                ReceiptPdfUtils.sharePdf(context, pdf)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.export_pdf))
                        }
                        OutlinedButton(
                            onClick = {
                                ReceiptPdfUtils.shareReceiptText(context, store, lastCompletedSale, lastCompletedSaleItems, currencyCode)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.share_whatsapp))
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = onDismissCompletedSale) { Text(stringResource(R.string.close)) }
            }
        )
    }
}
