package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AccountEntity
import com.example.data.local.BudgetEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.WendmiDatabase
import com.example.data.model.SourceType
import com.example.data.model.SpaceType
import com.example.data.model.TransactionType
import com.example.data.model.ValidationStatus
import kotlinx.coroutines.flow.Flow
import java.util.UUID

sealed interface SaveResult {
    data object Success : SaveResult
    data object Duplicate : SaveResult
    data class Error(val message: String) : SaveResult
}

class MoneyRepository(private val database: WendmiDatabase) {
    private val accountDao = database.accountDao()
    private val transactionDao = database.transactionDao()
    private val budgetDao = database.budgetDao()

    val accounts: Flow<List<AccountEntity>> = accountDao.observeAll()
    val transactions: Flow<List<TransactionEntity>> = transactionDao.observeAll()
    val budgets: Flow<List<BudgetEntity>> = budgetDao.observeAll()

    suspend fun saveAccount(account: AccountEntity) {
        accountDao.upsert(account)
    }

    suspend fun deleteAccount(account: AccountEntity) {
        accountDao.delete(account)
    }

    suspend fun ensureDefaultWalletsIfEmpty(current: List<AccountEntity>) {
        if (current.isEmpty()) {
            accountDao.insertAllIgnore(WendmiDatabase.defaultWallets())
        }
    }

    suspend fun addTransaction(transaction: TransactionEntity): SaveResult {
        if (transaction.amountFcfa <= 0L) {
            return SaveResult.Error("Le montant doit être supérieur à 0 F CFA.")
        }
        if (transaction.feeFcfa < 0L) {
            return SaveResult.Error("Les frais ne peuvent pas être négatifs.")
        }
        return try {
            if (transactionDao.existsByDedupHash(transaction.dedupHash)) {
                SaveResult.Duplicate
            } else {
                transactionDao.insert(transaction)
                SaveResult.Success
            }
        } catch (e: Exception) {
            val msg = e.message.orEmpty()
            if (msg.contains("UNIQUE", ignoreCase = true)) {
                SaveResult.Duplicate
            } else {
                SaveResult.Error("Impossible d'enregistrer l'opération.")
            }
        }
    }

    suspend fun updateTransaction(transaction: TransactionEntity): SaveResult {
        if (transaction.amountFcfa <= 0L) {
            return SaveResult.Error("Le montant doit être supérieur à 0 F CFA.")
        }
        return try {
            transactionDao.update(transaction)
            SaveResult.Success
        } catch (_: Exception) {
            SaveResult.Error("Impossible de modifier l'opération.")
        }
    }

    suspend fun validateTransaction(transaction: TransactionEntity) {
        transactionDao.update(transaction.copy(validationStatus = ValidationStatus.VALIDATED))
    }

    suspend fun deleteTransactionById(id: String) {
        transactionDao.deleteById(id)
    }

    suspend fun recordInternalTransfer(
        fromAccount: AccountEntity,
        toAccount: AccountEntity,
        amountFcfa: Long,
        feeFcfa: Long,
        space: SpaceType,
        note: String?,
        occurredAt: Long = System.currentTimeMillis(),
    ): SaveResult {
        if (fromAccount.id == toAccount.id) {
            return SaveResult.Error("Choisissez deux comptes différents.")
        }
        if (amountFcfa <= 0L) {
            return SaveResult.Error("Le montant doit être supérieur à 0 F CFA.")
        }
        if (feeFcfa < 0L) {
            return SaveResult.Error("Les frais ne peuvent pas être négatifs.")
        }
        val groupId = UUID.randomUUID().toString()
        val label = note?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Transfert ${fromAccount.operator.shortName} → ${toAccount.operator.shortName}"
        val outTx = TransactionEntity(
            id = "tx_tr_out_$groupId",
            accountId = fromAccount.id,
            type = TransactionType.TRANSFER_OUT,
            amountFcfa = amountFcfa,
            feeFcfa = feeFcfa,
            occurredAt = occurredAt,
            categoryId = "cat_transfert",
            description = label,
            counterparty = toAccount.walletName,
            source = SourceType.MANUAL,
            dedupHash = "transfer_out_$groupId",
            validationStatus = ValidationStatus.VALIDATED,
            isInternalTransfer = true,
            space = space,
        )
        val inTx = TransactionEntity(
            id = "tx_tr_in_$groupId",
            accountId = toAccount.id,
            type = TransactionType.TRANSFER_IN,
            amountFcfa = amountFcfa,
            feeFcfa = 0L,
            occurredAt = occurredAt + 1L,
            categoryId = "cat_transfert",
            description = label,
            counterparty = fromAccount.walletName,
            source = SourceType.MANUAL,
            dedupHash = "transfer_in_$groupId",
            validationStatus = ValidationStatus.VALIDATED,
            isInternalTransfer = true,
            space = space,
        )
        return try {
            database.withTransaction {
                transactionDao.insertAll(listOf(outTx, inTx))
            }
            SaveResult.Success
        } catch (_: Exception) {
            SaveResult.Error("Impossible d'effectuer le transfert interne.")
        }
    }

    suspend fun saveBudget(budget: BudgetEntity) {
        budgetDao.upsert(budget)
    }

    suspend fun deleteBudgetById(id: String) {
        budgetDao.deleteById(id)
    }

    suspend fun clearAllTransactions() {
        transactionDao.deleteAll()
    }
}
