package com.example.ui.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.example.data.model.CustomCategory
import com.example.data.model.Expense
import com.example.data.model.LedgerAccount
import com.example.data.model.TransactionType
import com.example.data.model.resolveCategoryShortLabel
import com.example.data.preferences.LedgerCurrency
import com.example.ui.LedgerDashboardData
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.OutputStream

enum class ExportFormat(
    val extension: String,
    val mimeType: String,
    val label: String
) {
    CSV("csv", "text/csv", "CSV Spreadsheet"),
    PDF("pdf", "application/pdf", "PDF Statement")
}

enum class ExportScope(val label: String) {
    CURRENT_MONTH("Selected Month"),
    ALL_TIME("All Transactions")
}

object TransactionExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 36f
    private const val MARGIN_BOTTOM = 44f

    fun buildFileName(scopeTag: String, format: ExportFormat): String {
        val sanitizedTag = scopeTag.lowercase()
            .replace(Regex("[^a-z0-9\\-_]+"), "_")
            .trim('_')
            .ifBlank { "all" }
        return "ledgerly_transactions_${sanitizedTag}.${format.extension}"
    }

    fun buildBackupFileName(): String {
        val dateStr = FormatUtils.formatDateIso(System.currentTimeMillis())
        return "ledgerly_backup_${dateStr}.json"
    }

    fun writeExportToUri(
        context: Context,
        uri: Uri,
        format: ExportFormat,
        expenses: List<Expense>,
        accountsById: Map<String, LedgerAccount>,
        customCategoriesById: Map<String, CustomCategory> = emptyMap(),
        periodLabel: String,
        currency: LedgerCurrency,
        accountLabel: String?
    ) {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            when (format) {
                ExportFormat.CSV -> stream.write(
                    buildCsvBytes(expenses, currency, accountsById, customCategoriesById)
                )
                ExportFormat.PDF -> writePdfToStream(
                    outputStream = stream,
                    expenses = expenses,
                    accountsById = accountsById,
                    customCategoriesById = customCategoriesById,
                    periodLabel = periodLabel,
                    currency = currency,
                    accountLabel = accountLabel
                )
            }
        } ?: error("Could not open destination file for writing.")
    }

    fun createShareableExportUri(
        context: Context,
        fileName: String,
        format: ExportFormat,
        expenses: List<Expense>,
        accountsById: Map<String, LedgerAccount>,
        customCategoriesById: Map<String, CustomCategory> = emptyMap(),
        periodLabel: String,
        currency: LedgerCurrency,
        accountLabel: String?
    ): Uri {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        exportDir.listFiles()?.forEach { old ->
            if (old.isFile) old.delete()
        }
        val targetFile = File(exportDir, fileName)
        targetFile.outputStream().use { stream ->
            when (format) {
                ExportFormat.CSV -> stream.write(
                    buildCsvBytes(expenses, currency, accountsById, customCategoriesById)
                )
                ExportFormat.PDF -> writePdfToStream(
                    outputStream = stream,
                    expenses = expenses,
                    accountsById = accountsById,
                    customCategoriesById = customCategoriesById,
                    periodLabel = periodLabel,
                    currency = currency,
                    accountLabel = accountLabel
                )
            }
        }
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            targetFile
        )
    }

    fun writeTextBackupToUri(context: Context, uri: Uri, content: String) {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.flush()
        } ?: error("Could not open backup destination.")
    }

    fun readTextBackupFromUri(context: Context, uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader(Charsets.UTF_8).readText()
        } ?: error("Could not read selected backup file.")
    }

    fun launchShareIntent(
        context: Context,
        uri: Uri,
        format: ExportFormat,
        periodLabel: String
    ) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Ledgerly Transactions — $periodLabel")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, "Share ${format.label}")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    fun buildFullBackupJson(data: LedgerDashboardData): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAtMillis", System.currentTimeMillis())
        root.put("currency", data.currency.code)

        val accountsArr = JSONArray()
        data.accountBalances.forEach { ab ->
            val a = ab.account
            accountsArr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    put("accountType", a.accountType)
                    put("initialBalanceCents", a.initialBalanceCents)
                    put("colorIndex", a.colorIndex)
                }
            )
        }
        root.put("accounts", accountsArr)

        val categoriesArr = JSONArray()
        data.customCategories.forEach { cat ->
            categoriesArr.put(
                JSONObject().apply {
                    put("id", cat.id)
                    put("name", cat.name)
                    put("entryType", cat.entryType)
                    put("iconKey", cat.iconKey)
                    put("colorIndex", cat.colorIndex)
                }
            )
        }
        root.put("categories", categoriesArr)

        val txnsArr = JSONArray()
        data.allExpenses.forEach { txn ->
            txnsArr.put(
                JSONObject().apply {
                    put("id", txn.id)
                    put("title", txn.title)
                    put("amountCents", txn.amountCents)
                    put("entryType", txn.entryTypeEnum().name)
                    put("category", txn.category)
                    put("monthKey", txn.monthKey)
                    put("spentAtMillis", txn.spentAtMillis)
                    if (!txn.accountId.isNullOrBlank()) put("accountId", txn.accountId)
                    if (!txn.toAccountId.isNullOrBlank()) put("toAccountId", txn.toAccountId)
                    if (!txn.note.isNullOrBlank()) put("note", txn.note)
                }
            )
        }
        root.put("transactions", txnsArr)

        val budgetsArr = JSONArray()
        data.allBudgets.forEach { b ->
            budgetsArr.put(
                JSONObject().apply {
                    put("id", b.id)
                    put("monthKey", b.monthKey)
                    put("category", b.category)
                    put("limitCents", b.limitCents)
                }
            )
        }
        root.put("budgets", budgetsArr)

        val goalsArr = JSONArray()
        data.allSavingsGoals.forEach { g ->
            goalsArr.put(
                JSONObject().apply {
                    put("id", g.id)
                    put("monthKey", g.monthKey)
                    put("targetCents", g.targetCents)
                    put("savedCents", g.savedCents)
                    if (!g.note.isNullOrBlank()) put("note", g.note)
                }
            )
        }
        root.put("savingsGoals", goalsArr)

        val loansArr = JSONArray()
        data.loans.forEach { l ->
            loansArr.put(
                JSONObject().apply {
                    put("id", l.id)
                    put("personName", l.personName)
                    put("direction", l.direction)
                    put("principalCents", l.principalCents)
                    put("paidCents", l.paidCents)
                    put("status", l.status)
                    if (l.dueDateMillis != null) put("dueDateMillis", l.dueDateMillis)
                    if (!l.note.isNullOrBlank()) put("note", l.note)
                }
            )
        }
        root.put("loans", loansArr)

        val recurringArr = JSONArray()
        data.recurringRules.forEach { r ->
            recurringArr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("amountCents", r.amountCents)
                    put("entryType", r.entryType)
                    put("category", r.category)
                    put("frequency", r.frequency)
                    put("nextDueMillis", r.nextDueMillis)
                    put("active", r.active)
                    if (!r.accountId.isNullOrBlank()) put("accountId", r.accountId)
                    if (!r.toAccountId.isNullOrBlank()) put("toAccountId", r.toAccountId)
                    if (!r.note.isNullOrBlank()) put("note", r.note)
                }
            )
        }
        root.put("recurring", recurringArr)

        return root.toString(2)
    }

    fun buildCsvBytes(
        expenses: List<Expense>,
        currency: LedgerCurrency,
        accountsById: Map<String, LedgerAccount> = emptyMap(),
        customCategoriesById: Map<String, CustomCategory> = emptyMap()
    ): ByteArray {
        val sorted = expenses.sortedByDescending { it.spentAtMillis }
        val sb = StringBuilder()
        sb.appendLine("Date,Month,Type,Title,Category,Account,Amount,Formatted Amount,Currency,Note")
        for (txn in sorted) {
            val date = FormatUtils.formatDateIso(txn.spentAtMillis)
            val month = txn.monthKey
            val type = txn.entryTypeEnum().label
            val title = escapeCsv(txn.title)
            val category = escapeCsv(txn.displayCategoryLabel(customCategoriesById))
            val accountName = formatAccountLabel(txn, accountsById)
            val plainAmount = FormatUtils.formatPlainDecimal(txn.amountCents)
            val formattedAmount = escapeCsv(FormatUtils.formatCents(txn.amountCents, currency))
            val currencyCode = currency.code
            val note = escapeCsv(txn.note.orEmpty())
            sb.appendLine("$date,$month,$type,$title,$category,${escapeCsv(accountName)},$plainAmount,$formattedAmount,$currencyCode,$note")
        }
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        val contentBytes = sb.toString().toByteArray(Charsets.UTF_8)
        return bom + contentBytes
    }

    private fun formatAccountLabel(
        txn: Expense,
        accountsById: Map<String, LedgerAccount>
    ): String {
        val src = txn.accountId?.let { accountsById[it]?.name }
        val dst = txn.toAccountId?.let { accountsById[it]?.name }
        return when {
            txn.entryTypeEnum() == TransactionType.TRANSFER && src != null && dst != null -> "$src -> $dst"
            src != null -> src
            else -> ""
        }
    }

    private fun escapeCsv(value: String): String {
        val normalized = value.replace("\r\n", " ").replace("\n", " ").replace("\r", " ")
        return if (normalized.contains(',') || normalized.contains('"')) {
            "\"${normalized.replace("\"", "\"\"")}\""
        } else {
            "\"$normalized\""
        }
    }

    fun writePdfToStream(
        outputStream: OutputStream,
        expenses: List<Expense>,
        accountsById: Map<String, LedgerAccount>,
        customCategoriesById: Map<String, CustomCategory> = emptyMap(),
        periodLabel: String,
        currency: LedgerCurrency,
        accountLabel: String?
    ) {
        val sorted = expenses.sortedByDescending { it.spentAtMillis }
        val totalExpenseCents = sorted
            .filter { it.entryTypeEnum() == TransactionType.EXPENSE }
            .sumOf { it.amountCents }
        val totalIncomeCents = sorted
            .filter { it.entryTypeEnum() == TransactionType.INCOME }
            .sumOf { it.amountCents }
        val netCashFlowCents = totalIncomeCents - totalExpenseCents
        val generatedDate = FormatUtils.formatDateShort(System.currentTimeMillis())

        val emerald = Color.rgb(13, 92, 70)
        val emeraldSoft = Color.rgb(232, 245, 240)
        val inkDark = Color.rgb(24, 30, 28)
        val inkMuted = Color.rgb(92, 102, 98)
        val incomeGreen = Color.rgb(22, 128, 72)
        val transferTeal = Color.rgb(18, 109, 130)
        val rowStripe = Color.rgb(247, 249, 248)
        val dividerColor = Color.rgb(220, 226, 223)

        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emerald }
        val softBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldSoft }
        val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = rowStripe }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dividerColor
            strokeWidth = 0.8f
        }

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 255, 255, 255)
            textSize = 10.5f
        }
        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDark
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val kpiLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = 9.5f
        }
        val kpiValuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emerald
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val tableHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDark
            textSize = 10f
        }
        val cellBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDark
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val incomeBoldPaint = TextPaint(cellBoldPaint).apply { color = incomeGreen }
        val transferBoldPaint = TextPaint(cellBoldPaint).apply { color = transferTeal }
        val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = 8.5f
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = 8.5f
        }

        val document = PdfDocument()
        try {
            var pageNumber = 1
            var page = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            var canvas = page.canvas

            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 92f, headerBgPaint)
            canvas.drawText("Ledgerly — Transaction Statement", MARGIN_X, 38f, brandPaint)
            canvas.drawText(
                "$periodLabel  •  Currency: ${currency.displayName} (${currency.code})",
                MARGIN_X,
                58f,
                headerSubPaint
            )
            val metaLine = buildString {
                append("Generated $generatedDate  •  ${sorted.size} entries")
                if (!accountLabel.isNullOrBlank()) {
                    append("  •  $accountLabel")
                }
            }
            canvas.drawText(metaLine, MARGIN_X, 74f, headerSubPaint)

            val contentWidth = PAGE_WIDTH - MARGIN_X * 2
            val boxGap = 10f
            val boxWidth = (contentWidth - boxGap * 2) / 3f
            val boxTop = 108f
            val boxHeight = 56f

            val netFormatted = if (netCashFlowCents >= 0L) {
                "+${FormatUtils.formatCents(netCashFlowCents, currency)}"
            } else {
                "-${FormatUtils.formatCents(-netCashFlowCents, currency)}"
            }
            val kpis = listOf(
                "Total Income" to FormatUtils.formatCents(totalIncomeCents, currency),
                "Total Spent" to FormatUtils.formatCents(totalExpenseCents, currency),
                "Net Cash Flow" to netFormatted
            )
            kpis.forEachIndexed { idx, (label, value) ->
                val left = MARGIN_X + idx * (boxWidth + boxGap)
                val rect = RectF(left, boxTop, left + boxWidth, boxTop + boxHeight)
                canvas.drawRoundRect(rect, 8f, 8f, softBoxPaint)
                canvas.drawText(label, left + 12f, boxTop + 20f, kpiLabelPaint)
                val fittedValue = TextUtils.ellipsize(
                    value,
                    kpiValuePaint,
                    boxWidth - 24f,
                    TextUtils.TruncateAt.END
                ).toString()
                canvas.drawText(fittedValue, left + 12f, boxTop + 42f, kpiValuePaint)
            }

            var cursorY = boxTop + boxHeight + 22f

            val byCategory = sorted
                .filter { it.entryTypeEnum() == TransactionType.EXPENSE }
                .groupBy { it.category }
                .mapValues { (_, list) -> list.sumOf { it.amountCents } }
                .entries
                .sortedByDescending { it.value }

            if (byCategory.isNotEmpty()) {
                canvas.drawText("Expense Category Summary", MARGIN_X, cursorY, sectionTitlePaint)
                cursorY += 14f
                val colWidth = (contentWidth - 16f) / 2f
                byCategory.chunked(2).forEach { pair ->
                    pair.forEachIndexed { colIdx, entry ->
                        val colX = MARGIN_X + colIdx * (colWidth + 16f)
                        val label = resolveCategoryShortLabel(
                            entry.key,
                            TransactionType.EXPENSE,
                            customCategoriesById
                        )
                        val amt = FormatUtils.formatCents(entry.value, currency)
                        canvas.drawText(label, colX, cursorY, cellPaint)
                        val amtWidth = cellBoldPaint.measureText(amt)
                        canvas.drawText(amt, colX + colWidth - amtWidth, cursorY, cellBoldPaint)
                    }
                    cursorY += 15f
                }
                cursorY += 8f
                canvas.drawLine(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY, dividerPaint)
                cursorY += 18f
            }

            fun drawTableHeader(y: Float): Float {
                canvas.drawText("Transactions", MARGIN_X, y, sectionTitlePaint)
                val headerY = y + 18f
                canvas.drawText("DATE", MARGIN_X, headerY, tableHeaderPaint)
                canvas.drawText("DESCRIPTION", MARGIN_X + 74f, headerY, tableHeaderPaint)
                canvas.drawText("CATEGORY", MARGIN_X + 324f, headerY, tableHeaderPaint)
                val amtHeader = "AMOUNT"
                val amtHeaderW = tableHeaderPaint.measureText(amtHeader)
                canvas.drawText(amtHeader, PAGE_WIDTH - MARGIN_X - amtHeaderW, headerY, tableHeaderPaint)
                val lineY = headerY + 6f
                canvas.drawLine(MARGIN_X, lineY, PAGE_WIDTH - MARGIN_X, lineY, dividerPaint)
                return lineY + 14f
            }

            cursorY = drawTableHeader(cursorY)

            if (sorted.isEmpty()) {
                canvas.drawText(
                    "No transactions recorded for this period.",
                    MARGIN_X,
                    cursorY + 6f,
                    notePaint
                )
            } else {
                sorted.forEachIndexed { index, txn ->
                    val acctLabel = formatAccountLabel(txn, accountsById)
                    val subDetails = listOfNotNull(
                        acctLabel.takeIf { it.isNotBlank() },
                        txn.note?.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    val hasSubLine = subDetails.isNotEmpty()
                    val rowHeight = if (hasSubLine) 32f else 22f

                    if (cursorY + rowHeight > PAGE_HEIGHT - MARGIN_BOTTOM) {
                        canvas.drawText(
                            "Ledgerly • Page $pageNumber",
                            MARGIN_X,
                            PAGE_HEIGHT - 18f,
                            footerPaint
                        )
                        document.finishPage(page)
                        pageNumber += 1
                        page = document.startPage(
                            PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                        )
                        canvas = page.canvas
                        cursorY = drawTableHeader(42f)
                    }

                    if (index % 2 == 1) {
                        canvas.drawRect(
                            MARGIN_X - 4f,
                            cursorY - 12f,
                            PAGE_WIDTH - MARGIN_X + 4f,
                            cursorY + rowHeight - 12f,
                            stripePaint
                        )
                    }

                    val dateStr = FormatUtils.formatDateIso(txn.spentAtMillis)
                    canvas.drawText(dateStr, MARGIN_X, cursorY, cellPaint)

                    val titleStr = TextUtils.ellipsize(
                        txn.title,
                        cellBoldPaint,
                        236f,
                        TextUtils.TruncateAt.END
                    ).toString()
                    canvas.drawText(titleStr, MARGIN_X + 74f, cursorY, cellBoldPaint)

                    val catStr = TextUtils.ellipsize(
                        txn.displayCategoryShortLabel(customCategoriesById),
                        cellPaint,
                        92f,
                        TextUtils.TruncateAt.END
                    ).toString()
                    canvas.drawText(catStr, MARGIN_X + 324f, cursorY, cellPaint)

                    val prefix = when (txn.entryTypeEnum()) {
                        TransactionType.INCOME -> "+"
                        TransactionType.EXPENSE -> "-"
                        TransactionType.TRANSFER -> "⇄ "
                    }
                    val amtPaint = when (txn.entryTypeEnum()) {
                        TransactionType.INCOME -> incomeBoldPaint
                        TransactionType.TRANSFER -> transferBoldPaint
                        TransactionType.EXPENSE -> cellBoldPaint
                    }
                    val amtStr = prefix + FormatUtils.formatCents(txn.amountCents, currency)
                    val amtWidth = amtPaint.measureText(amtStr)
                    canvas.drawText(amtStr, PAGE_WIDTH - MARGIN_X - amtWidth, cursorY, amtPaint)

                    if (hasSubLine) {
                        val noteStr = TextUtils.ellipsize(
                            subDetails,
                            notePaint,
                            236f,
                            TextUtils.TruncateAt.END
                        ).toString()
                        canvas.drawText(noteStr, MARGIN_X + 74f, cursorY + 12f, notePaint)
                    }

                    cursorY += rowHeight
                }
            }

            canvas.drawText(
                "Ledgerly • Page $pageNumber",
                MARGIN_X,
                PAGE_HEIGHT - 18f,
                footerPaint
            )
            document.finishPage(page)
            document.writeTo(outputStream)
            outputStream.flush()
        } finally {
            document.close()
        }
    }
}
