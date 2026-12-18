package com.smartisan.music.data.online

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * 网易云 HTTP 层：Cookie 会话、weapi/eapi 请求、JSON 解析。
 *
 * 与 APK 里的实现一致：固定 UA，Cookie 以字符串形式整体保存，响应里的 Set-Cookie 会被合并回会话。
 */
internal object NeteaseHttp {

    private const val WeapiHost = "music.163.com"
    private const val ConnectTimeoutMillis = 12_000
    private const val ReadTimeoutMillis = 20_000

    private val lock = Any()

    @Volatile
    private var cookieValue: String = ""

    fun cookie(): String = cookieValue

    fun updateCookie(raw: String?) {
        if (raw.isNullOrBlank()) return
        synchronized(lock) {
            cookieValue = mergeCookies(cookieValue, raw)
        }
    }

    fun replaceCookie(raw: String) {
        synchronized(lock) {
            cookieValue = mergeCookies("", raw)
        }
    }

    fun clearCookie() {
        synchronized(lock) {
            cookieValue = ""
        }
    }

    fun csrfToken(): String = cookieValue
        .split(';')
        .map(String::trim)
        .firstOrNull { it.startsWith("__csrf=") }
        ?.substringAfter('=')
        ?.takeIf(String::isNotBlank)
        ?: ""

    fun postWeapi(path: String, payload: JSONObject): JSONObject {
        // 网易云 web 加密通道的路径不带 "/api" 前缀：/api/v2/banner/get 要发到 /weapi/v2/banner/get。
        val weapiPath = if (path.startsWith("/api/")) path.removePrefix("/api") else path
        val url = "https://" + WeapiHost + "/weapi" + weapiPath + "?csrf_token=" + NeteaseCrypto.urlEncode(csrfToken())
        val body = NeteaseCrypto.weapiBody(payload.toString(), csrfToken())
        return post(url, body, eapi = false)
    }

    fun postEapi(host: String, path: String, payload: JSONObject, header: Map<String, String> = emptyMap()): JSONObject {
        val normalized = if (path.startsWith("/")) path else "/" + path
        val url = "https://" + host + "/eapi" + normalized
        val body = NeteaseCrypto.eapiBody(normalized, payload.toString())
        return post(url, body, eapi = true, header = header)
    }

    private fun post(
        url: String,
        body: String,
        eapi: Boolean,
        header: Map<String, String> = emptyMap(),
    ): JSONObject {
        val connection = openConnection(url)
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            header.forEach { (key, value) -> connection.setRequestProperty(key, value) }
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException(
                    if (eapi) {
                        "NetEase EAPI request failed: HTTP $code"
                    } else {
                        "NetEase WEAPI request failed: HTTP $code"
                    },
                )
            }
            captureCookies(connection)
            val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            if (text.isBlank()) {
                throw IOException("NetEase empty response: HTTP $code url=$url")
            }
            return JSONObject(text)
        } finally {
            connection.disconnect()
        }
    }

    fun getJson(url: String): JSONObject {
        val connection = openConnection(url)
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("NetEase request failed: HTTP $code")
            captureCookies(connection)
            val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return JSONObject(text)
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = ConnectTimeoutMillis
            readTimeout = ReadTimeoutMillis
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", NeteaseCrypto.UserAgent)
            setRequestProperty("Referer", "https://music.163.com/")
            val cookie = cookieValue
            if (cookie.isNotEmpty()) setRequestProperty("Cookie", cookie)
        }

    private fun captureCookies(connection: HttpURLConnection) {
        val headers = connection.headerFields ?: return
        val setCookies = headers.entries
            .filter { it.key != null && it.key.equals("Set-Cookie", ignoreCase = true) }
            .flatMap { it.value.orEmpty() }
        setCookies.forEach(::updateCookie)
    }

    private fun mergeCookies(existing: String, incoming: String): String {
        val pairs = LinkedHashMap<String, String>()
        listOf(existing, incoming).forEach { raw ->
            raw.split(';').forEach { segment ->
                val item = segment.trim()
                if (item.isEmpty()) return@forEach
                val index = item.indexOf('=')
                if (index <= 0) return@forEach
                val key = item.substring(0, index).trim()
                val value = item.substring(index + 1).trim()
                if (key.isEmpty()) return@forEach
                pairs[key] = value
            }
        }
        return pairs.entries.joinToString("; ") { (key, value) -> "$key=$value" }
    }
}
