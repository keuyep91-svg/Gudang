package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firestore.OperationType
import com.example.data.firestore.handleFirestoreError
import com.example.data.model.Product
import com.example.data.model.ProductVariant
import com.example.data.model.StockTransaction
import com.example.data.model.TransactionType
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class GudangRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")
        check(uid == expectedUserId) { "Sesi pengguna berubah; operasi dibatalkan." }
        return uid
    }

    fun observeProducts(userId: String): Flow<List<Product>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/products"
        emitAll(
            db.collection("users").document(uid).collection("products")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Product::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTransactions(userId: String): Flow<List<StockTransaction>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/transactions"
        emitAll(
            db.collection("users").document(uid).collection("transactions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StockTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveProduct(
        userId: String,
        productId: String?,
        name: String,
        variants: List<ProductVariant>
    ): Result<Unit> {
        val trimmedName = name.trim()
        val sanitizedVariants = variants.map { v ->
            v.copy(
                id = v.id.ifBlank { "v_${UUID.randomUUID().toString().take(8)}" },
                size = v.size.trim(),
                modal = v.modal.coerceAtLeast(0L),
                jual = v.jual.coerceAtLeast(0L),
                stock = v.stock.coerceAtLeast(0L)
            )
        }

        val isEditing = !productId.isNullOrBlank()
        val docPath = "users/$userId/products/${productId ?: "new"}"

        return try {
            val uid = requireUserId(userId)
            require(trimmedName.length in 1..120) { "Nama produk harus 1–120 karakter." }
            require(sanitizedVariants.size in 1..50) { "Harap tambahkan 1–50 varian ukuran." }
            require(sanitizedVariants.all { it.size.length in 1..30 }) {
                "Ukuran setiap varian harus diisi (maks 30 karakter)."
            }

            val variantMaps = sanitizedVariants.map { v ->
                mapOf(
                    "id" to v.id,
                    "size" to v.size,
                    "modal" to v.modal,
                    "jual" to v.jual,
                    "stock" to v.stock
                )
            }

            val collectionRef = db.collection("users").document(uid).collection("products")
            if (isEditing) {
                val docRef = collectionRef.document(productId!!)
                docRef.update(
                    mapOf(
                        "name" to trimmedName,
                        "variants" to variantMaps,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = collectionRef.document()
                val payload = mapOf(
                    "userId" to uid,
                    "name" to trimmedName,
                    "variants" to variantMaps,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (isEditing) OperationType.UPDATE else OperationType.CREATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(userId: String, productId: String): Result<Unit> {
        val docPath = "users/$userId/products/$productId"
        return try {
            val uid = requireUserId(userId)
            require(productId.isNotBlank()) { "ID produk tidak valid." }
            db.collection("users").document(uid)
                .collection("products").document(productId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordTransaction(
        userId: String,
        productId: String,
        variantId: String,
        type: TransactionType,
        qty: Long,
        unitPrice: Long,
        notes: String?
    ): Result<Unit> {
        val txPath = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)
            require(productId.isNotBlank() && variantId.isNotBlank()) {
                "Pilih produk dan varian ukuran terlebih dahulu."
            }
            require(qty in 1L..10_000_000L) { "Jumlah minimal 1." }
            require(unitPrice in 0L..1_000_000_000L) { "Harga satuan tidak valid." }
            val trimmedNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
            if (trimmedNotes != null) {
                require(trimmedNotes.length <= 200) { "Catatan maksimal 200 karakter." }
            }

            val productRef = db.collection("users").document(uid)
                .collection("products").document(productId)
            val txRef = db.collection("users").document(uid)
                .collection("transactions").document()

            db.runTransaction { transaction ->
                val snapshot = transaction.get(productRef)
                val product = snapshot.toObject(
                    Product::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Produk tidak ditemukan.")

                val targetVariant = product.variants.firstOrNull { it.id == variantId }
                    ?: throw IllegalStateException("Varian ukuran tidak ditemukan.")

                val newStock = when (type) {
                    TransactionType.MASUK -> targetVariant.stock + qty
                    TransactionType.KELUAR -> {
                        if (targetVariant.stock < qty) {
                            throw IllegalStateException("Stok pada ukuran ini tidak mencukupi!")
                        }
                        targetVariant.stock - qty
                    }
                }

                val updatedVariantMaps = product.variants.map { variant ->
                    val updatedCount = if (variant.id == variantId) newStock else variant.stock
                    mapOf(
                        "id" to variant.id,
                        "size" to variant.size,
                        "modal" to variant.modal,
                        "jual" to variant.jual,
                        "stock" to updatedCount
                    )
                }

                transaction.update(
                    productRef,
                    mapOf(
                        "variants" to updatedVariantMaps,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val txPayload = mapOf(
                    "userId" to uid,
                    "productId" to productId,
                    "productName" to product.name.take(120),
                    "variantId" to targetVariant.id,
                    "variantSize" to targetVariant.size.take(30),
                    "type" to type.wireValue,
                    "qty" to qty,
                    "price" to unitPrice,
                    "modalPrice" to targetVariant.modal,
                    "total" to (qty * unitPrice),
                    "notes" to trimmedNotes,
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                transaction.set(txRef, txPayload)
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, txPath)
            Result.failure(e)
        }
    }

    suspend fun seedSampleData(userId: String): Result<Unit> {
        val batchPath = "users/$userId/products"
        return try {
            val uid = requireUserId(userId)
            val productsRef = db.collection("users").document(uid).collection("products")
            val txRef = db.collection("users").document(uid).collection("transactions")

            val p1Doc = productsRef.document()
            val p2Doc = productsRef.document()

            val p1Variants = listOf(
                mapOf("id" to "v1_9", "size" to "9", "modal" to 15000L, "jual" to 18000L, "stock" to 12L),
                mapOf("id" to "v1_11", "size" to "11", "modal" to 15000L, "jual" to 18000L, "stock" to 20L),
                mapOf("id" to "v1_13", "size" to "13", "modal" to 15000L, "jual" to 18000L, "stock" to 3L),
                mapOf("id" to "v1_14", "size" to "14", "modal" to 15000L, "jual" to 18000L, "stock" to 25L),
                mapOf("id" to "v1_16", "size" to "16", "modal" to 16000L, "jual" to 19000L, "stock" to 8L),
                mapOf("id" to "v1_18", "size" to "18", "modal" to 16000L, "jual" to 19000L, "stock" to 4L)
            )

            val p2Variants = listOf(
                mapOf("id" to "v2_11", "size" to "11", "modal" to 22000L, "jual" to 26000L, "stock" to 10L),
                mapOf("id" to "v2_14", "size" to "14", "modal" to 22000L, "jual" to 26000L, "stock" to 15L)
            )

            val batch = db.batch()
            batch.set(
                p1Doc,
                mapOf(
                    "userId" to uid,
                    "name" to "Jarum Mesin High Speed Okachi (DBX1)",
                    "variants" to p1Variants,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                p2Doc,
                mapOf(
                    "userId" to uid,
                    "name" to "Jarum Obras Organ (DCX1)",
                    "variants" to p2Variants,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                txRef.document(),
                mapOf(
                    "userId" to uid,
                    "productId" to p1Doc.id,
                    "productName" to "Jarum Mesin High Speed Okachi (DBX1)",
                    "variantId" to "v1_14",
                    "variantSize" to "14",
                    "type" to "masuk",
                    "qty" to 10L,
                    "price" to 15000L,
                    "modalPrice" to 15000L,
                    "total" to 150000L,
                    "notes" to "Restock supplier",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                txRef.document(),
                mapOf(
                    "userId" to uid,
                    "productId" to p1Doc.id,
                    "productName" to "Jarum Mesin High Speed Okachi (DBX1)",
                    "variantId" to "v1_13",
                    "variantSize" to "13",
                    "type" to "keluar",
                    "qty" to 2L,
                    "price" to 18000L,
                    "modalPrice" to 15000L,
                    "total" to 36000L,
                    "notes" to "Konveksi Pak Budi",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, batchPath)
            Result.failure(e)
        }
    }

    fun buildExportJson(products: List<Product>, transactions: List<StockTransaction>): String {
        val productsArr = JSONArray()
        products.forEach { p ->
            val variantsArr = JSONArray()
            p.variants.forEach { v ->
                variantsArr.put(
                    JSONObject().apply {
                        put("id", v.id)
                        put("size", v.size)
                        put("modal", v.modal)
                        put("jual", v.jual)
                        put("stock", v.stock)
                    }
                )
            }
            productsArr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("variants", variantsArr)
                }
            )
        }

        val txArr = JSONArray()
        transactions.forEach { t ->
            txArr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("productId", t.productId)
                    put("productName", t.productName)
                    put("variantId", t.variantId)
                    put("variantSize", t.variantSize)
                    put("type", t.type)
                    put("qty", t.qty)
                    put("price", t.price)
                    put("modalPrice", t.modalPrice)
                    put("total", t.total)
                    put("notes", t.notes ?: "")
                    put("date", t.createdAt?.toDate()?.toInstant()?.toString() ?: "")
                }
            )
        }

        return JSONObject().apply {
            put("products", productsArr)
            put("transactions", txArr)
        }.toString(2)
    }
}
