package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.CategoryCatalog
import com.example.data.model.OperatorType
import com.example.data.model.SpaceFilter
import com.example.data.model.SpaceType
import com.example.domain.Formatters
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SpaceFilterRow
import com.example.ui.components.TransactionRowItem

private enum class DirectionFilter(val label: String) {
    ALL("Tout"),
    INCOME("Entrées"),
    EXPENSE("Dépenses"),
}

@Composable
fun HistoryScreen(
    accounts: List<AccountEntity>,
    transactions: List<TransactionEntity>,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onSelectTransaction: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    var query by remember { mutableStateOf("") }
    var spaceFilter by remember { mutableStateOf(SpaceFilter.ALL) }
    var directionFilter by remember { mutableStateOf(DirectionFilter.ALL) }
    var operatorFilter by remember { mutableStateOf<OperatorType?>(null) }

    val accountMap = remember(accounts) { accounts.associateBy { it.id } }

    val filtered = remember(transactions, query, spaceFilter, directionFilter, operatorFilter, accountMap) {
        val q = query.trim().lowercase()
        transactions.filter { tx ->
            val acc = accountMap[tx.accountId]
            val matchesSpace = when (spaceFilter) {
                SpaceFilter.ALL -> true
                SpaceFilter.PROFESSIONAL -> tx.space == SpaceType.PROFESSIONAL
                SpaceFilter.PERSONAL -> tx.space == SpaceType.PERSONAL
            }
            val matchesDir = when (directionFilter) {
                DirectionFilter.ALL -> true
                DirectionFilter.INCOME -> tx.type.isIncome
                DirectionFilter.EXPENSE -> !tx.type.isIncome
            }
            val matchesOp = operatorFilter == null || acc?.operator == operatorFilter
            val catLabel = CategoryCatalog.byId(tx.categoryId).label.lowercase()
            val matchesQuery = q.isEmpty() ||
                tx.description.orEmpty().lowercase().contains(q) ||
                tx.counterparty.orEmpty().lowercase().contains(q) ||
                tx.type.displayName.lowercase().contains(q) ||
                catLabel.contains(q) ||
                acc?.walletName.orEmpty().lowercase().contains(q)
            matchesSpace && matchesDir && matchesOp && matchesQuery
        }
    }

    val grouped = remember(filtered) {
        filtered.groupBy { Formatters.dayBucketKey(it.occurredAt) }
            .entries
            .sortedByDescending { it.key }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("history_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Retour",
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Historique complet",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "${filtered.size} opération(s) trouvée(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Search box
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Rechercher (montant, motif, contact...)") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Effacer la recherche")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("history_search_input"),
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Filters
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SpaceFilterRow(selected = spaceFilter, onSelect = { spaceFilter = it })
        }

        Spacer(modifier = Modifier.height(6.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(DirectionFilter.entries) { dir ->
                FilterChip(
                    selected = directionFilter == dir,
                    onClick = { directionFilter = dir },
                    label = { Text(dir.label) },
                )
            }
            items(OperatorType.entries) { op ->
                FilterChip(
                    selected = operatorFilter == op,
                    onClick = { operatorFilter = if (operatorFilter == op) null else op },
                    label = { Text(op.shortName) },
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (grouped.isEmpty()) {
            EmptyStateCard(
                title = "Aucun résultat",
                subtitle = "Aucune opération ne correspond à vos filtres actuels.",
                modifier = Modifier.padding(16.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                grouped.forEach { (_, txs) ->
                    val header = Formatters.formatDateHeader(txs.first().occurredAt)
                    item(key = "hdr_${txs.first().id}") {
                        Text(
                            text = header,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                        )
                    }
                    items(txs, key = { it.id }) { tx ->
                        TransactionRowItem(
                            transaction = tx,
                            account = accountMap[tx.accountId],
                            hideBalance = hideBalance,
                            onClick = { onSelectTransaction(tx) },
                        )
                    }
                }
            }
        }
    }
}
