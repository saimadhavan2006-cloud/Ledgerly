package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.util.CalculatorEngine

@Composable
fun InlineCalculatorPad(
    initialAmountText: String,
    currencySymbol: String,
    onApplyAmount: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expression by remember(initialAmountText) {
        mutableStateOf(initialAmountText.trim())
    }
    val preview = remember(expression) {
        CalculatorEngine.evaluateToFormattedAmount(expression)
    }

    fun appendToken(token: String) {
        val operators = setOf("+", "−", "×", "÷")
        if (token in operators) {
            if (expression.isEmpty()) return
            val last = expression.last().toString()
            expression = if (last in operators || last == ".") {
                expression.dropLast(1) + token
            } else {
                expression + token
            }
        } else if (token == ".") {
            val currentSegment = expression.split('+', '−', '×', '÷').lastOrNull().orEmpty()
            if (!currentSegment.contains('.')) {
                expression += if (currentSegment.isEmpty()) "0." else "."
            }
        } else {
            expression += token
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("inline_calculator_pad"),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = expression.ifBlank { "0" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (preview != null) "= $currencySymbol$preview" else "Enter arithmetic expression",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (preview != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                TextButton(onClick = onClose) {
                    Text("Hide")
                }
            }

            val rows = listOf(
                listOf("7", "8", "9", "÷"),
                listOf("4", "5", "6", "×"),
                listOf("1", "2", "3", "−"),
                listOf("C", "0", ".", "+")
            )
            rows.forEach { rowKeys ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowKeys.forEach { key ->
                        val isOperator = key in setOf("÷", "×", "−", "+")
                        val isClear = key == "C"
                        if (isOperator) {
                            FilledTonalButton(
                                onClick = { appendToken(key) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("calc_key_$key")
                            ) {
                                Text(key, style = MaterialTheme.typography.titleMedium)
                            }
                        } else if (isClear) {
                            OutlinedButton(
                                onClick = { expression = "" },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("calc_key_clear")
                            ) {
                                Text(key, color = MaterialTheme.colorScheme.error)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { appendToken(key) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("calc_key_$key")
                            ) {
                                Text(key, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (expression.isNotEmpty()) {
                            expression = expression.dropLast(1)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("calc_key_backspace")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Backspace",
                        modifier = Modifier.size(18.dp)
                    )
                }
                FilledTonalButton(
                    onClick = {
                        preview?.let { expression = it }
                    },
                    enabled = preview != null,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("calc_key_equals")
                ) {
                    Text("=", style = MaterialTheme.typography.titleLarge)
                }
                Button(
                    onClick = {
                        val resolved = preview ?: expression.trim()
                        if (resolved.isNotBlank()) {
                            onApplyAmount(resolved)
                        }
                        onClose()
                    },
                    enabled = preview != null,
                    modifier = Modifier
                        .weight(2f)
                        .height(48.dp)
                        .testTag("calc_apply_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("  Use ${preview?.let { "$currencySymbol$it" } ?: ""}")
                }
            }
        }
    }
}
