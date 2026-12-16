package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.CategoryColors
import com.example.ui.theme.LentGreen
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val CATEGORY_OVERALL = "OVERALL"
const val CATEGORY_TRANSFER = "TRANSFER"

enum class TransactionType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income"),
    TRANSFER("Transfer");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class ExpenseCategory(
    val label: String,
    val shortLabel: String,
    val colorIndex: Int
) {
    FOOD("Food & Dining", "Dining", 0),
    GROCERIES("Groceries", "Groceries", 1),
    HOUSING("Housing & Bills", "Housing", 2),
    TRANSPORT("Transport", "Transit", 3),
    SHOPPING("Shopping", "Shopping", 4),
    HEALTH("Health & Wellness", "Health", 5),
    ENTERTAINMENT("Entertainment", "Fun", 6),
    OTHER("Other", "Other", 7);

    val chartColor: Color
        get() = CategoryColors[colorIndex % CategoryColors.size]

    val icon: ImageVector
        get() = when (this) {
            FOOD -> Icons.Rounded.Restaurant
            GROCERIES -> Icons.Rounded.LocalGroceryStore
            HOUSING -> Icons.Rounded.Home
            TRANSPORT -> Icons.Rounded.DirectionsCar
            SHOPPING -> Icons.Rounded.ShoppingBag
            HEALTH -> Icons.Rounded.Favorite
            ENTERTAINMENT -> Icons.Rounded.Movie
            OTHER -> Icons.Rounded.Category
        }

    companion object {
        fun fromRaw(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class IncomeCategory(
    val label: String,
    val shortLabel: String,
    val colorIndex: Int
) {
    SALARY("Salary & Payroll", "Salary", 1),
    FREELANCE("Freelance", "Freelance", 3),
    BUSINESS("Business", "Business", 0),
    INVESTMENT("Investments", "Invest", 6),
    GIFT("Gifts & Bonus", "Bonus", 2),
    REFUND("Refunds", "Refund", 4),
    OTHER_INCOME("Other Income", "Other", 7);

    val chartColor: Color
        get() = if (this == SALARY) LentGreen else CategoryColors[colorIndex % CategoryColors.size]

    val icon: ImageVector
        get() = when (this) {
            SALARY -> Icons.Rounded.Work
            FREELANCE -> Icons.Rounded.LaptopMac
            BUSINESS -> Icons.Rounded.Storefront
            INVESTMENT -> Icons.AutoMirrored.Rounded.TrendingUp
            GIFT -> Icons.Rounded.CardGiftcard
            REFUND -> Icons.Rounded.Replay
            OTHER_INCOME -> Icons.Rounded.AccountBalanceWallet
        }

    companion object {
        fun fromRaw(raw: String?): IncomeCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER_INCOME
    }
}

enum class AccountType(val label: String) {
    BANK("Bank Account"),
    CASH("Cash Wallet"),
    CARD("Card"),
    WALLET("UPI / Wallet"),
    SAVINGS("Savings");

    val icon: ImageVector
        get() = when (this) {
            BANK -> Icons.Rounded.AccountBalance
            CASH -> Icons.Rounded.Payments
            CARD -> Icons.Rounded.CreditCard
            WALLET -> Icons.Rounded.AccountBalanceWallet
            SAVINGS -> Icons.Rounded.Savings
        }

    companion object {
        fun fromRaw(raw: String?): AccountType =
            entries.firstOrNull { it.name == raw } ?: BANK
    }
}

enum class RecurringFrequency(val label: String, val shortLabel: String) {
    WEEKLY("Weekly", "Weekly"),
    MONTHLY("Monthly", "Monthly"),
    YEARLY("Yearly", "Yearly");

    companion object {
        fun fromRaw(raw: String?): RecurringFrequency =
            entries.firstOrNull { it.name == raw } ?: MONTHLY
    }
}

enum class LoanDirection(val label: String, val badgeLabel: String) {
    LENT("Money Lent", "Owed to you"),
    BORROWED("Money Borrowed", "You owe");

    companion object {
        fun fromRaw(raw: String?): LoanDirection =
            entries.firstOrNull { it.name == raw } ?: LENT
    }
}

enum class LoanStatus(val label: String) {
    ACTIVE("Active"),
    SETTLED("Settled");

    companion object {
        fun fromRaw(raw: String?): LoanStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromRaw(raw: String?): AppThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class CustomCategoryIcon(val label: String, val icon: ImageVector) {
    COFFEE("Coffee", Icons.Rounded.LocalCafe),
    PETROL("Fuel", Icons.Rounded.LocalGasStation),
    PETS("Pets", Icons.Rounded.Pets),
    SCHOOL("Education", Icons.Rounded.School),
    FLIGHT("Travel", Icons.Rounded.Flight),
    FITNESS("Fitness", Icons.Rounded.FitnessCenter),
    SUBSCRIPTIONS("Subscriptions", Icons.Rounded.Subscriptions),
    ELECTRONICS("Gadgets", Icons.Rounded.Devices),
    KIDS("Family", Icons.Rounded.ChildCare),
    REPAIR("Repairs", Icons.Rounded.Build),
    SAVINGS("Savings", Icons.Rounded.Savings),
    MUSIC("Music", Icons.Rounded.MusicNote),
    GIFT("Rewards", Icons.Rounded.CardGiftcard),
    STAR("Priority", Icons.Rounded.Star);

    companion object {
        fun fromRaw(raw: String?): CustomCategoryIcon =
            entries.firstOrNull { it.name == raw } ?: STAR
    }
}

@Keep
@IgnoreExtraProperties
data class CustomCategory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val entryType: String = TransactionType.EXPENSE.name,
    val iconKey: String = CustomCategoryIcon.STAR.name,
    val colorIndex: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun entryTypeEnum(): TransactionType = TransactionType.fromRaw(entryType)
    fun iconEnum(): CustomCategoryIcon = CustomCategoryIcon.fromRaw(iconKey)
    val chartColor: Color
        get() = CategoryColors[colorIndex.coerceAtLeast(0) % CategoryColors.size]
}

fun resolveCategoryLabel(
    categoryKey: String,
    entryType: TransactionType,
    customCategoriesById: Map<String, CustomCategory> = emptyMap()
): String {
    if (entryType == TransactionType.TRANSFER) return "Account Transfer"
    val custom = customCategoriesById[categoryKey]
    if (custom != null) return custom.name
    return when (entryType) {
        TransactionType.EXPENSE -> ExpenseCategory.fromRaw(categoryKey).label
        TransactionType.INCOME -> IncomeCategory.fromRaw(categoryKey).label
        TransactionType.TRANSFER -> "Account Transfer"
    }
}

fun resolveCategoryShortLabel(
    categoryKey: String,
    entryType: TransactionType,
    customCategoriesById: Map<String, CustomCategory> = emptyMap()
): String {
    if (entryType == TransactionType.TRANSFER) return "Transfer"
    val custom = customCategoriesById[categoryKey]
    if (custom != null) return custom.name
    return when (entryType) {
        TransactionType.EXPENSE -> ExpenseCategory.fromRaw(categoryKey).shortLabel
        TransactionType.INCOME -> IncomeCategory.fromRaw(categoryKey).shortLabel
        TransactionType.TRANSFER -> "Transfer"
    }
}

fun resolveCategoryIcon(
    categoryKey: String,
    entryType: TransactionType,
    customCategoriesById: Map<String, CustomCategory> = emptyMap()
): ImageVector {
    if (entryType == TransactionType.TRANSFER) return Icons.Rounded.SwapHoriz
    val custom = customCategoriesById[categoryKey]
    if (custom != null) return custom.iconEnum().icon
    return when (entryType) {
        TransactionType.EXPENSE -> ExpenseCategory.fromRaw(categoryKey).icon
        TransactionType.INCOME -> IncomeCategory.fromRaw(categoryKey).icon
        TransactionType.TRANSFER -> Icons.Rounded.SwapHoriz
    }
}

fun resolveCategoryColor(
    categoryKey: String,
    entryType: TransactionType,
    customCategoriesById: Map<String, CustomCategory> = emptyMap()
): Color {
    if (entryType == TransactionType.TRANSFER) return CategoryColors[3]
    val custom = customCategoriesById[categoryKey]
    if (custom != null) return custom.chartColor
    return when (entryType) {
        TransactionType.EXPENSE -> ExpenseCategory.fromRaw(categoryKey).chartColor
        TransactionType.INCOME -> IncomeCategory.fromRaw(categoryKey).chartColor
        TransactionType.TRANSFER -> CategoryColors[3]
    }
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amountCents: Long = 0L,
    val entryType: String = TransactionType.EXPENSE.name,
    val category: String = ExpenseCategory.OTHER.name,
    val monthKey: String = "",
    val spentAtMillis: Long = 0L,
    val accountId: String? = null,
    val toAccountId: String? = null,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun entryTypeEnum(): TransactionType = TransactionType.fromRaw(entryType)

    fun categoryEnum(): ExpenseCategory = ExpenseCategory.fromRaw(category)

    fun incomeCategoryEnum(): IncomeCategory = IncomeCategory.fromRaw(category)

    fun displayCategoryLabel(
        customCategoriesById: Map<String, CustomCategory> = emptyMap()
    ): String = resolveCategoryLabel(category, entryTypeEnum(), customCategoriesById)

    fun displayCategoryShortLabel(
        customCategoriesById: Map<String, CustomCategory> = emptyMap()
    ): String = resolveCategoryShortLabel(category, entryTypeEnum(), customCategoriesById)

    fun displayCategoryIcon(
        customCategoriesById: Map<String, CustomCategory> = emptyMap()
    ): ImageVector = resolveCategoryIcon(category, entryTypeEnum(), customCategoriesById)

    fun displayCategoryColor(
        customCategoriesById: Map<String, CustomCategory> = emptyMap()
    ): Color = resolveCategoryColor(category, entryTypeEnum(), customCategoriesById)
}

@Keep
@IgnoreExtraProperties
data class Budget(
    @DocumentId val id: String = "",
    val userId: String = "",
    val monthKey: String = "",
    val category: String = CATEGORY_OVERALL,
    val limitCents: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LoanRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val personName: String = "",
    val direction: String = LoanDirection.LENT.name,
    val principalCents: Long = 0L,
    val paidCents: Long = 0L,
    val status: String = LoanStatus.ACTIVE.name,
    val dueDateMillis: Long? = null,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun directionEnum(): LoanDirection = LoanDirection.fromRaw(direction)
    fun statusEnum(): LoanStatus = LoanStatus.fromRaw(status)
    val remainingCents: Long
        get() = (principalCents - paidCents).coerceAtLeast(0L)
}

@Keep
@IgnoreExtraProperties
data class SavingsGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val monthKey: String = "",
    val targetCents: Long = 0L,
    val savedCents: Long = 0L,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val remainingToGoalCents: Long
        get() = (targetCents - savedCents).coerceAtLeast(0L)

    val progressFraction: Float
        get() = if (targetCents > 0L) (savedCents.toFloat() / targetCents.toFloat()).coerceAtLeast(0f) else 0f
}

@Keep
@IgnoreExtraProperties
data class LedgerAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val accountType: String = AccountType.BANK.name,
    val initialBalanceCents: Long = 0L,
    val colorIndex: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun accountTypeEnum(): AccountType = AccountType.fromRaw(accountType)
    val accentColor: Color
        get() = CategoryColors[colorIndex.coerceAtLeast(0) % CategoryColors.size]
}

@Keep
@IgnoreExtraProperties
data class RecurringTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amountCents: Long = 0L,
    val entryType: String = TransactionType.EXPENSE.name,
    val category: String = ExpenseCategory.OTHER.name,
    val frequency: String = RecurringFrequency.MONTHLY.name,
    val nextDueMillis: Long = 0L,
    val accountId: String? = null,
    val toAccountId: String? = null,
    val note: String? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun entryTypeEnum(): TransactionType = TransactionType.fromRaw(entryType)
    fun frequencyEnum(): RecurringFrequency = RecurringFrequency.fromRaw(frequency)
    fun displayCategoryLabel(
        customCategoriesById: Map<String, CustomCategory> = emptyMap()
    ): String = resolveCategoryShortLabel(category, entryTypeEnum(), customCategoriesById)

    fun displayCategoryIcon(
        customCategoriesById: Map<String, CustomCategory> = emptyMap()
    ): ImageVector = resolveCategoryIcon(category, entryTypeEnum(), customCategoriesById)

    fun displayCategoryColor(
        customCategoriesById: Map<String, CustomCategory> = emptyMap()
    ): Color = resolveCategoryColor(category, entryTypeEnum(), customCategoriesById)
}
