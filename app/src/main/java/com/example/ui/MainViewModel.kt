package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AccountEntity
import com.example.data.local.BudgetEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.WendmiDatabase
import com.example.data.model.OperatorType
import com.example.data.model.PeriodFilter
import com.example.data.model.SourceType
import com.example.data.model.SpaceFilter
import com.example.data.model.SpaceType
import com.example.data.model.ThemePreference
import com.example.data.model.TransactionType
import com.example.data.model.ValidationStatus
import com.example.data.repository.MoneyRepository
import com.example.data.repository.SaveResult
import com.example.data.security.AppPreferences
import com.example.data.security.PinVerifyResult
import com.example.data.security.SecurityPreferences
import com.example.domain.FinancialCalculator
import com.example.domain.FinancialSummary
import com.example.domain.Formatters
import com.example.domain.ParsedSmsTransaction
import com.example.domain.ReportExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class AppDestination {
    HOME,
    ACCOUNTS,
    STATS,
    SETTINGS,
    HISTORY,
}

data class MainUiState(
    val isReady: Boolean = false,
    val isUnlocked: Boolean = false,
    val prefs: AppPreferences = AppPreferences(),
    val accounts: List<AccountEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val spaceFilter: SpaceFilter = SpaceFilter.ALL,
    val periodFilter: PeriodFilter = PeriodFilter.ALL,
    val summary: FinancialSummary = FinancialSummary(),
    val currentDestination: AppDestination = AppDestination.HOME,
    val pinError: String? = null,
    val isCheckingPin: Boolean = false,
)

sealed interface UiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val database = WendmiDatabase.getInstance(application)
    private val repository = MoneyRepository(database)
    private val securityPrefs = SecurityPreferences(application)

    private val _isUnlocked = MutableStateFlow(false)
    private val _spaceFilter = MutableStateFlow(SpaceFilter.ALL)
    private val _periodFilter = MutableStateFlow(PeriodFilter.ALL)
    private val _currentDestination = MutableStateFlow(AppDestination.HOME)
    private val _pinError = MutableStateFlow<String?>(null)
    private val _isCheckingPin = MutableStateFlow(false)

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val _prefs = MutableStateFlow(AppPreferences())
    private val _prefsLoaded = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            securityPrefs.preferencesFlow.collect { prefs ->
                _prefs.value = prefs
                _prefsLoaded.value = true
            }
        }
        viewModelScope.launch {
            repository.accounts.collect { accs ->
                if (accs.isEmpty()) {
                    repository.ensureDefaultWalletsIfEmpty(accs)
                }
            }
        }
    }

    private data class FilterSnapshot(
        val unlocked: Boolean,
        val space: SpaceFilter,
        val period: PeriodFilter,
        val dest: AppDestination,
        val pinError: String?,
        val checkingPin: Boolean,
        val prefsLoaded: Boolean,
    )

    private val filterFlow = combine(
        combine(_isUnlocked, _spaceFilter, _periodFilter) { u, s, p -> Triple(u, s, p) },
        combine(_currentDestination, _pinError, _isCheckingPin, _prefsLoaded) { d, e, c, l ->
            listOf(d, e, c, l)
        },
    ) { (u, s, p), rest ->
        FilterSnapshot(
            unlocked = u,
            space = s,
            period = p,
            dest = rest[0] as AppDestination,
            pinError = rest[1] as String?,
            checkingPin = rest[2] as Boolean,
            prefsLoaded = rest[3] as Boolean,
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        repository.accounts,
        repository.transactions,
        repository.budgets,
        _prefs,
        filterFlow,
    ) { accounts, transactions, budgets, prefs, filters ->
        val summary = FinancialCalculator.compute(
            accounts = accounts,
            allTransactions = transactions,
            budgets = budgets,
            spaceFilter = filters.space,
            periodFilter = filters.period,
        )
        MainUiState(
            isReady = filters.prefsLoaded,
            isUnlocked = filters.unlocked,
            prefs = prefs,
            accounts = accounts,
            transactions = transactions,
            budgets = budgets,
            spaceFilter = filters.space,
            periodFilter = filters.period,
            summary = summary,
            currentDestination = filters.dest,
            pinError = filters.pinError,
            isCheckingPin = filters.checkingPin,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(),
    )

    // Navigation
    fun navigateTo(destination: AppDestination) {
        _currentDestination.value = destination
    }

    fun setSpaceFilter(filter: SpaceFilter) {
        _spaceFilter.value = filter
    }

    fun setPeriodFilter(filter: PeriodFilter) {
        _periodFilter.value = filter
    }

    // Security & Lock
    fun clearPinError() {
        _pinError.value = null
    }

    fun unlockFromBiometric() {
        _pinError.value = null
        _isUnlocked.value = true
    }

    fun lockApp() {
        _pinError.value = null
        _isUnlocked.value = false
    }

    fun createInitialPin(pin: String) {
        if (pin.length < 4) {
            _pinError.value = "Entrez au moins 4 chiffres."
            return
        }
        viewModelScope.launch {
            _isCheckingPin.value = true
            securityPrefs.setPin(pin)
            _pinError.value = null
            _isCheckingPin.value = false
            _isUnlocked.value = true
            emitMessage("Code PIN configuré et chiffré en local.")
        }
    }

    fun verifyAndUnlock(pin: String) {
        if (pin.length < 4) {
            _pinError.value = "Entrez votre code PIN (4 chiffres min.)."
            return
        }
        viewModelScope.launch {
            _isCheckingPin.value = true
            val result = securityPrefs.verifyPin(pin)
            _isCheckingPin.value = false
            when (result) {
                is PinVerifyResult.Success -> {
                    _pinError.value = null
                    _isUnlocked.value = true
                }
                is PinVerifyResult.NotConfigured -> {
                    securityPrefs.setPin(pin)
                    _pinError.value = null
                    _isUnlocked.value = true
                }
                is PinVerifyResult.Invalid -> {
                    _pinError.value = "Code PIN incorrect (${result.remainingAttempts} essai(s) restant(s))."
                }
                is PinVerifyResult.LockedOut -> {
                    _pinError.value = "Trop d'essais. Patientez ${result.secondsRemaining} s."
                }
            }
        }
    }

    fun changePin(currentPin: String, newPin: String, onComplete: (Boolean) -> Unit) {
        if (newPin.length < 4) {
            emitMessage("Le nouveau PIN doit contenir au moins 4 chiffres.", isError = true)
            onComplete(false)
            return
        }
        viewModelScope.launch {
            val check = securityPrefs.verifyPin(currentPin)
            if (check is PinVerifyResult.Success || check is PinVerifyResult.NotConfigured) {
                securityPrefs.setPin(newPin)
                emitMessage("Code PIN mis à jour avec succès.")
                onComplete(true)
            } else {
                emitMessage("Ancien code PIN incorrect.", isError = true)
                onComplete(false)
            }
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            securityPrefs.setBiometricEnabled(enabled)
            emitMessage(if (enabled) "Biométrie activée." else "Biométrie désactivée.")
        }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch {
            securityPrefs.setThemePreference(theme)
        }
    }

    fun setDefaultSpace(space: SpaceType) {
        viewModelScope.launch {
            securityPrefs.setDefaultSpace(space)
            emitMessage("Espace par défaut : ${space.displayName}.")
        }
    }

    fun toggleHideBalance() {
        viewModelScope.launch {
            securityPrefs.setHideBalance(!_prefs.value.hideBalance)
        }
    }

    // Account CRUD
    fun saveAccount(
        existingId: String?,
        operator: OperatorType,
        walletName: String,
        maskedNumber: String,
        initialBalanceFcfa: Long,
    ) {
        val name = walletName.trim().ifEmpty { operator.displayName }
        val masked = maskedNumber.trim().ifEmpty { operator.defaultMaskedNumber }
        viewModelScope.launch {
            val entity = AccountEntity(
                id = existingId ?: "acc_${operator.shortName.lowercase()}_${UUID.randomUUID().toString().take(8)}",
                operator = operator,
                walletName = name,
                maskedNumber = masked,
                initialBalanceFcfa = initialBalanceFcfa,
            )
            repository.saveAccount(entity)
            emitMessage(if (existingId == null) "Compte ajouté." else "Compte mis à jour.")
        }
    }

    fun deleteAccount(account: AccountEntity) {
        viewModelScope.launch {
            repository.deleteAccount(account)
            emitMessage("Compte supprimé.")
        }
    }

    // Transaction CRUD
    fun saveTransaction(
        existing: TransactionEntity?,
        accountId: String,
        type: TransactionType,
        amountFcfa: Long,
        feeFcfa: Long,
        categoryId: String,
        space: SpaceType,
        description: String?,
        counterparty: String?,
        projectId: String?,
        occurredAt: Long = existing?.occurredAt ?: System.currentTimeMillis(),
        source: SourceType = existing?.source ?: SourceType.MANUAL,
        dedupHash: String? = null,
        validationStatus: ValidationStatus = existing?.validationStatus ?: ValidationStatus.VALIDATED,
    ) {
        viewModelScope.launch {
            val id = existing?.id ?: "tx_${UUID.randomUUID()}"
            val entity = TransactionEntity(
                id = id,
                accountId = accountId,
                type = type,
                amountFcfa = amountFcfa,
                feeFcfa = feeFcfa.coerceAtLeast(0L),
                occurredAt = occurredAt,
                categoryId = categoryId,
                projectId = projectId?.trim()?.takeIf { it.isNotEmpty() },
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                counterparty = counterparty?.trim()?.takeIf { it.isNotEmpty() },
                source = source,
                dedupHash = existing?.dedupHash ?: dedupHash ?: "manual_$id",
                validationStatus = validationStatus,
                isInternalTransfer = existing?.isInternalTransfer ?: false,
                space = space,
            )
            val result = if (existing == null) {
                repository.addTransaction(entity)
            } else {
                repository.updateTransaction(entity)
            }
            when (result) {
                SaveResult.Success -> emitMessage(
                    if (existing == null) "Opération enregistrée (${Formatters.formatFcfa(amountFcfa)})."
                    else "Opération modifiée.",
                )
                SaveResult.Duplicate -> emitMessage(
                    "Ce SMS ou cette opération a déjà été importé(e).",
                    isError = true,
                )
                is SaveResult.Error -> emitMessage(result.message, isError = true)
            }
        }
    }

    fun importParsedSms(
        parsed: ParsedSmsTransaction,
        targetAccountId: String,
        space: SpaceType,
        categoryId: String,
    ) {
        saveTransaction(
            existing = null,
            accountId = targetAccountId,
            type = parsed.type,
            amountFcfa = parsed.amountFcfa,
            feeFcfa = parsed.feeFcfa,
            categoryId = categoryId,
            space = space,
            description = parsed.description,
            counterparty = parsed.counterparty,
            projectId = if (space == SpaceType.PROFESSIONAL) "proj_wendmi_tapissier" else null,
            source = SourceType.SMS,
            dedupHash = parsed.dedupHash,
            validationStatus = ValidationStatus.VALIDATED,
        )
    }

    fun validatePendingTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repository.validateTransaction(tx)
            emitMessage("Transaction validée.")
        }
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch {
            repository.deleteTransactionById(id)
            emitMessage("Opération supprimée.")
        }
    }

    fun recordInternalTransfer(
        fromAccount: AccountEntity,
        toAccount: AccountEntity,
        amountFcfa: Long,
        feeFcfa: Long,
        space: SpaceType,
        note: String?,
    ) {
        viewModelScope.launch {
            val result = repository.recordInternalTransfer(
                fromAccount = fromAccount,
                toAccount = toAccount,
                amountFcfa = amountFcfa,
                feeFcfa = feeFcfa,
                space = space,
                note = note,
            )
            when (result) {
                SaveResult.Success -> emitMessage("Transfert interne enregistré.")
                SaveResult.Duplicate -> emitMessage("Transfert en double détecté.", isError = true)
                is SaveResult.Error -> emitMessage(result.message, isError = true)
            }
        }
    }

    // Budgets
    fun saveBudget(
        existingId: String?,
        name: String,
        categoryId: String,
        space: SpaceType,
        limitFcfa: Long,
        alertThresholdPercent: Int,
    ) {
        if (limitFcfa <= 0L) {
            emitMessage("Le plafond doit être supérieur à 0 F CFA.", isError = true)
            return
        }
        viewModelScope.launch {
            val entity = BudgetEntity(
                id = existingId ?: "bdg_${UUID.randomUUID().toString().take(8)}",
                name = name.trim().ifEmpty { "Budget mensuel" },
                categoryId = categoryId,
                space = space,
                limitFcfa = limitFcfa,
                alertThresholdPercent = alertThresholdPercent.coerceIn(50, 99),
                monthYear = Formatters.currentMonthKey(),
            )
            repository.saveBudget(entity)
            emitMessage("Budget mensuel enregistré.")
        }
    }

    fun deleteBudget(id: String) {
        viewModelScope.launch {
            repository.deleteBudgetById(id)
            emitMessage("Budget supprimé.")
        }
    }

    fun clearAllTransactions() {
        viewModelScope.launch {
            repository.clearAllTransactions()
            emitMessage("Toutes les opérations ont été effacées.")
        }
    }

    // Exports
    fun exportCsv(context: Context, uri: Uri) {
        val state = uiState.value
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                ReportExporter.writeCsvReport(context, uri, state.accounts, state.transactions)
            }
            result.fold(
                onSuccess = { count -> emitMessage("Export CSV réussi ($count opérations).") },
                onFailure = { emitMessage("Échec de l'export CSV.", isError = true) },
            )
        }
    }

    fun exportPdf(context: Context, uri: Uri) {
        val state = uiState.value
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                ReportExporter.writePdfReport(context, uri, state.accounts, state.transactions, state.summary)
            }
            result.fold(
                onSuccess = { count -> emitMessage("Rapport PDF généré ($count opérations).") },
                onFailure = { emitMessage("Échec de la génération PDF.", isError = true) },
            )
        }
    }

    private fun emitMessage(message: String, isError: Boolean = false) {
        _events.tryEmit(UiEvent.ShowMessage(message, isError))
    }
}
