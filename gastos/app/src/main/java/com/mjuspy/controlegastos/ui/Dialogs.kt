@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.mjuspy.controlegastos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.mjuspy.controlegastos.data.Categories
import com.mjuspy.controlegastos.data.Category
import com.mjuspy.controlegastos.data.Entry
import com.mjuspy.controlegastos.data.Kind
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

data class EntryForm(
    val kind: Kind,
    val cents: Long,
    val categoryId: String,
    val note: String,
    val date: LocalDate,
    val repeat: Int,
)

@Composable
fun EntryDialog(
    initial: Entry?,
    startDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (EntryForm) -> Unit,
    onDelete: (() -> Unit)?,
    onDeleteSeries: (() -> Unit)?,
) {
    var kind by remember { mutableStateOf(initial?.kind ?: Kind.Expense) }
    var cents by remember { mutableStateOf(initial?.cents ?: 0L) }
    var categoryId by remember { mutableStateOf(initial?.categoryId) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var date by remember { mutableStateOf(startDate) }
    var repeat by remember { mutableIntStateOf(1) }
    var pickingDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val options = if (kind == Kind.Expense) Categories.expense else Categories.income
    val canSave = cents > 0L && categoryId != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Novo lançamento" else "Editar lançamento") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = kind == Kind.Expense,
                        onClick = {
                            kind = Kind.Expense
                            categoryId = null
                        },
                        label = { Text("Despesa") },
                    )
                    FilterChip(
                        selected = kind == Kind.Income,
                        onClick = {
                            kind = Kind.Income
                            categoryId = null
                        },
                        label = { Text("Receita") },
                    )
                }

                MoneyField(cents = cents, onChange = { cents = it }, label = "Valor", large = true)

                Text("Categoria", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    options.forEach { option ->
                        FilterChip(
                            selected = categoryId == option.id,
                            onClick = { categoryId = option.id },
                            label = { Text(option.name) },
                            leadingIcon = {
                                Icon(
                                    categoryIcon(option.id),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                        )
                    }
                }

                OutlinedButton(onClick = { pickingDate = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(Fmt.fullDate(date))
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(80) },
                    label = { Text("Descrição (opcional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (initial == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Repetir por meses", fontWeight = FontWeight.Medium)
                            Text(
                                if (repeat > 1) {
                                    "$repeat lançamentos de ${Fmt.money(cents)}, um por mês"
                                } else {
                                    "Use para parcelas e contas fixas"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { if (repeat > 1) repeat-- }) {
                            Icon(Icons.Filled.Remove, contentDescription = "Menos um mês")
                        }
                        Text(repeat.toString(), fontWeight = FontWeight.SemiBold)
                        IconButton(onClick = { if (repeat < 60) repeat++ }) {
                            Icon(Icons.Filled.Add, contentDescription = "Mais um mês")
                        }
                    }
                }

                if (initial != null && onDelete != null) {
                    if (!confirmDelete) {
                        TextButton(onClick = { confirmDelete = true }) {
                            Text("Excluir", color = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        Column {
                            Text("Excluir este lançamento mesmo?", style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = onDelete) {
                                    Text("Sim, excluir", color = MaterialTheme.colorScheme.error)
                                }
                                TextButton(onClick = { confirmDelete = false }) { Text("Não") }
                            }
                            if (onDeleteSeries != null) {
                                TextButton(onClick = onDeleteSeries) {
                                    Text("Excluir este e os próximos", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    val chosen = categoryId
                    if (chosen != null && cents > 0L) {
                        onSave(EntryForm(kind, cents, chosen, note, date, repeat))
                    }
                },
            ) { Text("Salvar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )

    if (pickingDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = state.selectedDateMillis
                        if (picked != null) {
                            date = Instant.ofEpochMilli(picked).atZone(ZoneOffset.UTC).toLocalDate()
                        }
                        pickingDate = false
                    },
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingDate = false }) { Text("Cancelar") }
            },
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
fun BudgetDialog(
    category: Category,
    current: Long,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit,
) {
    var cents by remember { mutableStateOf(current) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Meta de ${category.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Quanto você quer gastar no máximo por mês com ${category.name.lowercase()}?",
                    style = MaterialTheme.typography.bodyMedium,
                )
                MoneyField(cents = cents, onChange = { cents = it }, label = "Valor por mês", large = true)
                if (current > 0L) {
                    TextButton(onClick = { onSave(0L) }) {
                        Text("Remover meta", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(cents) }, enabled = cents > 0L) { Text("Salvar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}
