package com.mjuspy.controletv.tv.google

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.mjuspy.controletv.tv.FoundTv
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

object GoogleTvDiscovery {

    private const val SERVICE_TYPE = "_androidtvremote2._tcp."

    suspend fun search(context: Context): List<FoundTv> = withContext(Dispatchers.IO) {
        val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager
        val queue = LinkedBlockingQueue<NsdServiceInfo>()
        val found = LinkedHashMap<String, FoundTv>()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                queue.add(serviceInfo)
            }
        }
        try {
            nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
            val deadline = System.currentTimeMillis() + 4000
            while (System.currentTimeMillis() < deadline) {
                val info = queue.poll(300, TimeUnit.MILLISECONDS) ?: continue
                val resolved = resolve(nsd, info) ?: continue
                val address = resolved.host as? Inet4Address ?: continue
                val ip = address.hostAddress ?: continue
                if (ip !in found) found[ip] = FoundTv(ip, resolved.serviceName ?: "Google TV")
            }
        } catch (e: RuntimeException) {
            found.size
        } finally {
            runCatching { nsd.stopServiceDiscovery(listener) }
        }
        found.values.toList()
    }

    private suspend fun resolve(nsd: NsdManager, info: NsdServiceInfo): NsdServiceInfo? {
        val done = CompletableDeferred<NsdServiceInfo?>()
        try {
            nsd.resolveService(info, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    done.complete(null)
                }

                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    done.complete(serviceInfo)
                }
            })
        } catch (e: RuntimeException) {
            return null
        }
        return withTimeoutOrNull(2000) { done.await() }
    }
}
