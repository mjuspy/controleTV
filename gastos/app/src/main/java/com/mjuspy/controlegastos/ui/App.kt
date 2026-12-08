@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.mjuspy.controlegastos.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mjuspy.controlegastos.GastosViewModel
import com.mjuspy.controlegastos.data.Category
import com.mjuspy.controlegastos.data.Entry
import com.mjuspy.controlegastos.data.date
import com.mjuspy.controlegastos.data.month as entryMonth
import java.time.LocalDate
import java.time.YearMonth

private data class TabItem(val label: String, val icon: ImageVector)

private val tabs = listOf(
    TabItem("Resumo", Icons.Filled.BarChart),
    TabItem("Lançamentos", Icons.Filled.Receipt),
    TabItem("Metas", Icons.Filled.Flag),
)

@Composable
fun App(vm: GastosViewModel) {
    val entries by vm.entries.collectAsStateWithLifecycle()
    val budgets by vm.budgets.collectAsStateWithLifecycle()
    val month by vm.month.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Entry?>(null) }
    var budgetFor by remember { mutableStateOf<Category?>(null) }
    var pendingRestore by remember { mutableStateOf<Uri?>(null) }

    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        vm.messages.collect { snackbar.showSnackbar(it) }
    }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) vm.saveTo(uri, "﻿" + vm.csv())
    }
    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) vm.saveTo(uri, vm.backupJson())
    }
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) pendingRestore = uri
    }

    val monthEntries = remember(entries, month) { entries.filter { it.entryMonth == month } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                tabs.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(item.icon, contentDescription = null) },
                        label = { Text(item.label) },
                    )
                }
            }
        },
        floatingActionButton = {
            if (tab != 2) {
                FloatingActionButton(
                    onClick = { adding = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Novo lançamento")
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            MonthBar(
                month = month,
                onPrevious = { vm.shiftMonth(-1) },
                onNext = { vm.shiftMonth(1) },
                onToday = vm::today,
                onExportCsv = { csvLauncher.launch("gastos-$month.csv") },
                onBackup = { backupLauncher.launch("meus-gastos-backup.json") },
                onRestore = { restoreLauncher.launch(arrayOf("*/*")) },
            )
            when (tab) {
                0 -> HomeScreen(
                    allEntries = entries,
                    monthEntries = monthEntries,
                    budgets = budgets,
                    month = month,
                    modifier = Modifier.fillMaxSize(),
                )
                1 -> EntriesScreen(
                    monthEntries = monthEntries,
                    onOpen = { editing = it },
                    modifier = Modifier.fillMaxSize(),
                )
                else -> GoalsScreen(
                    monthEntries = monthEntries,
                    budgets = budgets,
                    onEdit = { budgetFor = it },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    if (adding) {
        EntryDialog(
            initial = null,
            startDate = defaultDate(month),
            onDismiss = { adding = false },
            onSave = { form ->
                vm.add(form.kind, form.cents, form.categoryId, form.note, form.date, form.repeat)
                adding = false
            },
            onDelete = null,
            onDeleteSeries = null,
        )
    }

    val current = editing
    if (current != null) {
        EntryDialog(
            initial = current,
            startDate = current.date,
            onDismiss = { editing = null },
            onSave = { form ->
                vm.update(
                    current.copy(
                        kind = form.kind,
                        cents = form.cents,
                        categoryId = form.categoryId,
                        note = form.note.trim(),
                        epochDay = form.date.toEpochDay(),
                    ),
                )
                editing = null
            },
            onDelete = {
                vm.delete(current.id)
                editing = null
            },
            onDeleteSeries = if (current.group != 0L) {
                {
                    vm.deleteFrom(current)
                    editing = null
                }
            } else {
                null
            },
        )
    }

    val goal = budgetFor
    if (goal != null) {
        BudgetDialog(
            category = goal,
            current = budgets[goal.id] ?: 0L,
            onDismiss = { budgetFor = null },
            onSave = { cents ->
                vm.setBudget(goal.id, cents)
                budgetFor = null
            },
        )
    }

    val restoreUri = pendingRestore
    if (restoreUri != null) {
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Restaurar backup?") },
            text = { Text("Isso troca todos os lançamentos e metas que estão no app pelos do arquivo.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.restoreFrom(restoreUri)
                        pendingRestore = null
                    },
                ) { Text("Restaurar") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) { Text("Cancelar") }
            },
        )
    }
}

private fun defaultDate(month: YearMonth): LocalDate =
    if (month == YearMonth.now()) LocalDate.now() else month.atDay(1)
