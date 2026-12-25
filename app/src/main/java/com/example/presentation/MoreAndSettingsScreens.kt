package com.example.presentation

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ProductEntity
import com.example.data.local.StoreEntity
import com.example.data.local.UserPrefsState
import com.example.presentation.components.StoreSubScreenTopBar
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.RoyalBlue
import com.example.utils.BackupCryptoUtils
import com.example.utils.BarcodeUtils
import com.example.utils.CsvUtils
import com.example.utils.CurrencyUtils
import java.io.File

private data class MoreItem(val route: String, val labelRes: Int, val icon: ImageVector, val color: Color)

@Composable
fun MoreScreen(onOpenRoute: (String) -> Unit) {
    val items = listOf(
        MoreItem("purchases", R.string.module_purchases, Icons.Default.ShoppingCart, Color(0xFF6366F1)),
        MoreItem("inventory", R.string.module_inventory, Icons.Default.Inventory2, RoyalBlue),
        MoreItem("customers", R.string.module_customers, Icons.Default.Group, EmeraldProfit),
        MoreItem("suppliers", R.string.module_suppliers, Icons.Default.LocalShipping, Color(0xFF0284C7)),
        MoreItem("udhaar", R.string.module_credit, Icons.Default.Badge, AmberWarning),
        MoreItem("expenses", R.string.module_expenses, Icons.Default.Payments, CoralDanger),
        MoreItem("accounting", R.string.module_accounting, Icons.Default.AccountBalance, EmeraldProfit),
        MoreItem("barcodes", R.string.module_barcodes, Icons.Default.QrCode2, RoyalBlue),
        MoreItem("notifications", R.string.module_notifications, Icons.Default.Notifications, AmberWarning),
        MoreItem("backup", R.string.module_backup, Icons.Default.Backup, Color(0xFF7C3AED)),
        MoreItem("settings", R.string.module_settings, Icons.Default.Settings, RoyalBlue)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(stringResource(R.string.nav_more), style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(4.dp))
        }
        items(items) { item ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onOpenRoute(item.route) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(item.color.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(item.icon, contentDescription = null, tint = item.color)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(stringResource(item.labelRes), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun BarcodeToolScreen(onBack: () -> Unit) {
    var code by remember { mutableStateOf(BarcodeUtils.generateUniqueCode()) }
    val bmp = remember(code) { BarcodeUtils.createBarcodeBitmap(code, 720, 220) }

    Scaffold(topBar = { StoreSubScreenTopBar(stringResource(R.string.module_barcodes), onBack) }) { innerPadding ->
        Column(
            modifier = Modifier.padding(innerPadding).fillMaxSize().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text(stringResource(R.string.barcode)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(onClick = { code = BarcodeUtils.generateUniqueCode() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.QrCode2, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.generate_barcode))
            }
            if (bmp != null) {
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = code, modifier = Modifier.fillMaxWidth().height(110.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(code, color = Color.Black, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(products: List<ProductEntity>, onBack: () -> Unit) {
    val lowStock = remember(products) { products.filter { it.currentStock <= it.minStock } }
    val expiring = remember(products) { products.filter { CurrencyUtils.isExpiringWithinDays(it.expiryDate, 30) } }

    Scaffold(topBar = { StoreSubScreenTopBar(stringResource(R.string.module_notifications), onBack) }) { innerPadding ->
        LazyColumn(modifier = Modifier.padding(innerPadding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (lowStock.isEmpty() && expiring.isEmpty()) {
                item { Text("All stock levels and expiry dates look healthy!", style = MaterialTheme.typography.bodyLarge) }
            }
            items(lowStock, key = { "low_${it.id}" }) { p ->
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = AmberWarning)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Low Stock: ${p.name}", fontWeight = FontWeight.Bold)
                            Text("Only ${CurrencyUtils.formatQty(p.currentStock)} ${p.unit} remaining (Min: ${CurrencyUtils.formatQty(p.minStock)})", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            items(expiring, key = { "exp_${it.id}" }) { p ->
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = CoralDanger)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Expiring Soon: ${p.name}", fontWeight = FontWeight.Bold)
                            Text("Expiry Date: ${p.expiryDate}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BackupScreen(
    prefs: UserPrefsState,
    onCreateBackup: (String, (File) -> Unit) -> Unit,
    onRestoreBackup: (File, String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var passphrase by remember { mutableStateOf("") }
    var backups by remember { mutableStateOf(BackupCryptoUtils.listLocalBackups(context)) }

    Scaffold(topBar = { StoreSubScreenTopBar(stringResource(R.string.module_backup), onBack) }) { innerPadding ->
        LazyColumn(modifier = Modifier.padding(innerPadding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.backup_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${stringResource(R.string.last_backup)}: ${CurrencyUtils.formatDateTime(prefs.lastBackupAt)}", style = MaterialTheme.typography.labelMedium)
                        OutlinedTextField(value = passphrase, onValueChange = { passphrase = it }, label = { Text("Backup PIN / Passphrase (min 4 chars)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                onCreateBackup(passphrase) { file ->
                                    backups = BackupCryptoUtils.listLocalBackups(context)
                                    CsvUtils.shareFile(context, file, "application/octet-stream", "Save Encrypted Backup to Drive")
                                }
                            },
                            enabled = passphrase.length >= 4,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(stringResource(R.string.create_backup)) }
                    }
                }
            }
            if (backups.isNotEmpty()) {
                item { Text("Local Encrypted Backups", style = MaterialTheme.typography.titleMedium) }
                items(backups, key = { it.name }) { file ->
                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(file.name, style = MaterialTheme.typography.titleSmall)
                                Text(CurrencyUtils.formatDateTime(file.lastModified()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(onClick = { onRestoreBackup(file, passphrase) }, enabled = passphrase.length >= 4) {
                                Text(stringResource(R.string.restore_backup))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    store: StoreEntity?,
    prefs: UserPrefsState,
    onSaveStore: (String, String, String, String, String, String, String, String, Double, String) -> Unit,
    onThemeChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    onCurrencyChange: (String) -> Unit,
    onAppLockChange: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    onDeleteCloudAccount: () -> Unit,
    onBack: () -> Unit
) {
    var storeName by remember(store) { mutableStateOf(store?.storeName.orEmpty()) }
    var ownerName by remember(store) { mutableStateOf(store?.ownerName.orEmpty()) }
    var phone by remember(store) { mutableStateOf(store?.phone.orEmpty()) }
    var address by remember(store) { mutableStateOf(store?.address.orEmpty()) }
    var taxStr by remember(store) { mutableStateOf(store?.taxPercent?.toString() ?: "0") }
    var footer by remember(store) { mutableStateOf(store?.receiptFooter ?: "Thank you for your business!") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(topBar = { StoreSubScreenTopBar(stringResource(R.string.module_settings), onBack) }) { innerPadding ->
        Column(
            modifier = Modifier.padding(innerPadding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("en" to "English", "ur" to "اردو", "hi" to "हिंदी").forEach { (code, label) ->
                    FilterChip(selected = prefs.language == code, onClick = { onLanguageChange(code) }, label = { Text(label) })
                }
            }

            Text(stringResource(R.string.theme), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "SYSTEM" to stringResource(R.string.theme_system),
                    "LIGHT" to stringResource(R.string.theme_light),
                    "DARK" to stringResource(R.string.theme_dark)
                ).forEach { (mode, label) ->
                    FilterChip(selected = prefs.themeMode == mode, onClick = { onThemeChange(mode) }, label = { Text(label) })
                }
            }

            Text(stringResource(R.string.currency), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CurrencyUtils.supportedCurrencies.take(5).forEach { c ->
                    FilterChip(selected = prefs.currency == c.code, onClick = { onCurrencyChange(c.code) }, label = { Text(c.code) })
                }
            }

            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.app_lock), style = MaterialTheme.typography.titleSmall)
                    Switch(checked = prefs.appLockEnabled, onCheckedChange = onAppLockChange)
                }
            }

            OutlinedTextField(value = storeName, onValueChange = { storeName = it }, label = { Text(stringResource(R.string.store_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text(stringResource(R.string.owner_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(stringResource(R.string.phone_number)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(stringResource(R.string.address)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = taxStr, onValueChange = { taxStr = it }, label = { Text(stringResource(R.string.tax_percent)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = footer, onValueChange = { footer = it }, label = { Text(stringResource(R.string.receipt_footer)) }, modifier = Modifier.fillMaxWidth())

            Button(
                onClick = {
                    onSaveStore(
                        storeName.ifBlank { "General Store" },
                        ownerName.ifBlank { "Owner" },
                        store?.country ?: "Pakistan",
                        store?.city.orEmpty(),
                        prefs.currency,
                        prefs.language,
                        address,
                        phone,
                        taxStr.toDoubleOrNull() ?: 0.0,
                        footer
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.save)) }

            OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.sign_out))
            }

            Button(
                onClick = { showDeleteConfirm = true },
                colors = ButtonDefaults.buttonColors(containerColor = CoralDanger),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.DeleteForever, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.delete_account))
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.delete_account)) },
            text = { Text(stringResource(R.string.delete_account_warning)) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CoralDanger),
                    onClick = { showDeleteConfirm = false; onDeleteCloudAccount() }
                ) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}
