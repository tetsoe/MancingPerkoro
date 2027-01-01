package com.mancingperkoro.game.net

import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class ApiException(message: String) : IOException(message)

/** Small HTTPS JSON client for account endpoints. Call from a background thread. */
object Api {
    const val DEFAULT_TIMEOUT_MS = 8000

    fun normalizeBase(input: String): String {
        var s = input.trim().trimEnd('/')
        if (s.isEmpty()) return ""
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "https://$s"
        return s
    }

    fun wsUrl(base: String, token: String): String {
        val b = normalizeBase(base)
        val wsBase = when {
            b.startsWith("https://") -> "wss://" + b.removePrefix("https://")
            b.startsWith("http://") -> "ws://" + b.removePrefix("http://")
            else -> "wss://$b"
        }
        return "$wsBase/ws?token=${java.net.URLEncoder.encode(token, "UTF-8")}"
    }

    fun register(base: String, username: String, password: String, terms: Boolean, gmCode: String): JSONObject {
        val body = JSONObject()
            .put("username", username)
            .put("password", password)
            .put("acceptTerms", terms)
        if (gmCode.isNotBlank()) body.put("gmCode", gmCode.trim())
        return post("${normalizeBase(base)}/api/register", body)
    }

    fun login(base: String, username: String, password: String): JSONObject {
        val body = JSONObject().put("username", username).put("password", password)
        return post("${normalizeBase(base)}/api/login", body)
    }

    private fun post(url: String, body: JSONObject): JSONObject {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = DEFAULT_TIMEOUT_MS
                readTimeout = DEFAULT_TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
            val json = if (text.isBlank()) JSONObject() else JSONObject(text)
            if (code !in 200..299) throw ApiException(json.optString("error", "Server lagi bermasalah (kode $code)."))
            return json
        } catch (e: ApiException) {
            throw e
        } catch (e: IOException) {
            throw ApiException("Gak bisa nyambung ke server. Cek internet kamu ya.")
        } catch (e: Exception) {
            throw ApiException("Balasan server gak kebaca. Coba lagi ya.")
        } finally {
            conn?.disconnect()
        }
    }
}
