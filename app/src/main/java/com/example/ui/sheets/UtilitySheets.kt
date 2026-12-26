package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.CategoryCatalog
import com.example.data.model.SpaceType
import com.example.data.model.ValidationStatus
import com.example.domain.FinancialSummary
import com.example.domain.Formatters
import com.example.domain.ParsedSmsTransaction
import com.example.domain.SmsParser
import com.example.ui.components.OperatorBadge
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsImportSheet(
    accounts: List<AccountEntity>,
    defaultSpace: SpaceType,
    onDismiss: () -> Unit,
    onImport: (ParsedSmsTransaction, String, SpaceType, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var smsText by remember { mutableStateOf("") }
    var parsed by remember { mutableStateOf<ParsedSmsTransaction?>(null) }
    var parseAttempted by remember { mutableStateOf(false) }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id.orEmpty()) }
    var selectedSpace by remember { mutableStateOf(defaultSpace) }
    var selectedCategoryId by remember {
        mutableStateOf(if (defaultSpace == SpaceType.PROFESSIONAL) "cat_commerce" else "cat_autres")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Sms, contentDescription = null, tint = GoldPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Analyseur de SMS local", style = MaterialTheme.typography.headlineSmall)
            }
            Text(
                text = "Collez un SMS de confirmation Orange Money, Moov Money ou Telecel Money. Aucune permission SMS invasive n'est requise.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = smsText,
                onValueChange = {
                    smsText = it
                    parseAttempted = false
                },
                label = { Text("Contenu du SMS opérateur") },
                placeholder = { Text("Ex: Vous avez recu 15 000 FCFA sur Orange Money...") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sms_paste_input"),
            )

            Button(
                onClick = {
                    parseAttempted = true
                    val res = SmsParser.parse(smsText)
                    parsed = res
                    if (res != null) {
                        val matchingAcc = accounts.find { it.operator == res.operator }
                        if (matchingAcc != null) {
                            selectedAccountId = matchingAcc.id
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sms_analyze_button"),
            ) {
                Text("Analyser le message")
            }

            if (parseAttempted && parsed == null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ExpenseRed.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Montant FCFA introuvable. Vérifiez que le message contient un montant suivi de FCFA / F CFA.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ExpenseRed,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            parsed?.let { p ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = IncomeGreen.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, IncomeGreen.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = IncomeGreen, modifier = Modifier.size(18.dp))
                            Text("Opération détectée", style = MaterialTheme.typography.titleSmall.copy(color = IncomeGreen))
                            Spacer(modifier = Modifier.weight(1f))
                            OperatorBadge(operator = p.operator)
                        }
                        Text("Type : ${p.type.displayName}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Montant : ${Formatters.formatFcfa(p.amountFcfa)}" +
                                if (p.feeFcfa > 0L) " (frais ${Formatters.formatFcfa(p.feeFcfa)})" else "",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        p.counterparty?.let {
                            Text("Réf / Numéro : $it", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                Text("Compte de destination", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(accounts, key = { it.id }) { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.id,
                            onClick = { selectedAccountId = acc.id },
                            label = { Text(acc.walletName) },
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SpaceType.entries.forEach { sp ->
                        FilterChip(
                            selected = selectedSpace == sp,
                            onClick = { selectedSpace = sp },
                            label = { Text(sp.shortLabel) },
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CategoryCatalog.all, key = { it.id }) { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text(cat.label) },
                        )
                    }
                }

                Button(
                    onClick = {
                        onImport(p, selectedAccountId, selectedSpace, selectedCategoryId)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = NavyDeep),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("sms_confirm_import_button"),
                ) {
                    Text("Importer cette opération", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetFormSheet(
    defaultSpace: SpaceType,
    onDismiss: () -> Unit,
    onSave: (name: String, categoryId: String, space: SpaceType, limitFcfa: Long, threshold: Int) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf("cat_alimentation") }
    var space by remember { mutableStateOf(defaultSpace) }
    var limitText by remember { mutableStateOf("") }
    var threshold by remember { mutableFloatStateOf(80f) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Nouveau budget mensuel", style = MaterialTheme.typography.headlineSmall)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nom du budget (ex: Courses du mois)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Catégorie", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CategoryCatalog.all, key = { it.id }) { cat ->
                    FilterChip(
                        selected = categoryId == cat.id,
                        onClick = { categoryId = cat.id },
                        label = { Text(cat.label) },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpaceType.entries.forEach { sp ->
                    FilterChip(
                        selected = space == sp,
                        onClick = { space = sp },
                        label = { Text(sp.displayName) },
                    )
                }
            }

            OutlinedTextField(
                value = limitText,
                onValueChange = { limitText = it.filter(Char::isDigit); error = null },
                label = { Text("Plafond mensuel (FCFA)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_limit_input"),
            )

            Column {
                Text(
                    text = "Seuil d'alerte : ${threshold.toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = threshold,
                    onValueChange = { threshold = it },
                    valueRange = 50f..95f,
                )
            }

            error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = ExpenseRed)
            }

            Button(
                onClick = {
                    val limit = limitText.toLongOrNull() ?: 0L
                    if (limit <= 0L) {
                        error = "Entrez un plafond supérieur à 0 F CFA."
                    } else {
                        val defaultName = CategoryCatalog.byId(categoryId).label
                        onSave(name.ifBlank { "Budget $defaultName" }, categoryId, space, limit, threshold.toInt())
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = NavyDeep),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("budget_save_button"),
            ) {
                Text("Enregistrer le budget", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsSheet(
    summary: FinancialSummary,
    pendingTransactions: List<TransactionEntity>,
    onDismiss: () -> Unit,
    onValidatePending: (TransactionEntity) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val budgetAlerts = summary.budgetStatuses.filter { it.isWarning || it.isExceeded }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = GoldPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Alertes & Validations", style = MaterialTheme.typography.headlineSmall)
            }

            if (budgetAlerts.isEmpty() && pendingTransactions.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Aucune alerte pour le moment. Vos budgets sont sous contrôle et toutes vos opérations sont validées.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            budgetAlerts.forEach { st ->
                val color = if (st.isExceeded) ExpenseRed else WarningAmber
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = color.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(color.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = color)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (st.isExceeded) "Budget dépassé : ${st.budget.name}" else "Alerte budget : ${st.budget.name}",
                                style = MaterialTheme.typography.titleSmall.copy(color = color),
                            )
                            Text(
                                text = "${Formatters.formatFcfa(st.spentFcfa, false)} / ${Formatters.formatFcfa(st.budget.limitFcfa)} (${st.percentUsed}%)",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }

            pendingTransactions.filter { it.validationStatus == ValidationStatus.PENDING }.forEach { tx ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tx.description ?: tx.type.displayName,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = Formatters.formatFcfa(tx.amountFcfa),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        TextButton(onClick = { onValidatePending(tx) }) {
                            Text("Valider")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChangePinDialog(
    onDismiss: () -> Unit,
    onSubmit: (currentPin: String, newPin: String, onDone: (Boolean) -> Unit) -> Unit,
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modifier le code PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = { currentPin = it.filter(Char::isDigit).take(6); error = null },
                    label = { Text("Code PIN actuel") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter(Char::isDigit).take(6); error = null },
                    label = { Text("Nouveau PIN (4–6 chiffres)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { confirmPin = it.filter(Char::isDigit).take(6); error = null },
                    label = { Text("Confirmer le nouveau PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                )
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = ExpenseRed)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when {
                        newPin.length < 4 -> error = "Le nouveau PIN doit avoir au moins 4 chiffres."
                        newPin != confirmPin -> error = "Les deux nouveaux codes ne correspondent pas."
                        else -> onSubmit(currentPin, newPin) { ok ->
                            if (ok) onDismiss() else error = "Code PIN actuel incorrect."
                        }
                    }
                },
            ) {
                Text("Mettre à jour")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        },
    )
}
