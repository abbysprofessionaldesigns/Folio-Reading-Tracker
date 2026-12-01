package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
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
import kotlin.math.max

sealed interface AccountDeletionOutcome {
    data object Deleted : AccountDeletionOutcome
    data object RequiresRecentLogin : AccountDeletionOutcome
    data class Error(val message: String) : AccountDeletionOutcome
}

class FolioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Folio data.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session mismatch while observing profile." }
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observeFolios(userId: String): Flow<List<Folio>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session mismatch while observing folios." }
        val path = "users/$uid/folios"
        emitAll(
            userDoc(uid).collection("folios")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Folio::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeHoldings(userId: String): Flow<List<Holding>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session mismatch while observing holdings." }
        val path = "users/$uid/holdings"
        emitAll(
            userDoc(uid).collection("holdings")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Holding::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeTransactions(userId: String): Flow<List<FolioTransaction>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session mismatch while observing transactions." }
        val path = "users/$uid/transactions"
        emitAll(
            userDoc(uid).collection("transactions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FolioTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.dateMillis }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeWatchlist(userId: String): Flow<List<WatchlistItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session mismatch while observing watchlist." }
        val path = "users/$uid/watchlist"
        emitAll(
            userDoc(uid).collection("watchlist")
                .snapshots()
                .map { snap ->
                    snap.toObjects(WatchlistItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.symbol }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun ensureUserProfile(displayName: String, defaultCurrency: CurrencyCode = CurrencyCode.USD): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snapshot = ref.get().await()
            if (!snapshot.exists()) {
                val safeName = displayName.trim().ifBlank { "Investor" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "defaultCurrency" to defaultCurrency.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDefaultCurrency(currency: CurrencyCode): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snapshot = ref.get().await()
            if (snapshot.exists()) {
                ref.update(
                    mapOf(
                        "defaultCurrency" to currency.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val safeName = auth.currentUser?.displayName?.trim()?.ifBlank { "Investor" }?.take(80) ?: "Investor"
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "defaultCurrency" to currency.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createFolio(
        name: String,
        description: String,
        currency: CurrencyCode,
        targetGoal: Double,
        accent: FolioAccent
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/folios"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            require(cleanName.length in 1..60) { "Folio name must be between 1 and 60 characters." }
            require(targetGoal >= 0.0 && targetGoal <= 1_000_000_000_000.0) { "Target goal must be non-negative." }
            val cleanDesc = description.trim().take(200)

            val docRef = userDoc(uid).collection("folios").document()
            path = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "name" to cleanName,
                "description" to cleanDesc.ifEmpty { null },
                "currency" to currency.name,
                "targetGoal" to targetGoal,
                "accentKey" to accent.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFolio(
        folioId: String,
        name: String,
        description: String,
        currency: CurrencyCode,
        targetGoal: Double,
        accent: FolioAccent
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/folios/$folioId"
        return try {
            val uid = requireUserId()
            require(folioId.isNotBlank()) { "Folio ID cannot be blank." }
            val cleanName = name.trim()
            require(cleanName.length in 1..60) { "Folio name must be between 1 and 60 characters." }
            require(targetGoal >= 0.0 && targetGoal <= 1_000_000_000_000.0) { "Target goal must be non-negative." }
            val cleanDesc = description.trim().take(200)

            val docRef = userDoc(uid).collection("folios").document(folioId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "name" to cleanName,
                    "description" to cleanDesc,
                    "currency" to currency.name,
                    "targetGoal" to targetGoal,
                    "accentKey" to accent.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFolioAndRelated(folioId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/folios/$folioId"
        return try {
            val uid = requireUserId()
            require(folioId.isNotBlank()) { "Folio ID cannot be blank." }
            val userRef = userDoc(uid)
            val folioRef = userRef.collection("folios").document(folioId)
            path = folioRef.path

            val holdingsSnap = userRef.collection("holdings")
                .whereEqualTo("folioId", folioId)
                .get()
                .await()
            val txSnap = userRef.collection("transactions")
                .whereEqualTo("folioId", folioId)
                .get()
                .await()

            val batch = db.batch()
            holdingsSnap.documents.forEach { batch.delete(it.reference) }
            txSnap.documents.forEach { batch.delete(it.reference) }
            batch.delete(folioRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addHolding(
        folioId: String,
        symbol: String,
        name: String,
        assetClass: AssetClass,
        sector: String,
        quantity: Double,
        avgCost: Double,
        currentPrice: Double,
        dividendYield: Double,
        notes: String
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/holdings"
        return try {
            val uid = requireUserId()
            val cleanSymbol = symbol.trim().uppercase()
            val cleanName = name.trim()
            require(folioId.isNotBlank()) { "Please select a folio." }
            require(cleanSymbol.length in 1..16) { "Symbol must be 1 to 16 characters." }
            require(cleanName.length in 1..80) { "Asset name must be 1 to 80 characters." }
            require(quantity >= 0.0 && avgCost >= 0.0 && currentPrice >= 0.0) { "Values must be non-negative." }
            require(dividendYield in 0.0..100.0) { "Dividend yield must be between 0% and 100%." }

            val docRef = userDoc(uid).collection("holdings").document()
            path = docRef.path
            val cleanSector = sector.trim().take(40)
            val cleanNotes = notes.trim().take(300)

            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "folioId" to folioId,
                "symbol" to cleanSymbol,
                "name" to cleanName,
                "assetClass" to assetClass.name,
                "sector" to cleanSector.ifEmpty { null },
                "quantity" to quantity,
                "avgCost" to avgCost,
                "currentPrice" to currentPrice,
                "dividendYield" to dividendYield,
                "notes" to cleanNotes.ifEmpty { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateHolding(
        holdingId: String,
        folioId: String,
        symbol: String,
        name: String,
        assetClass: AssetClass,
        sector: String,
        quantity: Double,
        avgCost: Double,
        currentPrice: Double,
        dividendYield: Double,
        notes: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/holdings/$holdingId"
        return try {
            val uid = requireUserId()
            require(holdingId.isNotBlank()) { "Holding ID cannot be blank." }
            val cleanSymbol = symbol.trim().uppercase()
            val cleanName = name.trim()
            require(folioId.isNotBlank()) { "Folio is required." }
            require(cleanSymbol.length in 1..16) { "Symbol must be 1 to 16 characters." }
            require(cleanName.length in 1..80) { "Asset name must be 1 to 80 characters." }
            require(quantity >= 0.0 && avgCost >= 0.0 && currentPrice >= 0.0) { "Values must be non-negative." }
            require(dividendYield in 0.0..100.0) { "Dividend yield must be between 0% and 100%." }

            val docRef = userDoc(uid).collection("holdings").document(holdingId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "folioId" to folioId,
                    "symbol" to cleanSymbol,
                    "name" to cleanName,
                    "assetClass" to assetClass.name,
                    "sector" to sector.trim().take(40),
                    "quantity" to quantity,
                    "avgCost" to avgCost,
                    "currentPrice" to currentPrice,
                    "dividendYield" to dividendYield,
                    "notes" to notes.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateHoldingPrices(priceUpdates: Map<String, Double>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/holdings"
        return try {
            val uid = requireUserId()
            if (priceUpdates.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            val col = userDoc(uid).collection("holdings")
            priceUpdates.forEach { (holdingId, price) ->
                if (holdingId.isNotBlank() && price >= 0.0 && price <= 1_000_000_000_000.0) {
                    batch.update(
                        col.document(holdingId),
                        mapOf(
                            "currentPrice" to price,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHolding(holdingId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/holdings/$holdingId"
        return try {
            val uid = requireUserId()
            require(holdingId.isNotBlank()) { "Holding ID cannot be blank." }
            val docRef = userDoc(uid).collection("holdings").document(holdingId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordTransaction(
        folioId: String,
        linkedHolding: Holding?,
        symbol: String,
        type: TransactionType,
        quantity: Double,
        pricePerUnit: Double,
        fees: Double,
        totalAmount: Double,
        dateMillis: Long,
        notes: String,
        applyToHolding: Boolean
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions"
        return try {
            val uid = requireUserId()
            val cleanSymbol = symbol.trim().uppercase()
            require(folioId.isNotBlank()) { "Please select a folio." }
            require(cleanSymbol.length in 1..16) { "Symbol must be 1 to 16 characters." }
            require(quantity >= 0.0 && pricePerUnit >= 0.0 && fees >= 0.0 && totalAmount >= 0.0) {
                "Amounts must be non-negative."
            }
            require(dateMillis > 0L) { "Invalid transaction date." }

            val txRef = userDoc(uid).collection("transactions").document()
            path = txRef.path
            val cleanNotes = notes.trim().take(300)
            val txPayload = mapOf<String, Any?>(
                "userId" to uid,
                "folioId" to folioId,
                "holdingId" to linkedHolding?.id?.takeIf { it.isNotBlank() },
                "symbol" to cleanSymbol,
                "type" to type.name,
                "quantity" to quantity,
                "pricePerUnit" to pricePerUnit,
                "fees" to fees,
                "totalAmount" to totalAmount,
                "dateMillis" to dateMillis,
                "notes" to cleanNotes.ifEmpty { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val batch = db.batch()
            batch.set(txRef, txPayload)

            if (applyToHolding && linkedHolding != null && linkedHolding.id.isNotBlank() && quantity > 0.0) {
                val holdingRef = userDoc(uid).collection("holdings").document(linkedHolding.id)
                when (type) {
                    TransactionType.BUY -> {
                        val newQty = linkedHolding.quantity + quantity
                        val newAvgCost = if (newQty > 0.0) {
                            ((linkedHolding.quantity * linkedHolding.avgCost) + (quantity * pricePerUnit) + fees) / newQty
                        } else {
                            pricePerUnit
                        }
                        batch.update(
                            holdingRef,
                            mapOf(
                                "quantity" to newQty,
                                "avgCost" to newAvgCost,
                                "currentPrice" to if (pricePerUnit > 0.0) pricePerUnit else linkedHolding.currentPrice,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    TransactionType.SELL -> {
                        val newQty = max(0.0, linkedHolding.quantity - quantity)
                        batch.update(
                            holdingRef,
                            mapOf(
                                "quantity" to newQty,
                                "currentPrice" to if (pricePerUnit > 0.0) pricePerUnit else linkedHolding.currentPrice,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    else -> Unit
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(transactionId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            require(transactionId.isNotBlank()) { "Transaction ID cannot be blank." }
            val docRef = userDoc(uid).collection("transactions").document(transactionId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addWatchlistItem(
        symbol: String,
        name: String,
        assetClass: AssetClass,
        currentPrice: Double,
        targetPrice: Double,
        notes: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/watchlist"
        return try {
            val uid = requireUserId()
            val cleanSymbol = symbol.trim().uppercase()
            val cleanName = name.trim()
            require(cleanSymbol.length in 1..16) { "Symbol must be 1 to 16 characters." }
            require(cleanName.length in 1..80) { "Name must be 1 to 80 characters." }
            require(currentPrice >= 0.0 && targetPrice >= 0.0) { "Prices must be non-negative." }

            val docRef = userDoc(uid).collection("watchlist").document()
            path = docRef.path
            val cleanNotes = notes.trim().take(300)
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "symbol" to cleanSymbol,
                "name" to cleanName,
                "assetClass" to assetClass.name,
                "currentPrice" to currentPrice,
                "targetPrice" to targetPrice,
                "notes" to cleanNotes.ifEmpty { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWatchlistItem(
        watchItemId: String,
        symbol: String,
        name: String,
        assetClass: AssetClass,
        currentPrice: Double,
        targetPrice: Double,
        notes: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/watchlist/$watchItemId"
        return try {
            val uid = requireUserId()
            require(watchItemId.isNotBlank()) { "Watchlist ID cannot be blank." }
            val cleanSymbol = symbol.trim().uppercase()
            val cleanName = name.trim()
            require(cleanSymbol.length in 1..16) { "Symbol must be 1 to 16 characters." }
            require(cleanName.length in 1..80) { "Name must be 1 to 80 characters." }
            require(currentPrice >= 0.0 && targetPrice >= 0.0) { "Prices must be non-negative." }

            val docRef = userDoc(uid).collection("watchlist").document(watchItemId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "symbol" to cleanSymbol,
                    "name" to cleanName,
                    "assetClass" to assetClass.name,
                    "currentPrice" to currentPrice,
                    "targetPrice" to targetPrice,
                    "notes" to notes.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWatchlistItem(watchItemId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/watchlist/$watchItemId"
        return try {
            val uid = requireUserId()
            require(watchItemId.isNotBlank()) { "Watchlist ID cannot be blank." }
            val docRef = userDoc(uid).collection("watchlist").document(watchItemId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeDeletionRequests(userId: String): Flow<List<AccountDeletionRequest>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Session mismatch while observing deletion requests." }
        val path = "users/$uid/deletion_requests"
        emitAll(
            userDoc(uid).collection("deletion_requests")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AccountDeletionRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun submitAccountDeletionRequest(reason: String, notes: String): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/deletion_requests"
        return try {
            val uid = requireUserId()
            val cleanReason = reason.trim().ifBlank { "User requested deletion" }.take(80)
            val cleanNotes = notes.trim().take(300)
            val docRef = userDoc(uid).collection("deletion_requests").document()
            path = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "reason" to cleanReason,
                "notes" to cleanNotes.ifEmpty { null },
                "status" to DeletionRequestStatus.PENDING.name,
                "deleteAllData" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelAccountDeletionRequest(requestId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/deletion_requests/$requestId"
        return try {
            val uid = requireUserId()
            require(requestId.isNotBlank()) { "Deletion request ID cannot be blank." }
            val docRef = userDoc(uid).collection("deletion_requests").document(requestId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to DeletionRequestStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserDataAndAccount(): AccountDeletionOutcome {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val user = auth.currentUser
                ?: return AccountDeletionOutcome.Error("User must be signed in to delete account.")
            val uid = user.uid
            val userRef = userDoc(uid)
            currentPath = userRef.path

            val subcollections = listOf("holdings", "transactions", "watchlist", "folios", "deletion_requests")
            val refsToDelete = mutableListOf<DocumentReference>()
            for (sub in subcollections) {
                currentPath = "users/$uid/$sub"
                val snap = userRef.collection(sub).get().await()
                snap.documents.forEach { refsToDelete.add(it.reference) }
            }
            refsToDelete.add(userRef)

            // Commit deletions in chunks safely below Firestore's 500-operation batch limit
            currentPath = "users/$uid"
            refsToDelete.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }

            user.delete().await()
            AccountDeletionOutcome.Deleted
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            AccountDeletionOutcome.RequiresRecentLogin
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, currentPath)
            AccountDeletionOutcome.Error(e.localizedMessage ?: "Failed to delete account.")
        }
    }
}
