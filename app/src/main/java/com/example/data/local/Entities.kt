package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.OperatorType
import com.example.data.model.SourceType
import com.example.data.model.SpaceType
import com.example.data.model.TransactionType
import com.example.data.model.ValidationStatus

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val operator: OperatorType,
    val walletName: String,
    val maskedNumber: String,
    val initialBalanceFcfa: Long,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["accountId"]),
        Index(value = ["occurredAt"]),
        Index(value = ["dedupHash"], unique = true),
    ],
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val type: TransactionType,
    val amountFcfa: Long,
    val feeFcfa: Long = 0L,
    val occurredAt: Long,
    val categoryId: String,
    val projectId: String? = null,
    val description: String? = null,
    val counterparty: String? = null,
    val source: SourceType = SourceType.MANUAL,
    val dedupHash: String,
    val validationStatus: ValidationStatus = ValidationStatus.VALIDATED,
    val isInternalTransfer: Boolean = false,
    val space: SpaceType = SpaceType.PROFESSIONAL,
)

@Entity(
    tableName = "budgets",
    indices = [
        Index(value = ["categoryId", "monthYear", "space"], unique = true),
    ],
)
data class BudgetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val categoryId: String,
    val space: SpaceType,
    val limitFcfa: Long,
    val alertThresholdPercent: Int = 80,
    val monthYear: String,
)
