package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ProductVariant(
    val id: String = "",
    val size: String = "",
    val modal: Long = 0L,
    val jual: Long = 0L,
    val stock: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val variants: List<ProductVariant> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StockTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val variantId: String = "",
    val variantSize: String = "",
    val type: String = TransactionType.MASUK.wireValue,
    val qty: Long = 0L,
    val price: Long = 0L,
    val modalPrice: Long = 0L,
    val total: Long = 0L,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val transactionType: TransactionType
        get() = TransactionType.fromWire(type)
}

enum class TransactionType(val wireValue: String, val label: String) {
    MASUK("masuk", "Barang Masuk"),
    KELUAR("keluar", "Barang Keluar");

    companion object {
        fun fromWire(raw: String?): TransactionType =
            entries.firstOrNull { it.wireValue == raw } ?: MASUK
    }
}

enum class ReportFilter(val label: String) {
    HARIAN("Harian (Hari Ini)"),
    BULANAN("Bulanan (Bulan Ini)"),
    SEMUA("Semua Waktu")
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
