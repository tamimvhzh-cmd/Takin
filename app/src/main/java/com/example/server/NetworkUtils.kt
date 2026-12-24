package com.example.server

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address
import java.net.NetworkInterface

object NetworkUtils {

    fun findLocalIpAddress(): Pair<String, Boolean> {
        val candidates = ArrayList<Pair<String, Int>>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                val name = intf.name.lowercase()
                val priority = when {
                    name.startsWith("wlan") -> 100
                    name.startsWith("ap") || name.startsWith("swlan") -> 95
                    name.startsWith("eth") -> 90
                    name.startsWith("rndis") || name.startsWith("usb") -> 80
                    name.startsWith("rmnet") || name.startsWith("ccmni") -> 40
                    else -> 50
                }
                for (addr in intf.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        val ip = addr.hostAddress ?: continue
                        val isPrivate = ip.startsWith("192.168.") || ip.startsWith("10.") ||
                            ip.startsWith("172.")
                        val bonus = if (isPrivate) 20 else 0
                        candidates.add(ip to (priority + bonus))
                    }
                }
            }
        }
        val best = candidates.maxByOrNull { it.second }
        return if (best != null) {
            best.first to true
        } else {
            "127.0.0.1" to false
        }
    }

    fun isWifiActive(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}
