package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Product
import com.example.data.model.ProductVariant
import com.example.data.model.ReportFilter
import com.example.data.model.StockTransaction
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.repository.GudangRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FeedbackEvent(
    val message: String,
    val isError: Boolean = false
)

class GudangViewModel(
    private val repository: GudangRepository,
    private val currentUserId: String
) : ViewModel() {

    val productsState: StateFlow<UiState<List<Product>>> = repository.observeProducts(currentUserId)
        .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing products", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat data produk"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val transactionsState: StateFlow<UiState<List<StockTransaction>>> =
        repository.observeTransactions(currentUserId)
            .map<List<StockTransaction>, UiState<List<StockTransaction>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing transactions", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat riwayat transaksi"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedTxType = MutableStateFlow(TransactionType.MASUK)
    val selectedTxType: StateFlow<TransactionType> = _selectedTxType.asStateFlow()

    private val _reportFilter = MutableStateFlow(ReportFilter.HARIAN)
    val reportFilter: StateFlow<ReportFilter> = _reportFilter.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedback = MutableSharedFlow<FeedbackEvent>()
    val feedback: SharedFlow<FeedbackEvent> = _feedback.asSharedFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedTxType(type: TransactionType) {
        _selectedTxType.value = type
    }

    fun setReportFilter(filter: ReportFilter) {
        _reportFilter.value = filter
    }

    fun saveProduct(
        productId: String?,
        name: String,
        variants: List<ProductVariant>,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveProduct(currentUserId, productId, name, variants)
            _isBusy.value = false
            result.onSuccess {
                val msg = if (productId.isNullOrBlank()) {
                    "Produk baru ditambahkan!"
                } else {
                    "Produk berhasil diperbarui!"
                }
                _feedback.emit(FeedbackEvent(msg))
                onSuccess()
            }.onFailure { err ->
                _feedback.emit(
                    FeedbackEvent(
                        err.localizedMessage ?: "Gagal menyimpan produk",
                        isError = true
                    )
                )
            }
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteProduct(currentUserId, productId)
            _isBusy.value = false
            result.onSuccess {
                _feedback.emit(FeedbackEvent("Produk dihapus"))
            }.onFailure { err ->
                _feedback.emit(
                    FeedbackEvent(
                        err.localizedMessage ?: "Gagal menghapus produk",
                        isError = true
                    )
                )
            }
        }
    }

    fun recordTransaction(
        productId: String,
        variantId: String,
        type: TransactionType,
        qty: Long,
        unitPrice: Long,
        notes: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.recordTransaction(
                userId = currentUserId,
                productId = productId,
                variantId = variantId,
                type = type,
                qty = qty,
                unitPrice = unitPrice,
                notes = notes
            )
            _isBusy.value = false
            result.onSuccess {
                _feedback.emit(
                    FeedbackEvent("Transaksi ${type.wireValue} berhasil dicatat!")
                )
                onSuccess()
            }.onFailure { err ->
                _feedback.emit(
                    FeedbackEvent(
                        err.localizedMessage ?: "Gagal mencatat transaksi",
                        isError = true
                    )
                )
            }
        }
    }

    fun seedSampleData() {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.seedSampleData(currentUserId)
            _isBusy.value = false
            result.onSuccess {
                _feedback.emit(FeedbackEvent("Data contoh produk berhasil dimuat!"))
            }.onFailure { err ->
                _feedback.emit(
                    FeedbackEvent(
                        err.localizedMessage ?: "Gagal memuat data contoh",
                        isError = true
                    )
                )
            }
        }
    }

    fun buildBackupJson(): String {
        val products = (productsState.value as? UiState.Success)?.data ?: emptyList()
        val transactions = (transactionsState.value as? UiState.Success)?.data ?: emptyList()
        return repository.buildExportJson(products, transactions)
    }

    private companion object {
        const val TAG = "GudangVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
