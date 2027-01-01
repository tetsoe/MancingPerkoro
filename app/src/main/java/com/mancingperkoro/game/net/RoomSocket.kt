package com.mancingperkoro.game.net

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** WebSocket link to the pond room Durable Object. */
class RoomSocket(base: String, token: String, map: String = "kota") {
    interface Listener {
        fun onMessage(msg: JSONObject)
        fun onClosed(reason: String, code: Int)
    }

    private val url = Api.wsUrl(base, token, map)
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    private var socket: WebSocket? = null
    private var closed = false

    fun connect(listener: Listener) {
        val request = Request.Builder().url(url).build()
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    listener.onMessage(JSONObject(text))
                } catch (_: Exception) {
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!closed) listener.onClosed(reason.ifBlank { "closed" }, code)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!closed) listener.onClosed(t.message ?: "failure", 0)
            }
        })
    }

    fun send(msg: JSONObject): Boolean = socket?.send(msg.toString()) == true

    fun close() {
        closed = true
        socket?.close(1000, "bye")
        socket = null
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }
}
