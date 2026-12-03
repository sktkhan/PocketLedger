package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.CurrencyCatalog
import com.example.data.local.TransactionType
import com.example.ui.components.CategoryAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.ChartColors
import com.example.ui.theme.FinanceColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.BudgetStatus
import com.example.ui.viewmodel.BudgetsUiState
import com.example.ui.viewmodel.CategoryBudgetItem
import kotlin.math.abs

@Composable
fun BudgetsScreen(
    uiState: BudgetsUiState,
    currencyCode: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSetCategoryBudget: (category: String, limitAmount: Double) -> Unit,
    onAddCustomExpenseCategory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingBudgetItem by remember { mutableStateOf<CategoryBudgetItem?>(null) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }

    val spendingSlices = remember(uiState.categoryItems) {
        uiState.categoryItems.filter { it.spentAmount > 0.0 }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("budgets_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Budgets & Analytics",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Monthly Spending Breakdown",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = { showAddCategoryDialog = true },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("budget_add_category_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Category")
                }
            }
        }

        // Month Selector
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPreviousMonth,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("budget_prev_month")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Previous Month"
                        )
                    }
                    Text(
                        text = uiState.monthLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("budget_month_label")
                    )
                    IconButton(
                        onClick = onNextMonth,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("budget_next_month")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Next Month"
                        )
                    }
                }
            }
        }

        // Donut Chart Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
            ) {
                if (spendingSlices.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.PieChart,
                        title = "No expenses in ${uiState.monthLabel}",
                        subtitle = "Log expenses or switch months to inspect spending distribution and budget progress."
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(144.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                ExpenseDonutChart(
                                    items = spendingSlices,
                                    totalExpense = uiState.totalMonthExpense,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "Spent",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = CurrencyCatalog.format(uiState.totalMonthExpense, currencyCode),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                spendingSlices.take(5).forEachIndexed { idx, slice ->
                                    val sharePct = if (uiState.totalMonthExpense > 0) {
                                        ((slice.spentAmount / uiState.totalMonthExpense) * 100).toInt()
                                    } else 0
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(ChartColors[idx % ChartColors.size])
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = slice.category,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "$sharePct%",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (uiState.totalMonthBudget > 0.0) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Total Monthly Budget",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = CurrencyCatalog.format(uiState.totalMonthBudget, currencyCode),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Category Budgets (Tap to Set Limit)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        itemsIndexed(
            items = uiState.categoryItems,
            key = { _, item -> item.category }
        ) { index, item ->
            CategoryBudgetCard(
                item = item,
                accentColor = ChartColors[index % ChartColors.size],
                currencyCode = currencyCode,
                onEditLimit = { editingBudgetItem = item }
            )
        }
    }

    editingBudgetItem?.let { item ->
        SetBudgetLimitDialog(
            category = item.category,
            currentLimit = item.limitAmount,
            currencyCode = currencyCode,
            onSave = { newLimit ->
                onSetCategoryBudget(item.category, newLimit)
                editingBudgetItem = null
            },
            onDismiss = { editingBudgetItem = null }
        )
    }

    if (showAddCategoryDialog) {
        var catName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCategoryDialog = false },
            title = { Text("Add Expense Category") },
            text = {
                OutlinedTextField(
                    value = catName,
                    onValueChange = { catName = it },
                    label = { Text("Category Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = catName.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddCustomExpenseCategory(trimmed)
                        }
                        showAddCategoryDialog = false
                    }
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddCategoryDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ExpenseDonutChart(
    items: List<CategoryBudgetItem>,
    totalExpense: Double,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.padding(8.dp)) {
        val strokeWidth = 22.dp.toPx()
        var startAngle = -90f
        if (totalExpense <= 0.0) return@Canvas
        items.forEachIndexed { index, item ->
            val sweep = ((item.spentAmount / totalExpense) * 360.0).toFloat()
            if (sweep > 0.5f) {
                drawArc(
                    color = ChartColors[index % ChartColors.size],
                    startAngle = startAngle,
                    sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                )
                startAngle += sweep
            }
        }
    }
}

@Composable
private fun CategoryBudgetCard(
    item: CategoryBudgetItem,
    accentColor: Color,
    currencyCode: String,
    onEditLimit: () -> Unit
) {
    val statusColor = when (item.status) {
        BudgetStatus.EXCEEDED -> FinanceColors.expense
        BudgetStatus.APPROACHING -> FinanceColors.warning
        BudgetStatus.ON_TRACK -> FinanceColors.income
        BudgetStatus.NO_LIMIT -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val progressFraction by animateFloatAsState(
        targetValue = item.percentageUsed.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 350),
        label = "budget_progress"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEditLimit)
            .testTag("budget_card_${item.category}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryAvatar(
                    category = item.category,
                    containerColor = accentColor.copy(alpha = 0.14f),
                    contentColor = accentColor
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.category,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    val subtitle = if (item.limitAmount != null) {
                        "${CurrencyCatalog.format(item.spentAmount, currencyCode)} of ${CurrencyCatalog.format(item.limitAmount, currencyCode)}"
                    } else {
                        "Spent: ${CurrencyCatalog.format(item.spentAmount, currencyCode)} • No limit set"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = onEditLimit, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit budget for ${item.category}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (item.limitAmount != null) {
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val pctInt = (item.percentageUsed * 100).toInt()
                    val statusBadge = when (item.status) {
                        BudgetStatus.EXCEEDED -> "$pctInt% • Over budget!"
                        BudgetStatus.APPROACHING -> "$pctInt% • Approaching limit"
                        BudgetStatus.ON_TRACK -> "$pctInt% used"
                        BudgetStatus.NO_LIMIT -> ""
                    }
                    Text(
                        text = statusBadge,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor
                    )

                    val rem = item.remainingAmount ?: 0.0
                    val remLabel = if (rem >= 0) {
                        "${CurrencyCatalog.format(rem, currencyCode)} left"
                    } else {
                        "${CurrencyCatalog.format(abs(rem), currencyCode)} over"
                    }
                    Text(
                        text = remLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = statusColor
                    )
                }
            }
        }
    }
}

@Composable
private fun SetBudgetLimitDialog(
    category: String,
    currentLimit: Double?,
    currencyCode: String,
    onSave: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    var limitText by remember {
        mutableStateOf(
            currentLimit?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: ""
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$category Monthly Budget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Set a monthly spending limit in $currencyCode, or leave 0 to remove the limit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { input ->
                        val cleaned = input.filter { it.isDigit() || it == '.' }
                        if (cleaned.count { it == '.' } <= 1) {
                            limitText = cleaned
                            errorMsg = null
                        }
                    },
                    label = { Text("Monthly Limit ($currencyCode)") },
                    isError = errorMsg != null,
                    supportingText = errorMsg?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_limit_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val value = if (limitText.isBlank()) 0.0 else limitText.toDoubleOrNull()
                    if (value == null || value < 0.0) {
                        errorMsg = "Enter a valid non-negative number"
                        return@TextButton
                    }
                    onSave(value)
                },
                modifier = Modifier.testTag("budget_limit_save")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (currentLimit != null) {
                    TextButton(onClick = { onSave(0.0) }) {
                        Text("Clear", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
