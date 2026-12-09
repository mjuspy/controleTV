package com.mjuspy.controletv.tv.google

import com.mjuspy.controletv.tv.Brand
import com.mjuspy.controletv.tv.TvApp
import com.mjuspy.controletv.tv.TvInput
import com.mjuspy.controletv.tv.TvRemote
import com.mjuspy.controletv.tv.TvState
import com.mjuspy.controletv.tv.TvStore
import com.mjuspy.controletv.tv.Volume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException

class GoogleTvClient(
    private val store: TvStore,
    private val scope: CoroutineScope,
) : TvRemote {

    override val brand: Brand = Brand.Google

    private val _state = MutableStateFlow<TvState>(TvState.Idle)
    override val state: StateFlow<TvState> = _state.asStateFlow()

    private val _volume = MutableStateFlow<Volume?>(null)
    override val volume: StateFlow<Volume?> = _volume.asStateFlow()

    private val _apps = MutableStateFlow(GoogleApps.list.map { (title, link) -> TvApp(link, title, null) })
    override val apps: StateFlow<List<TvApp>> = _apps.asStateFlow()

    private val _inputs = MutableStateFlow(
        listOf(TvInput(Keys.TV_INPUT.toString(), "Trocar entrada")) +
            GoogleApps.inputs.map { (label, code) -> TvInput(code.toString(), label) },
    )
    override val inputs: StateFlow<List<TvInput>> = _inputs.asStateFlow()

    @Volatile private var turningOff = false
    override val turnedOff: Boolean get() = turningOff

    @Volatile private var currentHost: String? = null
    @Volatile private var remote: GoogleRemote? = null
    @Volatile private var pairing: GooglePairing? = null
    @Volatile private var attempts = 0
    @Volatile private var wakeOnConnect = false
    @Volatile private var maxVolume = 0
    private var job: Job? = null
    private var reconnectJob: Job? = null
    private var identity: ClientIdentity? = null

    override fun connect(host: String) {
        close()
        currentHost = host
        turningOff = false
        attempts = 0
        start(host)
    }

    fun wake(host: String) {
        connect(host)
        wakeOnConnect = true
    }

    private fun start(host: String) {
        _state.value = TvState.Connecting
        job?.cancel()
        job = scope.launch(Dispatchers.IO) {
            val id = identity()
            if (!store.googlePaired(host)) {
                beginPairing(host, id, null)
            } else {
                openRemote(host, id)
            }
        }
    }

    private fun identity(): ClientIdentity {
        identity?.let { return it }
        val saved = store.googleIdentity()?.let { ClientIdentity.restore(it) }
        val ready = saved ?: ClientIdentity.generate().also { store.saveGoogleIdentity(it.serialize()) }
        identity = ready
        return ready
    }

    private fun openRemote(host: String, id: ClientIdentity) {
        val listener = object : RemoteListener {
            override fun onReady() {
                if (currentHost != host) return
                attempts = 0
                _state.value = TvState.Connected
            }

            override fun onVolume(level: Int, max: Int, muted: Boolean) {
                maxVolume = max
                _volume.value = Volume(level, muted)
            }

            override fun onPower(on: Boolean) {
                if (on) turningOff = false
                if (wakeOnConnect && !on) remote?.key(Keys.POWER)
                wakeOnConnect = false
            }

            override fun onClosed(reason: String, needsPairing: Boolean) {
                if (currentHost != host) return
                if (needsPairing) {
                    store.setGooglePaired(host, false)
                    scope.launch(Dispatchers.IO) { beginPairing(host, id, null) }
                } else {
                    lost(host, reason)
                }
            }
        }
        val session = GoogleRemote(id, host, listener)
        remote = session
        try {
            session.connect()
        } catch (e: NeedsPairingException) {
            remote = null
            if (currentHost != host) return
            store.setGooglePaired(host, false)
            beginPairing(host, id, null)
        } catch (e: IOException) {
            remote = null
            if (currentHost == host) lost(host, describe(e))
        }
    }

    private fun beginPairing(host: String, id: ClientIdentity, error: String?) {
        runCatching { pairing?.close() }
        val session = GooglePairing(id, host, "Controle TV")
        try {
            session.start()
        } catch (e: IOException) {
            session.close()
            if (currentHost == host) lost(host, describe(e))
            return
        }
        if (currentHost != host) {
            session.close()
            return
        }
        pairing = session
        _state.value = TvState.AwaitingCode(error)
    }

    fun submitCode(code: String) {
        val host = currentHost ?: return
        val session = pairing ?: return
        scope.launch(Dispatchers.IO) {
            try {
                session.finish(code.trim())
                pairing = null
                store.setGooglePaired(host, true)
                if (currentHost == host) {
                    _state.value = TvState.Connecting
                    openRemote(host, identity())
                }
            } catch (e: WrongCodeException) {
                _state.value = TvState.AwaitingCode("Código errado. Confira na tela da TV e digite de novo")
            } catch (e: PairingRejectedException) {
                pairing = null
                beginPairing(host, identity(), "A TV não aceitou o código. Digite o novo código que apareceu")
            } catch (e: IOException) {
                pairing = null
                beginPairing(host, identity(), "A conexão com a TV caiu. Digite o novo código que apareceu")
            }
        }
    }

    private fun describe(e: IOException): String = when (e) {
        is ConnectException, is NoRouteToHostException, is SocketTimeoutException -> "TV desligada ou fora da rede"
        else -> e.message?.take(80) ?: "A TV encerrou a conexão"
    }

    private fun lost(host: String, reason: String) {
        remote = null
        if (turningOff) {
            _state.value = TvState.Offline("TV desligada")
            return
        }
        if (attempts >= MAX_ATTEMPTS) {
            attempts = 0
            _state.value = TvState.Offline(reason)
            return
        }
        attempts++
        _state.value = TvState.Connecting
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(minOf(1000L * attempts, 4000L))
            if (currentHost == host && !turningOff) start(host)
        }
    }

    override fun close() {
        currentHost = null
        reconnectJob?.cancel()
        job?.cancel()
        remote?.close()
        remote = null
        pairing?.close()
        pairing = null
        wakeOnConnect = false
        _state.value = TvState.Idle
    }

    private fun press(code: Int) {
        if (_state.value == TvState.Connected) remote?.key(code)
    }

    override fun button(name: String) {
        Keys.byName(name)?.let(::press)
    }

    override fun settings() = press(Keys.SETTINGS)

    override fun volumeUp() = press(Keys.VOLUME_UP)

    override fun volumeDown() = press(Keys.VOLUME_DOWN)

    override fun toggleMute() = press(Keys.MUTE)

    override fun channelUp() = press(Keys.CHANNEL_UP)

    override fun channelDown() = press(Keys.CHANNEL_DOWN)

    override fun play() = press(Keys.PLAY)

    override fun pause() = press(Keys.PAUSE)

    override fun stop() = press(Keys.STOP)

    override fun rewind() = press(Keys.REWIND)

    override fun fastForward() = press(Keys.FAST_FORWARD)

    override fun launch(appId: String) {
        if (_state.value == TvState.Connected) remote?.launch(appId)
    }

    override fun switchInput(inputId: String) {
        inputId.toIntOrNull()?.let(::press)
    }

    override fun typeText(text: String, pressEnter: Boolean) {
        if (_state.value != TvState.Connected) return
        remote?.text(text)
        if (pressEnter) remote?.key(Keys.ENTER)
    }

    override fun deleteCharacters(count: Int) {
        repeat(count) { press(Keys.DEL) }
    }

    override fun turnOff() {
        turningOff = true
        press(Keys.POWER)
    }

    override suspend fun refreshApps() = Unit

    override suspend fun refreshInputs() = Unit

    private companion object {
        const val MAX_ATTEMPTS = 12
    }
}
