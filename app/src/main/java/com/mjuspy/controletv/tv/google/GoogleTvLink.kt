package com.mjuspy.controletv.tv.google

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509TrustManager

class NeedsPairingException : IOException("A TV não reconhece este celular")

class PairingRejectedException(message: String) : IOException(message)

class WrongCodeException : IOException("Código errado")

private const val ALIAS = "atv"

private class FixedKeyManager(private val identity: ClientIdentity) : X509ExtendedKeyManager() {
    override fun getClientAliases(keyType: String?, issuers: Array<out java.security.Principal>?) = arrayOf(ALIAS)
    override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out java.security.Principal>?, socket: Socket?) = ALIAS
    override fun chooseEngineClientAlias(keyType: Array<out String>?, issuers: Array<out java.security.Principal>?, engine: javax.net.ssl.SSLEngine?) = ALIAS
    override fun getServerAliases(keyType: String?, issuers: Array<out java.security.Principal>?): Array<String>? = null
    override fun chooseServerAlias(keyType: String?, issuers: Array<out java.security.Principal>?, socket: Socket?): String? = null
    override fun getCertificateChain(alias: String?): Array<X509Certificate> = arrayOf(identity.certificate)
    override fun getPrivateKey(alias: String?): PrivateKey = identity.privateKey
}

private object TrustEverything : X509TrustManager {
    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}

private fun socketFactory(identity: ClientIdentity): SSLSocketFactory {
    val context = SSLContext.getInstance("TLS")
    context.init(arrayOf(FixedKeyManager(identity)), arrayOf<TrustManager>(TrustEverything), null)
    return context.socketFactory
}

private fun openTls(identity: ClientIdentity, host: String, port: Int, timeoutMs: Int): SSLSocket {
    val raw = Socket()
    try {
        raw.connect(InetSocketAddress(host, port), timeoutMs)
    } catch (e: IOException) {
        raw.close()
        throw e
    }
    val socket = socketFactory(identity).createSocket(raw, host, port, true) as SSLSocket
    socket.soTimeout = timeoutMs
    try {
        socket.startHandshake()
    } catch (e: IOException) {
        socket.close()
        throw if (e is SSLException) NeedsPairingException() else e
    }
    return socket
}

class GooglePairing(private val identity: ClientIdentity, private val host: String, private val clientName: String) {
    private var socket: SSLSocket? = null
    private var input: BufferedInputStream? = null
    private var output: BufferedOutputStream? = null

    fun start() {
        val tls = openTls(identity, host, PAIR_PORT, 8000)
        socket = tls
        input = BufferedInputStream(tls.inputStream)
        output = BufferedOutputStream(tls.outputStream)
        send(Polo.pairingRequest(clientName))
        while (true) {
            val message = receive()
            when {
                message.has(Polo.PAIRING_REQUEST_ACK) -> send(Polo.options())
                message.has(Polo.OPTIONS) -> send(Polo.configuration())
                message.has(Polo.CONFIGURATION_ACK) -> return
                else -> throw PairingRejectedException("Resposta inesperada da TV")
            }
        }
    }

    fun finish(code: String): ByteArray {
        val tls = socket ?: throw IOException("Pareamento não iniciado")
        val serverKey = (tls.session.peerCertificates.firstOrNull() as? X509Certificate)?.publicKey as? RSAPublicKey
            ?: throw PairingRejectedException("Certificado da TV inesperado")
        val clientKey = identity.certificate.publicKey as RSAPublicKey
        val hash = PairingSecret.compute(
            clientKey.modulus,
            clientKey.publicExponent,
            serverKey.modulus,
            serverKey.publicExponent,
            code,
        ) ?: throw WrongCodeException()
        send(Polo.secret(hash))
        val reply = try {
            receive()
        } catch (e: WrongCodeException) {
            throw PairingRejectedException("A TV não aceitou o código")
        }
        if (!reply.has(Polo.SECRET_ACK)) throw PairingRejectedException("A TV não aceitou o código")
        close()
        return hash
    }

    fun close() {
        runCatching { socket?.close() }
        socket = null
    }

    private fun send(payload: ByteArray) {
        val out = output ?: throw IOException("Conexão fechada")
        out.write(Frames.encode(payload))
        out.flush()
    }

    private fun receive(): ProtoReader {
        val stream = input ?: throw IOException("Conexão fechada")
        val message = ProtoReader.parse(Frames.read(stream)) ?: throw PairingRejectedException("Mensagem inválida da TV")
        val status = message.int(2) ?: 200
        if (status != 200) {
            throw if (status == 402) WrongCodeException() else PairingRejectedException("A TV recusou o pareamento")
        }
        return message
    }

    private companion object {
        const val PAIR_PORT = 6467
    }
}

interface RemoteListener {
    fun onReady()
    fun onVolume(level: Int, max: Int, muted: Boolean)
    fun onPower(on: Boolean)
    fun onClosed(reason: String, needsPairing: Boolean)
}

class GoogleRemote(
    private val identity: ClientIdentity,
    private val host: String,
    private val listener: RemoteListener,
) {
    @Volatile private var socket: SSLSocket? = null
    @Volatile private var closed = false
    @Volatile private var imeCounter = 0
    @Volatile private var fieldCounter = 0
    @Volatile private var hasAppCounter = false
    @Volatile private var hasFieldCounter = false
    @Volatile var deviceName: String? = null
        private set
    private var features = Remote.WANTED_FEATURES
    private val writer = Executors.newSingleThreadExecutor { Thread(it, "gtv-writer").apply { isDaemon = true } }
    private var output: BufferedOutputStream? = null

    fun connect() {
        val tls = openTls(identity, host, REMOTE_PORT, CONNECT_TIMEOUT)
        tls.soTimeout = IDLE_TIMEOUT
        socket = tls
        output = BufferedOutputStream(tls.outputStream)
        val input = BufferedInputStream(tls.inputStream)
        val ready = CountDownLatch(1)
        var failure: Throwable? = null
        val thread = Thread({
            try {
                loop(input, ready)
            } catch (e: SocketTimeoutException) {
                failure = IOException("A TV parou de responder")
            } catch (e: IOException) {
                failure = if (started) e else NeedsPairingException()
            } catch (e: Throwable) {
                failure = e
            } finally {
                ready.countDown()
                finish(failure)
            }
        }, "gtv-reader")
        thread.isDaemon = true
        thread.start()
        if (!ready.await(CONNECT_TIMEOUT.toLong(), TimeUnit.MILLISECONDS) || !started) {
            val error = failure
            close()
            throw when {
                error is NeedsPairingException -> error
                error is IOException -> error
                else -> IOException("A TV não respondeu")
            }
        }
    }

    @Volatile private var started = false

    private fun loop(input: BufferedInputStream, ready: CountDownLatch) {
        while (!closed) {
            val message = ProtoReader.parse(Frames.read(input)) ?: continue
            when {
                message.has(Remote.CONFIGURE) -> {
                    val configure = message.message(Remote.CONFIGURE)
                    val supported = configure?.int(1) ?: Remote.WANTED_FEATURES
                    features = Remote.WANTED_FEATURES and supported
                    deviceName = configure?.message(2)?.string(1)
                    write(Remote.configureReply(features))
                }
                message.has(Remote.SET_ACTIVE) -> write(Remote.setActiveReply(features))
                message.has(Remote.PING_REQUEST) ->
                    write(Remote.pingReply(message.message(Remote.PING_REQUEST)?.int(1) ?: 0))
                message.has(Remote.IME_KEY_INJECT) -> {
                    val inject = message.message(Remote.IME_KEY_INJECT)
                    val app = inject?.message(1)?.int(1) ?: 0
                    val field = inject?.message(2)?.int(1) ?: 0
                    imeCounter = app
                    fieldCounter = field
                    hasAppCounter = app != 0
                    hasFieldCounter = field != 0
                }
                message.has(Remote.IME_SHOW_REQUEST) -> {
                    val field = message.message(Remote.IME_SHOW_REQUEST)?.message(2)?.int(1)
                    if (field != null) {
                        fieldCounter = field
                        hasFieldCounter = true
                    }
                }
                message.has(Remote.IME_BATCH_EDIT) -> {
                    val batch = message.message(Remote.IME_BATCH_EDIT)
                    if (!hasAppCounter) imeCounter = batch?.int(1) ?: imeCounter
                    if (!hasFieldCounter) fieldCounter = batch?.int(2) ?: fieldCounter
                }
                message.has(Remote.SET_VOLUME_LEVEL) -> {
                    val volume = message.message(Remote.SET_VOLUME_LEVEL)
                    listener.onVolume(
                        volume?.int(7) ?: 0,
                        volume?.int(6) ?: 0,
                        volume?.bool(8) ?: false,
                    )
                }
                message.has(Remote.START) -> {
                    val on = message.message(Remote.START)?.bool(1) ?: false
                    listener.onPower(on)
                    if (!started) {
                        started = true
                        ready.countDown()
                        listener.onReady()
                    }
                }
            }
        }
    }

    private fun finish(error: Throwable?) {
        if (closed) return
        closed = true
        runCatching { socket?.close() }
        writer.shutdown()
        if (!started) return
        val needs = error is NeedsPairingException
        listener.onClosed(error?.message ?: "A TV encerrou a conexão", needs)
    }

    private fun write(payload: ByteArray) {
        writer.execute {
            try {
                val out = output ?: return@execute
                out.write(Frames.encode(payload))
                out.flush()
            } catch (e: IOException) {
                runCatching { socket?.close() }
            }
        }
    }

    fun key(code: Int) = write(Remote.key(code))

    fun launch(link: String) = write(Remote.appLink(link))

    fun text(value: String) {
        if (value.isNotEmpty()) write(Remote.text(value, imeCounter, fieldCounter))
    }

    fun close() {
        closed = true
        runCatching { socket?.close() }
        writer.shutdown()
    }

    private companion object {
        const val REMOTE_PORT = 6466
        const val CONNECT_TIMEOUT = 8000
        const val IDLE_TIMEOUT = 20000
    }
}
