package com.mjuspy.controlegastos

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mjuspy.controlegastos.data.Codec
import com.mjuspy.controlegastos.data.Entry
import com.mjuspy.controlegastos.data.Kind
import com.mjuspy.controlegastos.data.Snapshot
import com.mjuspy.controlegastos.data.Storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

class GastosViewModel(app: Application) : AndroidViewModel(app) {

    private val storage = Storage(File(app.filesDir, "dados.json"))
    private val lock = Any()
    private val initial = storage.load()

    private val _entries = MutableStateFlow(initial.entries)
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()

    private val _budgets = MutableStateFlow(initial.budgets)
    val budgets: StateFlow<Map<String, Long>> = _budgets.asStateFlow()

    private val _month = MutableStateFlow(YearMonth.now())
    val month: StateFlow<YearMonth> = _month.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private fun persist() {
        viewModelScope.launch(Dispatchers.IO) {
            synchronized(lock) {
                storage.save(Snapshot(_entries.value, _budgets.value))
            }
        }
    }

    fun shiftMonth(delta: Int) {
        _month.update { it.plusMonths(delta.toLong()) }
    }

    fun today() {
        _month.value = YearMonth.now()
    }

    fun add(kind: Kind, cents: Long, categoryId: String, note: String, date: LocalDate, repeat: Int) {
        val count = repeat.coerceIn(1, 60)
        val base = (_entries.value.maxOfOrNull { it.id } ?: 0L) + 1L
        val created = (0 until count).map { i ->
            Entry(
                id = base + i,
                kind = kind,
                cents = cents,
                categoryId = categoryId,
                note = note.trim(),
                epochDay = date.plusMonths(i.toLong()).toEpochDay(),
                group = if (count > 1) base else 0L,
                part = if (count > 1) i + 1 else 0,
                total = if (count > 1) count else 0,
            )
        }
        _entries.update { it + created }
        persist()
    }

    fun update(entry: Entry) {
        _entries.update { list -> list.map { if (it.id == entry.id) entry else it } }
        persist()
    }

    fun delete(id: Long) {
        _entries.update { list -> list.filter { it.id != id } }
        persist()
    }

    fun deleteFrom(entry: Entry) {
        _entries.update { list ->
            list.filter { !(it.group == entry.group && it.epochDay >= entry.epochDay) }
        }
        persist()
    }

    fun setBudget(categoryId: String, cents: Long) {
        _budgets.update { map ->
            if (cents > 0L) map + (categoryId to cents) else map - categoryId
        }
        persist()
    }

    fun csv(): String = Codec.toCsv(_entries.value)

    fun backupJson(): String = Codec.toJson(Snapshot(_entries.value, _budgets.value))

    fun saveTo(uri: Uri, text: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = runCatching {
                val stream = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                    ?: error("sem saída")
                stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            }.isSuccess
            _messages.tryEmit(if (ok) "Arquivo salvo" else "Não consegui salvar o arquivo")
        }
    }

    fun restoreFrom(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val text = runCatching {
                val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?: error("sem entrada")
                stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.getOrNull()
            val snapshot = text?.let { runCatching { Codec.fromJson(it) }.getOrNull() }
            if (snapshot == null) {
                _messages.tryEmit("Esse arquivo não parece um backup válido")
            } else {
                _entries.value = snapshot.entries
                _budgets.value = snapshot.budgets
                persist()
                _messages.tryEmit("Backup restaurado: ${snapshot.entries.size} lançamentos")
            }
        }
    }
}
