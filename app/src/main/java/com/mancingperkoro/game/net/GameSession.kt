package com.mancingperkoro.game.net

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.mancingperkoro.game.BuildConfig
import com.mancingperkoro.game.game.FishTable
import com.mancingperkoro.game.game.Progression
import com.mancingperkoro.game.model.FishCatch
import com.mancingperkoro.game.model.GmPlayer
import com.mancingperkoro.game.model.PlayerState
import com.mancingperkoro.game.model.RemotePlayer
import org.json.JSONObject
import java.util.Random
import java.util.concurrent.Executors

/**
 * Holds the player data, the account actions and the live map connection.
 * Online, the server is the source of truth. When the server cannot be reached
 * the fishing loop keeps working with a local save.
 */
class GameSession(context: Context) {
    sealed class Event {
        object ConnectionChanged : Event()
        object PlayersChanged : Event()
        object StateUpdated : Event()
        data class Caught(val fish: FishCatch, val levelUps: Int) : Event()
        data class CatchFull(val message: String) : Event()
        data class Sold(val amount: Int) : Event()
        data class Toast(val message: String) : Event()
        data class Chat(val from: String, val isGm: Boolean, val text: String, val title: String) : Event()
        data class GmList(val players: List<GmPlayer>) : Event()
        object AuthExpired : Event()
        object Kicked : Event()
        data class MapChanged(val map: String) : Event()
    }

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private val rng = Random()
    private val io = Executors.newSingleThreadExecutor()

    val state = PlayerState()
    val others: MutableList<RemotePlayer> = mutableListOf()
    var onlineCount: Int = 1
    var online: Boolean = false
        private set
    var inWorld: Boolean = false
        private set
    var currentMap: String = "kota"
        private set
    var stopped: Boolean = false
        private set
    val serverUrl: String = BuildConfig.SERVER_URL
    var onEvent: ((Event) -> Unit)? = null

    private var token: String? = prefs.getString(KEY_TOKEN, null)
    private var socket: RoomSocket? = null
    private var retryScheduled = false
    private var pendingCatch = false
    private var pendingSell = false

    fun hasSavedLogin(): Boolean = !token.isNullOrBlank() && prefs.getString(KEY_USER, null) != null

    fun savedUsername(): String = prefs.getString(KEY_USER, "") ?: ""

    /** Stores a fresh session after login or register. */
    fun adoptSession(username: String, token: String, player: PlayerState) {
        this.token = token
        prefs.edit().putString(KEY_TOKEN, token).putString(KEY_USER, username).apply()
        state.copyFrom(player)
        if (state.username.isBlank()) state.username = username
        if (state.px == 0f && state.py == 0f) {
            state.px = 800f
            state.py = 600f
        }
        currentMap = state.map
        savePlayer()
    }

    fun loadSavedPlayer(): Boolean {
        val raw = prefs.getString(KEY_PLAYER, null) ?: return false
        return try {
            state.copyFrom(PlayerState.fromJson(JSONObject(raw)))
            currentMap = state.map
            true
        } catch (_: Exception) {
            false
        }
    }

    fun savePlayer() {
        prefs.edit().putString(KEY_PLAYER, state.toJson().toString()).apply()
    }

    /** Connects to the current map room. */
    fun enterWorld() {
        stopped = false
        inWorld = true
        if (state.username.isBlank()) state.username = savedUsername()
        currentMap = state.map
        tryConnect()
    }

    /** Leaves the map room but keeps the login. */
    fun leaveWorld() {
        inWorld = false
        stopped = true
        main.removeCallbacksAndMessages(null)
        socket?.close()
        socket = null
        online = false
        retryScheduled = false
        emit(Event.ConnectionChanged)
    }

    fun stop() {
        inWorld = false
        stopped = true
        main.removeCallbacksAndMessages(null)
        socket?.close()
        socket = null
        online = false
    }

    fun logout() {
        stop()
        prefs.edit().remove(KEY_TOKEN).remove(KEY_USER).remove(KEY_PLAYER).apply()
        token = null
    }

    private fun tryConnect() {
        val t = token
        if (t.isNullOrBlank()) {
            online = false
            emit(Event.ConnectionChanged)
            return
        }
        socket?.close()
        val s = RoomSocket(serverUrl, t, currentMap)
        socket = s
        s.connect(object : RoomSocket.Listener {
            override fun onMessage(msg: JSONObject) {
                main.post { handleMessage(msg) }
            }

            override fun onClosed(reason: String, code: Int) {
                main.post { onSocketClosed(code, reason) }
            }
        })
    }

    private fun onSocketClosed(code: Int, reason: String) {
        if (stopped || !inWorld) return
        online = false
        if (code == KICK_CODE) {
            emit(Event.Kicked)
            return
        }
        emit(Event.ConnectionChanged)
        scheduleRetry()
    }

    private fun scheduleRetry() {
        if (retryScheduled || stopped || token.isNullOrBlank()) return
        retryScheduled = true
        main.postDelayed({
            retryScheduled = false
            if (!stopped && inWorld && !online) tryConnect()
        }, RETRY_MS)
    }

    private fun handleMessage(msg: JSONObject) {
        when (msg.optString("t")) {
            "welcome" -> {
                val w = Protocol.parseWelcome(msg)
                w.player?.let { state.copyFrom(it) }
                if (w.map.isNotBlank()) {
                    currentMap = w.map
                    if (state.map != w.map) state.map = w.map
                }
                others.clear()
                others.addAll(w.players)
                onlineCount = w.online
                online = true
                savePlayer()
                emit(Event.ConnectionChanged)
                emit(Event.PlayersChanged)
                emit(Event.StateUpdated)
            }
            "players" -> {
                others.clear()
                others.addAll(Protocol.parsePlayers(msg.optJSONArray("players")))
                onlineCount = msg.optInt("online", others.size + 1)
                emit(Event.PlayersChanged)
            }
            "caught" -> {
                val fish = Protocol.parseFish(msg)
                val oldLevel = state.level
                Protocol.parsePlayer(msg)?.let { state.copyFrom(it) }
                if (fish != null) {
                    val levels = state.level - oldLevel
                    savePlayer()
                    pendingCatch = false
                    emit(Event.Caught(fish, levels))
                    emit(Event.StateUpdated)
                }
            }
            "catch_failed" -> {
                pendingCatch = false
                emit(Event.CatchFull(Protocol.errorMessage(msg)))
            }
            "sold" -> {
                val amount = msg.optInt("amount", 0)
                Protocol.parsePlayer(msg)?.let { state.copyFrom(it) }
                if (msg.optJSONObject("player") == null) state.basket.clear()
                savePlayer()
                pendingSell = false
                emit(Event.Sold(amount))
                emit(Event.StateUpdated)
            }
            "chat" -> {
                val chat = Protocol.parseChat(msg)
                if (chat.text.isNotBlank()) emit(Event.Chat(chat.from, chat.isGm, chat.text, chat.title))
            }
            "gm_list" -> emit(Event.GmList(Protocol.parseGmList(msg)))
            "gm_denied" -> emit(Event.Toast("Aksi itu khusus moderator."))
            "sys" -> emit(Event.Toast(Protocol.errorMessage(msg)))
            "auth" -> {
                token = null
                prefs.edit().remove(KEY_TOKEN).apply()
                online = false
                emit(Event.AuthExpired)
            }
        }
    }

    fun isOnline(): Boolean = online

    private fun send(msg: JSONObject): Boolean {
        if (!online) return false
        return socket?.send(msg) ?: false
    }

    fun sendMove(x: Float, y: Float, dir: Int, act: Int) {
        if (!online) return
        state.px = x
        state.py = y
        send(Protocol.moveMessage(x, y, dir, act))
    }

    fun sendCast() {
        send(Protocol.castMessage())
    }

    fun sendChat(text: String) {
        val clean = text.trim()
        if (clean.isNotEmpty()) {
            if (!online) {
                emit(Event.Toast("Chat butuh koneksi ke server."))
                return
            }
            send(Protocol.chatMessage(clean))
        }
    }

    fun requestGmList() {
        if (!online) {
            emit(Event.Toast("Butuh koneksi ke server."))
            return
        }
        send(Protocol.gmMessage("list"))
    }

    fun sendGmAction(action: String, target: String = "", minutes: Int = 0) {
        if (!online) {
            emit(Event.Toast("Butuh koneksi ke server."))
            return
        }
        send(Protocol.gmMessage(action, target, minutes))
    }

    /** Sends an account action over HTTPS and updates the player state on success. */
    fun sendAction(action: String, params: JSONObject = JSONObject(), onDone: ((String?, JSONObject?) -> Unit)? = null) {
        val t = token
        if (t.isNullOrBlank()) {
            emit(Event.AuthExpired)
            return
        }
        io.execute {
            try {
                val body = JSONObject(params.toString()).put("action", action)
                val resp = Api.action(serverUrl, t, body)
                main.post {
                    Protocol.parsePlayer(resp)?.let {
                        state.copyFrom(it)
                        savePlayer()
                    }
                    emit(Event.StateUpdated)
                    onDone?.invoke(null, resp)
                }
            } catch (e: ApiException) {
                main.post {
                    if ((e.message ?: "").contains("Sesi berakhir")) {
                        emit(Event.AuthExpired)
                    } else {
                        emit(Event.Toast(e.message ?: "Gagal terhubung ke server."))
                        onDone?.invoke(e.message ?: "Gagal", null)
                    }
                }
            } catch (e: Exception) {
                main.post {
                    emit(Event.Toast("Terjadi kesalahan. Coba lagi."))
                    onDone?.invoke("Terjadi kesalahan. Coba lagi.", null)
                }
            }
        }
    }

    fun syncFromServer() {
        if (token.isNullOrBlank()) return
        sendAction("sync")
    }

    /** Moves the player to another map. The server stores the new map and position. */
    fun travel(map: String, x: Float = 800f, y: Float = 600f, onDone: ((String?) -> Unit)? = null) {
        val params = JSONObject().put("map", map).put("x", Math.round(x)).put("y", Math.round(y))
        sendAction("travel", params) { err, _ ->
            if (err == null) {
                currentMap = map
                state.map = map
                state.px = x
                state.py = y
                savePlayer()
                if (inWorld) {
                    socket?.close()
                    socket = null
                    online = false
                    tryConnect()
                }
                emit(Event.MapChanged(map))
            }
            onDone?.invoke(err)
        }
    }

    /** Called when the local fishing engine landed a fish. */
    fun finishCatch() {
        if (online) {
            if (pendingCatch) return
            pendingCatch = true
            if (!send(Protocol.catchMessage())) {
                pendingCatch = false
                finishCatchLocally()
            }
            return
        }
        finishCatchLocally()
    }

    private fun finishCatchLocally() {
        val fish = FishTable.roll(state.level, rng)
        if (!Progression.addCatch(state, fish)) {
            emit(Event.CatchFull("Keranjang penuh, bro. Jual dulu ah."))
            return
        }
        val levels = Progression.applyXp(state, fish.xp)
        savePlayer()
        emit(Event.Caught(fish, levels))
    }

    /** Sells every fish in the basket. */
    fun sellBasket() {
        if (online) {
            if (pendingSell) return
            pendingSell = true
            if (!send(Protocol.sellMessage())) {
                pendingSell = false
                sellLocally()
            }
            return
        }
        sellLocally()
    }

    private fun sellLocally() {
        if (state.basket.isEmpty()) {
            emit(Event.Toast("Keranjang masih kosong, bro."))
            return
        }
        val amount = Progression.sellBasket(state)
        savePlayer()
        emit(Event.Sold(amount))
    }

    /** Used by screenshot tests and previews. */
    fun seedForPreview(player: PlayerState, remote: List<RemotePlayer>, onlineFlag: Boolean = true) {
        state.copyFrom(player)
        others.clear()
        others.addAll(remote)
        online = onlineFlag
        onlineCount = remote.size + 1
        currentMap = player.map
    }

    private fun emit(event: Event) {
        onEvent?.invoke(event)
    }

    companion object {
        private const val PREFS = "mancing_perkoro"
        private const val KEY_TOKEN = "token"
        private const val KEY_USER = "user"
        private const val KEY_PLAYER = "player_json"
        private const val RETRY_MS = 5000L
        const val KICK_CODE = 4001
    }
}
