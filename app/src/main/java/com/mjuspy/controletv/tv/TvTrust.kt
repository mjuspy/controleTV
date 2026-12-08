package com.mjuspy.controletv.tv

import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.X509TrustManager

class TvTrustManager(private val store: TvStore, private val host: String) : X509TrustManager {

    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        throw CertificateException("Não suportado")
    }

    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        if (chain.isNullOrEmpty()) throw CertificateException("A TV não enviou certificado")
        val prints = chain.map { fingerprint(it) }
        if (prints.any { it in LG_FINGERPRINTS }) return
        val pinned = store.pinnedFingerprint(host)
        if (pinned == null) {
            store.savePinnedFingerprint(host, prints.first())
            return
        }
        if (pinned in prints) return
        throw CertificateException("O certificado da TV mudou")
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()

    fun socketFactory(): SSLSocketFactory {
        val context = SSLContext.getInstance("TLS")
        context.init(null, arrayOf(this), SecureRandom())
        return context.socketFactory
    }

    private fun fingerprint(cert: X509Certificate): String =
        MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString("") { "%02X".format(it) }

    private companion object {
        val LG_FINGERPRINTS = setOf(
            "E2BD6464D3F51C1B95B7697D9D6773C33D9412EBA0299C568C34937D3FE68AA0",
            "11C5B1C5907750ABB9DA2A6665CCCE2BB288A583F45A3339E71F87BF2F808552",
        )
    }
}
