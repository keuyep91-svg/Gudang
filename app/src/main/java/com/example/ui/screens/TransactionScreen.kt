package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Product
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.ui.theme.LocalGudangColors
import com.example.ui.util.formatRupiah

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionScreen(
    productsState: UiState<List<Product>>,
    selectedTxType: TransactionType,
    isBusy: Boolean,
    onSelectTxType: (TransactionType) -> Unit,
    onRecordTransaction: (
        productId: String,
        variantId: String,
        type: TransactionType,
        qty: Long,
        unitPrice: Long,
        notes: String?,
        onSuccess: () -> Unit
    ) -> Unit,
    onGoToProducts: () -> Unit
) {
    val gudangColors = LocalGudangColors.current
    val products = (productsState as? UiState.Success)?.data ?: emptyList()

    var selectedProductId by remember(products) {
        mutableStateOf(products.firstOrNull()?.id ?: "")
    }
    val selectedProduct = remember(products, selectedProductId) {
        products.firstOrNull { it.id == selectedProductId } ?: products.firstOrNull()
    }

    var selectedVariantId by remember(selectedProduct) {
        mutableStateOf(selectedProduct?.variants?.firstOrNull()?.id ?: "")
    }
    val selectedVariant = remember(selectedProduct, selectedVariantId) {
        selectedProduct?.variants?.firstOrNull { it.id == selectedVariantId }
            ?: selectedProduct?.variants?.firstOrNull()
    }

    var qtyText by remember { mutableStateOf("1") }
    var unitPriceText by remember { mutableStateOf("0") }
    var notesText by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedVariant?.id, selectedTxType) {
        if (selectedVariant != null) {
            unitPriceText = if (selectedTxType == TransactionType.MASUK) {
                selectedVariant.modal.toString()
            } else {
                selectedVariant.jual.toString()
            }
        }
    }

    val qty = qtyText.toLongOrNull() ?: 0L
    val unitPrice = unitPriceText.toLongOrNull() ?: 0L
    val totalAmount = qty * unitPrice

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(R.string.record_transaction_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        // Segmented Masuk / Keluar Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val isMasuk = selectedTxType == TransactionType.MASUK
            Surface(
                onClick = {
                    localError = null
                    onSelectTxType(TransactionType.MASUK)
                },
                shape = RoundedCornerShape(14.dp),
                color = if (isMasuk) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.background.copy(alpha = 0f),
                shadowElevation = if (isMasuk) 1.dp else 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("tab_tx_masuk")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.tab_stock_in),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isMasuk) gudangColors.income else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                onClick = {
                    localError = null
                    onSelectTxType(TransactionType.KELUAR)
                },
                shape = RoundedCornerShape(14.dp),
                color = if (!isMasuk) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.background.copy(alpha = 0f),
                shadowElevation = if (!isMasuk) 1.dp else 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("tab_tx_keluar")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.tab_stock_out),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (!isMasuk) gudangColors.expense else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (products.isEmpty()) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, gudangColors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Belum ada produk tersedia",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Tambahkan produk terlebih dahulu di halaman Barang sebelum mencatat transaksi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onGoToProducts,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Ke Halaman Barang")
                    }
                }
            }
            return@Column
        }

        // Transaction Form Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, gudangColors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                var prodExpanded by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = prodExpanded,
                    onExpandedChange = { prodExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedProduct?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Pilih Produk & Tipe") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = prodExpanded)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("tx_product_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = prodExpanded,
                        onDismissRequest = { prodExpanded = false }
                    ) {
                        products.forEach { prod ->
                            DropdownMenuItem(
                                text = { Text(prod.name) },
                                onClick = {
                                    selectedProductId = prod.id
                                    selectedVariantId = prod.variants.firstOrNull()?.id ?: ""
                                    prodExpanded = false
                                    localError = null
                                }
                            )
                        }
                    }
                }

                var variantExpanded by remember { mutableStateOf(false) }
                val variants = selectedProduct?.variants ?: emptyList()
                ExposedDropdownMenuBox(
                    expanded = variantExpanded,
                    onExpandedChange = { variantExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedVariant?.let { "Ukuran ${it.size} (Stok: ${it.stock})" } ?: "-",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Pilih Ukuran Varian") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = variantExpanded)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("tx_variant_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = variantExpanded,
                        onDismissRequest = { variantExpanded = false }
                    ) {
                        variants.forEach { v ->
                            DropdownMenuItem(
                                text = { Text("Ukuran ${v.size} (Stok: ${v.stock})") },
                                onClick = {
                                    selectedVariantId = v.id
                                    variantExpanded = false
                                    localError = null
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = {
                            qtyText = it.filter(Char::isDigit)
                            localError = null
                        },
                        label = { Text("Jumlah / Qty") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tx_qty_input")
                    )
                    OutlinedTextField(
                        value = unitPriceText,
                        onValueChange = {
                            unitPriceText = it.filter(Char::isDigit)
                            localError = null
                        },
                        label = {
                            Text(
                                if (selectedTxType == TransactionType.MASUK) {
                                    "Harga Beli (Rp)"
                                } else {
                                    "Harga Jual (Rp)"
                                }
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("tx_price_input")
                    )
                }

                // Total Harga Highlight
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = gudangColors.subtleSurface,
                    border = BorderStroke(1.dp, gudangColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Total Harga",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatRupiah(totalAmount),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("tx_total_display")
                        )
                    }
                }

                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Catatan / Keterangan (Opsional)") },
                    placeholder = { Text("Misal: Toko Konveksi Abadi") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_notes_input")
                )

                if (localError != null) {
                    Text(
                        text = localError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = gudangColors.expense
                    )
                }

                Button(
                    onClick = {
                        val prod = selectedProduct
                        val variant = selectedVariant
                        if (prod == null || variant == null) {
                            localError = "Pilih produk dan varian terlebih dahulu."
                            return@Button
                        }
                        if (qty <= 0L) {
                            localError = "Jumlah minimal 1."
                            return@Button
                        }
                        if (selectedTxType == TransactionType.KELUAR && variant.stock < qty) {
                            localError = "Stok pada ukuran ini tidak mencukupi (tersedia: ${variant.stock})."
                            return@Button
                        }
                        onRecordTransaction(
                            prod.id,
                            variant.id,
                            selectedTxType,
                            qty,
                            unitPrice,
                            notesText
                        ) {
                            qtyText = "1"
                            notesText = ""
                            localError = null
                        }
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedTxType == TransactionType.MASUK) {
                            gudangColors.income
                        } else {
                            gudangColors.expense
                        },
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("submit_tx_button")
                ) {
                    Text(
                        text = if (selectedTxType == TransactionType.MASUK) {
                            "Simpan Transaksi Masuk"
                        } else {
                            "Simpan Transaksi Keluar"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
