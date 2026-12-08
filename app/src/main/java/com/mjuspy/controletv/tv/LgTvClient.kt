package com.mjuspy.controletv.tv

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

sealed interface TvState {
    data object Idle : TvState
    data object Connecting : TvState
    data object Pairing : TvState
    data object Connected : TvState
    data class Offline(val reason: String) : TvState
}

data class Volume(val level: Int, val muted: Boolean)

data class TvApp(val id: String, val title: String, val icon: String?)

data class TvInput(val id: String, val label: String)

class LgTvClient(
    private val store: TvStore,
    private val scope: CoroutineScope,
    private val pairingPayload: String,
) {
    private val _state = MutableStateFlow<TvState>(TvState.Idle)
    val state: StateFlow<TvState> = _state.asStateFlow()

    private val _volume = MutableStateFlow<Volume?>(null)
    val volume: StateFlow<Volume?> = _volume.asStateFlow()

    private val _apps = MutableStateFlow<List<TvApp>>(emptyList())
    val apps: StateFlow<List<TvApp>> = _apps.asStateFlow()

    private val _inputs = MutableStateFlow<List<TvInput>>(emptyList())
    val inputs: StateFlow<List<TvInput>> = _inputs.asStateFlow()

    @Volatile private var socket: WebSocket? = null
    @Volatile private var pointer: WebSocket? = null
    @Volatile private var http: OkHttpClient? = null
    @Volatile private var turningOff = false

    private val pending = ConcurrentHashMap<String, CompletableDeferred<JSONObject>>()
    private val listeners = ConcurrentHashMap<String, (JSONObject) -> Unit>()
    private val ids = AtomicInteger(1)
    private val pointerLock = Mutex()
    private var setupJob: Job? = null
    private var reconnectJob: Job? = null
    @Volatile private var currentHost: String? = null
    val turnedOff: Boolean get() = turningOff
    @Volatile private var attempts = 0

    fun connect(host: String) {
        close()
        currentHost = host
        turningOff = false
        attempts = 0
        startConnection(host)
    }

    private fun startConnection(host: String) {
        http = buildHttp(host)
        _state.value = TvState.Connecting
        open(host, secure = true)
    }

    private fun scheduleReconnect(host: String, reason: String) {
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
            if (currentHost == host && !turningOff) startConnection(host)
        }
    }

    fun close() {
        currentHost = null
        reconnectJob?.cancel()
        setupJob?.cancel()
        socket?.let {
            socket = null
            it.close(1000, null)
        }
        closePointer()
        failPending()
        listeners.clear()
        _state.value = TvState.Idle
    }

    private fun buildHttp(host: String): OkHttpClient {
        val trust = TvTrustManager(store, host)
        return OkHttpClient.Builder()
            .sslSocketFactory(trust.socketFactory(), trust)
            .hostnameVerifier { _, _ -> true }
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(25, TimeUnit.SECONDS)
            .build()
    }

    private fun open(host: String, secure: Boolean) {
        val client = http ?: return
        val url = if (secure) "wss://$host:3001" else "ws://$host:3000"
        socket = client.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (webSocket === socket) register(webSocket, host)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (webSocket === socket) handle(text, host)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (webSocket !== socket) return
                socket = null
                if (secure && _state.value == TvState.Connecting) {
                    open(host, secure = false)
                } else {
                    val cause = t.message?.take(80)?.let { " ($it)" }.orEmpty()
                    lost("TV desligada ou fora da rede$cause")
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket !== socket) return
                socket = null
                lost("A TV encerrou a conexão")
            }
        })
    }

    private fun lost(reason: String) {
        closePointer()
        failPending()
        listeners.clear()
        val host = currentHost
        if (turningOff || host == null || store.clientKey(host) == null) {
            _state.value = TvState.Offline(if (turningOff) "TV desligada" else reason)
        } else {
            scheduleReconnect(host, reason)
        }
    }

    private fun failPending() {
        pending.values.forEach { it.completeExceptionally(IOException("Conexão perdida")) }
        pending.clear()
    }

    private fun register(ws: WebSocket, host: String) {
        val payload = JSONObject(pairingPayload)
        store.clientKey(host)?.let { payload.put("client-key", it) }
        ws.send(JSONObject().put("id", REGISTER_ID).put("type", "register").put("payload", payload).toString())
    }

    private fun handle(text: String, host: String) {
        val json = runCatching { JSONObject(text) }.getOrNull() ?: return
        val id = json.optString("id")
        val type = json.optString("type")
        val payload = json.optJSONObject("payload") ?: JSONObject()

        if (id == REGISTER_ID) {
            when (type) {
                "response" -> if (payload.optString("pairingType") == "PROMPT") _state.value = TvState.Pairing
                "registered" -> {
                    payload.optString("client-key").takeIf { it.isNotEmpty() }?.let { store.saveClientKey(host, it) }
                    attempts = 0
                    _state.value = TvState.Connected
                    setupJob = scope.launch { afterConnect(host) }
                }
                "error" -> {
                    store.clearClientKey(host)
                    val ws = socket
                    socket = null
                    ws?.close(1000, null)
                    _state.value = TvState.Offline("A TV recusou o pareamento. Tente de novo e aceite na TV")
                }
            }
            return
        }

        listeners[id]?.invoke(payload)
        pending.remove(id)?.complete(json)
    }

    private suspend fun afterConnect(host: String) {
        subscribe("ssap://audio/getVolume") { payload -> parseVolume(payload)?.let { _volume.value = it } }
        openPointer()
        request("ssap://com.webos.service.connectionmanager/getinfo")?.optJSONObject("payload")?.let { info ->
            val macs = listOfNotNull(
                info.optJSONObject("wiredInfo")?.optString("macAddress"),
                info.optJSONObject("wifiInfo")?.optString("macAddress"),
            ).filter { it.isNotBlank() }
            if (macs.isNotEmpty()) store.saveMacs(host, macs)
        }
        refreshApps()
        refreshInputs()
    }

    private fun parseVolume(payload: JSONObject): Volume? {
        payload.optJSONObject("volumeStatus")?.let {
            return Volume(it.optInt("volume", -1), it.optBoolean("muteStatus", false))
        }
        if (payload.has("volume")) {
            return Volume(payload.optInt("volume", -1), payload.optBoolean("muted", payload.optBoolean("mute", false)))
        }
        return null
    }

    suspend fun request(uri: String, payload: JSONObject? = null): JSONObject? {
        val ws = socket ?: return null
        if (_state.value != TvState.Connected) return null
        val id = "r${ids.getAndIncrement()}"
        val deferred = CompletableDeferred<JSONObject>()
        pending[id] = deferred
        val message = JSONObject().put("id", id).put("type", "request").put("uri", uri)
        if (payload != null) message.put("payload", payload)
        if (!ws.send(message.toString())) {
            pending.remove(id)
            return null
        }
        return try {
            withTimeoutOrNull(6000) { deferred.await() }
        } catch (e: IOException) {
            null
        } finally {
            pending.remove(id)
        }
    }

    private fun fire(uri: String, payload: JSONObject? = null) {
        scope.launch { request(uri, payload) }
    }

    private fun subscribe(uri: String, onEvent: (JSONObject) -> Unit) {
        val ws = socket ?: return
        val id = "s${ids.getAndIncrement()}"
        listeners[id] = onEvent
        ws.send(JSONObject().put("id", id).put("type", "subscribe").put("uri", uri).toString())
    }

    private suspend fun openPointer(): WebSocket? = pointerLock.withLock {
        pointer?.let { return@withLock it }
        val path = request("ssap://com.webos.service.networkinput/getPointerInputSocket")
            ?.optJSONObject("payload")
            ?.optString("socketPath")
            .orEmpty()
        val client = http
        if (path.isEmpty() || client == null) return@withLock null
        val ws = client.newWebSocket(Request.Builder().url(path).build(), object : WebSocketListener() {
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (webSocket === pointer) pointer = null
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (webSocket === pointer) pointer = null
            }
        })
        pointer = ws
        ws
    }

    private fun closePointer() {
        pointer?.let {
            pointer = null
            it.close(1000, null)
        }
    }

    private fun pointerSend(type: String, vararg fields: Pair<String, Any>) {
        if (_state.value != TvState.Connected) return
        val message = buildString {
            append("type:").append(type).append('\n')
            fields.forEach { (key, value) -> append(key).append(':').append(value).append('\n') }
            append('\n')
        }
        val ready = pointer
        if (ready != null) {
            ready.send(message)
        } else {
            scope.launch { openPointer()?.send(message) }
        }
    }

    fun button(name: String) = pointerSend("button", "name" to name)

    fun move(dx: Int, dy: Int) = pointerSend("move", "dx" to dx, "dy" to dy, "down" to 0)

    fun click() = pointerSend("click")

    fun scroll(dx: Int, dy: Int) = pointerSend("scroll", "dx" to dx, "dy" to dy)

    fun volumeUp() = fire("ssap://audio/volumeUp")

    fun volumeDown() = fire("ssap://audio/volumeDown")

    fun toggleMute() = fire("ssap://audio/setMute", JSONObject().put("mute", !(_volume.value?.muted ?: false)))

    fun channelUp() = fire("ssap://tv/channelUp")

    fun channelDown() = fire("ssap://tv/channelDown")

    fun play() = fire("ssap://media.controls/play")

    fun pause() = fire("ssap://media.controls/pause")

    fun stop() = fire("ssap://media.controls/stop")

    fun rewind() = fire("ssap://media.controls/rewind")

    fun fastForward() = fire("ssap://media.controls/fastForward")

    fun launch(appId: String) = fire("ssap://system.launcher/launch", JSONObject().put("id", appId))

    fun switchInput(inputId: String) = fire("ssap://tv/switchInput", JSONObject().put("inputId", inputId))

    fun typeText(text: String, pressEnter: Boolean) {
        scope.launch {
            request("ssap://com.webos.service.ime/insertText", JSONObject().put("text", text).put("replace", 0))
            if (pressEnter) request("ssap://com.webos.service.ime/sendEnterKey")
        }
    }

    fun deleteCharacters(count: Int) =
        fire("ssap://com.webos.service.ime/deleteCharacters", JSONObject().put("count", count))

    fun turnOff() {
        turningOff = true
        fire("ssap://system/turnOff")
    }

    suspend fun refreshApps() {
        val list = request("ssap://com.webos.applicationManager/listLaunchPoints")
            ?.optJSONObject("payload")
            ?.optJSONArray("launchPoints") ?: return
        _apps.value = (0 until list.length())
            .mapNotNull { list.optJSONObject(it) }
            .map { TvApp(it.optString("id"), it.optString("title"), it.optString("icon").ifBlank { null }) }
            .filter { it.id.isNotBlank() }
            .distinctBy { it.id }
            .sortedBy { it.title.lowercase() }
    }

    suspend fun refreshInputs() {
        val list = request("ssap://tv/getExternalInputList")
            ?.optJSONObject("payload")
            ?.optJSONArray("devices") ?: return
        _inputs.value = (0 until list.length())
            .mapNotNull { list.optJSONObject(it) }
            .map { TvInput(it.optString("id"), it.optString("label").ifBlank { it.optString("id") }) }
            .filter { it.id.isNotBlank() }
            .distinctBy { it.id }
    }

    private companion object {
        const val REGISTER_ID = "register_0"
        const val MAX_ATTEMPTS = 12
    }
}
