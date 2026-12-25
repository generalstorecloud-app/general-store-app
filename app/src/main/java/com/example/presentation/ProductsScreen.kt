package com.example.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ProductEntity
import com.example.presentation.components.EmptyModuleState
import com.example.presentation.components.SearchFieldBar
import com.example.utils.BarcodeUtils
import com.example.utils.CsvUtils
import com.example.utils.CurrencyUtils
import java.util.UUID

private val DEFAULT_UNITS = listOf("Piece", "Packet", "Box", "Carton", "Kilogram", "Gram", "Liter", "Milliliter", "Dozen", "Meter")

@Composable
fun ProductsScreen(
    userId: String,
    products: List<ProductEntity>,
    currencyCode: String,
    onSaveProduct: (ProductEntity, String) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit,
    onImportProducts: (List<ProductEntity>) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("ALL") } // ALL, LOW, OUT, EXPIRING
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val csvImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val parsed = CsvUtils.parseProductsCsv(text, userId)
                if (parsed.isNotEmpty()) onImportProducts(parsed)
            } catch (_: Exception) {
            }
        }
    }

    val filtered = remember(products, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase()
        products.filter { p ->
            val matchQuery = q.isEmpty() || p.name.lowercase().contains(q) || p.barcode.lowercase().contains(q) || p.category.lowercase().contains(q)
            val matchFilter = when (activeFilter) {
                "LOW" -> p.currentStock in 0.0001..p.minStock
                "OUT" -> p.currentStock <= 0.0
                "EXPIRING" -> CurrencyUtils.isExpiringWithinDays(p.expiryDate, 30)
                else -> true
            }
            matchQuery && matchFilter
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingProduct = null; showAddDialog = true },
                modifier = Modifier.testTag("add_product_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_product))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SearchFieldBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = stringResource(R.string.search),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { csvImportLauncher.launch("text/*") }) {
                    Icon(Icons.Default.FileUpload, contentDescription = stringResource(R.string.import_csv))
                }
                IconButton(onClick = {
                    val file = CsvUtils.exportProductsCsv(context, products)
                    CsvUtils.shareFile(context, file, "text/csv", "Export Products CSV")
                }) {
                    Icon(Icons.Default.FileDownload, contentDescription = stringResource(R.string.export_csv))
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "ALL" to R.string.all,
                    "LOW" to R.string.low_stock_badge,
                    "OUT" to R.string.out_of_stock_badge,
                    "EXPIRING" to R.string.expiring_badge
                ).forEach { (key, labelRes) ->
                    item {
                        FilterChip(
                            selected = activeFilter == key,
                            onClick = { activeFilter = key },
                            label = { Text(stringResource(labelRes)) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                EmptyModuleState(
                    title = stringResource(R.string.no_records),
                    subtitle = stringResource(R.string.empty_products_tip),
                    actionButton = {
                        Button(onClick = { editingProduct = null; showAddDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.add_product))
                        }
                    }
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { prod ->
                        val isOut = prod.currentStock <= 0.0
                        val isLow = !isOut && prod.currentStock <= prod.minStock
                        val isExpiring = CurrencyUtils.isExpiringWithinDays(prod.expiryDate, 30)

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prod.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${prod.category} • ${prod.unit}${if (prod.barcode.isNotBlank()) " • #${prod.barcode}" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            CurrencyUtils.format(prod.sellingPrice, currencyCode),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            "Cost: ${CurrencyUtils.format(prod.purchasePrice, currencyCode)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Surface(
                                            color = when {
                                                isOut -> MaterialTheme.colorScheme.errorContainer
                                                isLow -> MaterialTheme.colorScheme.tertiaryContainer
                                                else -> MaterialTheme.colorScheme.secondaryContainer
                                            },
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                "${CurrencyUtils.formatQty(prod.currentStock)} ${prod.unit}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when {
                                                    isOut -> MaterialTheme.colorScheme.error
                                                    isLow -> MaterialTheme.colorScheme.tertiary
                                                    else -> MaterialTheme.colorScheme.secondary
                                                },
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (isExpiring) {
                                            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(8.dp)) {
                                                Text(stringResource(R.string.expiring_badge), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                        }
                                    }
                                }
                                IconButton(onClick = { editingProduct = prod; showAddDialog = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit))
                                }
                                IconButton(onClick = { onDeleteProduct(prod) }) {
                                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete), tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        ProductEditorDialog(
            initial = editingProduct,
            userId = userId,
            onDismiss = { showAddDialog = false },
            onSave = { p ->
                onSaveProduct(p, if (editingProduct == null) "Initial stock added" else "Product edited")
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun ProductEditorDialog(
    initial: ProductEntity?,
    userId: String,
    onDismiss: () -> Unit,
    onSave: (ProductEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var barcode by remember { mutableStateOf(initial?.barcode.orEmpty()) }
    var sku by remember { mutableStateOf(initial?.sku.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: "Grocery") }
    var brand by remember { mutableStateOf(initial?.brand.orEmpty()) }
    var purchasePrice by remember { mutableStateOf(initial?.purchasePrice?.toString().orEmpty()) }
    var sellingPrice by remember { mutableStateOf(initial?.sellingPrice?.toString().orEmpty()) }
    var wholesalePrice by remember { mutableStateOf(initial?.wholesalePrice?.toString().orEmpty()) }
    var unit by remember { mutableStateOf(initial?.unit ?: "Piece") }
    var currentStock by remember { mutableStateOf(initial?.currentStock?.toString() ?: "0") }
    var minStock by remember { mutableStateOf(initial?.minStock?.toString() ?: "5") }
    var expiryDate by remember { mutableStateOf(initial?.expiryDate.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    val barcodeBmp = remember(barcode) { BarcodeUtils.createBarcodeBitmap(barcode, 480, 120) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) stringResource(R.string.add_product) else stringResource(R.string.edit)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.product_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("product_name_input"))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = barcode, onValueChange = { barcode = it }, label = { Text(stringResource(R.string.barcode)) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { barcode = BarcodeUtils.generateUniqueCode() }) {
                        Icon(Icons.Default.QrCode2, contentDescription = stringResource(R.string.generate_barcode), modifier = Modifier.size(18.dp))
                    }
                }
                if (barcodeBmp != null) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Image(bitmap = barcodeBmp.asImageBitmap(), contentDescription = "Barcode", modifier = Modifier.fillMaxWidth().height(56.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text(stringResource(R.string.category)) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text(stringResource(R.string.brand)) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = purchasePrice, onValueChange = { purchasePrice = it }, label = { Text(stringResource(R.string.purchase_price)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sellingPrice, onValueChange = { sellingPrice = it }, label = { Text(stringResource(R.string.selling_price)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = wholesalePrice, onValueChange = { wholesalePrice = it }, label = { Text(stringResource(R.string.wholesale_price)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text(stringResource(R.string.unit)) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(DEFAULT_UNITS) { u ->
                        FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = currentStock, onValueChange = { currentStock = it }, label = { Text(stringResource(R.string.current_stock)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = minStock, onValueChange = { minStock = it }, label = { Text(stringResource(R.string.min_stock)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = expiryDate, onValueChange = { expiryDate = it }, label = { Text(stringResource(R.string.expiry_date)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text(stringResource(R.string.description)) }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            ProductEntity(
                                id = initial?.id ?: UUID.randomUUID().toString(),
                                userId = userId,
                                name = name.trim(),
                                barcode = barcode.trim(),
                                sku = sku.trim().ifBlank { BarcodeUtils.sanitizeSku(name) },
                                category = category.trim().ifBlank { "General" },
                                brand = brand.trim(),
                                purchasePrice = purchasePrice.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                sellingPrice = sellingPrice.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                wholesalePrice = wholesalePrice.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                unit = unit.trim().ifBlank { "Piece" },
                                currentStock = currentStock.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                minStock = minStock.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 5.0,
                                expiryDate = expiryDate.trim(),
                                description = description.trim(),
                                createdAt = initial?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("product_save_button")
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
