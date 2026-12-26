package com.example.domain

import com.example.data.model.OperatorType
import com.example.data.model.TransactionType
import java.security.MessageDigest

data class ParsedSmsTransaction(
    val operator: OperatorType,
    val type: TransactionType,
    val amountFcfa: Long,
    val feeFcfa: Long,
    val counterparty: String?,
    val referenceId: String?,
    val description: String,
    val dedupHash: String,
)

object SmsParser {
    private val amountPatterns = listOf(
        Regex("""montant\s*[:\-]?\s*([0-9][0-9\s.,]*)\s*(?:f\s*cfa|fcfa|xof|f\b)""", RegexOption.IGNORE_CASE),
        Regex("""([0-9][0-9\s.,]*)\s*(?:f\s*cfa|fcfa|xof)\b""", RegexOption.IGNORE_CASE),
        Regex("""(?:recu|reçu|envoye|envoyé|paye|payé|retire|retiré|depot|dépôt)\s+(?:de\s+)?([0-9][0-9\s.,]*)""", RegexOption.IGNORE_CASE),
    )

    private val feePatterns = listOf(
        Regex("""frais\s*[:\-]?\s*([0-9][0-9\s.,]*)\s*(?:f\s*cfa|fcfa|xof|f\b)?""", RegexOption.IGNORE_CASE),
        Regex("""commission\s*[:\-]?\s*([0-9][0-9\s.,]*)""", RegexOption.IGNORE_CASE),
    )

    private val refPattern = Regex(
        """(?:ref|id|trans(?:action)?|tx)\s*[:.#\-]?\s*([A-Z0-9]{6,})""",
        RegexOption.IGNORE_CASE,
    )

    private val phonePattern = Regex("""\b(\+226\s?)?([0-9]{2}[\s\-]?[0-9]{2}[\s\-]?[0-9]{2}[\s\-]?[0-9]{2})\b""")

    fun parse(rawSms: String): ParsedSmsTransaction? {
        val text = rawSms.trim()
        if (text.length < 10) return null

        val lower = text.lowercase()

        val operator = when {
            lower.contains("moov") || lower.contains("flooz") -> OperatorType.MOOV_MONEY
            lower.contains("telecel") || lower.contains("tz") -> OperatorType.TELECEL_MONEY
            else -> OperatorType.ORANGE_MONEY
        }

        val type = when {
            lower.contains("rembours") -> TransactionType.REFUND
            lower.contains("depot") || lower.contains("dépôt") || lower.contains("cash in") -> TransactionType.DEPOSIT
            lower.contains("retrait") || lower.contains("retiré") || lower.contains("retire") || lower.contains("cash out") -> TransactionType.WITHDRAWAL
            lower.contains("reçu") || lower.contains("recu") || lower.contains("reception") || lower.contains("réception") -> TransactionType.RECEIVED
            lower.contains("paiement") || lower.contains("payé") || lower.contains("paye") || lower.contains("marchand") -> TransactionType.MERCHANT_PAYMENT
            lower.contains("facture") || lower.contains("sonabel") || lower.contains("onea") || lower.contains("canal") -> TransactionType.BILL_PAYMENT
            lower.contains("forfait") || lower.contains("crédit") || lower.contains("credit") || lower.contains("recharge") -> TransactionType.AIRTIME
            lower.contains("transf") || lower.contains("envoyé") || lower.contains("envoye") -> TransactionType.TRANSFER_OUT
            else -> TransactionType.MERCHANT_PAYMENT
        }

        val amount = amountPatterns.firstNotNullOfOrNull { regex ->
            regex.find(text)?.groupValues?.getOrNull(1)?.let(::parseFcfaInteger)
        } ?: return null

        if (amount <= 0L) return null

        val fee = feePatterns.firstNotNullOfOrNull { regex ->
            regex.find(text)?.groupValues?.getOrNull(1)?.let(::parseFcfaInteger)
        } ?: 0L

        val refId = refPattern.find(text)?.groupValues?.getOrNull(1)?.uppercase()
        val phone = phonePattern.find(text)?.value?.trim()

        val desc = "${type.displayName} ${operator.displayName}" +
            (if (!phone.isNullOrBlank()) " ($phone)" else "")

        val canonical = "${operator.name}|${type.name}|$amount|$fee|${refId ?: text.lowercase().replace(Regex("\\s+"), " ")}"
        val hash = sha256Hex(canonical)

        return ParsedSmsTransaction(
            operator = operator,
            type = type,
            amountFcfa = amount,
            feeFcfa = fee.coerceAtLeast(0L),
            counterparty = phone ?: refId,
            referenceId = refId,
            description = desc,
            dedupHash = "sms_${hash.take(32)}",
        )
    }

    private fun parseFcfaInteger(raw: String): Long? {
        val cleaned = raw.trim()
            .replace(" ", "")
            .replace("\u00A0", "")
        // Handle decimal comma/dot only if ending with .00 or ,00
        val normalized = cleaned.replace(Regex("[.,]00$"), "")
            .replace(",", "")
            .replace(".", "")
        return normalized.toLongOrNull()
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
