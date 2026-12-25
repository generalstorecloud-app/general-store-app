package com.example.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntryEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ProductEntity
import com.example.data.local.PurchaseEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.SupplierEntity
import com.example.data.repository.PurchaseCartLine
import com.example.presentation.components.EmptyModuleState
import com.example.presentation.components.StoreSubScreenTopBar
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldProfit
import com.example.utils.CurrencyUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchasesScreen(
    purchases: List<PurchaseEntity>,
    products: List<ProductEntity>,
    suppliers: List<SupplierEntity>,
    currencyCode: String,
    onCompletePurchase: (List<PurchaseCartLine>, Double, Double, Double, SupplierEntity?, () -> Unit) -> Unit,
    onBack: () -> Unit
) {
    var showNew by remember { mutableStateOf(false) }
    val cart = remember { mutableStateListOf<PurchaseCartLine>() }
    var selectedSupplier by remember { mutableStateOf<SupplierEntity?>(null) }
    var supExpanded by remember { mutableStateOf(false) }
    var prodExpanded by remember { mutableStateOf(false) }
    var qtyStr by remember { mutableStateOf("10") }
    var costStr by remember { mutableStateOf("") }
    var pickedProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var paidStr by remember { mutableStateOf("") }

    Scaffold(
        topBar = { StoreSubScreenTopBar(stringResource(R.string.module_purchases), onBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showNew = true }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.new_purchase))
            }
        }
    ) { innerPadding ->
        if (purchases.isEmpty()) {
            EmptyModuleState(
                title = stringResource(R.string.no_records),
                subtitle = "Record supplier purchases to automatically increase inventory and payables.",
                modifier = Modifier.padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier.padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(purchases, key = { it.id }) { p ->
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(p.invoiceNumber, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                Text(CurrencyUtils.format(p.totalAmount, currencyCode), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Text("${p.supplierName} • ${p.itemCount} items • ${CurrencyUtils.formatDateTime(p.createdAt)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (p.remainingPayable > 0) {
                                Text("Payable: ${CurrencyUtils.format(p.remainingPayable, currencyCode)}", style = MaterialTheme.typography.labelSmall, color = CoralDanger)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNew) {
        val total = CurrencyUtils.roundMoney(cart.sumOf { it.lineTotal })
        AlertDialog(
            onDismissRequest = { showNew = false },
            title = { Text(stringResource(R.string.new_purchase)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(expanded = supExpanded, onExpandedChange = { supExpanded = !supExpanded }) {
                        OutlinedTextField(
                            value = selectedSupplier?.name ?: "General Supplier",
                            onValueChange = {}, readOnly = true,
                            label = { Text(stringResource(R.string.module_suppliers)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(supExpanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(expanded = supExpanded, onDismissRequest = { supExpanded = false }) {
                            DropdownMenuItem(text = { Text("General Supplier") }, onClick = { selectedSupplier = null; supExpanded = false })
                            suppliers.forEach { s ->
                                DropdownMenuItem(text = { Text(s.name) }, onClick = { selectedSupplier = s; supExpanded = false })
                            }
                        }
                    }

                    ExposedDropdownMenuBox(expanded = prodExpanded, onExpandedChange = { prodExpanded = !prodExpanded }) {
                        OutlinedTextField(
                            value = pickedProduct?.name ?: "Select Product",
                            onValueChange = {}, readOnly = true,
                            label = { Text(stringResource(R.string.nav_products)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(prodExpanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(expanded = prodExpanded, onDismissRequest = { prodExpanded = false }) {
                            products.forEach { pr ->
                                DropdownMenuItem(text = { Text(pr.name) }, onClick = {
                                    pickedProduct = pr
                                    costStr = pr.purchasePrice.toString()
                                    prodExpanded = false
                                })
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = qtyStr, onValueChange = { qtyStr = it }, label = { Text(stringResource(R.string.quantity)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = costStr, onValueChange = { costStr = it }, label = { Text(stringResource(R.string.purchase_price)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedButton(onClick = {
                        val pr = pickedProduct
                        val q = qtyStr.toDoubleOrNull() ?: 0.0
                        val c = costStr.toDoubleOrNull() ?: 0.0
                        if (pr != null && q > 0) {
                            cart.add(PurchaseCartLine(pr, q, c))
                            paidStr = cart.sumOf { it.lineTotal }.toString()
                        }
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("+ Add to Purchase")
                    }
                    cart.forEach { line ->
                        Text("• ${line.product.name} x${CurrencyUtils.formatQty(line.quantity)} = ${CurrencyUtils.format(line.lineTotal, currencyCode)}", style = MaterialTheme.typography.labelMedium)
                    }
                    Text("${stringResource(R.string.grand_total)}: ${CurrencyUtils.format(total, currencyCode)}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    OutlinedTextField(value = paidStr, onValueChange = { paidStr = it }, label = { Text(stringResource(R.string.amount_received) + " (Paid)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (cart.isNotEmpty()) {
                        onCompletePurchase(cart.toList(), 0.0, 0.0, paidStr.toDoubleOrNull() ?: total, selectedSupplier) {
                            cart.clear()
                            showNew = false
                        }
                    }
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { showNew = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
fun InventoryScreen(
    products: List<ProductEntity>,
    movements: List<StockMovementEntity>,
    currencyCode: String,
    onAdjustStock: (ProductEntity, String, Double, String) -> Unit,
    onBack: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var adjustTarget by remember { mutableStateOf<ProductEntity?>(null) }
    var movType by remember { mutableStateOf("STOCK_IN") }
    var qtyStr by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }

    Scaffold(topBar = { StoreSubScreenTopBar(stringResource(R.string.module_inventory), onBack) }) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.current_stock)) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.movement_history)) })
            }
            if (tab == 0) {
                if (products.isEmpty()) {
                    EmptyModuleState(stringResource(R.string.no_records), stringResource(R.string.empty_products_tip))
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(products, key = { it.id }) { p ->
                            val isLow = p.currentStock <= p.minStock
                            val isExp = CurrencyUtils.isExpiringWithinDays(p.expiryDate, 30)
                            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Stock: ${CurrencyUtils.formatQty(p.currentStock)} ${p.unit} • Value: ${CurrencyUtils.format(p.currentStock * p.purchasePrice, currencyCode)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isLow) CoralDanger else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (isExp) Text("Expiry: ${p.expiryDate}", style = MaterialTheme.typography.labelSmall, color = CoralDanger)
                                    }
                                    IconButton(onClick = { adjustTarget = p; qtyStr = ""; reason = "" }) {
                                        Icon(Icons.Default.SwapVert, contentDescription = stringResource(R.string.stock_adjustment))
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(movements, key = { it.id }) { m ->
                        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.productName, style = MaterialTheme.typography.titleSmall)
                                    Text("${m.movementType} • ${m.reason}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(CurrencyUtils.formatDateTime(m.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    "${if (m.quantityDelta >= 0) "+" else ""}${CurrencyUtils.formatQty(m.quantityDelta)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (m.quantityDelta >= 0) EmeraldProfit else CoralDanger
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (adjustTarget != null) {
        AlertDialog(
            onDismissRequest = { adjustTarget = null },
            title = { Text("${stringResource(R.string.stock_adjustment)}: ${adjustTarget?.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("STOCK_IN", "STOCK_OUT", "DAMAGED", "EXPIRED").forEach { t ->
                            item { FilterChip(selected = movType == t, onClick = { movType = t }, label = { Text(t, style = MaterialTheme.typography.labelSmall) }) }
                        }
                    }
                    OutlinedTextField(value = qtyStr, onValueChange = { qtyStr = it }, label = { Text(stringResource(R.string.quantity)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text(stringResource(R.string.reason)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val q = qtyStr.toDoubleOrNull() ?: 0.0
                    val prod = adjustTarget
                    if (prod != null && q > 0 && reason.isNotBlank()) {
                        onAdjustStock(prod, movType, q, reason)
                        adjustTarget = null
                    }
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { adjustTarget = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

private val EXPENSE_CATS = listOf("Shop Rent", "Electricity", "Water", "Internet", "Employee Salaries", "Transportation", "Maintenance", "Packaging", "Other")

@Composable
fun ExpensesScreen(
    expenses: List<ExpenseEntity>,
    currencyCode: String,
    onSaveExpense: (String, Double, String, String) -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    onBack: () -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("Electricity") }
    var amountStr by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("CASH") }
    var desc by remember { mutableStateOf("") }

    Scaffold(
        topBar = { StoreSubScreenTopBar(stringResource(R.string.module_expenses), onBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_expense))
            }
        }
    ) { innerPadding ->
        if (expenses.isEmpty()) {
            EmptyModuleState(stringResource(R.string.no_records), "Track rent, bills, salaries, and daily shop expenses.", modifier = Modifier.padding(innerPadding))
        } else {
            LazyColumn(modifier = Modifier.padding(innerPadding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(expenses, key = { it.id }) { e ->
                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(e.category, style = MaterialTheme.typography.titleMedium)
                                Text("${e.paymentMethod} • ${e.expenseDate}${if (e.description.isNotBlank()) " • ${e.description}" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(CurrencyUtils.format(e.amount, currencyCode), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = CoralDanger)
                            IconButton(onClick = { onDeleteExpense(e) }) {
                                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete), tint = CoralDanger)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(stringResource(R.string.add_expense)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text(stringResource(R.string.expense_category)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(EXPENSE_CATS) { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c, style = MaterialTheme.typography.labelSmall) }) }
                    }
                    OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text(stringResource(R.string.amount)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CASH", "BANK", "DIGITAL").forEach { m -> FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) }) }
                    }
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text(stringResource(R.string.description)) }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (amt > 0) {
                        onSaveExpense(category, amt, method, desc)
                        amountStr = ""; desc = ""; showAdd = false
                    }
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
fun AccountingScreen(
    entries: List<AccountEntryEntity>,
    currencyCode: String,
    onBack: () -> Unit
) {
    fun netBalance(acct: String, debitPositive: Boolean = true): Double {
        val deb = entries.filter { it.accountType == acct && it.entryType == "DEBIT" }.sumOf { it.amount }
        val cred = entries.filter { it.accountType == acct && it.entryType == "CREDIT" }.sumOf { it.amount }
        return CurrencyUtils.roundMoney(if (debitPositive) deb - cred else cred - deb)
    }

    Scaffold(topBar = { StoreSubScreenTopBar(stringResource(R.string.module_accounting), onBack) }) { innerPadding ->
        LazyColumn(modifier = Modifier.padding(innerPadding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.daily_cash_book), style = MaterialTheme.typography.titleMedium)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.cash_in_hand)); Text(CurrencyUtils.format(netBalance("CASH"), currencyCode), fontWeight = FontWeight.Bold, color = EmeraldProfit)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Bank Account"); Text(CurrencyUtils.format(netBalance("BANK"), currencyCode), fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Digital Wallet"); Text(CurrencyUtils.format(netBalance("DIGITAL"), currencyCode), fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.accounts_receivable)); Text(CurrencyUtils.format(netBalance("RECEIVABLE"), currencyCode), fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.accounts_payable)); Text(CurrencyUtils.format(netBalance("PAYABLE", false), currencyCode), fontWeight = FontWeight.Bold, color = CoralDanger)
                        }
                    }
                }
            }
            item { Text("Double-Entry Ledger", style = MaterialTheme.typography.titleMedium) }
            items(entries, key = { it.id }) { e ->
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(e.description, style = MaterialTheme.typography.titleSmall)
                            Text("${e.accountType} • ${e.entryType} • ${CurrencyUtils.formatDateTime(e.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(
                            color = if (e.entryType == "DEBIT") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                CurrencyUtils.format(e.amount, currencyCode),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (e.entryType == "DEBIT") EmeraldProfit else CoralDanger,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
