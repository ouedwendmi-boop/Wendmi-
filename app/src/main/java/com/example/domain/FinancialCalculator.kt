package com.example.domain

import com.example.data.local.AccountEntity
import com.example.data.local.BudgetEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.OperatorType
import com.example.data.model.PeriodFilter
import com.example.data.model.SpaceFilter
import com.example.data.model.SpaceType
import com.example.data.model.ValidationStatus
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class OperatorShare(
    val operator: OperatorType,
    val balanceFcfa: Long,
    val sharePercent: Float,
    val transactionCount: Int,
)

data class CategoryBreakdown(
    val categoryId: String,
    val amountFcfa: Long,
    val sharePercent: Float,
    val count: Int,
)

data class MonthlyFlowPoint(
    val monthKey: String,
    val label: String,
    val incomeFcfa: Long,
    val expenseFcfa: Long,
)

data class BudgetStatus(
    val budget: BudgetEntity,
    val spentFcfa: Long,
    val progress: Float,
    val percentUsed: Int,
    val isWarning: Boolean,
    val isExceeded: Boolean,
)

data class FinancialSummary(
    val totalBalanceFcfa: Long = 0L,
    val totalIncomeFcfa: Long = 0L,
    val totalExpenseFcfa: Long = 0L,
    val totalFeesFcfa: Long = 0L,
    val netFlowFcfa: Long = 0L,
    val proIncomeFcfa: Long = 0L,
    val proExpenseFcfa: Long = 0L,
    val personalIncomeFcfa: Long = 0L,
    val personalExpenseFcfa: Long = 0L,
    val balanceByAccount: Map<String, Long> = emptyMap(),
    val txCountByAccount: Map<String, Int> = emptyMap(),
    val operatorShares: List<OperatorShare> = emptyList(),
    val expenseByCategory: List<CategoryBreakdown> = emptyList(),
    val monthlyFlow: List<MonthlyFlowPoint> = emptyList(),
    val budgetStatuses: List<BudgetStatus> = emptyList(),
    val pendingSmsCount: Int = 0,
) {
    val alertCount: Int
        get() = pendingSmsCount + budgetStatuses.count { it.isWarning || it.isExceeded }
}

object FinancialCalculator {
    fun compute(
        accounts: List<AccountEntity>,
        allTransactions: List<TransactionEntity>,
        budgets: List<BudgetEntity>,
        spaceFilter: SpaceFilter = SpaceFilter.ALL,
        periodFilter: PeriodFilter = PeriodFilter.ALL,
        nowMs: Long = System.currentTimeMillis(),
    ): FinancialSummary {
        val accountMap = accounts.associateBy { it.id }

        // Always compute real wallet balances across ALL transactions
        val balanceByAccount = accounts.associate { it.id to it.initialBalanceFcfa }.toMutableMap()
        val txCountByAccount = accounts.associate { it.id to 0 }.toMutableMap()
        val txCountByOperator = OperatorType.entries.associateWith { 0 }.toMutableMap()

        for (tx in allTransactions) {
            val accId = tx.accountId
            val currentBal = balanceByAccount[accId] ?: 0L
            val delta = if (tx.type.isIncome) {
                tx.amountFcfa - tx.feeFcfa
            } else {
                -(tx.amountFcfa + tx.feeFcfa)
            }
            balanceByAccount[accId] = currentBal + delta
            txCountByAccount[accId] = (txCountByAccount[accId] ?: 0) + 1
            accountMap[accId]?.operator?.let { op ->
                txCountByOperator[op] = (txCountByOperator[op] ?: 0) + 1
            }
        }

        val totalBalanceFcfa = balanceByAccount.values.sum()

        // Operator shares based on positive balances
        val balanceByOperator = OperatorType.entries.associateWith { op ->
            accounts.filter { it.operator == op }.sumOf { balanceByAccount[it.id] ?: 0L }
        }
        val positiveTotal = balanceByOperator.values.filter { it > 0L }.sum()
        val operatorShares = OperatorType.entries.map { op ->
            val bal = balanceByOperator[op] ?: 0L
            val pct = if (positiveTotal > 0L && bal > 0L) {
                (bal.toDouble() / positiveTotal.toDouble()).toFloat() * 100f
            } else {
                0f
            }
            OperatorShare(
                operator = op,
                balanceFcfa = bal,
                sharePercent = pct,
                transactionCount = txCountByOperator[op] ?: 0,
            )
        }

        // Filter transactions for flow/stat metrics
        val cutoffMs = periodFilter.days?.let { nowMs - it * 86_400_000L }
        val filteredTxs = allTransactions.filter { tx ->
            val matchesSpace = when (spaceFilter) {
                SpaceFilter.ALL -> true
                SpaceFilter.PROFESSIONAL -> tx.space == SpaceType.PROFESSIONAL
                SpaceFilter.PERSONAL -> tx.space == SpaceType.PERSONAL
            }
            val matchesPeriod = cutoffMs == null || tx.occurredAt >= cutoffMs
            matchesSpace && matchesPeriod
        }

        var totalIncome = 0L
        var totalExpense = 0L
        var totalFees = 0L
        var proIncome = 0L
        var proExpense = 0L
        var personalIncome = 0L
        var personalExpense = 0L

        val expenseCatAmounts = mutableMapOf<String, Long>()
        val expenseCatCounts = mutableMapOf<String, Int>()

        for (tx in filteredTxs) {
            totalFees += tx.feeFcfa
            // Do not double-count internal wallet-to-wallet transfers in global income/expense
            if (tx.isInternalTransfer) continue

            if (tx.type.isIncome) {
                totalIncome += tx.amountFcfa
                if (tx.space == SpaceType.PROFESSIONAL) proIncome += tx.amountFcfa else personalIncome += tx.amountFcfa
            } else {
                totalExpense += tx.amountFcfa + tx.feeFcfa
                if (tx.space == SpaceType.PROFESSIONAL) {
                    proExpense += tx.amountFcfa + tx.feeFcfa
                } else {
                    personalExpense += tx.amountFcfa + tx.feeFcfa
                }
                expenseCatAmounts[tx.categoryId] = (expenseCatAmounts[tx.categoryId] ?: 0L) + tx.amountFcfa
                expenseCatCounts[tx.categoryId] = (expenseCatCounts[tx.categoryId] ?: 0) + 1
            }
        }

        val totalCatExpense = expenseCatAmounts.values.sum()
        val expenseByCategory = expenseCatAmounts.entries
            .sortedByDescending { it.value }
            .map { (catId, amt) ->
                val pct = if (totalCatExpense > 0L) {
                    (amt.toDouble() / totalCatExpense.toDouble()).toFloat() * 100f
                } else {
                    0f
                }
                CategoryBreakdown(
                    categoryId = catId,
                    amountFcfa = amt,
                    sharePercent = pct,
                    count = expenseCatCounts[catId] ?: 0,
                )
            }

        // Last 6 months flow chart points
        val monthlyFlow = computeLastSixMonths(allTransactions, spaceFilter, nowMs)

        // Budget statuses for each configured budget
        val budgetStatuses = budgets.map { budget ->
            val spent = allTransactions
                .filter { tx ->
                    !tx.isInternalTransfer &&
                        !tx.type.isIncome &&
                        tx.categoryId == budget.categoryId &&
                        tx.space == budget.space &&
                        Formatters.currentMonthKey(tx.occurredAt) == budget.monthYear
                }
                .sumOf { it.amountFcfa + it.feeFcfa }

            val rawRatio = if (budget.limitFcfa > 0L) {
                spent.toDouble() / budget.limitFcfa.toDouble()
            } else {
                0.0
            }
            val pct = (rawRatio * 100.0).toInt()
            BudgetStatus(
                budget = budget,
                spentFcfa = spent,
                progress = rawRatio.toFloat().coerceIn(0f, 1f),
                percentUsed = pct,
                isWarning = pct >= budget.alertThresholdPercent && pct < 100,
                isExceeded = pct >= 100,
            )
        }.sortedByDescending { it.percentUsed }

        val pendingSmsCount = allTransactions.count { it.validationStatus == ValidationStatus.PENDING }

        return FinancialSummary(
            totalBalanceFcfa = totalBalanceFcfa,
            totalIncomeFcfa = totalIncome,
            totalExpenseFcfa = totalExpense,
            totalFeesFcfa = totalFees,
            netFlowFcfa = totalIncome - totalExpense,
            proIncomeFcfa = proIncome,
            proExpenseFcfa = proExpense,
            personalIncomeFcfa = personalIncome,
            personalExpenseFcfa = personalExpense,
            balanceByAccount = balanceByAccount,
            txCountByAccount = txCountByAccount,
            operatorShares = operatorShares,
            expenseByCategory = expenseByCategory,
            monthlyFlow = monthlyFlow,
            budgetStatuses = budgetStatuses,
            pendingSmsCount = pendingSmsCount,
        )
    }

    private fun computeLastSixMonths(
        allTransactions: List<TransactionEntity>,
        spaceFilter: SpaceFilter,
        nowMs: Long,
    ): List<MonthlyFlowPoint> {
        val fr = Locale.Builder().setLanguage("fr").setRegion("BF").build()
        val labelFormat = SimpleDateFormat("MMM", fr)
        val keyFormat = SimpleDateFormat("yyyy-MM", Locale.US)

        val buckets = (5 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMs
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -offset)
            }
            val key = keyFormat.format(cal.time)
            val label = labelFormat.format(cal.time).replace(".", "").replaceFirstChar { it.uppercaseChar() }
            key to label
        }

        val incomeMap = mutableMapOf<String, Long>()
        val expenseMap = mutableMapOf<String, Long>()

        for (tx in allTransactions) {
            if (tx.isInternalTransfer) continue
            val matchesSpace = when (spaceFilter) {
                SpaceFilter.ALL -> true
                SpaceFilter.PROFESSIONAL -> tx.space == SpaceType.PROFESSIONAL
                SpaceFilter.PERSONAL -> tx.space == SpaceType.PERSONAL
            }
            if (!matchesSpace) continue
            val monthKey = Formatters.currentMonthKey(tx.occurredAt)
            if (tx.type.isIncome) {
                incomeMap[monthKey] = (incomeMap[monthKey] ?: 0L) + tx.amountFcfa
            } else {
                expenseMap[monthKey] = (expenseMap[monthKey] ?: 0L) + tx.amountFcfa + tx.feeFcfa
            }
        }

        return buckets.map { (key, label) ->
            MonthlyFlowPoint(
                monthKey = key,
                label = label,
                incomeFcfa = incomeMap[key] ?: 0L,
                expenseFcfa = expenseMap[key] ?: 0L,
            )
        }
    }
}
