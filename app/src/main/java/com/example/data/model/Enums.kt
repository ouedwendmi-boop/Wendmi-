package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

enum class OperatorType(
    val displayName: String,
    val shortName: String,
    val brandColorHex: Long,
    val accentHex: Long,
    val defaultMaskedNumber: String,
) {
    ORANGE_MONEY(
        displayName = "Orange Money",
        shortName = "Orange",
        brandColorHex = 0xFFFF7900,
        accentHex = 0xFFFFA94D,
        defaultMaskedNumber = "**** 47 07",
    ),
    MOOV_MONEY(
        displayName = "Moov Money",
        shortName = "Moov",
        brandColorHex = 0xFF0066CC,
        accentHex = 0xFF3399FF,
        defaultMaskedNumber = "**** 62 18",
    ),
    TELECEL_MONEY(
        displayName = "Telecel Money",
        shortName = "Telecel",
        brandColorHex = 0xFFE31E24,
        accentHex = 0xFFFF5A5F,
        defaultMaskedNumber = "**** 78 40",
    ),
}

enum class TransactionType(
    val displayName: String,
    val isIncome: Boolean,
) {
    DEPOSIT("Dépôt", true),
    RECEIVED("Réception", true),
    TRANSFER_IN("Transfert entrant", true),
    REFUND("Remboursement", true),
    MERCHANT_PAYMENT("Paiement marchand", false),
    TRANSFER_OUT("Transfert sortant", false),
    WITHDRAWAL("Retrait", false),
    BILL_PAYMENT("Paiement facture", false),
    AIRTIME("Crédit / Forfait", false),
}

enum class SpaceType(val displayName: String, val shortLabel: String) {
    PROFESSIONAL("Espace Professionnel", "Pro"),
    PERSONAL("Espace Personnel", "Perso"),
}

enum class SourceType(val displayName: String) {
    MANUAL("Manuel"),
    SMS("SMS"),
}

enum class ValidationStatus(val displayName: String) {
    VALIDATED("Validée"),
    PENDING("En attente"),
}

enum class ThemePreference(val displayName: String) {
    SYSTEM("Système"),
    LIGHT("Clair"),
    DARK("Sombre"),
}

enum class SpaceFilter(val label: String) {
    ALL("Tout"),
    PROFESSIONAL("Pro"),
    PERSONAL("Perso"),
}

enum class PeriodFilter(val label: String, val days: Int?) {
    MONTH("Ce mois", 30),
    QUARTER("3 mois", 90),
    ALL("Tout", null),
}

data class CategoryInfo(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val defaultSpace: SpaceType,
)

object CategoryCatalog {
    val all: List<CategoryInfo> = listOf(
        CategoryInfo(
            id = "cat_commerce",
            label = "Commerce",
            icon = Icons.Rounded.Storefront,
            color = Color(0xFFFF7900),
            defaultSpace = SpaceType.PROFESSIONAL,
        ),
        CategoryInfo(
            id = "cat_atelier",
            label = "Atelier & Projet",
            icon = Icons.Rounded.Construction,
            color = Color(0xFFD89600),
            defaultSpace = SpaceType.PROFESSIONAL,
        ),
        CategoryInfo(
            id = "cat_salaire",
            label = "Revenus",
            icon = Icons.Rounded.Payments,
            color = Color(0xFF12A150),
            defaultSpace = SpaceType.PERSONAL,
        ),
        CategoryInfo(
            id = "cat_alimentation",
            label = "Alimentation",
            icon = Icons.Rounded.Restaurant,
            color = Color(0xFFEF6C00),
            defaultSpace = SpaceType.PERSONAL,
        ),
        CategoryInfo(
            id = "cat_transport",
            label = "Transport",
            icon = Icons.Rounded.DirectionsBus,
            color = Color(0xFF0066CC),
            defaultSpace = SpaceType.PERSONAL,
        ),
        CategoryInfo(
            id = "cat_energie",
            label = "Énergie & Eau",
            icon = Icons.Rounded.Bolt,
            color = Color(0xFF00897B),
            defaultSpace = SpaceType.PERSONAL,
        ),
        CategoryInfo(
            id = "cat_telecom",
            label = "Télécom",
            icon = Icons.Rounded.PhoneAndroid,
            color = Color(0xFF5E35B1),
            defaultSpace = SpaceType.PERSONAL,
        ),
        CategoryInfo(
            id = "cat_factures",
            label = "Factures",
            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
            color = Color(0xFF3949AB),
            defaultSpace = SpaceType.PROFESSIONAL,
        ),
        CategoryInfo(
            id = "cat_sante",
            label = "Santé",
            icon = Icons.Rounded.LocalHospital,
            color = Color(0xFFE31E24),
            defaultSpace = SpaceType.PERSONAL,
        ),
        CategoryInfo(
            id = "cat_transfert",
            label = "Transfert",
            icon = Icons.Rounded.AccountBalanceWallet,
            color = Color(0xFF1D4E89),
            defaultSpace = SpaceType.PERSONAL,
        ),
        CategoryInfo(
            id = "cat_autres",
            label = "Autres",
            icon = Icons.Rounded.Category,
            color = Color(0xFF607D8B),
            defaultSpace = SpaceType.PERSONAL,
        ),
    )

    fun byId(id: String): CategoryInfo =
        all.find { it.id == id } ?: all.last()
}
