package com.iptv.player.data

import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/**
 * Shared OkHttpClient with optional DNS over HTTPS (DoH):
 * Cloudflare (1.1.1.1) -> Google (8.8.8.8) -> System DNS fallback.
 * Falls back transparently to system DNS for local/LAN hosts or if DoH fails.
 */
object DohClient {

    @Volatile
    var enabled: Boolean = true

    private val bootstrap: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private val cloudflare: Dns by lazy {
        DnsOverHttps.Builder()
            .client(bootstrap)
            .url("https://cloudflare-dns.com/dns-query".toHttpUrl())
            .bootstrapDnsHosts(
                InetAddress.getByName("1.1.1.1"),
                InetAddress.getByName("1.0.0.1"),
            )
            .includeIPv6(false)
            .build()
    }

    private val google: Dns by lazy {
        DnsOverHttps.Builder()
            .client(bootstrap)
            .url("https://dns.google/dns-query".toHttpUrl())
            .bootstrapDnsHosts(
                InetAddress.getByName("8.8.8.8"),
                InetAddress.getByName("8.8.4.4"),
            )
            .includeIPv6(false)
            .build()
    }

    private fun isLocalOrIp(hostname: String): Boolean {
        if (hostname.equals("localhost", ignoreCase = true) || hostname.endsWith(".local", ignoreCase = true)) {
            return true
        }
        val parts = hostname.split('.')
        if (parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 }) return true
        return hostname.contains(':')
    }

    private val fallbackDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            if (!enabled || isLocalOrIp(hostname)) {
                return Dns.SYSTEM.lookup(hostname)
            }
            return try {
                cloudflare.lookup(hostname).ifEmpty { throw UnknownHostException(hostname) }
            } catch (_: Exception) {
                try {
                    google.lookup(hostname).ifEmpty { throw UnknownHostException(hostname) }
                } catch (_: Exception) {
                    Dns.SYSTEM.lookup(hostname)
                }
            }
        }
    }

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(fallbackDns)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }
}
