package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.SpaceFilter
import com.example.domain.FinancialSummary
import com.example.domain.Formatters
import com.example.ui.components.BalanceDonutChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FlowMetricChip
import com.example.ui.components.SpaceFilterRow
import com.example.ui.components.TransactionRowItem
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavyPrimary

@Composable
fun DashboardScreen(
    summary: FinancialSummary,
    accounts: List<AccountEntity>,
    transactions: List<TransactionEntity>,
    spaceFilter: SpaceFilter,
    hideBalance: Boolean,
    onSpaceFilterChange: (SpaceFilter) -> Unit,
    onToggleHideBalance: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenAddTransaction: () -> Unit,
    onOpenSmsImport: () -> Unit,
    onSeeAllTransactions: () -> Unit,
    onSelectTransaction: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accountMap = accounts.associateBy { it.id }
    val filteredRecent = transactions.filter { tx ->
        when (spaceFilter) {
            SpaceFilter.ALL -> true
            SpaceFilter.PROFESSIONAL -> tx.space == com.example.data.model.SpaceType.PROFESSIONAL
            SpaceFilter.PERSONAL -> tx.space == com.example.data.model.SpaceType.PERSONAL
        }
    }.take(6)

    val positiveTotal = summary.operatorShares.filter { it.balanceFcfa > 0L }.sumOf { it.balanceFcfa }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Curved deep-navy brand header with hero balance card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(NavyDeep, NavyPrimary, NavyElevated),
                        ),
                        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                    )
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp, bottom = 22.dp),
            ) {
                // Top Brand Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.6f)),
                        color = NavyDeep,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.app_logo),
                            contentDescription = "Wendmi Money Track",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "WENDMI",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp,
                            ),
                            color = Color.White,
                        )
                        Text(
                            text = "MONEY TRACK",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp,
                            ),
                            color = GoldBright,
                        )
                    }
                    IconButton(
                        onClick = onOpenAlerts,
                        modifier = Modifier.testTag("alerts_button"),
                    ) {
                        BadgedBox(
                            badge = {
                                if (summary.alertCount > 0) {
                                    Badge(
                                        containerColor = GoldPrimary,
                                        contentColor = NavyDeep,
                                    ) {
                                        Text("${summary.alertCount}")
                                    }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = "Alertes et budgets",
                                tint = Color.White,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Space Filter chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SpaceFilterRow(
                        selected = spaceFilter,
                        onSelect = onSpaceFilterChange,
                        darkSurface = true,
                    )
                    Surface(
                        color = Color.White.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .testTag("quick_sms_button")
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onOpenSmsImport),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sms,
                                contentDescription = "Importer SMS",
                                tint = GoldBright,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "SMS",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = GoldBright,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Hero Total Balance Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.White.copy(alpha = 0.09f),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GoldPrimary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = GoldBright,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Solde total disponible",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                )
                                Text(
                                    text = if (hideBalance) "••••••• F CFA" else Formatters.formatFcfa(summary.totalBalanceFcfa),
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = Color.White,
                                )
                            }
                            IconButton(
                                onClick = onToggleHideBalance,
                                modifier = Modifier.testTag("toggle_balance_visibility"),
                            ) {
                                Icon(
                                    imageVector = if (hideBalance) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                    contentDescription = if (hideBalance) "Afficher les montants" else "Masquer les montants",
                                    tint = Color.White.copy(alpha = 0.85f),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FlowMetricChip(
                                label = "Entrées",
                                amountFcfa = summary.totalIncomeFcfa,
                                isIncome = true,
                                hideBalance = hideBalance,
                                modifier = Modifier.weight(1f),
                            )
                            FlowMetricChip(
                                label = "Dépenses",
                                amountFcfa = summary.totalExpenseFcfa,
                                isIncome = false,
                                hideBalance = hideBalance,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        if (summary.totalFeesFcfa > 0L) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Frais opérateurs cumulés : ${
                                    if (hideBalance) "••• F" else Formatters.formatFcfa(summary.totalFeesFcfa)
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldBright.copy(alpha = 0.9f),
                            )
                        }
                    }
                }
            }
        }

        // Donut Distribution Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Répartition des soldes",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${accounts.size} compte(s)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    BalanceDonutChart(
                        shares = summary.operatorShares,
                        totalPositiveBalance = positiveTotal,
                        hideBalance = hideBalance,
                    )
                }
            }
        }

        // Recent Transactions Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Dernières transactions",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(
                    modifier = Modifier
                        .testTag("see_all_transactions_button")
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onSeeAllTransactions)
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Voir tout",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (filteredRecent.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Aucune opération enregistrée",
                    subtitle = "Ajoutez votre première opération manuelle ou collez un SMS Orange Money, Moov Money ou Telecel Money.",
                    actionLabel = "Ajouter une opération",
                    onAction = onOpenAddTransaction,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        } else {
            items(filteredRecent, key = { it.id }) { tx ->
                TransactionRowItem(
                    transaction = tx,
                    account = accountMap[tx.accountId],
                    hideBalance = hideBalance,
                    onClick = { onSelectTransaction(tx) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}
