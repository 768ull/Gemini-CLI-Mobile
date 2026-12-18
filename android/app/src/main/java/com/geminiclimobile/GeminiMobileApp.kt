package com.geminiclimobile

import android.app.Application
import android.net.ConnectivityManager
import id.or.oo.pr.engine.NetworkDns
import id.or.oo.pr.engine.ProotHost
import id.or.oo.pr.session.PrBootstrap
import java.io.File
import java.net.Inet6Address
import kotlin.jvm.JvmName

class GeminiMobileApp : Application(), ProotHost {

    override val prefixDir: File
        get() = File(filesDir, "usr")

    override val homeDir: File
        get() = File(filesDir, "home")

    @get:JvmName("getProotPackageName")
    override val packageName: String
        get() = super.getPackageName()

    @get:JvmName("getProotCacheDir")
    override val cacheDir: File
        get() = super.getCacheDir()

    override val dnsServers: List<String>
        get() {
            val connectivity = getSystemService(ConnectivityManager::class.java)
                ?: return emptyList()
            val network = connectivity.activeNetwork ?: return emptyList()
            val link = connectivity.getLinkProperties(network) ?: return emptyList()
            val hasIpv6DefaultRoute = link.routes.any {
                it.destination.prefixLength == 0 && it.destination.address is Inet6Address
            }
            return NetworkDns.usableServers(link.dnsServers, hasIpv6DefaultRoute)
        }

    @Volatile
    var bootstrapSucceeded: Boolean = false
        private set

    override fun onCreate() {
        super.onCreate()
        bootstrapSucceeded = PrBootstrap(this, this, BOOTSTRAP_VERSION).run()
    }

    private companion object {
        const val BOOTSTRAP_VERSION = 1
    }
}
