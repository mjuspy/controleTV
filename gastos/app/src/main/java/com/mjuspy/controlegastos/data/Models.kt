package com.mjuspy.controlegastos.data

import java.time.LocalDate
import java.time.YearMonth

enum class Kind { Expense, Income }

data class Category(val id: String, val name: String, val color: Long, val kind: Kind)

object Categories {
    val expense = listOf(
        Category("mercado", "Mercado", 0xFF2E8B57, Kind.Expense),
        Category("alimentacao", "Alimentação", 0xFFF08A24, Kind.Expense),
        Category("transporte", "Transporte", 0xFF3B82F6, Kind.Expense),
        Category("moradia", "Moradia", 0xFF8B5CF6, Kind.Expense),
        Category("contas", "Contas", 0xFFEAB308, Kind.Expense),
        Category("saude", "Saúde", 0xFFE5484D, Kind.Expense),
        Category("educacao", "Educação", 0xFF0EA5E9, Kind.Expense),
        Category("lazer", "Lazer", 0xFFEC4899, Kind.Expense),
        Category("roupas", "Roupas", 0xFF14B8A6, Kind.Expense),
        Category("assinaturas", "Assinaturas", 0xFF6366F1, Kind.Expense),
        Category("outros", "Outros", 0xFF6B7280, Kind.Expense),
    )

    val income = listOf(
        Category("salario", "Salário", 0xFF1F9D78, Kind.Income),
        Category("extra", "Renda extra", 0xFF22C55E, Kind.Income),
        Category("presente", "Presente", 0xFFF59E0B, Kind.Income),
        Category("rendimentos", "Rendimentos", 0xFF10B981, Kind.Income),
        Category("outras_receitas", "Outras receitas", 0xFF6B7280, Kind.Income),
    )

    val all = expense + income

    fun find(id: String): Category = all.firstOrNull { it.id == id } ?: expense.last()
}

data class Entry(
    val id: Long,
    val kind: Kind,
    val cents: Long,
    val categoryId: String,
    val note: String,
    val epochDay: Long,
    val group: Long = 0L,
    val part: Int = 0,
    val total: Int = 0,
)

val Entry.date: LocalDate get() = LocalDate.ofEpochDay(epochDay)

val Entry.month: YearMonth get() = YearMonth.from(date)

val Entry.signed: Long get() = if (kind == Kind.Expense) -cents else cents

data class Snapshot(val entries: List<Entry>, val budgets: Map<String, Long>)
