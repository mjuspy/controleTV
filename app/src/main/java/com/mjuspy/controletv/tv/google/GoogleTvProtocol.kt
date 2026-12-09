package com.mjuspy.controletv.tv.google

import java.math.BigInteger
import java.security.MessageDigest

object PairingSecret {

    fun compute(
        clientModulus: BigInteger,
        clientExponent: BigInteger,
        serverModulus: BigInteger,
        serverExponent: BigInteger,
        code: String,
    ): ByteArray? {
        val clean = code.trim()
        if (clean.length != 6 || !clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        val bytes = ByteArray(3) { clean.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(unsigned(clientModulus))
        digest.update(unsigned(clientExponent))
        digest.update(unsigned(serverModulus))
        digest.update(unsigned(serverExponent))
        digest.update(bytes, 1, 2)
        val hash = digest.digest()
        return if (hash[0] == bytes[0]) hash else null
    }

    private fun unsigned(value: BigInteger): ByteArray {
        val raw = value.toByteArray()
        return if (raw.size > 1 && raw[0] == 0.toByte()) raw.copyOfRange(1, raw.size) else raw
    }
}

object Polo {
    private const val VERSION = 2
    private const val STATUS_OK = 200
    private const val ENCODING_HEX = 3
    private const val SYMBOL_LENGTH = 6
    private const val ROLE_INPUT = 1

    const val PAIRING_REQUEST_ACK = 11
    const val OPTIONS = 20
    const val CONFIGURATION_ACK = 31
    const val SECRET_ACK = 41

    private fun outer(build: ProtoWriter.() -> Unit): ByteArray {
        val writer = ProtoWriter().int(1, VERSION).int(2, STATUS_OK)
        writer.build()
        return writer.toBytes()
    }

    fun pairingRequest(clientName: String): ByteArray = outer {
        message(10, ProtoWriter().string(1, "atvremote").string(2, clientName))
    }

    fun options(): ByteArray = outer {
        message(20, ProtoWriter().message(1, encoding()).int(3, ROLE_INPUT))
    }

    fun configuration(): ByteArray = outer {
        message(30, ProtoWriter().message(1, encoding()).int(2, ROLE_INPUT))
    }

    fun secret(hash: ByteArray): ByteArray = outer {
        message(40, ProtoWriter().bytes(1, hash))
    }

    private fun encoding() = ProtoWriter().int(1, ENCODING_HEX).int(2, SYMBOL_LENGTH)
}

object Remote {
    const val FEATURE_PING = 1
    const val FEATURE_KEY = 2
    const val FEATURE_IME = 4
    const val FEATURE_POWER = 32
    const val FEATURE_VOLUME = 64
    const val FEATURE_APP_LINK = 512
    const val WANTED_FEATURES =
        FEATURE_PING or FEATURE_KEY or FEATURE_IME or FEATURE_POWER or FEATURE_VOLUME or FEATURE_APP_LINK

    const val CONFIGURE = 1
    const val SET_ACTIVE = 2
    const val ERROR = 3
    const val PING_REQUEST = 8
    const val IME_KEY_INJECT = 20
    const val IME_BATCH_EDIT = 21
    const val IME_SHOW_REQUEST = 22
    const val START = 40
    const val SET_VOLUME_LEVEL = 50

    private const val DIRECTION_SHORT = 3

    fun configureReply(features: Int): ByteArray = ProtoWriter()
        .message(
            1,
            ProtoWriter()
                .int(1, features)
                .message(2, ProtoWriter().int(3, 1).string(4, "1").string(5, "atvremote").string(6, "1.0.0")),
        )
        .toBytes()

    fun setActiveReply(features: Int): ByteArray = ProtoWriter().message(2, ProtoWriter().int(1, features)).toBytes()

    fun pingReply(value: Int): ByteArray = ProtoWriter().message(9, ProtoWriter().int(1, value)).toBytes()

    fun key(code: Int): ByteArray =
        ProtoWriter().message(10, ProtoWriter().int(1, code).int(2, DIRECTION_SHORT)).toBytes()

    fun appLink(link: String): ByteArray = ProtoWriter().message(90, ProtoWriter().string(1, link)).toBytes()

    fun text(value: String, imeCounter: Int, fieldCounter: Int): ByteArray {
        val length = value.length
        val edit = ProtoWriter()
            .int(1, 1)
            .message(2, ProtoWriter().int(1, length).int(2, length).string(3, value))
        val batch = ProtoWriter().int(1, imeCounter).int(2, fieldCounter).message(3, edit)
        return ProtoWriter().message(21, batch).toBytes()
    }
}

object Keys {
    const val HOME = 3
    const val BACK = 4
    const val UP = 19
    const val DOWN = 20
    const val LEFT = 21
    const val RIGHT = 22
    const val CENTER = 23
    const val VOLUME_UP = 24
    const val VOLUME_DOWN = 25
    const val POWER = 26
    const val ENTER = 66
    const val DEL = 67
    const val MINUS = 69
    const val MENU = 82
    const val PLAY_PAUSE = 85
    const val STOP = 86
    const val REWIND = 89
    const val FAST_FORWARD = 90
    const val MUTE = 164
    const val INFO = 165
    const val CHANNEL_UP = 166
    const val CHANNEL_DOWN = 167
    const val GUIDE = 172
    const val SETTINGS = 176
    const val TV_INPUT = 178
    const val PROG_RED = 183
    const val PROG_GREEN = 184
    const val PROG_YELLOW = 185
    const val PROG_BLUE = 186
    const val PLAY = 126
    const val PAUSE = 127

    private const val DIGIT_0 = 7

    fun byName(name: String): Int? = when (name) {
        "UP" -> UP
        "DOWN" -> DOWN
        "LEFT" -> LEFT
        "RIGHT" -> RIGHT
        "ENTER" -> CENTER
        "BACK" -> BACK
        "HOME" -> HOME
        "MENU" -> MENU
        "DASH" -> MINUS
        "RED" -> PROG_RED
        "GREEN" -> PROG_GREEN
        "YELLOW" -> PROG_YELLOW
        "BLUE" -> PROG_BLUE
        "INFO" -> INFO
        "GUIDE" -> GUIDE
        else -> name.singleOrNull()?.takeIf { it in '0'..'9' }?.let { DIGIT_0 + (it - '0') }
    }
}

object GoogleApps {
    val list = listOf(
        "YouTube" to "https://www.youtube.com",
        "Netflix" to "netflix://",
        "Prime Video" to "https://app.primevideo.com",
        "Disney+" to "https://www.disneyplus.com",
        "Globoplay" to "market://launch?id=com.globo.globotv",
        "Spotify" to "spotify://",
        "Max" to "https://play.hbomax.com",
        "Plex" to "plex://",
    )

    val inputs = listOf(
        "HDMI 1" to 243,
        "HDMI 2" to 244,
        "HDMI 3" to 245,
        "HDMI 4" to 246,
    )
}
