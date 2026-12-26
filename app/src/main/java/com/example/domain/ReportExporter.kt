package com.example.domain

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.CategoryCatalog
import java.io.OutputStreamWriter

object ReportExporter {
    fun writeCsvReport(
        context: Context,
        uri: Uri,
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
    ): Result<Int> {
        return runCatching {
            val accMap = accounts.associateBy { it.id }
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                OutputStreamWriter(stream, Charsets.UTF_8).use { writer ->
                    // UTF-8 BOM for clean French Excel rendering
                    writer.write("\uFEFF")
                    writer.write("Date;Opérateur;Compte;Type;Espace;Catégorie;Montant (FCFA);Frais (FCFA);Description;Contrepartie;Source;Statut\n")
                    transactions.forEach { tx ->
                        val acc = accMap[tx.accountId]
                        val cat = CategoryCatalog.byId(tx.categoryId)
                        val row = listOf(
                            Formatters.formatFullDateTime(tx.occurredAt),
                            acc?.operator?.displayName ?: "-",
                            acc?.walletName ?: tx.accountId,
                            tx.type.displayName,
                            tx.space.shortLabel,
                            cat.label,
                            if (tx.type.isIncome) tx.amountFcfa.toString() else "-${tx.amountFcfa}",
                            tx.feeFcfa.toString(),
                            escapeCsv(tx.description.orEmpty()),
                            escapeCsv(tx.counterparty.orEmpty()),
                            tx.source.displayName,
                            tx.validationStatus.displayName,
                        ).joinToString(";")
                        writer.write("$row\n")
                    }
                }
            } ?: error("Impossible d'ouvrir le fichier de destination.")
            transactions.size
        }
    }

    fun writePdfReport(
        context: Context,
        uri: Uri,
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        summary: FinancialSummary,
    ): Result<Int> {
        return runCatching {
            val accMap = accounts.associateBy { it.id }
            val pdf = PdfDocument()
            val pageWidth = 595 // A4
            val pageHeight = 842
            val margin = 36f

            val navyPaint = Paint().apply { color = Color.rgb(7, 26, 61) }
            val goldPaint = Paint().apply { color = Color.rgb(244, 180, 0) }
            val lightBgPaint = Paint().apply { color = Color.rgb(245, 247, 251) }
            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subTitlePaint = Paint().apply {
                color = Color.rgb(255, 213, 79)
                textSize = 11f
                isAntiAlias = true
            }
            val sectionPaint = Paint().apply {
                color = Color.rgb(7, 26, 61)
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(30, 41, 59)
                textSize = 9.5f
                isAntiAlias = true
            }
            val mutedPaint = Paint().apply {
                color = Color.rgb(100, 116, 139)
                textSize = 8.5f
                isAntiAlias = true
            }
            val incomePaint = Paint().apply {
                color = Color.rgb(18, 161, 80)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val expensePaint = Paint().apply {
                color = Color.rgb(220, 38, 38)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }

            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            var canvas = page.canvas

            // Header banner
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, navyPaint)
            canvas.drawRect(0f, 92f, pageWidth.toFloat(), 96f, goldPaint)
            canvas.drawText("WENDMI MONEY TRACK", margin, 42f, titlePaint)
            canvas.drawText("Rapport financier local • Franc CFA (XOF)", margin, 62f, subTitlePaint)
            canvas.drawText(
                "Généré le ${Formatters.formatFullDateTime(System.currentTimeMillis())}",
                margin,
                78f,
                Paint(subTitlePaint).apply { color = Color.LTGRAY; textSize = 9.5f },
            )

            var y = 122f

            // KPI summary boxes
            canvas.drawRoundRect(margin, y, pageWidth - margin, y + 66f, 10f, 10f, lightBgPaint)
            canvas.drawText("Solde total disponible", margin + 14f, y + 20f, mutedPaint)
            canvas.drawText(
                Formatters.formatFcfa(summary.totalBalanceFcfa),
                margin + 14f,
                y + 44f,
                Paint(sectionPaint).apply { textSize = 16f },
            )
            canvas.drawText("Entrées", margin + 210f, y + 20f, mutedPaint)
            canvas.drawText(
                Formatters.formatSignedFcfa(summary.totalIncomeFcfa, isIncome = true, compactSuffix = false),
                margin + 210f,
                y + 42f,
                incomePaint,
            )
            canvas.drawText("Dépenses", margin + 340f, y + 20f, mutedPaint)
            canvas.drawText(
                Formatters.formatSignedFcfa(summary.totalExpenseFcfa, isIncome = false, compactSuffix = false),
                margin + 340f,
                y + 42f,
                expensePaint,
            )
            canvas.drawText(
                "Frais : ${Formatters.formatFcfa(summary.totalFeesFcfa)}",
                margin + 340f,
                y + 56f,
                mutedPaint,
            )
            y += 88f

            // Operator balances
            canvas.drawText("Soldes par opérateur", margin, y, sectionPaint)
            y += 18f
            summary.operatorShares.forEach { op ->
                canvas.drawText(
                    "${op.operator.displayName} : ${Formatters.formatFcfa(op.balanceFcfa)} (${op.sharePercent.toInt()}% • ${op.transactionCount} op.)",
                    margin + 8f,
                    y,
                    bodyPaint,
                )
                y += 15f
            }
            y += 14f

            // Transactions table header
            canvas.drawText("Historique des opérations (${transactions.size})", margin, y, sectionPaint)
            y += 16f

            fun drawTableHeader() {
                canvas.drawRect(margin, y - 11f, pageWidth - margin, y + 6f, navyPaint)
                val hdr = Paint(bodyPaint).apply {
                    color = Color.WHITE
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textSize = 8.5f
                }
                canvas.drawText("Date", margin + 4f, y, hdr)
                canvas.drawText("Opérateur", margin + 88f, y, hdr)
                canvas.drawText("Description / Type", margin + 172f, y, hdr)
                canvas.drawText("Espace", margin + 365f, y, hdr)
                canvas.drawText("Montant", margin + 430f, y, hdr)
                y += 18f
            }

            drawTableHeader()

            transactions.forEachIndexed { idx, tx ->
                if (y > pageHeight - 54f) {
                    canvas.drawText("Page $pageNum", pageWidth - margin - 40f, pageHeight - 22f, mutedPaint)
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = 44f
                    drawTableHeader()
                }
                if (idx % 2 == 1) {
                    canvas.drawRect(margin, y - 11f, pageWidth - margin, y + 5f, lightBgPaint)
                }
                val opName = accMap[tx.accountId]?.operator?.shortName ?: "-"
                val label = (tx.description?.takeIf { it.isNotBlank() } ?: tx.type.displayName).take(32)
                canvas.drawText(Formatters.formatFullDateTime(tx.occurredAt).take(16), margin + 4f, y, mutedPaint)
                canvas.drawText(opName, margin + 88f, y, bodyPaint)
                canvas.drawText(label, margin + 172f, y, bodyPaint)
                canvas.drawText(tx.space.shortLabel, margin + 365f, y, mutedPaint)
                canvas.drawText(
                    Formatters.formatSignedFcfa(tx.amountFcfa, tx.type.isIncome),
                    margin + 430f,
                    y,
                    if (tx.type.isIncome) incomePaint else expensePaint,
                )
                y += 16f
            }

            canvas.drawText("Page $pageNum", pageWidth - margin - 40f, pageHeight - 22f, mutedPaint)
            pdf.finishPage(page)

            context.contentResolver.openOutputStream(uri)?.use { out ->
                pdf.writeTo(out)
            } ?: error("Impossible d'écrire le fichier PDF.")
            pdf.close()
            transactions.size
        }
    }

    private fun escapeCsv(value: String): String {
        val cleaned = value.replace("\r", " ").replace("\n", " ").replace("\"", "\"\"")
        return "\"$cleaned\""
    }
}
