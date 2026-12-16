package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomCategory
import com.example.data.model.Expense
import com.example.data.model.LedgerAccount
import com.example.data.model.TransactionType
import com.example.data.preferences.LedgerCurrency
import com.example.ui.LedgerDashboardData
import com.example.ui.util.ExportFormat
import com.example.ui.util.FormatUtils
import com.example.ui.util.TransactionExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PendingExportRequest(
    val format: ExportFormat,
    val expenses: List<Expense>,
    val accountsById: Map<String, LedgerAccount>,
    val customCategoriesById: Map<String, CustomCategory>,
    val periodLabel: String,
    val currency: LedgerCurrency,
    val accountLabel: String?
)

@Stable
class TransactionExportActions(
    val isExporting: Boolean,
    val saveToDevice: (
        format: ExportFormat,
        expenses: List<Expense>,
        accountsById: Map<String, LedgerAccount>,
        customCategoriesById: Map<String, CustomCategory>,
        periodLabel: String,
        scopeTag: String,
        currency: LedgerCurrency,
        accountLabel: String?
    ) -> Unit,
    val shareReport: (
        format: ExportFormat,
        expenses: List<Expense>,
        accountsById: Map<String, LedgerAccount>,
        customCategoriesById: Map<String, CustomCategory>,
        periodLabel: String,
        scopeTag: String,
        currency: LedgerCurrency,
        accountLabel: String?
    ) -> Unit
)

@Stable
class BackupActions(
    val isBusy: Boolean,
    val exportBackupJson: (LedgerDashboardData) -> Unit,
    val importBackupJson: () -> Unit
)

@Composable
fun rememberTransactionExportActions(
    onFeedback: (String) -> Unit
): TransactionExportActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isExporting by remember { mutableStateOf(false) }
    var pendingSave by remember { mutableStateOf<PendingExportRequest?>(null) }

    fun handleUriResult(uri: android.net.Uri?, expectedFormat: ExportFormat) {
        val request = pendingSave
        pendingSave = null
        if (uri == null || request == null) return
        scope.launch {
            isExporting = true
            try {
                withContext(Dispatchers.IO) {
                    TransactionExporter.writeExportToUri(
                        context = context,
                        uri = uri,
                        format = expectedFormat,
                        expenses = request.expenses,
                        accountsById = request.accountsById,
                        customCategoriesById = request.customCategoriesById,
                        periodLabel = request.periodLabel,
                        currency = request.currency,
                        accountLabel = request.accountLabel
                    )
                }
                onFeedback("Exported ${request.expenses.size} transactions to ${expectedFormat.extension.uppercase()}")
            } catch (e: Exception) {
                onFeedback(e.localizedMessage ?: "Could not save ${expectedFormat.extension.uppercase()} file")
            } finally {
                isExporting = false
            }
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        handleUriResult(uri, ExportFormat.CSV)
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        handleUriResult(uri, ExportFormat.PDF)
    }

    return remember(isExporting) {
        TransactionExportActions(
            isExporting = isExporting,
            saveToDevice = { format, expenses, accountsById, customCategoriesById, periodLabel, scopeTag, currency, accountLabel ->
                if (expenses.isEmpty()) {
                    onFeedback("No transactions to export")
                } else {
                    pendingSave = PendingExportRequest(
                        format = format,
                        expenses = expenses,
                        accountsById = accountsById,
                        customCategoriesById = customCategoriesById,
                        periodLabel = periodLabel,
                        currency = currency,
                        accountLabel = accountLabel
                    )
                    val fileName = TransactionExporter.buildFileName(scopeTag, format)
                    when (format) {
                        ExportFormat.CSV -> csvLauncher.launch(fileName)
                        ExportFormat.PDF -> pdfLauncher.launch(fileName)
                    }
                }
            },
            shareReport = { format, expenses, accountsById, customCategoriesById, periodLabel, scopeTag, currency, accountLabel ->
                if (expenses.isEmpty()) {
                    onFeedback("No transactions to export")
                } else {
                    scope.launch {
                        isExporting = true
                        try {
                            val fileName = TransactionExporter.buildFileName(scopeTag, format)
                            val uri = withContext(Dispatchers.IO) {
                                TransactionExporter.createShareableExportUri(
                                    context = context,
                                    fileName = fileName,
                                    format = format,
                                    expenses = expenses,
                                    accountsById = accountsById,
                                    customCategoriesById = customCategoriesById,
                                    periodLabel = periodLabel,
                                    currency = currency,
                                    accountLabel = accountLabel
                                )
                            }
                            TransactionExporter.launchShareIntent(
                                context = context,
                                uri = uri,
                                format = format,
                                periodLabel = periodLabel
                            )
                        } catch (e: Exception) {
                            onFeedback(e.localizedMessage ?: "Could not prepare ${format.extension.uppercase()} to share")
                        } finally {
                            isExporting = false
                        }
                    }
                }
            }
        )
    }
}

@Composable
fun rememberBackupActions(
    onRestoreJson: (String) -> Unit,
    onFeedback: (String) -> Unit
): BackupActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isBusy by remember { mutableStateOf(false) }
    var pendingJson by remember { mutableStateOf<String?>(null) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingJson
        pendingJson = null
        if (uri == null || json == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            try {
                withContext(Dispatchers.IO) {
                    TransactionExporter.writeTextBackupToUri(context, uri, json)
                }
                onFeedback("Full JSON backup saved")
            } catch (e: Exception) {
                onFeedback(e.localizedMessage ?: "Could not write backup file")
            } finally {
                isBusy = false
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            try {
                val jsonText = withContext(Dispatchers.IO) {
                    TransactionExporter.readTextBackupFromUri(context, uri)
                }
                onRestoreJson(jsonText)
            } catch (e: Exception) {
                onFeedback(e.localizedMessage ?: "Could not read backup file")
            } finally {
                isBusy = false
            }
        }
    }

    return remember(isBusy) {
        BackupActions(
            isBusy = isBusy,
            exportBackupJson = { data ->
                pendingJson = TransactionExporter.buildFullBackupJson(data)
                createBackupLauncher.launch(TransactionExporter.buildBackupFileName())
            },
            importBackupJson = {
                openBackupLauncher.launch(arrayOf("application/json", "text/plain"))
            }
        )
    }
}

@Composable
fun ExportTransactionsDialog(
    viewExpenses: List<Expense>,
    viewLabel: String,
    viewScopeTag: String,
    allExpenses: List<Expense>,
    currency: LedgerCurrency,
    isExporting: Boolean,
    onSave: (ExportFormat, List<Expense>, String, String) -> Unit,
    onShare: (ExportFormat, List<Expense>, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var useAllTransactions by remember { mutableStateOf(viewExpenses.isEmpty() && allExpenses.isNotEmpty()) }
    val activeList = if (useAllTransactions) allExpenses else viewExpenses
    val activeLabel = if (useAllTransactions) "All Transactions" else viewLabel
    val activeTag = if (useAllTransactions) "all" else viewScopeTag
    val spentCents = activeList
        .filter { it.entryTypeEnum() == TransactionType.EXPENSE }
        .sumOf { it.amountCents }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Export Transactions",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !useAllTransactions,
                        onClick = { useAllTransactions = false },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text("Current View")
                    }
                    SegmentedButton(
                        selected = useAllTransactions,
                        onClick = { useAllTransactions = true },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text("All (${allExpenses.size})")
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = activeLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${activeList.size} transaction${if (activeList.size == 1) "" else "s"} • Spent ${FormatUtils.formatCents(spentCents, currency)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                onSave(ExportFormat.PDF, activeList, activeLabel, activeTag)
                            },
                            enabled = !isExporting && activeList.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dialog_save_pdf_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save PDF")
                        }
                        FilledTonalButton(
                            onClick = {
                                onShare(ExportFormat.PDF, activeList, activeLabel, activeTag)
                            },
                            enabled = !isExporting && activeList.isNotEmpty(),
                            modifier = Modifier.testTag("dialog_share_pdf_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share PDF",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                onSave(ExportFormat.CSV, activeList, activeLabel, activeTag)
                            },
                            enabled = !isExporting && activeList.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dialog_save_csv_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TableChart,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save CSV")
                        }
                        FilledTonalButton(
                            onClick = {
                                onShare(ExportFormat.CSV, activeList, activeLabel, activeTag)
                            },
                            enabled = !isExporting && activeList.isNotEmpty(),
                            modifier = Modifier.testTag("dialog_share_csv_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share CSV",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
