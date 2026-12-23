package com.example.data.repository

import com.example.core.OperationType
import com.example.core.currentMonthKey
import com.example.core.handleFirestoreError
import com.example.core.todayDayKey
import com.example.data.model.Business
import com.example.data.model.Customer
import com.example.data.model.HeldBill
import com.example.data.model.LedgerEntry
import com.example.data.model.Purchase
import com.example.data.model.PurchaseLineItem
import com.example.data.model.Sale
import com.example.data.model.SaleLineItem
import com.example.data.model.Supplier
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
import java.util.Locale

class TradingRepository(private val db: FirebaseFirestore) {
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

    // --- Real-time Streams ---
    fun observeCustomers(businessId: String): Flow<List<Customer>> = flow {
        val uid = requireUserId()
        val path = "businesses/$businessId/customers"
        emitAll(
            db.collection("businesses").document(businessId).collection("customers")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Customer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .catch { handleStreamError(it, uid, path) }
        )
    }

    fun observeSuppliers(businessId: String): Flow<List<Supplier>> = flow {
        val uid = requireUserId()
        val path = "businesses/$businessId/suppliers"
        emitAll(
            db.collection("businesses").document(businessId).collection("suppliers")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Supplier::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .catch { handleStreamError(it, uid, path) }
        )
    }

    fun observeSales(businessId: String): Flow<List<Sale>> = flow {
        val uid = requireUserId()
        val path = "businesses/$businessId/sales"
        emitAll(
            db.collection("businesses").document(businessId).collection("sales")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Sale::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { handleStreamError(it, uid, path) }
        )
    }

    fun observeHeldBills(businessId: String): Flow<List<HeldBill>> = flow {
        val uid = requireUserId()
        val path = "businesses/$businessId/heldBills"
        emitAll(
            db.collection("businesses").document(businessId).collection("heldBills")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(HeldBill::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { handleStreamError(it, uid, path) }
        )
    }

    fun observePurchases(businessId: String): Flow<List<Purchase>> = flow {
        val uid = requireUserId()
        val path = "businesses/$businessId/purchases"
        emitAll(
            db.collection("businesses").document(businessId).collection("purchases")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Purchase::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { handleStreamError(it, uid, path) }
        )
    }

    fun observeLedger(businessId: String): Flow<List<LedgerEntry>> = flow {
        val uid = requireUserId()
        val path = "businesses/$businessId/ledgerEntries"
        emitAll(
            db.collection("businesses").document(businessId).collection("ledgerEntries")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LedgerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { handleStreamError(it, uid, path) }
        )
    }

    // --- Customers ---
    suspend fun saveCustomer(
        business: Business,
        existingId: String? = null,
        name: String,
        phone: String,
        address: String,
        openingBalance: Double,
        creditLimit: Double,
        notes: String
    ): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        if (name.trim().isEmpty()) return Result.failure(IllegalArgumentException("Customer name is required."))
        val bizRef = db.collection("businesses").document(business.id)
        val ref = if (existingId.isNullOrBlank()) bizRef.collection("customers").document()
        else bizRef.collection("customers").document(existingId)
        return try {
            val batch = db.batch()
            if (existingId.isNullOrBlank()) {
                batch.set(
                    ref,
                    mapOf(
                        "businessId" to business.id,
                        "ownerId" to business.ownerId,
                        "memberUids" to business.memberUids.ifEmpty { listOf(user.uid) },
                        "name" to name.trim().take(120),
                        "phone" to phone.trim().take(40),
                        "address" to address.trim().take(240),
                        "openingBalance" to openingBalance,
                        "currentBalance" to openingBalance,
                        "creditLimit" to creditLimit.coerceAtLeast(0.0),
                        "notes" to notes.trim().take(300),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (openingBalance > 0.0) {
                    val ledRef = bizRef.collection("ledgerEntries").document()
                    batch.set(
                        ledRef,
                        mapOf(
                            "businessId" to business.id,
                            "ownerId" to business.ownerId,
                            "memberUids" to business.memberUids.ifEmpty { listOf(user.uid) },
                            "partyType" to "CUSTOMER",
                            "partyId" to ref.id,
                            "partyName" to name.trim().take(120),
                            "entryType" to "OPENING",
                            "debit" to openingBalance,
                            "credit" to 0.0,
                            "balanceAfter" to openingBalance,
                            "paymentMethod" to "OPENING",
                            "referenceId" to ref.id,
                            "notes" to "Opening Khata Balance",
                            "userId" to user.uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            } else {
                batch.update(
                    ref,
                    mapOf(
                        "name" to name.trim().take(120),
                        "phone" to phone.trim().take(40),
                        "address" to address.trim().take(240),
                        "creditLimit" to creditLimit.coerceAtLeast(0.0),
                        "notes" to notes.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun receiveCustomerPayment(
        business: Business,
        customer: Customer,
        amount: Double,
        paymentMethod: String,
        notes: String
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than zero."))
        val bizRef = db.collection("businesses").document(business.id)
        val custRef = bizRef.collection("customers").document(customer.id)
        val ledRef = bizRef.collection("ledgerEntries").document()
        val accId = if (paymentMethod == "CASH") "cash_main" else "bank_main"
        val accRef = bizRef.collection("accounts").document(accId)

        return try {
            db.runTransaction { tx ->
                val cSnap = tx.get(custRef)
                val accSnap = tx.get(accRef)
                val curBal = (cSnap.get("currentBalance") as? Number)?.toDouble() ?: 0.0
                val newBal = (curBal - amount).coerceAtLeast(0.0)
                tx.update(custRef, mapOf("currentBalance" to newBal, "updatedAt" to FieldValue.serverTimestamp()))
                if (accSnap.exists()) {
                    val accBal = (accSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                    tx.update(accRef, mapOf("balance" to (accBal + amount), "updatedAt" to FieldValue.serverTimestamp()))
                }
                tx.set(
                    ledRef,
                    mapOf(
                        "businessId" to business.id,
                        "ownerId" to business.ownerId,
                        "memberUids" to business.memberUids.ifEmpty { listOf(user.uid) },
                        "partyType" to "CUSTOMER",
                        "partyId" to customer.id,
                        "partyName" to customer.name.take(120),
                        "entryType" to "PAYMENT_RECEIVED",
                        "debit" to 0.0,
                        "credit" to amount,
                        "balanceAfter" to newBal,
                        "paymentMethod" to paymentMethod,
                        "referenceId" to ledRef.id,
                        "notes" to notes.trim().ifBlank { "Payment Received ($paymentMethod)" }.take(300),
                        "userId" to user.uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, custRef.path)
            Result.failure(e)
        }
    }

    // --- Suppliers ---
    suspend fun saveSupplier(
        business: Business,
        name: String,
        company: String,
        phone: String,
        address: String,
        openingBalance: Double,
        notes: String
    ): Result<String> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        if (name.trim().isEmpty()) return Result.failure(IllegalArgumentException("Supplier name is required."))
        val bizRef = db.collection("businesses").document(business.id)
        val ref = bizRef.collection("suppliers").document()
        return try {
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "businessId" to business.id,
                    "ownerId" to business.ownerId,
                    "memberUids" to business.memberUids.ifEmpty { listOf(user.uid) },
                    "name" to name.trim().take(120),
                    "company" to company.trim().take(120),
                    "phone" to phone.trim().take(40),
                    "address" to address.trim().take(240),
                    "openingBalance" to openingBalance,
                    "currentBalance" to openingBalance,
                    "notes" to notes.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (openingBalance > 0.0) {
                batch.set(
                    bizRef.collection("ledgerEntries").document(),
                    mapOf(
                        "businessId" to business.id,
                        "ownerId" to business.ownerId,
                        "memberUids" to business.memberUids.ifEmpty { listOf(user.uid) },
                        "partyType" to "SUPPLIER",
                        "partyId" to ref.id,
                        "partyName" to name.trim().take(120),
                        "entryType" to "OPENING",
                        "debit" to 0.0,
                        "credit" to openingBalance,
                        "balanceAfter" to openingBalance,
                        "paymentMethod" to "OPENING",
                        "referenceId" to ref.id,
                        "notes" to "Opening Payable Balance",
                        "userId" to user.uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun paySupplier(
        business: Business,
        supplier: Supplier,
        amount: Double,
        paymentMethod: String,
        notes: String
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than zero."))
        val bizRef = db.collection("businesses").document(business.id)
        val supRef = bizRef.collection("suppliers").document(supplier.id)
        val ledRef = bizRef.collection("ledgerEntries").document()
        val accId = if (paymentMethod == "CASH") "cash_main" else "bank_main"
        val accRef = bizRef.collection("accounts").document(accId)
        return try {
            db.runTransaction { tx ->
                val sSnap = tx.get(supRef)
                val accSnap = tx.get(accRef)
                val curBal = (sSnap.get("currentBalance") as? Number)?.toDouble() ?: 0.0
                val newBal = (curBal - amount).coerceAtLeast(0.0)
                tx.update(supRef, mapOf("currentBalance" to newBal, "updatedAt" to FieldValue.serverTimestamp()))
                if (accSnap.exists()) {
                    val accBal = (accSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                    tx.update(accRef, mapOf("balance" to (accBal - amount), "updatedAt" to FieldValue.serverTimestamp()))
                }
                tx.set(
                    ledRef,
                    mapOf(
                        "businessId" to business.id,
                        "ownerId" to business.ownerId,
                        "memberUids" to business.memberUids.ifEmpty { listOf(user.uid) },
                        "partyType" to "SUPPLIER",
                        "partyId" to supplier.id,
                        "partyName" to supplier.name.take(120),
                        "entryType" to "PAYMENT_MADE",
                        "debit" to amount,
                        "credit" to 0.0,
                        "balanceAfter" to newBal,
                        "paymentMethod" to paymentMethod,
                        "referenceId" to ledRef.id,
                        "notes" to notes.trim().ifBlank { "Paid to Supplier ($paymentMethod)" }.take(300),
                        "userId" to user.uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, supRef.path)
            Result.failure(e)
        }
    }

    // --- Atomic POS Checkout ---
    suspend fun completeSaleCheckout(
        business: Business,
        customerId: String,
        customerName: String,
        items: List<SaleLineItem>,
        discountAmount: Double,
        taxAmount: Double,
        paymentMethod: String,
        amountReceivedInput: Double,
        wholesaleApplied: Boolean,
        notes: String,
        idempotencyKey: String,
        orderType: String = "",
        tableNumber: String = "",
        kotNotes: String = "",
        customerTaxId: String = ""
    ): Result<Sale> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        if (items.isEmpty()) return Result.failure(IllegalArgumentException("Cart is empty."))
        val subtotal = items.sumOf { it.lineTotal }
        val grandTotal = (subtotal - discountAmount + taxAmount).coerceAtLeast(0.0)
        val totalCost = items.sumOf { it.costPrice * it.qty }
        val grossProfit = grandTotal - totalCost - taxAmount

        val effectivePaid = when (paymentMethod) {
            "CREDIT" -> amountReceivedInput.coerceIn(0.0, grandTotal)
            else -> amountReceivedInput.coerceAtLeast(0.0).coerceAtMost(grandTotal)
        }
        val changeAmount = if (paymentMethod == "CREDIT") 0.0 else (amountReceivedInput - grandTotal).coerceAtLeast(0.0)
        val dueAmount = (grandTotal - effectivePaid).coerceAtLeast(0.0)
        val paymentStatus = when {
            dueAmount <= 0.01 -> "PAID"
            effectivePaid > 0.01 -> "PARTIAL"
            else -> "PENDING"
        }

        val bizRef = db.collection("businesses").document(business.id)
        val saleRef = bizRef.collection("sales").document(idempotencyKey.take(120).replace(Regex("[^a-zA-Z0-9_\\-]"), "_"))
        val accId = if (paymentMethod == "CASH") "cash_main" else "bank_main"
        val accRef = bizRef.collection("accounts").document(accId)
        val members = business.memberUids.ifEmpty { listOf(user.uid) }
        val dayKey = todayDayKey()
        val monthKey = currentMonthKey()

        return try {
            val savedSale = db.runTransaction { tx ->
                // Duplicate checkout guard
                val existingSale = tx.get(saleRef)
                if (existingSale.exists()) {
                    throw IllegalStateException("This bill was already completed.")
                }

                val bizSnap = tx.get(bizRef)
                val nextSeq = ((bizSnap.get("invoiceSeq") as? Number)?.toLong() ?: 0L) + 1L
                val invNo = String.format(Locale.US, "INV-%04d", nextSeq)

                // Read all product snapshots FIRST (Firestore transaction rule: all reads before writes)
                val productSnaps = items.map { item ->
                    item to tx.get(bizRef.collection("products").document(item.productId))
                }
                val custRef = if (customerId.isNotBlank()) bizRef.collection("customers").document(customerId) else null
                val custSnap = if (custRef != null && dueAmount > 0.0) tx.get(custRef) else null
                val accSnap = if (effectivePaid > 0.0) tx.get(accRef) else null

                // Validate stock availability
                for ((item, pSnap) in productSnaps) {
                    if (pSnap.exists()) {
                        val currentStock = (pSnap.get("stockQty") as? Number)?.toDouble() ?: 0.0
                        val newStock = currentStock - item.qty
                        if (newStock < 0.0 && !business.allowNegativeStock) {
                            throw IllegalStateException("Insufficient stock for ${item.name} (${currentStock} left).")
                        }
                    }
                }

                // Perform writes: update business sequence
                tx.update(bizRef, mapOf("invoiceSeq" to nextSeq, "updatedAt" to FieldValue.serverTimestamp()))

                // Deduct stock + write immutable StockMovements
                for ((item, pSnap) in productSnaps) {
                    if (pSnap.exists()) {
                        val currentStock = (pSnap.get("stockQty") as? Number)?.toDouble() ?: 0.0
                        val newStock = currentStock - item.qty
                        tx.update(
                            pSnap.reference,
                            mapOf("stockQty" to newStock, "updatedAt" to FieldValue.serverTimestamp())
                        )
                        val movRef = bizRef.collection("stockMovements").document()
                        tx.set(
                            movRef,
                            mapOf(
                                "businessId" to business.id,
                                "ownerId" to business.ownerId,
                                "memberUids" to members,
                                "productId" to item.productId,
                                "productName" to item.name.take(140),
                                "movementType" to "OUT",
                                "quantity" to item.qty,
                                "previousQty" to currentStock,
                                "newQty" to newStock,
                                "reason" to "POS Sale $invNo",
                                "referenceId" to saleRef.id,
                                "userId" to user.uid,
                                "userName" to (user.displayName ?: "Cashier").take(120),
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                // Update cash/bank account balance ONLY for amount actually received (never credit!)
                if (effectivePaid > 0.0 && accSnap != null && accSnap.exists()) {
                    val curAccBal = (accSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                    tx.update(accRef, mapOf("balance" to (curAccBal + effectivePaid), "updatedAt" to FieldValue.serverTimestamp()))
                }

                // Update customer Khata balance + immutable ledger entry if dueAmount > 0
                if (dueAmount > 0.0 && custRef != null && custSnap != null && custSnap.exists()) {
                    val curCustBal = (custSnap.get("currentBalance") as? Number)?.toDouble() ?: 0.0
                    val newCustBal = curCustBal + dueAmount
                    tx.update(custRef, mapOf("currentBalance" to newCustBal, "updatedAt" to FieldValue.serverTimestamp()))
                    val ledRef = bizRef.collection("ledgerEntries").document()
                    tx.set(
                        ledRef,
                        mapOf(
                            "businessId" to business.id,
                            "ownerId" to business.ownerId,
                            "memberUids" to members,
                            "partyType" to "CUSTOMER",
                            "partyId" to customerId,
                            "partyName" to customerName.take(120),
                            "entryType" to "SALE",
                            "debit" to dueAmount,
                            "credit" to 0.0,
                            "balanceAfter" to newCustBal,
                            "paymentMethod" to paymentMethod,
                            "referenceId" to invNo,
                            "notes" to "Credit balance from $invNo",
                            "userId" to user.uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val itemMaps = items.map {
                    mapOf(
                        "productId" to it.productId,
                        "name" to it.name,
                        "unit" to it.unit,
                        "qty" to it.qty,
                        "unitPrice" to it.unitPrice,
                        "costPrice" to it.costPrice,
                        "itemDiscount" to it.itemDiscount,
                        "wholesaleRateUsed" to it.wholesaleRateUsed,
                        "lineTotal" to it.lineTotal,
                        "variantInfo" to it.variantInfo.take(80),
                        "batchNumber" to it.batchNumber.take(60),
                        "expiryDate" to it.expiryDate.take(30),
                        "imeiOrSerial" to it.imeiOrSerial.take(80),
                        "warrantyMonths" to it.warrantyMonths.coerceAtLeast(0L)
                    )
                }

                val cleanOrderType = orderType.trim().take(40)
                val cleanTableNumber = tableNumber.trim().take(20)
                val cleanKotNotes = kotNotes.trim().take(240)
                val cleanTaxId = customerTaxId.trim().take(60)

                val salePayload = buildMap<String, Any> {
                    put("businessId", business.id)
                    put("ownerId", business.ownerId)
                    put("memberUids", members)
                    put("invoiceNumber", invNo)
                    put("customerId", customerId)
                    put("customerName", customerName.ifBlank { "Walk-in Customer" }.take(120))
                    if (cleanTaxId.isNotBlank()) put("customerTaxId", cleanTaxId)
                    put("items", itemMaps)
                    put("subtotal", subtotal)
                    put("discountAmount", discountAmount)
                    put("taxAmount", taxAmount)
                    put("grandTotal", grandTotal)
                    put("totalCost", totalCost)
                    put("grossProfit", grossProfit)
                    put("paidAmount", effectivePaid)
                    put("dueAmount", dueAmount)
                    put("changeAmount", changeAmount)
                    put("paymentMethod", paymentMethod)
                    put("paymentStatus", paymentStatus)
                    put("wholesaleApplied", wholesaleApplied)
                    put("returnedAmount", 0.0)
                    put("notes", notes.trim().take(300))
                    if (cleanOrderType.isNotBlank()) put("orderType", cleanOrderType)
                    if (cleanTableNumber.isNotBlank()) put("tableNumber", cleanTableNumber)
                    if (cleanKotNotes.isNotBlank()) put("kotNotes", cleanKotNotes)
                    put("cashierUid", user.uid)
                    put("cashierName", (user.displayName ?: "Cashier").take(120))
                    put("idempotencyKey", saleRef.id)
                    put("dayKey", dayKey)
                    put("monthKey", monthKey)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                tx.set(saleRef, salePayload)

                Sale(
                    id = saleRef.id,
                    businessId = business.id,
                    ownerId = business.ownerId,
                    memberUids = members,
                    invoiceNumber = invNo,
                    customerId = customerId,
                    customerName = customerName.ifBlank { "Walk-in Customer" },
                    customerTaxId = cleanTaxId,
                    items = items,
                    subtotal = subtotal,
                    discountAmount = discountAmount,
                    taxAmount = taxAmount,
                    grandTotal = grandTotal,
                    totalCost = totalCost,
                    grossProfit = grossProfit,
                    paidAmount = effectivePaid,
                    dueAmount = dueAmount,
                    changeAmount = changeAmount,
                    paymentMethod = paymentMethod,
                    paymentStatus = paymentStatus,
                    wholesaleApplied = wholesaleApplied,
                    notes = notes.trim().take(300),
                    orderType = cleanOrderType,
                    tableNumber = cleanTableNumber,
                    kotNotes = cleanKotNotes,
                    cashierUid = user.uid,
                    cashierName = (user.displayName ?: "Cashier").take(120),
                    dayKey = dayKey,
                    monthKey = monthKey
                )
            }.await()
            Result.success(savedSale)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, saleRef.path)
            Result.failure(e)
        }
    }

    // --- Sales Return & Exchange ---
    suspend fun processSaleReturn(
        business: Business,
        sale: Sale,
        returnAmount: Double,
        restockItems: Boolean,
        reason: String,
        refundMethod: String = "CASH", // CASH | BANK | KHATA_ONLY
        returnedItems: Map<String, Double> = emptyMap() // productId -> exact qty to restock
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val maxEligible = (sale.grandTotal - sale.returnedAmount).coerceAtLeast(0.0)
        if (returnAmount <= 0.0 || returnAmount > maxEligible + 0.01) {
            return Result.failure(IllegalArgumentException("Return amount must be between Rs 1 and Rs ${maxEligible.toLong()}."))
        }
        val bizRef = db.collection("businesses").document(business.id)
        val saleRef = bizRef.collection("sales").document(sale.id)
        val members = business.memberUids.ifEmpty { listOf(user.uid) }
        val refundAccId = when (refundMethod) {
            "CASH" -> "cash_main"
            "BANK" -> "bank_main"
            else -> null
        }
        val refundAccRef = refundAccId?.let { bizRef.collection("accounts").document(it) }
        return try {
            db.runTransaction { tx ->
                // All reads first
                val sSnap = tx.get(saleRef)
                val alreadyRet = (sSnap.get("returnedAmount") as? Number)?.toDouble() ?: 0.0
                val newReturned = (alreadyRet + returnAmount).coerceAtMost(sale.grandTotal)
                val newStatus = if (newReturned >= sale.grandTotal - 0.01) "RETURNED" else sale.paymentStatus
                val custRef = if (sale.customerId.isNotBlank()) bizRef.collection("customers").document(sale.customerId) else null
                val custSnap = if (custRef != null) tx.get(custRef) else null
                val accSnap = if (refundAccRef != null) tx.get(refundAccRef) else null

                val itemsToProcess = sale.items.filter { item ->
                    if (returnedItems.isEmpty()) true else (returnedItems[item.productId] ?: 0.0) > 0.0
                }
                val prodSnaps = if (restockItems) {
                    itemsToProcess.map { it to tx.get(bizRef.collection("products").document(it.productId)) }
                } else emptyList()

                // Compute new due/paid for accurate reporting
                val updatedDue = (sale.dueAmount - if (refundMethod == "KHATA_ONLY") returnAmount else 0.0).coerceAtLeast(0.0)
                val noteSuffix = "Return ($refundMethod): $reason"

                // Writes
                tx.update(
                    saleRef,
                    mapOf(
                        "returnedAmount" to newReturned,
                        "dueAmount" to updatedDue,
                        "paymentStatus" to newStatus,
                        "notes" to "${sale.notes} | $noteSuffix".trim(' ', '|').take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                // Refund from Cash / Bank drawer if selected
                if (refundAccRef != null && accSnap != null && accSnap.exists()) {
                    val curAccBal = (accSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                    tx.update(
                        refundAccRef,
                        mapOf("balance" to (curAccBal - returnAmount), "updatedAt" to FieldValue.serverTimestamp())
                    )
                }

                if (restockItems) {
                    for ((item, pSnap) in prodSnaps) {
                        if (pSnap.exists()) {
                            val curStock = (pSnap.get("stockQty") as? Number)?.toDouble() ?: 0.0
                            val qtyBack = if (returnedItems.isNotEmpty()) {
                                (returnedItems[item.productId] ?: 0.0).coerceIn(0.0, item.qty)
                            } else {
                                val ratio = (returnAmount / sale.grandTotal.coerceAtLeast(1.0)).coerceIn(0.0, 1.0)
                                item.qty * ratio
                            }
                            if (qtyBack > 0.0) {
                                tx.update(pSnap.reference, mapOf("stockQty" to (curStock + qtyBack), "updatedAt" to FieldValue.serverTimestamp()))
                                tx.set(
                                    bizRef.collection("stockMovements").document(),
                                    mapOf(
                                        "businessId" to business.id,
                                        "ownerId" to business.ownerId,
                                        "memberUids" to members,
                                        "productId" to item.productId,
                                        "productName" to item.name.take(140),
                                        "movementType" to "RETURN",
                                        "quantity" to qtyBack,
                                        "previousQty" to curStock,
                                        "newQty" to (curStock + qtyBack),
                                        "reason" to "Return ${sale.invoiceNumber} ($refundMethod): $reason".take(200),
                                        "referenceId" to sale.id,
                                        "userId" to user.uid,
                                        "userName" to (user.displayName ?: "Owner").take(120),
                                        "createdAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                        }
                    }
                }

                // Adjust customer Khata ledger if linked customer and (khata refund or credit balance exists)
                if (custRef != null && custSnap != null && custSnap.exists()) {
                    val curBal = (custSnap.get("currentBalance") as? Number)?.toDouble() ?: 0.0
                    val deductFromKhata = if (refundMethod == "KHATA_ONLY") returnAmount else 0.0
                    val newBal = (curBal - deductFromKhata).coerceAtLeast(0.0)
                    if (deductFromKhata > 0.0) {
                        tx.update(custRef, mapOf("currentBalance" to newBal, "updatedAt" to FieldValue.serverTimestamp()))
                    }
                    tx.set(
                        bizRef.collection("ledgerEntries").document(),
                        mapOf(
                            "businessId" to business.id,
                            "ownerId" to business.ownerId,
                            "memberUids" to members,
                            "partyType" to "CUSTOMER",
                            "partyId" to sale.customerId,
                            "partyName" to sale.customerName.take(120),
                            "entryType" to "SALE_RETURN",
                            "debit" to 0.0,
                            "credit" to returnAmount,
                            "balanceAfter" to newBal,
                            "paymentMethod" to refundMethod,
                            "referenceId" to sale.invoiceNumber,
                            "notes" to "$refundMethod refund: $reason".take(300),
                            "userId" to user.uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, saleRef.path)
            Result.failure(e)
        }
    }

    // --- Held Bills ---
    suspend fun holdBill(
        business: Business,
        label: String,
        customerId: String,
        customerName: String,
        items: List<SaleLineItem>,
        wholesaleApplied: Boolean,
        discountAmount: Double,
        orderType: String = "",
        tableNumber: String = "",
        kotNotes: String = ""
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = db.collection("businesses").document(business.id).collection("heldBills").document()
        val cleanOrderType = orderType.trim().take(40)
        val cleanTableNumber = tableNumber.trim().take(20)
        val cleanKotNotes = kotNotes.trim().take(240)
        return try {
            val payload = buildMap<String, Any> {
                put("businessId", business.id)
                put("ownerId", business.ownerId)
                put("memberUids", business.memberUids.ifEmpty { listOf(user.uid) })
                put("label", label.trim().ifBlank { customerName.ifBlank { "Held Bill" } }.take(120))
                put("customerId", customerId)
                put("customerName", customerName.ifBlank { "Walk-in Customer" }.take(120))
                put(
                    "items",
                    items.map {
                        mapOf(
                            "productId" to it.productId,
                            "name" to it.name,
                            "unit" to it.unit,
                            "qty" to it.qty,
                            "unitPrice" to it.unitPrice,
                            "costPrice" to it.costPrice,
                            "itemDiscount" to it.itemDiscount,
                            "wholesaleRateUsed" to it.wholesaleRateUsed,
                            "lineTotal" to it.lineTotal,
                            "variantInfo" to it.variantInfo.take(80),
                            "batchNumber" to it.batchNumber.take(60),
                            "expiryDate" to it.expiryDate.take(30),
                            "imeiOrSerial" to it.imeiOrSerial.take(80),
                            "warrantyMonths" to it.warrantyMonths.coerceAtLeast(0L)
                        )
                    }
                )
                put("wholesaleApplied", wholesaleApplied)
                put("discountAmount", discountAmount)
                put("notes", cleanKotNotes.take(200))
                if (cleanOrderType.isNotBlank()) put("orderType", cleanOrderType)
                if (cleanTableNumber.isNotBlank()) put("tableNumber", cleanTableNumber)
                if (cleanKotNotes.isNotBlank()) put("kotNotes", cleanKotNotes)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteHeldBill(businessId: String, billId: String): Result<Unit> {
        return try {
            db.collection("businesses").document(businessId).collection("heldBills").document(billId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "businesses/$businessId/heldBills/$billId")
            Result.failure(e)
        }
    }

    // --- Purchases ---
    suspend fun recordPurchase(
        business: Business,
        supplier: Supplier,
        items: List<PurchaseLineItem>,
        discountAmount: Double,
        paidAmount: Double,
        notes: String
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        if (items.isEmpty()) return Result.failure(IllegalArgumentException("Add at least one product to purchase."))
        val subtotal = items.sumOf { it.lineTotal }
        val grandTotal = (subtotal - discountAmount).coerceAtLeast(0.0)
        val effPaid = paidAmount.coerceIn(0.0, grandTotal)
        val due = (grandTotal - effPaid).coerceAtLeast(0.0)
        val status = when {
            due <= 0.01 -> "PAID"
            effPaid > 0.01 -> "PARTIAL"
            else -> "PENDING"
        }
        val bizRef = db.collection("businesses").document(business.id)
        val purRef = bizRef.collection("purchases").document()
        val supRef = bizRef.collection("suppliers").document(supplier.id)
        val members = business.memberUids.ifEmpty { listOf(user.uid) }
        val poNumber = "PO-${System.currentTimeMillis() % 100000}"

        return try {
            db.runTransaction { tx ->
                val supSnap = tx.get(supRef)
                val prodSnaps = items.map { it to tx.get(bizRef.collection("products").document(it.productId)) }
                val accRef = bizRef.collection("accounts").document("cash_main")
                val accSnap = if (effPaid > 0.0) tx.get(accRef) else null

                for ((item, pSnap) in prodSnaps) {
                    if (pSnap.exists()) {
                        val curQty = (pSnap.get("stockQty") as? Number)?.toDouble() ?: 0.0
                        val newQty = curQty + item.qty
                        tx.update(
                            pSnap.reference,
                            mapOf(
                                "stockQty" to newQty,
                                "purchasePrice" to item.purchasePrice,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        tx.set(
                            bizRef.collection("stockMovements").document(),
                            mapOf(
                                "businessId" to business.id,
                                "ownerId" to business.ownerId,
                                "memberUids" to members,
                                "productId" to item.productId,
                                "productName" to item.name.take(140),
                                "movementType" to "IN",
                                "quantity" to item.qty,
                                "previousQty" to curQty,
                                "newQty" to newQty,
                                "reason" to "Purchase $poNumber",
                                "referenceId" to purRef.id,
                                "userId" to user.uid,
                                "userName" to (user.displayName ?: "Owner").take(120),
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                if (effPaid > 0.0 && accSnap != null && accSnap.exists()) {
                    val curAcc = (accSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                    tx.update(accRef, mapOf("balance" to (curAcc - effPaid), "updatedAt" to FieldValue.serverTimestamp()))
                }

                if (due > 0.0 && supSnap.exists()) {
                    val curBal = (supSnap.get("currentBalance") as? Number)?.toDouble() ?: 0.0
                    val newBal = curBal + due
                    tx.update(supRef, mapOf("currentBalance" to newBal, "updatedAt" to FieldValue.serverTimestamp()))
                    tx.set(
                        bizRef.collection("ledgerEntries").document(),
                        mapOf(
                            "businessId" to business.id,
                            "ownerId" to business.ownerId,
                            "memberUids" to members,
                            "partyType" to "SUPPLIER",
                            "partyId" to supplier.id,
                            "partyName" to supplier.name.take(120),
                            "entryType" to "PURCHASE",
                            "debit" to 0.0,
                            "credit" to due,
                            "balanceAfter" to newBal,
                            "paymentMethod" to "CREDIT",
                            "referenceId" to poNumber,
                            "notes" to "Payable from $poNumber",
                            "userId" to user.uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.set(
                    purRef,
                    mapOf(
                        "businessId" to business.id,
                        "ownerId" to business.ownerId,
                        "memberUids" to members,
                        "purchaseNumber" to poNumber,
                        "supplierId" to supplier.id,
                        "supplierName" to supplier.name.take(120),
                        "items" to items.map {
                            mapOf(
                                "productId" to it.productId,
                                "name" to it.name,
                                "unit" to it.unit,
                                "qty" to it.qty,
                                "purchasePrice" to it.purchasePrice,
                                "lineTotal" to it.lineTotal
                            )
                        },
                        "subtotal" to subtotal,
                        "discountAmount" to discountAmount,
                        "taxAmount" to 0.0,
                        "grandTotal" to grandTotal,
                        "paidAmount" to effPaid,
                        "dueAmount" to due,
                        "paymentStatus" to status,
                        "notes" to notes.trim().take(300),
                        "userId" to user.uid,
                        "dayKey" to todayDayKey(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, purRef.path)
            Result.failure(e)
        }
    }
}
