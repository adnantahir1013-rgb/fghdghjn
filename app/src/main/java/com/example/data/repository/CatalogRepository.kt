package com.example.data.repository

import com.example.core.OperationType
import com.example.core.SubscriptionPlans
import com.example.core.handleFirestoreError
import com.example.data.model.Business
import com.example.data.model.Product
import com.example.data.model.StockMovement
import com.google.firebase.Firebase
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

class CatalogRepository(private val db: FirebaseFirestore) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google.")
    }

    private fun handleStreamError(error: Throwable, uid: String, path: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val ex = fsError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, OperationType.LIST, path)
        }
        throw error
    }

    fun observeProducts(businessId: String): Flow<List<Product>> = flow {
        val uid = requireUserId()
        val path = "businesses/$businessId/products"
        emitAll(
            db.collection("businesses").document(businessId).collection("products")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .catch { handleStreamError(it, uid, path) }
        )
    }

    fun observeStockMovements(businessId: String): Flow<List<StockMovement>> = flow {
        val uid = requireUserId()
        val path = "businesses/$businessId/stockMovements"
        emitAll(
            db.collection("businesses").document(businessId).collection("stockMovements")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StockMovement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                        .take(100)
                }
                .catch { handleStreamError(it, uid, path) }
        )
    }

    suspend fun saveProduct(
        business: Business,
        existingId: String? = null,
        currentStockCount: Int,
        name: String,
        sku: String,
        barcode: String,
        category: String,
        unit: String,
        purchasePrice: Double,
        retailPrice: Double,
        wholesalePrice: Double,
        openingOrNewStock: Double,
        minStock: Double,
        variantInfo: String,
        batchNumber: String,
        expiryDate: String,
        imeiOrSerial: String,
        active: Boolean = true
    ): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Product name is required."))
        if (retailPrice < 0.0) return Result.failure(IllegalArgumentException("Retail price cannot be negative."))

        if (existingId.isNullOrBlank()) {
            val plan = SubscriptionPlans.byId(business.planId)
            if (currentStockCount >= plan.maxProducts) {
                return Result.failure(
                    IllegalStateException("Plan limit reached (${plan.maxProducts} products on ${plan.name}). Upgrade your plan.")
                )
            }
        }

        val bizRef = db.collection("businesses").document(business.id)
        val prodRef = if (existingId.isNullOrBlank()) {
            bizRef.collection("products").document()
        } else {
            bizRef.collection("products").document(existingId)
        }

        return try {
            if (existingId.isNullOrBlank()) {
                val batch = db.batch()
                val payload = mapOf(
                    "businessId" to business.id,
                    "ownerId" to business.ownerId,
                    "memberUids" to business.memberUids.ifEmpty { listOf(user.uid) },
                    "name" to cleanName.take(140),
                    "sku" to sku.trim().take(60),
                    "barcode" to barcode.trim().take(80),
                    "category" to category.trim().ifBlank { "General" }.take(60),
                    "unit" to unit.trim().ifBlank { "pc" }.take(30),
                    "purchasePrice" to purchasePrice.coerceAtLeast(0.0),
                    "retailPrice" to retailPrice.coerceAtLeast(0.0),
                    "wholesalePrice" to wholesalePrice.coerceAtLeast(0.0),
                    "stockQty" to openingOrNewStock.coerceAtLeast(0.0),
                    "minStock" to minStock.coerceAtLeast(0.0),
                    "variantInfo" to variantInfo.trim().take(140),
                    "batchNumber" to batchNumber.trim().take(60),
                    "expiryDate" to expiryDate.trim().take(30),
                    "imeiOrSerial" to imeiOrSerial.trim().take(80),
                    "active" to active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(prodRef, payload)
                batch.update(
                    bizRef,
                    mapOf(
                        "productCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (openingOrNewStock > 0.0) {
                    val movRef = bizRef.collection("stockMovements").document()
                    batch.set(
                        movRef,
                        mapOf(
                            "businessId" to business.id,
                            "ownerId" to business.ownerId,
                            "memberUids" to business.memberUids.ifEmpty { listOf(user.uid) },
                            "productId" to prodRef.id,
                            "productName" to cleanName.take(140),
                            "movementType" to "IN",
                            "quantity" to openingOrNewStock,
                            "previousQty" to 0.0,
                            "newQty" to openingOrNewStock,
                            "reason" to "Opening Stock",
                            "referenceId" to prodRef.id,
                            "userId" to user.uid,
                            "userName" to (user.displayName ?: "Owner").take(120),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            } else {
                val safeNewStock = openingOrNewStock.coerceAtLeast(0.0)
                db.runTransaction { tx ->
                    val snap = tx.get(prodRef)
                    if (!snap.exists()) {
                        throw IllegalStateException("Product not found.")
                    }
                    val previousQty = (snap.get("stockQty") as? Number)?.toDouble() ?: 0.0
                    val updatePayload = mapOf(
                        "name" to cleanName.take(140),
                        "sku" to sku.trim().take(60),
                        "barcode" to barcode.trim().take(80),
                        "category" to category.trim().ifBlank { "General" }.take(60),
                        "unit" to unit.trim().ifBlank { "pc" }.take(30),
                        "purchasePrice" to purchasePrice.coerceAtLeast(0.0),
                        "retailPrice" to retailPrice.coerceAtLeast(0.0),
                        "wholesalePrice" to wholesalePrice.coerceAtLeast(0.0),
                        "stockQty" to safeNewStock,
                        "minStock" to minStock.coerceAtLeast(0.0),
                        "variantInfo" to variantInfo.trim().take(140),
                        "batchNumber" to batchNumber.trim().take(60),
                        "expiryDate" to expiryDate.trim().take(30),
                        "imeiOrSerial" to imeiOrSerial.trim().take(80),
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    tx.update(prodRef, updatePayload)
                    if (safeNewStock != previousQty) {
                        val movRef = bizRef.collection("stockMovements").document()
                        tx.set(
                            movRef,
                            mapOf(
                                "businessId" to business.id,
                                "ownerId" to business.ownerId,
                                "memberUids" to business.memberUids.ifEmpty { listOf(user.uid) },
                                "productId" to prodRef.id,
                                "productName" to cleanName.take(140),
                                "movementType" to "ADJUST",
                                "quantity" to safeNewStock,
                                "previousQty" to previousQty,
                                "newQty" to safeNewStock,
                                "reason" to "Stock edited in Product Editor",
                                "referenceId" to prodRef.id,
                                "userId" to user.uid,
                                "userName" to (user.displayName ?: "Owner").take(120),
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }.await()
            }
            Result.success(prodRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, prodRef.path)
            Result.failure(e)
        }
    }

    suspend fun adjustStock(
        business: Business,
        product: Product,
        movementType: String,
        quantityDelta: Double,
        reason: String
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        if (quantityDelta < 0.0) return Result.failure(IllegalArgumentException("Quantity must be positive."))
        val bizRef = db.collection("businesses").document(business.id)
        val prodRef = bizRef.collection("products").document(product.id)
        val movRef = bizRef.collection("stockMovements").document()

        return try {
            db.runTransaction { tx ->
                val snap = tx.get(prodRef)
                val currentQty = (snap.get("stockQty") as? Number)?.toDouble() ?: 0.0
                val newQty = when (movementType) {
                    "IN", "RETURN" -> currentQty + quantityDelta
                    "OUT", "DAMAGED" -> currentQty - quantityDelta
                    "ADJUST" -> quantityDelta
                    else -> currentQty
                }
                if (newQty < 0.0 && !business.allowNegativeStock) {
                    throw IllegalStateException("Insufficient stock (${currentQty} available). Enable negative stock in Settings to override.")
                }
                tx.update(
                    prodRef,
                    mapOf("stockQty" to newQty, "updatedAt" to FieldValue.serverTimestamp())
                )
                tx.set(
                    movRef,
                    mapOf(
                        "businessId" to business.id,
                        "ownerId" to business.ownerId,
                        "memberUids" to business.memberUids.ifEmpty { listOf(user.uid) },
                        "productId" to product.id,
                        "productName" to product.name.take(140),
                        "movementType" to movementType,
                        "quantity" to quantityDelta,
                        "previousQty" to currentQty,
                        "newQty" to newQty,
                        "reason" to reason.trim().ifBlank { "Manual $movementType" }.take(200),
                        "referenceId" to movRef.id,
                        "userId" to user.uid,
                        "userName" to (user.displayName ?: "Owner").take(120),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, prodRef.path)
            Result.failure(e)
        }
    }
}
