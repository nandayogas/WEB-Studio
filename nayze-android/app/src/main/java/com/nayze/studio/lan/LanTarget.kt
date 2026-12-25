package com.nayze.studio.lan

/**
 * Alamat dev server di LAN. Hanya bisa dibuat lewat [parse] sehingga selalu valid.
 */
data class LanTarget(
    val scheme: String,
    val host: String,
    val port: Int,
) {
    /** URL dengan path, misalnya http://192.168.1.5:3000/ */
    fun url(path: String = "/"): String = "$scheme://${hostForUrl()}:$port$path"

    /** IPv6 harus dibungkus kurung siku di URL. */
    fun hostForUrl(): String = if (host.contains(':')) "[$host]" else host

    /** True jika host termasuk alamat privat atau lokal. Dipakai untuk peringatan. */
    val isLanHost: Boolean get() = isPrivateHost(host)

    /** Membandingkan host dari URI WebView. WebView memakai kurung siku untuk IPv6. */
    fun matchesHost(uriHost: String?): Boolean {
        if (uriHost == null) return false
        return uriHost.trim('[', ']').equals(host, ignoreCase = true)
    }

    companion object {
        private val SCHEME = Regex("^(https?)://", RegexOption.IGNORE_CASE)

        fun parse(raw: String): ParseResult {
            var rest = raw.trim()
            if (rest.isEmpty()) return ParseResult.Error(ParseError.EMPTY)

            var scheme = "http"
            SCHEME.find(rest)?.let { match ->
                scheme = match.groupValues[1].lowercase()
                rest = rest.substring(match.value.length)
            }
            if (rest.endsWith("/")) rest = rest.dropLast(1)
            if (rest.contains('/')) return ParseResult.Error(ParseError.HAS_PATH)

            val host: String
            val portText: String
            if (rest.startsWith("[")) {
                val end = rest.indexOf(']')
                if (end < 0) return ParseResult.Error(ParseError.INVALID_HOST)
                host = rest.substring(1, end)
                val after = rest.substring(end + 1)
                if (!after.startsWith(":")) return ParseResult.Error(ParseError.PORT_MISSING)
                portText = after.substring(1)
            } else {
                val idx = rest.lastIndexOf(':')
                if (idx < 0) return ParseResult.Error(ParseError.PORT_MISSING)
                host = rest.substring(0, idx)
                portText = rest.substring(idx + 1)
            }

            if (!isValidHost(host)) return ParseResult.Error(ParseError.INVALID_HOST)
            val port = portText.toIntOrNull()
            if (port == null || port !in 1..65535) return ParseResult.Error(ParseError.INVALID_PORT)

            return ParseResult.Ok(LanTarget(scheme, host, port))
        }
    }
}

enum class ParseError(val message: String) {
    EMPTY("Isi alamat dulu, misalnya 192.168.1.5:3000."),
    HAS_PATH("Isi hanya host dan port, tanpa path."),
    PORT_MISSING("Port wajib diisi, misalnya :3000."),
    INVALID_HOST("Host tidak valid."),
    INVALID_PORT("Port harus angka antara 1 dan 65535."),
}

sealed interface ParseResult {
    data class Ok(val target: LanTarget) : ParseResult
    data class Error(val reason: ParseError) : ParseResult
}

private val IPV4 = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")
private val IPV6 = Regex("^[0-9A-Fa-f:]+$")
private val HOSTNAME = Regex("^[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?(\\.[A-Za-z0-9]([A-Za-z0-9-]{0,61}[A-Za-z0-9])?)*$")

internal fun isValidHost(host: String): Boolean {
    if (host.isEmpty()) return false
    if (host.contains(':')) return IPV6.matches(host)
    IPV4.matchEntire(host)?.let { match ->
        return match.groupValues.drop(1).all { it.toInt() <= 255 }
    }
    return HOSTNAME.matches(host)
}

internal fun isPrivateHost(host: String): Boolean {
    val h = host.lowercase()
    if (h == "localhost" || h.endsWith(".local")) return true
    if (h.contains(':')) {
        return h == "::1" || h.startsWith("fe80") || h.startsWith("fc") || h.startsWith("fd")
    }
    val match = IPV4.matchEntire(h) ?: return false
    val a = match.groupValues[1].toInt()
    val b = match.groupValues[2].toInt()
    return a == 10 ||
        a == 127 ||
        (a == 192 && b == 168) ||
        (a == 172 && b in 16..31) ||
        (a == 169 && b == 254)
}
