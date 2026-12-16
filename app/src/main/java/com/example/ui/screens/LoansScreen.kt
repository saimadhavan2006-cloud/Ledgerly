package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.LoanDirection
import com.example.data.model.LoanRecord
import com.example.data.model.LoanStatus
import com.example.ui.LedgerDashboardData
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.BorrowedCoral
import com.example.ui.theme.LentGreen
import com.example.ui.util.FormatUtils

private enum class LoanFilter(val label: String) {
    ALL("All Active"),
    LENT("Lent"),
    BORROWED("Borrowed"),
    SETTLED("Settled")
}

@Composable
fun LoansScreen(
    data: LedgerDashboardData,
    onAddLoan: () -> Unit,
    onEditLoan: (LoanRecord) -> Unit,
    onRecordPayment: (LoanRecord) -> Unit,
    onMarkSettled: (LoanRecord) -> Unit,
    onDeleteLoan: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(LoanFilter.ALL) }

    val filteredLoans = remember(data.loans, selectedFilter) {
        when (selectedFilter) {
            LoanFilter.ALL -> data.loans.filter { it.statusEnum() == LoanStatus.ACTIVE }
            LoanFilter.LENT -> data.loans.filter {
                it.statusEnum() == LoanStatus.ACTIVE && it.directionEnum() == LoanDirection.LENT
            }
            LoanFilter.BORROWED -> data.loans.filter {
                it.statusEnum() == LoanStatus.ACTIVE && it.directionEnum() == LoanDirection.BORROWED
            }
            LoanFilter.SETTLED -> data.loans.filter { it.statusEnum() == LoanStatus.SETTLED }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Net Position Banner
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Net Lent / Borrowed Position",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val net = data.netLoanBalanceCents
                            Text(
                                text = when {
                                    net > 0L -> "+${FormatUtils.formatCents(net)}"
                                    net < 0L -> "-${FormatUtils.formatCents(-net)}"
                                    else -> FormatUtils.formatCents(0L)
                                },
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    net > 0L -> LentGreen
                                    net < 0L -> BorrowedCoral
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = LentGreen.copy(alpha = 0.12f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Owed to You",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LentGreen
                                )
                                Text(
                                    text = FormatUtils.formatCents(data.totalLentOutstandingCents),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = LentGreen
                                )
                            }
                        }
                        Surface(
                            color = BorrowedCoral.copy(alpha = 0.12f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "You Owe",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BorrowedCoral
                                )
                                Text(
                                    text = FormatUtils.formatCents(data.totalBorrowedOutstandingCents),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = BorrowedCoral
                                )
                            }
                        }
                    }
                }
            }
        }

        // Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LoanFilter.entries) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label) }
                    )
                }
            }
        }

        if (filteredLoans.isEmpty()) {
            item {
                EmptyStateCard(
                    title = when (selectedFilter) {
                        LoanFilter.SETTLED -> "No settled records yet"
                        LoanFilter.LENT -> "No active lent money"
                        LoanFilter.BORROWED -> "No active borrowed money"
                        LoanFilter.ALL -> "No active lent or borrowed records"
                    },
                    subtitle = "Keep track of IOUs, split bills, and partial repayments in one place.",
                    actionLabel = "Add Record",
                    onActionClick = onAddLoan
                )
            }
        } else {
            items(
                items = filteredLoans,
                key = { it.id }
            ) { loan ->
                LoanRecordCard(
                    loan = loan,
                    onEdit = { onEditLoan(loan) },
                    onRecordPayment = { onRecordPayment(loan) },
                    onMarkSettled = { onMarkSettled(loan) },
                    onDelete = { onDeleteLoan(loan.id) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun LoanRecordCard(
    loan: LoanRecord,
    onEdit: () -> Unit,
    onRecordPayment: () -> Unit,
    onMarkSettled: () -> Unit,
    onDelete: () -> Unit
) {
    val direction = loan.directionEnum()
    val status = loan.statusEnum()
    val isLent = direction == LoanDirection.LENT
    val isSettled = status == LoanStatus.SETTLED
    val accentColor = if (isLent) LentGreen else BorrowedCoral
    val progress = if (loan.principalCents > 0L) {
        (loan.paidCents.toFloat() / loan.principalCents.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSettled) {
                            Icons.Rounded.CheckCircle
                        } else if (isLent) {
                            Icons.Rounded.ArrowUpward
                        } else {
                            Icons.Rounded.ArrowDownward
                        },
                        contentDescription = direction.label,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = loan.personName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = direction.badgeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (loan.dueDateMillis != null) {
                            Text(
                                text = "• Due ${FormatUtils.formatDateChip(loan.dueDateMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (isSettled) {
                            FormatUtils.formatCents(loan.principalCents)
                        } else {
                            FormatUtils.formatCents(loan.remainingCents)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isSettled) MaterialTheme.colorScheme.onSurfaceVariant else accentColor
                    )
                    Text(
                        text = if (isSettled) {
                            "Settled"
                        } else {
                            "of ${FormatUtils.formatCents(loan.principalCents)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!loan.note.isNullOrBlank()) {
                Text(
                    text = loan.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (loan.paidCents > 0L && !isSettled) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = accentColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round
                    )
                    Text(
                        text = "Repaid ${FormatUtils.formatCents(loan.paidCents)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isSettled) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Button(
                            onClick = onRecordPayment,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Payments,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pay", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onMarkSettled,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("Settle", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit record",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete record",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "Settled in full",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete settled record",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
