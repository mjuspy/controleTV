package com.mjuspy.controlegastos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mjuspy.controlegastos.data.Categories
import com.mjuspy.controlegastos.data.Category
import com.mjuspy.controlegastos.data.Entry
import com.mjuspy.controlegastos.data.Kind
import com.mjuspy.controlegastos.data.month
import java.time.YearMonth

@Composable
fun HomeScreen(
    allEntries: List<Entry>,
    monthEntries: List<Entry>,
    budgets: Map<String, Long>,
    month: YearMonth,
    modifier: Modifier = Modifier,
) {
    val income = monthEntries.filter { it.kind == Kind.Income }.sumOf { it.cents }
    val expense = monthEntries.filter { it.kind == Kind.Expense }.sumOf { it.cents }
    val balance = income - expense

    val byCategory = remember(monthEntries) {
        monthEntries
            .filter { it.kind == Kind.Expense }
            .groupBy { it.categoryId }
            .map { (id, list) -> id to list.sumOf { it.cents } }
            .sortedByDescending { it.second }
    }

    val history = remember(allEntries, month) {
        (5 downTo 0).map { back ->
            val target = month.minusMonths(back.toLong())
            target to allEntries.filter { it.kind == Kind.Expense && it.month == target }.sumOf { it.cents }
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SummaryCard(balance = balance, income = income, expense = expense)
        }
        item {
            SectionCard(title = "Gastos por categoria") {
                if (byCategory.isEmpty()) {
                    Text(
                        "Nenhuma despesa neste mês ainda. Toque no + para anotar a primeira.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        byCategory.forEach { (id, spent) ->
                            CategoryRow(
                                category = Categories.find(id),
                                spent = spent,
                                total = expense,
                                budget = budgets[id],
                            )
                        }
                    }
                }
            }
        }
        item {
            SectionCard(title = "Últimos 6 meses") {
                HistoryChart(history = history, selected = month)
            }
        }
    }
}

@Composable
private fun SummaryCard(balance: Long, income: Long, expense: Long) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column {
                Text(
                    "Saldo do mês",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                )
                Text(
                    Fmt.money(balance),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (balance < 0) ExpenseColor else MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryItem("Receitas", Fmt.money(income), IncomeColor, Modifier.weight(1f))
                SummaryItem("Despesas", Fmt.money(expense), ExpenseColor, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SummaryItem(label: String, value: String, color: Color, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
            .padding(12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.SemiBold, color = color)
    }
}

@Composable
private fun CategoryRow(category: Category, spent: Long, total: Long, budget: Long?) {
    val over = budget != null && spent > budget
    val fraction = if (budget != null && budget > 0L) spent.toFloat() / budget else spent.toFloat() / total
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(category, 32.dp)
            Spacer(Modifier.width(10.dp))
            Text(category.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
            Text(Fmt.money(spent), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(8.dp))
            Text(
                Fmt.percent(spent.toFloat() / total),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.width(40.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Bar(fraction, if (over) ExpenseColor else Color(category.color))
        if (budget != null) {
            val text = if (over) {
                "Passou ${Fmt.money(spent - budget)} da meta de ${Fmt.money(budget)}"
            } else {
                "Meta de ${Fmt.money(budget)}, restam ${Fmt.money(budget - spent)}"
            }
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = if (over) ExpenseColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun HistoryChart(history: List<Pair<YearMonth, Long>>, selected: YearMonth) {
    val max = history.maxOfOrNull { it.second } ?: 0L
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        history.forEach { (target, value) ->
            val fraction = if (max == 0L) 0f else value.toFloat() / max
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (value > 0L) {
                        Box(
                            Modifier
                                .fillMaxWidth(0.7f)
                                .fillMaxHeight(fraction.coerceIn(0.03f, 1f))
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(
                                    if (target == selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                ),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    Fmt.monthShort(target),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (target == selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = if (target == selected) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}
