package com.mjuspy.controletv

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mjuspy.controletv.tv.FoundTv
import com.mjuspy.controletv.tv.LgTvClient
import com.mjuspy.controletv.tv.TvDiscovery
import com.mjuspy.controletv.tv.TvState
import com.mjuspy.controletv.tv.TvStore
import com.mjuspy.controletv.tv.WakeOnLan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RemoteViewModel(app: Application) : AndroidViewModel(app) {

    private val store = TvStore(app)

    val tv = LgTvClient(
        store = store,
        scope = viewModelScope,
        pairingPayload = app.resources.openRawResource(R.raw.pairing).bufferedReader().use { it.readText() },
    )

    private val _host = MutableStateFlow(store.lastHost())
    val host: StateFlow<String?> = _host.asStateFlow()

    private val _tvName = MutableStateFlow(store.lastHost()?.let { store.name(it) } ?: "TV LG")
    val tvName: StateFlow<String> = _tvName.asStateFlow()

    private val _found = MutableStateFlow<List<FoundTv>>(emptyList())
    val found: StateFlow<List<FoundTv>> = _found.asStateFlow()

    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching.asStateFlow()

    private val _waking = MutableStateFlow(false)
    val waking: StateFlow<Boolean> = _waking.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        val saved = _host.value
        if (saved != null) tv.connect(saved) else search()
    }

    fun search() {
        if (_searching.value) return
        viewModelScope.launch {
            _searching.value = true
            _found.value = TvDiscovery.search(getApplication<Application>())
            _searching.value = false
        }
    }

    fun choose(found: FoundTv) {
        store.setLastHost(found.host)
        store.saveName(found.host, found.name)
        _tvName.value = found.name
        _host.value = found.host
        tv.connect(found.host)
    }

    fun connectManual(ip: String) {
        val clean = ip.trim()
        if (!Regex("""^(\d{1,3}\.){3}\d{1,3}$""").matches(clean)) {
            _messages.tryEmit("Esse IP não parece certo. Exemplo: 192.168.0.25")
            return
        }
        choose(FoundTv(clean, store.name(clean) ?: "TV LG"))
    }

    fun reconnect() {
        val target = _host.value ?: return
        when (tv.state.value) {
            TvState.Connected, TvState.Connecting, TvState.Pairing -> Unit
            else -> tv.connect(target)
        }
    }

    fun changeTv() {
        tv.close()
        store.setLastHost(null)
        _host.value = null
        search()
    }

    fun refreshLists() {
        viewModelScope.launch {
            tv.refreshApps()
            tv.refreshInputs()
        }
    }

    fun power() {
        if (tv.state.value == TvState.Connected) tv.turnOff() else wake()
    }

    fun wake() {
        val target = _host.value ?: return
        val macs = store.macs(target)
        if (macs.isEmpty()) {
            _messages.tryEmit("Conecte uma vez com a TV ligada para o app aprender a ligá-la")
            reconnect()
            return
        }
        if (_waking.value) return
        viewModelScope.launch {
            _waking.value = true
            withContext(Dispatchers.IO) { WakeOnLan.send(macs, target) }
            repeat(8) {
                delay(2500)
                when (tv.state.value) {
                    TvState.Connected -> {
                        _waking.value = false
                        return@launch
                    }
                    TvState.Connecting, TvState.Pairing -> Unit
                    else -> {
                        withContext(Dispatchers.IO) { WakeOnLan.send(macs, target) }
                        tv.connect(target)
                    }
                }
            }
            _waking.value = false
            if (tv.state.value != TvState.Connected) {
                _messages.tryEmit("A TV não respondeu. Veja se \"Ligar via Wi-Fi\" está ativado nela")
            }
        }
    }

    override fun onCleared() {
        tv.close()
    }
}
