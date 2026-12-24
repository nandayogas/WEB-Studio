package com.webstudio.runtime

import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

/** Pengelolaan port lokal (PRD 5.11). Hanya memakai loopback 127.0.0.1. */
object PortManager {
    private val LOOPBACK: InetAddress = InetAddress.getByName("127.0.0.1")

    /** Port bebas jika bisa di-bind sekarang. */
    fun isFree(port: Int): Boolean {
        if (port !in 1..65535) return false
        return try {
            ServerSocket().use { it.bind(InetSocketAddress(LOOPBACK, port)) }
            true
        } catch (e: IOException) {
            false
        }
    }

    /** Ada yang mendengarkan di port ini. Dipakai untuk menentukan layanan sudah siap. */
    fun isListening(port: Int): Boolean {
        return try {
            Socket().use { it.connect(InetSocketAddress(LOOPBACK, port), 200) }
            true
        } catch (e: IOException) {
            false
        }
    }

    /** Memakai [preferred] jika bebas; jika tidak, meminta port bebas dari sistem. */
    fun pickFree(preferred: Int? = null): Int {
        if (preferred != null && isFree(preferred)) return preferred
        return ServerSocket(0, 0, LOOPBACK).use { it.localPort }
    }
}
