package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.CategoryCatalog
import com.example.data.model.OperatorType
import com.example.data.model.SpaceType
import com.example.data.model.TransactionType
import com.example.ui.theme.ExpenseRed
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDeep

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormSheet(
    accounts: List<AccountEntity>,
    defaultSpace: SpaceType,
    existing: TransactionEntity?,
    onDismiss: () -> Unit,
    onSave: (
        accountId: String,
        type: TransactionType,
        amountFcfa: Long,
        feeFcfa: Long,
        categoryId: String,
        space: SpaceType,
        description: String?,
        counterparty: String?,
        projectId: String?,
    ) -> Unit,
    onDelete: ((String) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedAccountId by remember {
        mutableStateOf(existing?.accountId ?: accounts.firstOrNull()?.id.orEmpty())
    }
    var selectedType by remember {
        mutableStateOf(existing?.type ?: TransactionType.MERCHANT_PAYMENT)
    }
    var selectedSpace by remember {
        mutableStateOf(existing?.space ?: defaultSpace)
    }
    var selectedCategoryId by remember {
        mutableStateOf(
            existing?.categoryId ?: if (selectedSpace == SpaceType.PROFESSIONAL) "cat_commerce" else "cat_autres",
        )
    }
    var amountText by remember { mutableStateOf(existing?.amountFcfa?.toString().orEmpty()) }
    var feeText by remember { mutableStateOf(existing?.feeFcfa?.takeIf { it > 0L }?.toString().orEmpty()) }
    var descText by remember { mutableStateOf(existing?.description.orEmpty()) }
    var counterpartyText by remember { mutableStateOf(existing?.counterparty.orEmpty()) }
    var projectText by remember {
        mutableStateOf(
            existing?.projectId ?: if (selectedSpace == SpaceType.PROFESSIONAL) "proj_wendmi_tapissier" else "",
        )
    }
    var errorText by remember { mutableStateOf<String?>(null) }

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
            Text(
                text = if (existing == null) "Nouvelle opération (FCFA)" else "Modifier l'opération",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Account selector
            Text("Compte mobile money", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(accounts, key = { it.id }) { acc ->
                    FilterChip(
                        selected = selectedAccountId == acc.id,
                        onClick = { selectedAccountId = acc.id },
                        label = { Text(acc.operator.shortName + " (" + acc.maskedNumber.takeLast(5).trim() + ")") },
                    )
                }
            }

            // Type selector
            Text("Type d'opération", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TransactionType.entries) { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        label = { Text(type.displayName) },
                    )
                }
            }

            // Space selector
            Text("Espace", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpaceType.entries.forEach { sp ->
                    FilterChip(
                        selected = selectedSpace == sp,
                        onClick = {
                            selectedSpace = sp
                            if (existing == null) {
                                projectText = if (sp == SpaceType.PROFESSIONAL) "proj_wendmi_tapissier" else ""
                            }
                        },
                        label = { Text(sp.displayName) },
                    )
                }
            }

            // Amount & Fee
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it.filter { ch -> ch.isDigit() }
                        errorText = null
                    },
                    label = { Text("Montant (FCFA)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("tx_amount_input"),
                )
                OutlinedTextField(
                    value = feeText,
                    onValueChange = { feeText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Frais (FCFA)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tx_fee_input"),
                )
            }

            // Category selector
            Text("Catégorie", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CategoryCatalog.all, key = { it.id }) { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(cat.label) },
                    )
                }
            }

            OutlinedTextField(
                value = descText,
                onValueChange = { descText = it },
                label = { Text("Description (optionnel)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_description_input"),
            )

            OutlinedTextField(
                value = counterpartyText,
                onValueChange = { counterpartyText = it },
                label = { Text("Contact / Marchand (optionnel)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            if (selectedSpace == SpaceType.PROFESSIONAL) {
                OutlinedTextField(
                    value = projectText,
                    onValueChange = { projectText = it },
                    label = { Text("Projet pro (ex: proj_wendmi_tapissier)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (errorText != null) {
                Text(
                    text = errorText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = ExpenseRed,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (existing != null && onDelete != null) {
                    OutlinedButton(
                        onClick = {
                            onDelete(existing.id)
                            onDismiss()
                        },
                        border = BorderStroke(1.dp, ExpenseRed.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseRed),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("tx_delete_button"),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer", modifier = Modifier.size(20.dp))
                    }
                }
                Button(
                    onClick = {
                        val amount = amountText.toLongOrNull() ?: 0L
                        val fee = feeText.toLongOrNull() ?: 0L
                        if (selectedAccountId.isEmpty()) {
                            errorText = "Sélectionnez un compte."
                        } else if (amount <= 0L) {
                            errorText = "Entrez un montant valide en FCFA."
                        } else {
                            onSave(
                                selectedAccountId,
                                selectedType,
                                amount,
                                fee,
                                selectedCategoryId,
                                selectedSpace,
                                descText,
                                counterpartyText,
                                projectText.takeIf { selectedSpace == SpaceType.PROFESSIONAL },
                            )
                            onDismiss()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldPrimary,
                        contentColor = NavyDeep,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("tx_save_button"),
                ) {
                    Text(
                        text = "Enregistrer",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountFormSheet(
    existing: AccountEntity?,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        operator: OperatorType,
        walletName: String,
        maskedNumber: String,
        initialBalanceFcfa: Long,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var operator by remember { mutableStateOf(existing?.operator ?: OperatorType.ORANGE_MONEY) }
    var name by remember { mutableStateOf(existing?.walletName ?: operator.displayName) }
    var masked by remember { mutableStateOf(existing?.maskedNumber ?: operator.defaultMaskedNumber) }
    var initialBal by remember {
        mutableStateOf(existing?.initialBalanceFcfa?.toString() ?: "0")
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
            Text(
                text = if (existing == null) "Ajouter un compte" else "Modifier le compte",
                style = MaterialTheme.typography.headlineSmall,
            )

            Text("Opérateur", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OperatorType.entries.forEach { op ->
                    FilterChip(
                        selected = operator == op,
                        onClick = {
                            operator = op
                            if (existing == null) {
                                name = op.displayName
                                masked = op.defaultMaskedNumber
                            }
                        },
                        label = { Text(op.shortName) },
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nom du portefeuille") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = masked,
                onValueChange = { masked = it },
                label = { Text("Numéro masqué (ex: **** 47 07)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = initialBal,
                onValueChange = { initialBal = it.filter { ch -> ch.isDigit() } },
                label = { Text("Solde initial (FCFA)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_initial_balance_input"),
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    val balance = initialBal.toLongOrNull() ?: 0L
                    onSave(existing?.id, operator, name, masked, balance)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldPrimary,
                    contentColor = NavyDeep,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("account_save_button"),
            ) {
                Text("Enregistrer le compte", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InternalTransferSheet(
    accounts: List<AccountEntity>,
    defaultSpace: SpaceType,
    onDismiss: () -> Unit,
    onConfirm: (
        fromAccount: AccountEntity,
        toAccount: AccountEntity,
        amountFcfa: Long,
        feeFcfa: Long,
        space: SpaceType,
        note: String?,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var fromId by remember { mutableStateOf(accounts.firstOrNull()?.id.orEmpty()) }
    var toId by remember { mutableStateOf(accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id.orEmpty()) }
    var amountText by remember { mutableStateOf("") }
    var feeText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var space by remember { mutableStateOf(defaultSpace) }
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = GoldPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Transfert interne", style = MaterialTheme.typography.headlineSmall)
            }
            Text(
                text = "Transférez des fonds entre vos portefeuilles sans gonfler vos entrées/dépenses globales.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text("Compte source", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(accounts, key = { "from_${it.id}" }) { acc ->
                    FilterChip(
                        selected = fromId == acc.id,
                        onClick = { fromId = acc.id },
                        label = { Text(acc.walletName) },
                    )
                }
            }

            Text("Compte destinataire", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(accounts, key = { "to_${it.id}" }) { acc ->
                    FilterChip(
                        selected = toId == acc.id,
                        onClick = { toId = acc.id },
                        label = { Text(acc.walletName) },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit); error = null },
                    label = { Text("Montant (FCFA)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.4f),
                )
                OutlinedTextField(
                    value = feeText,
                    onValueChange = { feeText = it.filter(Char::isDigit) },
                    label = { Text("Frais (FCFA)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpaceType.entries.forEach { sp ->
                    FilterChip(
                        selected = space == sp,
                        onClick = { space = sp },
                        label = { Text(sp.shortLabel) },
                    )
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Note (optionnel)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = ExpenseRed)
            }

            Button(
                onClick = {
                    val fromAcc = accounts.find { it.id == fromId }
                    val toAcc = accounts.find { it.id == toId }
                    val amt = amountText.toLongOrNull() ?: 0L
                    val fee = feeText.toLongOrNull() ?: 0L
                    when {
                        fromAcc == null || toAcc == null -> error = "Comptes invalides."
                        fromAcc.id == toAcc.id -> error = "Choisissez deux comptes différents."
                        amt <= 0L -> error = "Entrez un montant supérieur à 0."
                        else -> {
                            onConfirm(fromAcc, toAcc, amt, fee, space, noteText)
                            onDismiss()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = NavyDeep),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text("Valider le transfert", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}
