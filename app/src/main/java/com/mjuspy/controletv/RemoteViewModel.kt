package com.mjuspy.controletv

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mjuspy.controletv.tv.Brand
import com.mjuspy.controletv.tv.FoundTv
import com.mjuspy.controletv.tv.LgTvClient
import com.mjuspy.controletv.tv.TvDiscovery
import com.mjuspy.controletv.tv.TvRemote
import com.mjuspy.controletv.tv.TvState
import com.mjuspy.controletv.tv.TvStore
import com.mjuspy.controletv.tv.WakeOnLan
import com.mjuspy.controletv.tv.google.GoogleTvClient
import com.mjuspy.controletv.tv.google.GoogleTvDiscovery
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

    private val lg = LgTvClient(
        store = store,
        scope = viewModelScope,
        pairingPayload = app.resources.openRawResource(R.raw.pairing).bufferedReader().use { it.readText() },
    )

    private val google = GoogleTvClient(store = store, scope = viewModelScope)

    private val _brand = MutableStateFlow(store.brand())
    val brand: StateFlow<Brand> = _brand.asStateFlow()

    val tv: TvRemote get() = if (_brand.value == Brand.Google) google else lg

    private val _host = MutableStateFlow(store.lastHost(_brand.value))
    val host: StateFlow<String?> = _host.asStateFlow()

    private val _tvName = MutableStateFlow(
        store.lastHost(_brand.value)?.let { store.name(it) } ?: _brand.value.defaultName,
    )
    val tvName: StateFlow<String> = _tvName.asStateFlow()

    private val _found = MutableStateFlow<List<FoundTv>>(emptyList())
    val found: StateFlow<List<FoundTv>> = _found.asStateFlow()

    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching.asStateFlow()

    private val _waking = MutableStateFlow(false)
    val waking: StateFlow<Boolean> = _waking.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var lastRediscover = 0L

    init {
        val saved = _host.value
        if (saved != null) tv.connect(saved) else search()
        watch(lg)
        watch(google)
    }

    private fun watch(client: TvRemote) {
        viewModelScope.launch {
            client.state.collect { state ->
                if (client === tv && state is TvState.Offline && !client.turnedOff && !_waking.value) rediscover()
            }
        }
    }

    private suspend fun discover(brand: Brand): List<FoundTv> = when (brand) {
        Brand.Lg -> TvDiscovery.search(getApplication<Application>())
        Brand.Google -> GoogleTvDiscovery.search(getApplication<Application>())
    }

    private suspend fun rediscover(): Boolean {
        val old = _host.value ?: return false
        val now = System.currentTimeMillis()
        if (now - lastRediscover < 15000) return false
        lastRediscover = now
        val list = discover(_brand.value)
        if (list.isEmpty() || list.any { it.host == old }) return false
        val savedName = store.name(old)?.takeIf { it != _brand.value.defaultName }
        val candidate = if (savedName != null) list.firstOrNull { it.name == savedName } else list.singleOrNull()
        val match = candidate ?: return false
        store.migrate(old, match.host)
        choose(match)
        _messages.tryEmit("A TV mudou de endereço. Reconectei no novo IP")
        return true
    }

    fun search() {
        if (_searching.value) return
        viewModelScope.launch {
            _searching.value = true
            _found.value = discover(_brand.value)
            _searching.value = false
        }
    }

    fun savedTv(brand: Brand): FoundTv? {
        val saved = store.lastHost(brand) ?: return null
        return FoundTv(saved, store.name(saved) ?: brand.defaultName)
    }

    fun selectBrand(brand: Brand) {
        if (_brand.value == brand) return
        lg.close()
        google.close()
        store.setBrand(brand)
        _brand.value = brand
        _host.value = null
        _found.value = emptyList()
        search()
    }

    fun submitCode(code: String) = google.submitCode(code)

    fun choose(found: FoundTv) {
        val brand = _brand.value
        store.setBrand(brand)
        store.setLastHost(brand, found.host)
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
        choose(FoundTv(clean, store.name(clean) ?: _brand.value.defaultName))
    }

    fun reconnect() {
        val target = _host.value ?: return
        when (tv.state.value) {
            TvState.Connected, TvState.Connecting, TvState.Pairing, is TvState.AwaitingCode -> Unit
            else -> tv.connect(target)
        }
    }

    fun changeTv() {
        tv.close()
        _host.value = null
        _found.value = emptyList()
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
        if (_brand.value == Brand.Google) {
            google.wake(target)
            _messages.tryEmit("Tentando ligar a TV pela rede. Se ela estiver em espera, liga em alguns segundos")
            return
        }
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
            repeat(16) { round ->
                delay(2500)
                val state = tv.state.value
                if (state == TvState.Connected) {
                    _waking.value = false
                    return@launch
                }
                if (state == TvState.Pairing) return@repeat
                if (round >= 2 && rediscover()) return@repeat
                val current = _host.value ?: return@launch
                if (round % 4 == 3 || (state != TvState.Connecting)) {
                    withContext(Dispatchers.IO) { WakeOnLan.send(macs, current) }
                }
                if (state != TvState.Connecting) tv.connect(current)
            }
            _waking.value = false
            if (tv.state.value != TvState.Connected) {
                _messages.tryEmit("A TV não respondeu. Veja se \"Ligar via Wi-Fi\" está ativado nela")
            }
        }
    }

    override fun onCleared() {
        lg.close()
        google.close()
    }
}
