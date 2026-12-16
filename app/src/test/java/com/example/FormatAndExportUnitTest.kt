package com.example

import com.example.data.model.AccountType
import com.example.data.model.CustomCategory
import com.example.data.model.CustomCategoryIcon
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.IncomeCategory
import com.example.data.model.LedgerAccount
import com.example.data.model.TransactionType
import com.example.data.preferences.LedgerCurrency
import com.example.data.preferences.PinHasher
import com.example.ui.LedgerDashboardData
import com.example.ui.util.CalculatorEngine
import com.example.ui.util.ExportFormat
import com.example.ui.util.FormatUtils
import com.example.ui.util.TransactionExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatAndExportUnitTest {

    @Test
    fun inrFormattingAndParsingWorkCorrectly() {
        val formatted = FormatUtils.formatCents(12500050L, LedgerCurrency.INR)
        assertTrue("Expected rupee symbol in $formatted", formatted.contains("₹"))
        assertTrue("Expected decimals in $formatted", formatted.contains(".50"))

        assertEquals("₹1.5L", FormatUtils.formatCentsCompact(15000000L, LedgerCurrency.INR))
        assertEquals("₹12.5k", FormatUtils.formatCentsCompact(1250000L, LedgerCurrency.INR))
        assertEquals(125050L, FormatUtils.parseAmountToCents("₹1,250.50"))
        assertEquals(50000L, FormatUtils.parseAmountToCents("INR 500"))
    }

    @Test
    fun csvExportIncludesTypeAccountBomCustomCategoriesAndEscapedRows() {
        val accounts = mapOf(
            "acc1" to LedgerAccount(
                id = "acc1",
                userId = "u1",
                name = "Main Bank",
                accountType = AccountType.BANK.name,
                initialBalanceCents = 100000L
            ),
            "acc2" to LedgerAccount(
                id = "acc2",
                userId = "u1",
                name = "Cash Wallet",
                accountType = AccountType.CASH.name,
                initialBalanceCents = 5000L
            )
        )
        val customCategories = mapOf(
            "custom_coffee" to CustomCategory(
                id = "custom_coffee",
                userId = "u1",
                name = "Artisan Coffee",
                entryType = TransactionType.EXPENSE.name,
                iconKey = CustomCategoryIcon.COFFEE.name,
                colorIndex = 0
            )
        )
        val expenses = listOf(
            Expense(
                id = "e1",
                userId = "u1",
                title = "Coffee, Bagel \"Special\"",
                amountCents = 45000L,
                entryType = TransactionType.EXPENSE.name,
                category = "custom_coffee",
                monthKey = "2026-12",
                spentAtMillis = 1765800000000L,
                accountId = "acc1",
                note = "Client meetup"
            ),
            Expense(
                id = "e2",
                userId = "u1",
                title = "Monthly Salary",
                amountCents = 500000L,
                entryType = TransactionType.INCOME.name,
                category = IncomeCategory.SALARY.name,
                monthKey = "2026-12",
                spentAtMillis = 1765800001000L,
                accountId = "acc1"
            ),
            Expense(
                id = "e3",
                userId = "u1",
                title = "ATM Withdrawal",
                amountCents = 20000L,
                entryType = TransactionType.TRANSFER.name,
                category = "TRANSFER",
                monthKey = "2026-12",
                spentAtMillis = 1765800002000L,
                accountId = "acc1",
                toAccountId = "acc2"
            )
        )
        val bytes = TransactionExporter.buildCsvBytes(expenses, LedgerCurrency.INR, accounts, customCategories)
        assertEquals(0xEF.toByte(), bytes[0])
        assertEquals(0xBB.toByte(), bytes[1])
        assertEquals(0xBF.toByte(), bytes[2])

        val csv = String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        assertTrue(csv.contains("Date,Month,Type,Title,Category,Account,Amount,Formatted Amount,Currency,Note"))
        assertTrue(csv.contains("\"Coffee, Bagel \"\"Special\"\"\""))
        assertTrue(csv.contains("\"Artisan Coffee\""))
        assertTrue(csv.contains("\"Main Bank\""))
        assertTrue(csv.contains("\"Main Bank -> Cash Wallet\""))
        assertTrue(csv.contains(",Income,"))
        assertTrue(csv.contains(",Transfer,"))
        assertTrue(csv.contains("450.00"))
        assertTrue(csv.contains(",INR,"))
        assertTrue(csv.contains("₹"))
    }

    @Test
    fun calculatorEngineEvaluatesOperatorPrecedenceAndHandlesEdgeCases() {
        assertEquals("14", CalculatorEngine.evaluateToFormattedAmount("2+3*4"))
        assertEquals("20", CalculatorEngine.evaluateToFormattedAmount("100÷5"))
        assertEquals("18.75", CalculatorEngine.evaluateToFormattedAmount("12.50+2.5×2.5"))
        assertEquals("45", CalculatorEngine.evaluateToFormattedAmount("50−5"))
        assertNull(CalculatorEngine.evaluate("10÷0"))
        assertNull(CalculatorEngine.evaluateToFormattedAmount("-5+2"))
    }

    @Test
    fun pinHasherUsesSaltAndVerifiesCorrectly() {
        val salt1 = PinHasher.generateSaltHex()
        val salt2 = PinHasher.generateSaltHex()
        assertNotEquals(salt1, salt2)

        val hash1 = PinHasher.hashPin("4829", salt1)
        val hash2 = PinHasher.hashPin("4829", salt2)
        assertNotEquals(hash1, hash2)
        assertTrue(PinHasher.verify("4829", salt1, hash1))
        assertFalse(PinHasher.verify("4828", salt1, hash1))
    }

    @Test
    fun cashFlowAndExportFileNamesWorkCorrectly() {
        val data = LedgerDashboardData(
            selectedMonthKey = "2026-12",
            monthTransactions = emptyList(),
            monthExpenses = emptyList(),
            allExpenses = emptyList(),
            totalMonthSpentCents = 120000L,
            totalMonthIncomeCents = 350000L,
            overallBudgetCents = 200000L,
            hasExplicitOverallBudget = true,
            categoryBreakdowns = emptyList(),
            incomeBreakdowns = emptyList(),
            dailyPoints = emptyList(),
            sixMonthTrend = emptyList(),
            yearlyCashFlow = emptyList(),
            monthBudgets = emptyMap(),
            allBudgets = emptyList(),
            currentSavingsGoal = null,
            allSavingsGoals = emptyList(),
            sixMonthSavingsTrend = emptyList(),
            loans = emptyList(),
            totalLentOutstandingCents = 0L,
            totalBorrowedOutstandingCents = 0L,
            accountBalances = emptyList(),
            accountsById = emptyMap(),
            totalAccountsBalanceCents = 0L,
            recurringRules = emptyList(),
            dueRecurringRules = emptyList(),
            currency = LedgerCurrency.USD
        )

        assertEquals(230000L, data.netCashFlowCents)
        assertEquals("ledgerly_transactions_2026-12.pdf", TransactionExporter.buildFileName("2026-12", ExportFormat.PDF))
        assertTrue(TransactionExporter.buildBackupFileName().endsWith(".json"))
    }
}
