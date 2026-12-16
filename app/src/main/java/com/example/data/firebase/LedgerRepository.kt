package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AccountType
import com.example.data.model.Budget
import com.example.data.model.CATEGORY_OVERALL
import com.example.data.model.CATEGORY_TRANSFER
import com.example.data.model.CustomCategory
import com.example.data.model.CustomCategoryIcon
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.IncomeCategory
import com.example.data.model.LedgerAccount
import com.example.data.model.LoanDirection
import com.example.data.model.LoanRecord
import com.example.data.model.LoanStatus
import com.example.data.model.RecurringFrequency
import com.example.data.model.RecurringTransaction
import com.example.data.model.SavingsGoal
import com.example.data.model.TransactionType
import com.google.firebase.Firebase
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
import java.util.Calendar

class LedgerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun checkUserMatches(userId: String): String {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
        return uid
    }

    private fun isValidCategoryKey(key: String): Boolean {
        return key == CATEGORY_TRANSFER ||
            ExpenseCategory.entries.any { it.name == key } ||
            IncomeCategory.entries.any { it.name == key } ||
            CUSTOM_CATEGORY_REGEX.matches(key)
    }

    // --- REALTIME STREAMS ---

    fun observeExpenses(userId: String): Flow<List<Expense>> = flow {
        val path = "users/$userId/expenses"
        if (auth.currentUser?.uid.isNullOrBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users").document(userId).collection("expenses")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Expense::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.spentAtMillis }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBudgets(userId: String): Flow<List<Budget>> = flow {
        val path = "users/$userId/budgets"
        if (auth.currentUser?.uid.isNullOrBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users").document(userId).collection("budgets")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Budget::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLoans(userId: String): Flow<List<LoanRecord>> = flow {
        val path = "users/$userId/loans"
        if (auth.currentUser?.uid.isNullOrBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users").document(userId).collection("loans")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LoanRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<LoanRecord> { it.statusEnum() == LoanStatus.SETTLED }
                            .thenByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSavingsGoals(userId: String): Flow<List<SavingsGoal>> = flow {
        val path = "users/$userId/savings_goals"
        if (auth.currentUser?.uid.isNullOrBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users").document(userId).collection("savings_goals")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavingsGoal::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAccounts(userId: String): Flow<List<LedgerAccount>> = flow {
        val path = "users/$userId/accounts"
        if (auth.currentUser?.uid.isNullOrBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users").document(userId).collection("accounts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LedgerAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRecurring(userId: String): Flow<List<RecurringTransaction>> = flow {
        val path = "users/$userId/recurring"
        if (auth.currentUser?.uid.isNullOrBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users").document(userId).collection("recurring")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RecurringTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<RecurringTransaction> { !it.active }
                            .thenBy { it.nextDueMillis }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCategories(userId: String): Flow<List<CustomCategory>> = flow {
        val path = "users/$userId/categories"
        if (auth.currentUser?.uid.isNullOrBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users").document(userId).collection("categories")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CustomCategory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- TRANSACTIONS (EXPENSES, INCOME, TRANSFERS) MUTATIONS ---

    suspend fun addTransaction(
        userId: String,
        title: String,
        amountCents: Long,
        entryType: TransactionType,
        categoryKey: String,
        monthKey: String,
        spentAtMillis: Long,
        accountId: String?,
        toAccountId: String?,
        note: String?
    ): Result<Unit> {
        var docPath = "users/$userId/expenses"
        return try {
            val uid = checkUserMatches(userId)
            val trimmedTitle = title.trim()
            val trimmedNote = note?.trim()?.takeIf { it.isNotEmpty() }
            val cleanAccountId = accountId?.trim()?.takeIf { it.isNotEmpty() }
            val cleanToAccountId = toAccountId?.trim()?.takeIf { it.isNotEmpty() }
            require(trimmedTitle.length in 1..80) { "Title must be between 1 and 80 characters." }
            require(amountCents in 1L..MAX_AMOUNT_CENTS) { "Amount must be greater than zero." }
            require(isValidCategoryKey(categoryKey)) { "Invalid category." }
            require(MONTH_KEY_REGEX.matches(monthKey)) { "Invalid month format." }
            require(spentAtMillis >= 0L) { "Invalid transaction date." }
            if (cleanAccountId != null) require(ID_REGEX.matches(cleanAccountId)) { "Invalid account ID." }
            if (cleanToAccountId != null) require(ID_REGEX.matches(cleanToAccountId)) { "Invalid destination account ID." }
            if (trimmedNote != null) {
                require(trimmedNote.length <= 200) { "Note must be 200 characters or fewer." }
            }

            val docRef = db.collection("users").document(uid).collection("expenses").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to trimmedTitle,
                "amountCents" to amountCents,
                "entryType" to entryType.name,
                "category" to categoryKey,
                "monthKey" to monthKey,
                "spentAtMillis" to spentAtMillis,
                "accountId" to cleanAccountId,
                "toAccountId" to cleanToAccountId,
                "note" to trimmedNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(
        userId: String,
        expenseId: String,
        title: String,
        amountCents: Long,
        entryType: TransactionType,
        categoryKey: String,
        monthKey: String,
        spentAtMillis: Long,
        accountId: String?,
        toAccountId: String?,
        note: String?
    ): Result<Unit> {
        var docPath = "users/$userId/expenses/$expenseId"
        return try {
            val uid = checkUserMatches(userId)
            require(expenseId.isNotBlank() && ID_REGEX.matches(expenseId)) { "Invalid transaction ID." }
            val trimmedTitle = title.trim()
            val trimmedNote = note?.trim()?.takeIf { it.isNotEmpty() }
            val cleanAccountId = accountId?.trim()?.takeIf { it.isNotEmpty() }
            val cleanToAccountId = toAccountId?.trim()?.takeIf { it.isNotEmpty() }
            require(trimmedTitle.length in 1..80) { "Title must be between 1 and 80 characters." }
            require(amountCents in 1L..MAX_AMOUNT_CENTS) { "Amount must be greater than zero." }
            require(isValidCategoryKey(categoryKey)) { "Invalid category." }
            require(MONTH_KEY_REGEX.matches(monthKey)) { "Invalid month format." }
            require(spentAtMillis >= 0L) { "Invalid transaction date." }
            if (cleanAccountId != null) require(ID_REGEX.matches(cleanAccountId)) { "Invalid account ID." }
            if (cleanToAccountId != null) require(ID_REGEX.matches(cleanToAccountId)) { "Invalid destination account ID." }
            if (trimmedNote != null) {
                require(trimmedNote.length <= 200) { "Note must be 200 characters or fewer." }
            }

            val docRef = db.collection("users").document(uid)
                .collection("expenses").document(expenseId)
            docPath = docRef.path
            val updateMap = mutableMapOf<String, Any>(
                "title" to trimmedTitle,
                "amountCents" to amountCents,
                "entryType" to entryType.name,
                "category" to categoryKey,
                "monthKey" to monthKey,
                "spentAtMillis" to spentAtMillis,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            updateMap["accountId"] = cleanAccountId ?: FieldValue.delete()
            updateMap["toAccountId"] = cleanToAccountId ?: FieldValue.delete()
            updateMap["note"] = trimmedNote ?: FieldValue.delete()
            docRef.update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit> {
        var docPath = "users/$userId/expenses/$expenseId"
        return try {
            val uid = checkUserMatches(userId)
            require(expenseId.isNotBlank() && ID_REGEX.matches(expenseId)) { "Invalid expense ID." }
            val docRef = db.collection("users").document(uid)
                .collection("expenses").document(expenseId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- BUDGETS MUTATIONS ---

    suspend fun upsertBudget(
        userId: String,
        monthKey: String,
        categoryKey: String,
        limitCents: Long
    ): Result<Unit> {
        val budgetId = "${monthKey}_${categoryKey}"
        var docPath = "users/$userId/budgets/$budgetId"
        return try {
            val uid = checkUserMatches(userId)
            require(MONTH_KEY_REGEX.matches(monthKey)) { "Invalid month format." }
            require(
                categoryKey == CATEGORY_OVERALL ||
                    ExpenseCategory.entries.any { it.name == categoryKey } ||
                    CUSTOM_CATEGORY_REGEX.matches(categoryKey)
            ) { "Invalid budget category." }
            require(limitCents in 1L..MAX_AMOUNT_CENTS) { "Budget limit must be greater than zero." }
            require(ID_REGEX.matches(budgetId)) { "Invalid budget ID." }

            val docRef = db.collection("users").document(uid)
                .collection("budgets").document(budgetId)
            docPath = docRef.path

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "limitCents" to limitCents,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "monthKey" to monthKey,
                        "category" to categoryKey,
                        "limitCents" to limitCents,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBudget(userId: String, budgetId: String): Result<Unit> {
        var docPath = "users/$userId/budgets/$budgetId"
        return try {
            val uid = checkUserMatches(userId)
            require(budgetId.isNotBlank() && ID_REGEX.matches(budgetId)) { "Invalid budget ID." }
            val docRef = db.collection("users").document(uid)
                .collection("budgets").document(budgetId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- LENT & BORROWED LOANS MUTATIONS ---

    suspend fun addLoan(
        userId: String,
        personName: String,
        direction: LoanDirection,
        principalCents: Long,
        dueDateMillis: Long?,
        note: String?
    ): Result<Unit> {
        var docPath = "users/$userId/loans"
        return try {
            val uid = checkUserMatches(userId)
            val trimmedPerson = personName.trim()
            val trimmedNote = note?.trim()?.takeIf { it.isNotEmpty() }
            require(trimmedPerson.length in 1..60) { "Person name must be 1 to 60 characters." }
            require(principalCents in 1L..MAX_AMOUNT_CENTS) { "Amount must be greater than zero." }
            if (dueDateMillis != null) {
                require(dueDateMillis > 0L) { "Invalid due date." }
            }
            if (trimmedNote != null) {
                require(trimmedNote.length <= 200) { "Note must be 200 characters or fewer." }
            }

            val docRef = db.collection("users").document(uid).collection("loans").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "personName" to trimmedPerson,
                "direction" to direction.name,
                "principalCents" to principalCents,
                "paidCents" to 0L,
                "status" to LoanStatus.ACTIVE.name,
                "dueDateMillis" to dueDateMillis,
                "note" to trimmedNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordLoanPayment(
        userId: String,
        loan: LoanRecord,
        paymentCents: Long
    ): Result<Unit> {
        var docPath = "users/$userId/loans/${loan.id}"
        return try {
            val uid = checkUserMatches(userId)
            require(loan.id.isNotBlank() && ID_REGEX.matches(loan.id)) { "Invalid loan ID." }
            require(loan.statusEnum() == LoanStatus.ACTIVE) { "Loan is already settled." }
            require(paymentCents > 0L) { "Payment amount must be greater than zero." }

            val newPaid = (loan.paidCents + paymentCents).coerceAtMost(loan.principalCents)
            val newStatus = if (newPaid >= loan.principalCents) {
                LoanStatus.SETTLED.name
            } else {
                LoanStatus.ACTIVE.name
            }

            val docRef = db.collection("users").document(uid)
                .collection("loans").document(loan.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "paidCents" to newPaid,
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markLoanSettled(userId: String, loan: LoanRecord): Result<Unit> {
        var docPath = "users/$userId/loans/${loan.id}"
        return try {
            val uid = checkUserMatches(userId)
            require(loan.id.isNotBlank() && ID_REGEX.matches(loan.id)) { "Invalid loan ID." }
            require(loan.statusEnum() == LoanStatus.ACTIVE) { "Loan is already settled." }

            val docRef = db.collection("users").document(uid)
                .collection("loans").document(loan.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "paidCents" to loan.principalCents,
                    "status" to LoanStatus.SETTLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLoanDetails(
        userId: String,
        loan: LoanRecord,
        personName: String,
        direction: LoanDirection,
        principalCents: Long,
        dueDateMillis: Long?,
        note: String?
    ): Result<Unit> {
        var docPath = "users/$userId/loans/${loan.id}"
        return try {
            val uid = checkUserMatches(userId)
            require(loan.id.isNotBlank() && ID_REGEX.matches(loan.id)) { "Invalid loan ID." }
            require(loan.statusEnum() == LoanStatus.ACTIVE) { "Settled loans cannot be edited." }
            val trimmedPerson = personName.trim()
            val trimmedNote = note?.trim()?.takeIf { it.isNotEmpty() }
            require(trimmedPerson.length in 1..60) { "Person name must be 1 to 60 characters." }
            require(principalCents in 1L..MAX_AMOUNT_CENTS) { "Amount must be greater than zero." }
            if (dueDateMillis != null) {
                require(dueDateMillis > 0L) { "Invalid due date." }
            }
            if (trimmedNote != null) {
                require(trimmedNote.length <= 200) { "Note must be 200 characters or fewer." }
            }

            val clampedPaid = loan.paidCents.coerceAtMost(principalCents)
            val newStatus = if (clampedPaid >= principalCents) {
                LoanStatus.SETTLED.name
            } else {
                LoanStatus.ACTIVE.name
            }

            val docRef = db.collection("users").document(uid)
                .collection("loans").document(loan.id)
            docPath = docRef.path
            val updateMap = mutableMapOf<String, Any>(
                "personName" to trimmedPerson,
                "direction" to direction.name,
                "principalCents" to principalCents,
                "paidCents" to clampedPaid,
                "status" to newStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            updateMap["dueDateMillis"] = dueDateMillis ?: FieldValue.delete()
            updateMap["note"] = trimmedNote ?: FieldValue.delete()
            docRef.update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLoan(userId: String, loanId: String): Result<Unit> {
        var docPath = "users/$userId/loans/$loanId"
        return try {
            val uid = checkUserMatches(userId)
            require(loanId.isNotBlank() && ID_REGEX.matches(loanId)) { "Invalid loan ID." }
            val docRef = db.collection("users").document(uid)
                .collection("loans").document(loanId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- MONTHLY SAVINGS GOALS MUTATIONS ---

    suspend fun upsertSavingsGoal(
        userId: String,
        monthKey: String,
        targetCents: Long,
        savedCents: Long,
        note: String?
    ): Result<Unit> {
        var docPath = "users/$userId/savings_goals/$monthKey"
        return try {
            val uid = checkUserMatches(userId)
            require(MONTH_KEY_REGEX.matches(monthKey)) { "Invalid month format." }
            require(ID_REGEX.matches(monthKey)) { "Invalid goal ID." }
            require(targetCents in 1L..MAX_AMOUNT_CENTS) { "Target must be greater than zero." }
            require(savedCents in 0L..MAX_AMOUNT_CENTS) { "Saved amount must be zero or positive." }
            val trimmedNote = note?.trim()?.takeIf { it.isNotEmpty() }
            if (trimmedNote != null) {
                require(trimmedNote.length <= 100) { "Goal label must be 100 characters or fewer." }
            }

            val docRef = db.collection("users").document(uid)
                .collection("savings_goals").document(monthKey)
            docPath = docRef.path

            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updateMap = mutableMapOf<String, Any>(
                    "targetCents" to targetCents,
                    "savedCents" to savedCents,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                updateMap["note"] = trimmedNote ?: FieldValue.delete()
                docRef.update(updateMap).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "monthKey" to monthKey,
                    "targetCents" to targetCents,
                    "savedCents" to savedCents,
                    "note" to trimmedNote,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addSavingsDeposit(
        userId: String,
        goal: SavingsGoal,
        depositCents: Long
    ): Result<Unit> {
        var docPath = "users/$userId/savings_goals/${goal.id}"
        return try {
            val uid = checkUserMatches(userId)
            val goalId = goal.id.ifBlank { goal.monthKey }
            require(goalId.isNotBlank() && ID_REGEX.matches(goalId)) { "Invalid goal ID." }
            require(depositCents > 0L) { "Deposit amount must be greater than zero." }
            val newSaved = (goal.savedCents + depositCents).coerceAtMost(MAX_AMOUNT_CENTS)

            val docRef = db.collection("users").document(uid)
                .collection("savings_goals").document(goalId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "savedCents" to newSaved,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSavingsGoal(userId: String, goalId: String): Result<Unit> {
        var docPath = "users/$userId/savings_goals/$goalId"
        return try {
            val uid = checkUserMatches(userId)
            require(goalId.isNotBlank() && ID_REGEX.matches(goalId)) { "Invalid goal ID." }
            val docRef = db.collection("users").document(uid)
                .collection("savings_goals").document(goalId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- ACCOUNTS & WALLETS MUTATIONS ---

    suspend fun addAccount(
        userId: String,
        name: String,
        accountType: AccountType,
        initialBalanceCents: Long,
        colorIndex: Int
    ): Result<Unit> {
        var docPath = "users/$userId/accounts"
        return try {
            val uid = checkUserMatches(userId)
            val trimmedName = name.trim()
            require(trimmedName.length in 1..50) { "Account name must be 1 to 50 characters." }
            require(initialBalanceCents in -MAX_AMOUNT_CENTS..MAX_AMOUNT_CENTS) { "Balance out of range." }
            val safeColor = colorIndex.coerceIn(0, 15)

            val docRef = db.collection("users").document(uid).collection("accounts").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to trimmedName,
                    "accountType" to accountType.name,
                    "initialBalanceCents" to initialBalanceCents,
                    "colorIndex" to safeColor,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAccount(
        userId: String,
        accountId: String,
        name: String,
        accountType: AccountType,
        initialBalanceCents: Long,
        colorIndex: Int
    ): Result<Unit> {
        var docPath = "users/$userId/accounts/$accountId"
        return try {
            val uid = checkUserMatches(userId)
            require(accountId.isNotBlank() && ID_REGEX.matches(accountId)) { "Invalid account ID." }
            val trimmedName = name.trim()
            require(trimmedName.length in 1..50) { "Account name must be 1 to 50 characters." }
            require(initialBalanceCents in -MAX_AMOUNT_CENTS..MAX_AMOUNT_CENTS) { "Balance out of range." }
            val safeColor = colorIndex.coerceIn(0, 15)

            val docRef = db.collection("users").document(uid).collection("accounts").document(accountId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "name" to trimmedName,
                    "accountType" to accountType.name,
                    "initialBalanceCents" to initialBalanceCents,
                    "colorIndex" to safeColor,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAccount(userId: String, accountId: String): Result<Unit> {
        var docPath = "users/$userId/accounts/$accountId"
        return try {
            val uid = checkUserMatches(userId)
            require(accountId.isNotBlank() && ID_REGEX.matches(accountId)) { "Invalid account ID." }
            val docRef = db.collection("users").document(uid).collection("accounts").document(accountId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- RECURRING TRANSACTIONS MUTATIONS ---

    suspend fun addRecurring(
        userId: String,
        title: String,
        amountCents: Long,
        entryType: TransactionType,
        categoryKey: String,
        frequency: RecurringFrequency,
        nextDueMillis: Long,
        accountId: String?,
        toAccountId: String?,
        note: String?
    ): Result<Unit> {
        var docPath = "users/$userId/recurring"
        return try {
            val uid = checkUserMatches(userId)
            val trimmedTitle = title.trim()
            val trimmedNote = note?.trim()?.takeIf { it.isNotEmpty() }
            val cleanAccountId = accountId?.trim()?.takeIf { it.isNotEmpty() }
            val cleanToAccountId = toAccountId?.trim()?.takeIf { it.isNotEmpty() }
            require(trimmedTitle.length in 1..80) { "Title must be 1 to 80 characters." }
            require(amountCents in 1L..MAX_AMOUNT_CENTS) { "Amount must be greater than zero." }
            require(isValidCategoryKey(categoryKey)) { "Invalid category." }
            require(nextDueMillis >= 0L) { "Invalid next due date." }
            if (cleanAccountId != null) require(ID_REGEX.matches(cleanAccountId)) { "Invalid account ID." }
            if (cleanToAccountId != null) require(ID_REGEX.matches(cleanToAccountId)) { "Invalid destination account ID." }
            if (trimmedNote != null) require(trimmedNote.length <= 200) { "Note must be 200 characters or fewer." }

            val docRef = db.collection("users").document(uid).collection("recurring").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to trimmedTitle,
                "amountCents" to amountCents,
                "entryType" to entryType.name,
                "category" to categoryKey,
                "frequency" to frequency.name,
                "nextDueMillis" to nextDueMillis,
                "accountId" to cleanAccountId,
                "toAccountId" to cleanToAccountId,
                "note" to trimmedNote,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateRecurring(
        userId: String,
        recurringId: String,
        title: String,
        amountCents: Long,
        entryType: TransactionType,
        categoryKey: String,
        frequency: RecurringFrequency,
        nextDueMillis: Long,
        accountId: String?,
        toAccountId: String?,
        note: String?,
        active: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/recurring/$recurringId"
        return try {
            val uid = checkUserMatches(userId)
            require(recurringId.isNotBlank() && ID_REGEX.matches(recurringId)) { "Invalid recurring ID." }
            val trimmedTitle = title.trim()
            val trimmedNote = note?.trim()?.takeIf { it.isNotEmpty() }
            val cleanAccountId = accountId?.trim()?.takeIf { it.isNotEmpty() }
            val cleanToAccountId = toAccountId?.trim()?.takeIf { it.isNotEmpty() }
            require(trimmedTitle.length in 1..80) { "Title must be 1 to 80 characters." }
            require(amountCents in 1L..MAX_AMOUNT_CENTS) { "Amount must be greater than zero." }
            require(isValidCategoryKey(categoryKey)) { "Invalid category." }
            require(nextDueMillis >= 0L) { "Invalid next due date." }
            if (cleanAccountId != null) require(ID_REGEX.matches(cleanAccountId)) { "Invalid account ID." }
            if (cleanToAccountId != null) require(ID_REGEX.matches(cleanToAccountId)) { "Invalid destination account ID." }
            if (trimmedNote != null) require(trimmedNote.length <= 200) { "Note must be 200 characters or fewer." }

            val docRef = db.collection("users").document(uid).collection("recurring").document(recurringId)
            docPath = docRef.path
            val updateMap = mutableMapOf<String, Any>(
                "title" to trimmedTitle,
                "amountCents" to amountCents,
                "entryType" to entryType.name,
                "category" to categoryKey,
                "frequency" to frequency.name,
                "nextDueMillis" to nextDueMillis,
                "active" to active,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            updateMap["accountId"] = cleanAccountId ?: FieldValue.delete()
            updateMap["toAccountId"] = cleanToAccountId ?: FieldValue.delete()
            updateMap["note"] = trimmedNote ?: FieldValue.delete()
            docRef.update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleRecurringActive(
        userId: String,
        recurringId: String,
        active: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/recurring/$recurringId"
        return try {
            val uid = checkUserMatches(userId)
            require(recurringId.isNotBlank() && ID_REGEX.matches(recurringId)) { "Invalid recurring ID." }
            val docRef = db.collection("users").document(uid).collection("recurring").document(recurringId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun postAndAdvanceRecurring(
        userId: String,
        recurring: RecurringTransaction,
        transactionMonthKey: String
    ): Result<Unit> {
        var docPath = "users/$userId/recurring/${recurring.id}"
        return try {
            val uid = checkUserMatches(userId)
            require(recurring.id.isNotBlank() && ID_REGEX.matches(recurring.id)) { "Invalid recurring ID." }

            val txnRef = db.collection("users").document(uid).collection("expenses").document()
            val recRef = db.collection("users").document(uid).collection("recurring").document(recurring.id)

            val txnPayload = mapOf(
                "userId" to uid,
                "title" to recurring.title,
                "amountCents" to recurring.amountCents,
                "entryType" to recurring.entryTypeEnum().name,
                "category" to recurring.category,
                "monthKey" to transactionMonthKey,
                "spentAtMillis" to recurring.nextDueMillis,
                "accountId" to recurring.accountId,
                "toAccountId" to recurring.toAccountId,
                "note" to recurring.note,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val nextMillis = computeNextDueMillis(recurring.nextDueMillis, recurring.frequencyEnum())

            val batch = db.batch()
            batch.set(txnRef, txnPayload)
            batch.update(
                recRef,
                mapOf(
                    "nextDueMillis" to nextMillis,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun skipRecurringOccurrence(
        userId: String,
        recurring: RecurringTransaction
    ): Result<Unit> {
        var docPath = "users/$userId/recurring/${recurring.id}"
        return try {
            val uid = checkUserMatches(userId)
            require(recurring.id.isNotBlank() && ID_REGEX.matches(recurring.id)) { "Invalid recurring ID." }
            val nextMillis = computeNextDueMillis(recurring.nextDueMillis, recurring.frequencyEnum())
            val docRef = db.collection("users").document(uid).collection("recurring").document(recurring.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "nextDueMillis" to nextMillis,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRecurring(userId: String, recurringId: String): Result<Unit> {
        var docPath = "users/$userId/recurring/$recurringId"
        return try {
            val uid = checkUserMatches(userId)
            require(recurringId.isNotBlank() && ID_REGEX.matches(recurringId)) { "Invalid recurring ID." }
            val docRef = db.collection("users").document(uid).collection("recurring").document(recurringId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- CUSTOM CATEGORIES MUTATIONS ---

    suspend fun addCustomCategory(
        userId: String,
        name: String,
        entryType: TransactionType,
        icon: CustomCategoryIcon,
        colorIndex: Int
    ): Result<Unit> {
        var docPath = "users/$userId/categories"
        return try {
            val uid = checkUserMatches(userId)
            val trimmedName = name.trim()
            require(trimmedName.length in 1..40) { "Category name must be 1 to 40 characters." }
            require(entryType == TransactionType.EXPENSE || entryType == TransactionType.INCOME) {
                "Custom categories apply to Expenses or Income."
            }
            val safeColor = colorIndex.coerceIn(0, 15)
            val docId = "custom_${java.util.UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = db.collection("users").document(uid).collection("categories").document(docId)
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to trimmedName,
                    "entryType" to entryType.name,
                    "iconKey" to icon.name,
                    "colorIndex" to safeColor,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCustomCategory(
        userId: String,
        categoryId: String,
        name: String,
        icon: CustomCategoryIcon,
        colorIndex: Int
    ): Result<Unit> {
        var docPath = "users/$userId/categories/$categoryId"
        return try {
            val uid = checkUserMatches(userId)
            require(CUSTOM_CATEGORY_REGEX.matches(categoryId)) { "Invalid custom category ID." }
            val trimmedName = name.trim()
            require(trimmedName.length in 1..40) { "Category name must be 1 to 40 characters." }
            val safeColor = colorIndex.coerceIn(0, 15)
            val docRef = db.collection("users").document(uid).collection("categories").document(categoryId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "name" to trimmedName,
                    "iconKey" to icon.name,
                    "colorIndex" to safeColor,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomCategory(userId: String, categoryId: String): Result<Unit> {
        var docPath = "users/$userId/categories/$categoryId"
        return try {
            val uid = checkUserMatches(userId)
            require(CUSTOM_CATEGORY_REGEX.matches(categoryId)) { "Invalid custom category ID." }
            val docRef = db.collection("users").document(uid).collection("categories").document(categoryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- FULL JSON BACKUP RESTORE ---

    suspend fun restoreFromBackupJson(userId: String, jsonText: String): Result<Int> {
        var docPath = "users/$userId"
        return try {
            val uid = checkUserMatches(userId)
            val root = JSONObject(jsonText)
            val userDoc = db.collection("users").document(uid)
            var restoredCount = 0

            suspend fun restoreArray(
                collectionName: String,
                array: JSONArray?,
                buildPayload: (JSONObject) -> Pair<String?, Map<String, Any>>?
            ) {
                if (array == null) return
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val built = buildPayload(item) ?: continue
                    val (rawId, payload) = built
                    val docRef = if (rawId != null && ID_REGEX.matches(rawId)) {
                        userDoc.collection(collectionName).document(rawId)
                    } else {
                        userDoc.collection(collectionName).document()
                    }
                    docPath = docRef.path
                    val existingSnap = docRef.get().await()
                    if (!existingSnap.exists()) {
                        docRef.set(payload).await()
                        restoredCount += 1
                    }
                }
            }

            restoreArray("categories", root.optJSONArray("categories")) { obj ->
                val rawId = obj.optString("id").trim()
                val name = obj.optString("name").trim()
                if (!CUSTOM_CATEGORY_REGEX.matches(rawId) || name.length !in 1..40) {
                    return@restoreArray null
                }
                val entryType = TransactionType.fromRaw(obj.optString("entryType")).let {
                    if (it == TransactionType.INCOME) TransactionType.INCOME.name else TransactionType.EXPENSE.name
                }
                val iconKey = CustomCategoryIcon.fromRaw(obj.optString("iconKey")).name
                val color = obj.optInt("colorIndex", 0).coerceIn(0, 15)
                rawId to mapOf(
                    "userId" to uid,
                    "name" to name,
                    "entryType" to entryType,
                    "iconKey" to iconKey,
                    "colorIndex" to color,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }

            restoreArray("accounts", root.optJSONArray("accounts")) { obj ->
                val name = obj.optString("name").trim()
                if (name.length !in 1..50) return@restoreArray null
                val type = AccountType.fromRaw(obj.optString("accountType")).name
                val balance = obj.optLong("initialBalanceCents", 0L)
                    .coerceIn(-MAX_AMOUNT_CENTS, MAX_AMOUNT_CENTS)
                val color = obj.optInt("colorIndex", 0).coerceIn(0, 15)
                val id = obj.optString("id").takeIf { it.isNotBlank() }
                id to mapOf(
                    "userId" to uid,
                    "name" to name,
                    "accountType" to type,
                    "initialBalanceCents" to balance,
                    "colorIndex" to color,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }

            restoreArray("expenses", root.optJSONArray("transactions")) { obj ->
                val title = obj.optString("title").trim()
                val amount = obj.optLong("amountCents", 0L)
                val monthKey = obj.optString("monthKey")
                val category = obj.optString("category")
                if (title.length !in 1..80 || amount !in 1L..MAX_AMOUNT_CENTS ||
                    !MONTH_KEY_REGEX.matches(monthKey) || !isValidCategoryKey(category)
                ) return@restoreArray null
                val entryType = TransactionType.fromRaw(obj.optString("entryType")).name
                val spentAt = obj.optLong("spentAtMillis", System.currentTimeMillis()).coerceAtLeast(0L)
                val accountId = obj.optString("accountId").trim().takeIf { it.isNotEmpty() && ID_REGEX.matches(it) }
                val toAccountId = obj.optString("toAccountId").trim().takeIf { it.isNotEmpty() && ID_REGEX.matches(it) }
                val note = obj.optString("note").trim().take(200).takeIf { it.isNotEmpty() }
                val id = obj.optString("id").takeIf { it.isNotBlank() }
                val payload = mapOf(
                    "userId" to uid,
                    "title" to title,
                    "amountCents" to amount,
                    "entryType" to entryType,
                    "category" to category,
                    "monthKey" to monthKey,
                    "spentAtMillis" to spentAt,
                    "accountId" to accountId,
                    "toAccountId" to toAccountId,
                    "note" to note,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                id to payload
            }

            restoreArray("budgets", root.optJSONArray("budgets")) { obj ->
                val monthKey = obj.optString("monthKey")
                val category = obj.optString("category")
                val limit = obj.optLong("limitCents", 0L)
                val validCat = category == CATEGORY_OVERALL ||
                    ExpenseCategory.entries.any { it.name == category } ||
                    CUSTOM_CATEGORY_REGEX.matches(category)
                if (!MONTH_KEY_REGEX.matches(monthKey) || !validCat || limit !in 1L..MAX_AMOUNT_CENTS) {
                    return@restoreArray null
                }
                val id = "${monthKey}_${category}"
                id to mapOf(
                    "userId" to uid,
                    "monthKey" to monthKey,
                    "category" to category,
                    "limitCents" to limit,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }

            restoreArray("savings_goals", root.optJSONArray("savingsGoals")) { obj ->
                val monthKey = obj.optString("monthKey")
                val target = obj.optLong("targetCents", 0L)
                val saved = obj.optLong("savedCents", 0L)
                if (!MONTH_KEY_REGEX.matches(monthKey) || target !in 1L..MAX_AMOUNT_CENTS || saved !in 0L..MAX_AMOUNT_CENTS) {
                    return@restoreArray null
                }
                val note = obj.optString("note").trim().take(100).takeIf { it.isNotEmpty() }
                val payload = mapOf(
                    "userId" to uid,
                    "monthKey" to monthKey,
                    "targetCents" to target,
                    "savedCents" to saved,
                    "note" to note,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                monthKey to payload
            }

            restoreArray("loans", root.optJSONArray("loans")) { obj ->
                val person = obj.optString("personName").trim()
                val principal = obj.optLong("principalCents", 0L)
                val paid = obj.optLong("paidCents", 0L).coerceIn(0L, principal.coerceAtLeast(0L))
                if (person.length !in 1..60 || principal !in 1L..MAX_AMOUNT_CENTS) return@restoreArray null
                val direction = LoanDirection.fromRaw(obj.optString("direction")).name
                val status = if (paid >= principal) LoanStatus.SETTLED.name else LoanStatus.fromRaw(obj.optString("status")).name
                val due = if (obj.has("dueDateMillis") && !obj.isNull("dueDateMillis")) {
                    obj.optLong("dueDateMillis").takeIf { it > 0L }
                } else null
                val note = obj.optString("note").trim().take(200).takeIf { it.isNotEmpty() }
                val id = obj.optString("id").takeIf { it.isNotBlank() }
                val payload = mapOf(
                    "userId" to uid,
                    "personName" to person,
                    "direction" to direction,
                    "principalCents" to principal,
                    "paidCents" to paid,
                    "status" to status,
                    "dueDateMillis" to due,
                    "note" to note,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                id to payload
            }

            restoreArray("recurring", root.optJSONArray("recurring")) { obj ->
                val title = obj.optString("title").trim()
                val amount = obj.optLong("amountCents", 0L)
                val category = obj.optString("category")
                if (title.length !in 1..80 || amount !in 1L..MAX_AMOUNT_CENTS || !isValidCategoryKey(category)) {
                    return@restoreArray null
                }
                val entryType = TransactionType.fromRaw(obj.optString("entryType")).name
                val frequency = RecurringFrequency.fromRaw(obj.optString("frequency")).name
                val nextDue = obj.optLong("nextDueMillis", System.currentTimeMillis()).coerceAtLeast(0L)
                val active = obj.optBoolean("active", true)
                val accountId = obj.optString("accountId").trim().takeIf { it.isNotEmpty() && ID_REGEX.matches(it) }
                val toAccountId = obj.optString("toAccountId").trim().takeIf { it.isNotEmpty() && ID_REGEX.matches(it) }
                val note = obj.optString("note").trim().take(200).takeIf { it.isNotEmpty() }
                val id = obj.optString("id").takeIf { it.isNotBlank() }
                val payload = mapOf(
                    "userId" to uid,
                    "title" to title,
                    "amountCents" to amount,
                    "entryType" to entryType,
                    "category" to category,
                    "frequency" to frequency,
                    "nextDueMillis" to nextDue,
                    "accountId" to accountId,
                    "toAccountId" to toAccountId,
                    "note" to note,
                    "active" to active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                id to payload
            }

            Result.success(restoredCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun computeNextDueMillis(currentMillis: Long, frequency: RecurringFrequency): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = currentMillis
            when (frequency) {
                RecurringFrequency.WEEKLY -> add(Calendar.WEEK_OF_YEAR, 1)
                RecurringFrequency.MONTHLY -> add(Calendar.MONTH, 1)
                RecurringFrequency.YEARLY -> add(Calendar.YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    private companion object {
        const val MAX_AMOUNT_CENTS = 1_000_000_000L
        val MONTH_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}$")
        val ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
        val CUSTOM_CATEGORY_REGEX = Regex("^custom_[a-zA-Z0-9_\\-]{1,57}$")
    }
}
