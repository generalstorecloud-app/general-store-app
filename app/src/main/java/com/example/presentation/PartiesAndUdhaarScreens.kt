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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CustomerEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.StoreEntity
import com.example.data.local.SupplierEntity
import com.example.presentation.components.EmptyModuleState
import com.example.presentation.components.StoreSubScreenTopBar
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldProfit
import com.example.utils.CurrencyUtils
import com.example.utils.ReceiptPdfUtils

@Composable
fun CustomersScreen(
    store: StoreEntity?,
    customers: List<CustomerEntity>,
    currencyCode: String,
    onAddCustomer: (String, String, String, String, Double, String) -> Unit,
    onRecordPayment: (CustomerEntity, Double, String, String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var showAdd by remember { mutableStateOf(false) }
    var payTarget by remember { mutableStateOf<CustomerEntity?>(null) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var whatsapp by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var opening by remember { mutableStateOf("0") }
    var dueDate by remember { mutableStateOf("") }

    Scaffold(
        topBar = { StoreSubScreenTopBar(stringResource(R.string.module_customers), onBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_customer))
            }
        }
    ) { innerPadding ->
        if (customers.isEmpty()) {
            EmptyModuleState(stringResource(R.string.no_records), "Add customers to track sales history, Udhaar balances, and WhatsApp reminders.", modifier = Modifier.padding(innerPadding))
        } else {
            LazyColumn(modifier = Modifier.padding(innerPadding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(customers, key = { it.id }) { c ->
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                if (c.phone.isNotBlank()) Text(c.phone, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "Udhaar: ${CurrencyUtils.format(c.outstandingBalance, currencyCode)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (c.outstandingBalance > 0) AmberWarning else EmeraldProfit
                                )
                            }
                            if (c.outstandingBalance > 0) {
                                IconButton(onClick = {
                                    ReceiptPdfUtils.shareUdhaarReminder(context, store?.storeName ?: "General Store", c.name, c.outstandingBalance, currencyCode)
                                }) {
                                    Icon(Icons.Default.Share, contentDescription = stringResource(R.string.send_reminder))
                                }
                                IconButton(onClick = { payTarget = c }) {
                                    Icon(Icons.Default.Payments, contentDescription = stringResource(R.string.record_payment), tint = EmeraldProfit)
                                }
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
            title = { Text(stringResource(R.string.add_customer)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(stringResource(R.string.phone_number)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = whatsapp, onValueChange = { whatsapp = it }, label = { Text(stringResource(R.string.whatsapp_number)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(stringResource(R.string.address)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = opening, onValueChange = { opening = it }, label = { Text(stringResource(R.string.opening_balance)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("Due Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onAddCustomer(name, phone, whatsapp, address, opening.toDoubleOrNull() ?: 0.0, dueDate)
                        name = ""; phone = ""; whatsapp = ""; address = ""; opening = "0"; dueDate = ""
                        showAdd = false
                    }
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    if (payTarget != null) {
        PaymentDialog(
            title = "${stringResource(R.string.record_payment)}: ${payTarget?.name}",
            maxAmount = payTarget?.outstandingBalance ?: 0.0,
            currencyCode = currencyCode,
            onDismiss = { payTarget = null },
            onSubmit = { amt, method, note ->
                onRecordPayment(payTarget!!, amt, method, note)
                payTarget = null
            }
        )
    }
}

@Composable
fun SuppliersScreen(
    suppliers: List<SupplierEntity>,
    currencyCode: String,
    onAddSupplier: (String, String, String, Double, String) -> Unit,
    onRecordPayment: (SupplierEntity, Double, String, String) -> Unit,
    onBack: () -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    var payTarget by remember { mutableStateOf<SupplierEntity?>(null) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var opening by remember { mutableStateOf("0") }
    var dueDate by remember { mutableStateOf("") }

    Scaffold(
        topBar = { StoreSubScreenTopBar(stringResource(R.string.module_suppliers), onBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_supplier))
            }
        }
    ) { innerPadding ->
        if (suppliers.isEmpty()) {
            EmptyModuleState(stringResource(R.string.no_records), "Add suppliers to track purchases and remaining payables.", modifier = Modifier.padding(innerPadding))
        } else {
            LazyColumn(modifier = Modifier.padding(innerPadding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(suppliers, key = { it.id }) { s ->
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                if (s.phone.isNotBlank()) Text(s.phone, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "Payable: ${CurrencyUtils.format(s.remainingPayable, currencyCode)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (s.remainingPayable > 0) CoralDanger else EmeraldProfit
                                )
                            }
                            if (s.remainingPayable > 0) {
                                IconButton(onClick = { payTarget = s }) {
                                    Icon(Icons.Default.Payments, contentDescription = stringResource(R.string.record_payment), tint = MaterialTheme.colorScheme.primary)
                                }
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
            title = { Text(stringResource(R.string.add_supplier)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(stringResource(R.string.phone_number)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(stringResource(R.string.address)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = opening, onValueChange = { opening = it }, label = { Text(stringResource(R.string.opening_balance)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("Due Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onAddSupplier(name, phone, address, opening.toDoubleOrNull() ?: 0.0, dueDate)
                        name = ""; phone = ""; address = ""; opening = "0"; dueDate = ""
                        showAdd = false
                    }
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    if (payTarget != null) {
        PaymentDialog(
            title = "${stringResource(R.string.record_payment)}: ${payTarget?.name}",
            maxAmount = payTarget?.remainingPayable ?: 0.0,
            currencyCode = currencyCode,
            onDismiss = { payTarget = null },
            onSubmit = { amt, method, note ->
                onRecordPayment(payTarget!!, amt, method, note)
                payTarget = null
            }
        )
    }
}

@Composable
fun UdhaarScreen(
    store: StoreEntity?,
    customers: List<CustomerEntity>,
    suppliers: List<SupplierEntity>,
    payments: List<PaymentEntity>,
    currencyCode: String,
    onCustomerPay: (CustomerEntity, Double, String, String) -> Unit,
    onSupplierPay: (SupplierEntity, Double, String, String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var custTarget by remember { mutableStateOf<CustomerEntity?>(null) }
    var supTarget by remember { mutableStateOf<SupplierEntity?>(null) }

    Scaffold(topBar = { StoreSubScreenTopBar(stringResource(R.string.module_credit), onBack) }) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Receivable") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Payable") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("History") })
            }
            when (tab) {
                0 -> {
                    val debtors = customers.filter { it.outstandingBalance > 0 }
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(debtors, key = { it.id }) { c ->
                            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(c.name, style = MaterialTheme.typography.titleMedium)
                                        Text(CurrencyUtils.format(c.outstandingBalance, currencyCode), color = AmberWarning, fontWeight = FontWeight.Bold)
                                    }
                                    IconButton(onClick = { ReceiptPdfUtils.shareUdhaarReminder(context, store?.storeName ?: "General Store", c.name, c.outstandingBalance, currencyCode) }) {
                                        Icon(Icons.Default.Share, contentDescription = stringResource(R.string.send_reminder))
                                    }
                                    Button(onClick = { custTarget = c }) { Text("Recover") }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    val creditors = suppliers.filter { it.remainingPayable > 0 }
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(creditors, key = { it.id }) { s ->
                            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(s.name, style = MaterialTheme.typography.titleMedium)
                                        Text(CurrencyUtils.format(s.remainingPayable, currencyCode), color = CoralDanger, fontWeight = FontWeight.Bold)
                                    }
                                    Button(onClick = { supTarget = s }) { Text("Pay") }
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(payments, key = { it.id }) { p ->
                            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text(p.partyName, style = MaterialTheme.typography.titleSmall)
                                        Text("${p.partyType} • ${p.paymentMethod} • ${CurrencyUtils.formatDateTime(p.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        "${if (p.direction == "IN") "+" else "-"}${CurrencyUtils.format(p.amount, currencyCode)}",
                                        color = if (p.direction == "IN") EmeraldProfit else CoralDanger,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (custTarget != null) {
        PaymentDialog("${stringResource(R.string.record_payment)}: ${custTarget?.name}", custTarget?.outstandingBalance ?: 0.0, currencyCode, { custTarget = null }) { amt, m, n ->
            onCustomerPay(custTarget!!, amt, m, n); custTarget = null
        }
    }
    if (supTarget != null) {
        PaymentDialog("${stringResource(R.string.record_payment)}: ${supTarget?.name}", supTarget?.remainingPayable ?: 0.0, currencyCode, { supTarget = null }) { amt, m, n ->
            onSupplierPay(supTarget!!, amt, m, n); supTarget = null
        }
    }
}

@Composable
private fun PaymentDialog(
    title: String,
    maxAmount: Double,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSubmit: (Double, String, String) -> Unit
) {
    var amtStr by remember { mutableStateOf(maxAmount.toString()) }
    var method by remember { mutableStateOf("CASH") }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Due: ${CurrencyUtils.format(maxAmount, currencyCode)}", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(value = amtStr, onValueChange = { amtStr = it }, label = { Text(stringResource(R.string.payment_amount)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CASH", "BANK", "DIGITAL").forEach { m -> FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) }) }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(stringResource(R.string.reference_note)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                val a = amtStr.toDoubleOrNull() ?: 0.0
                if (a > 0) onSubmit(a, method, note)
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
