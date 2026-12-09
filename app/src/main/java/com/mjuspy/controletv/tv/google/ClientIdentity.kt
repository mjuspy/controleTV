package com.mjuspy.controletv.tv.google

import java.io.ByteArrayInputStream
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

class ClientIdentity(val privateKey: PrivateKey, val certificate: X509Certificate) {

    fun serialize(): String {
        val encoder = Base64.getEncoder()
        return encoder.encodeToString(privateKey.encoded) + ":" + encoder.encodeToString(certificate.encoded)
    }

    companion object {
        fun restore(text: String): ClientIdentity? = runCatching {
            val (key, cert) = text.split(':')
            val decoder = Base64.getDecoder()
            val privateKey = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(decoder.decode(key)))
            val certificate = CertificateFactory.getInstance("X.509")
                .generateCertificate(ByteArrayInputStream(decoder.decode(cert))) as X509Certificate
            ClientIdentity(privateKey, certificate)
        }.getOrNull()

        fun generate(name: String = "atvremote", now: Date = Date()): ClientIdentity {
            val generator = KeyPairGenerator.getInstance("RSA")
            generator.initialize(2048)
            val pair = generator.generateKeyPair()

            val nameDer = sequence(set(sequence(oid(OID_CN), tagged(0x0C, name.toByteArray(Charsets.UTF_8)))))
            val signatureAlgorithm = sequence(oid(OID_SHA256_RSA), byteArrayOf(0x05, 0x00))
            val validity = sequence(utcTime(now), utcTime(plusYears(now, 10)))
            val basicConstraints = sequence(
                oid(OID_BASIC_CONSTRAINTS),
                tagged(0x04, sequence(byteArrayOf(0x01, 0x01, 0xFF.toByte()), byteArrayOf(0x02, 0x01, 0x00))),
            )
            val alternativeName = sequence(
                oid(OID_SUBJECT_ALT_NAME),
                tagged(0x04, sequence(tagged(0x82, name.toByteArray(Charsets.UTF_8)))),
            )
            val extensions = tagged(0xA3, sequence(basicConstraints, alternativeName))

            val tbs = sequence(
                tagged(0xA0, byteArrayOf(0x02, 0x01, 0x02)),
                byteArrayOf(0x02, 0x02, 0x03, 0xE8.toByte()),
                signatureAlgorithm,
                nameDer,
                validity,
                nameDer,
                pair.public.encoded,
                extensions,
            )

            val signer = Signature.getInstance("SHA256withRSA")
            signer.initSign(pair.private)
            signer.update(tbs)
            val signature = signer.sign()

            val der = sequence(tbs, signatureAlgorithm, tagged(0x03, byteArrayOf(0x00) + signature))
            val certificate = CertificateFactory.getInstance("X.509")
                .generateCertificate(ByteArrayInputStream(der)) as X509Certificate
            return ClientIdentity(pair.private, certificate)
        }

        private val OID_CN = byteArrayOf(0x55, 0x04, 0x03)
        private val OID_BASIC_CONSTRAINTS = byteArrayOf(0x55, 0x1D, 0x13)
        private val OID_SUBJECT_ALT_NAME = byteArrayOf(0x55, 0x1D, 0x11)
        private val OID_SHA256_RSA = byteArrayOf(0x2A, 0x86.toByte(), 0x48, 0x86.toByte(), 0xF7.toByte(), 0x0D, 0x01, 0x01, 0x0B)

        private fun plusYears(from: Date, years: Int): Date {
            val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            calendar.time = from
            calendar.add(Calendar.YEAR, years)
            return calendar.time
        }

        private fun utcTime(date: Date): ByteArray {
            val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            calendar.time = date
            val text = "%02d%02d%02d%02d%02d%02dZ".format(
                calendar.get(Calendar.YEAR) % 100,
                calendar.get(Calendar.MONTH) + 1,
                calendar.get(Calendar.DAY_OF_MONTH),
                calendar.get(Calendar.HOUR_OF_DAY),
                calendar.get(Calendar.MINUTE),
                calendar.get(Calendar.SECOND),
            )
            return tagged(0x17, text.toByteArray(Charsets.US_ASCII))
        }

        private fun oid(body: ByteArray) = tagged(0x06, body)

        private fun sequence(vararg parts: ByteArray) = tagged(0x30, concat(parts))

        private fun set(vararg parts: ByteArray) = tagged(0x31, concat(parts))

        private fun concat(parts: Array<out ByteArray>): ByteArray {
            var size = 0
            parts.forEach { size += it.size }
            val out = ByteArray(size)
            var pos = 0
            parts.forEach {
                it.copyInto(out, pos)
                pos += it.size
            }
            return out
        }

        private fun tagged(tag: Int, content: ByteArray): ByteArray {
            val length = content.size
            val header = when {
                length < 0x80 -> byteArrayOf(tag.toByte(), length.toByte())
                length < 0x100 -> byteArrayOf(tag.toByte(), 0x81.toByte(), length.toByte())
                else -> byteArrayOf(tag.toByte(), 0x82.toByte(), (length shr 8).toByte(), length.toByte())
            }
            return header + content
        }
    }
}
