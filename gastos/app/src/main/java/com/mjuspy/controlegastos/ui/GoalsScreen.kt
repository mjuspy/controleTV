package com.mjuspy.controlegastos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mjuspy.controlegastos.data.Categories
import com.mjuspy.controlegastos.data.Category
import com.mjuspy.controlegastos.data.Entry
import com.mjuspy.controlegastos.data.Kind

@Composable
fun GoalsScreen(
    monthEntries: List<Entry>,
    budgets: Map<String, Long>,
    onEdit: (Category) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spentByCategory = monthEntries
        .filter { it.kind == Kind.Expense }
        .groupBy { it.categoryId }
        .mapValues { (_, list) -> list.sumOf { it.cents } }

    val budgeted = Categories.expense.filter { (budgets[it.id] ?: 0L) > 0L }
    val totalBudget = budgeted.sumOf { budgets[it.id] ?: 0L }
    val totalSpent = budgeted.sumOf { spentByCategory[it.id] ?: 0L }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            SectionCard(title = "Metas do mês") {
                if (budgeted.isEmpty()) {
                    Text(
                        "Defina quanto você quer gastar por mês em cada categoria. Toque numa categoria abaixo para criar a meta.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val over = totalSpent > totalBudget
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "${Fmt.money(totalSpent)} de ${Fmt.money(totalBudget)}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (over) ExpenseColor else MaterialTheme.colorScheme.onSurface,
                        )
                        Bar(
                            fraction = totalSpent.toFloat() / totalBudget,
                            color = if (over) ExpenseColor else MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            if (over) {
                                "Você passou ${Fmt.money(totalSpent - totalBudget)} das metas"
                            } else {
                                "Ainda restam ${Fmt.money(totalBudget - totalSpent)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (over) ExpenseColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        items(Categories.expense, key = { it.id }) { category ->
            GoalRow(
                category = category,
                spent = spentByCategory[category.id] ?: 0L,
                budget = budgets[category.id] ?: 0L,
                onClick = { onEdit(category) },
            )
        }
    }
}

@Composable
private fun GoalRow(category: Category, spent: Long, budget: Long, onClick: () -> Unit) {
    val over = budget > 0L && spent > budget
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(category, 36.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(category.name, fontWeight = FontWeight.Medium)
                Text(
                    if (budget > 0L) "Meta de ${Fmt.money(budget)}" else "Sem meta",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                Fmt.money(spent),
                fontWeight = FontWeight.SemiBold,
                color = if (over) ExpenseColor else MaterialTheme.colorScheme.onSurface,
            )
        }
        if (budget > 0L) {
            Spacer(Modifier.height(10.dp))
            Bar(
                fraction = spent.toFloat() / budget,
                color = if (over) ExpenseColor else Color(category.color),
            )
        }
    }
}
