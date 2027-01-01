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

/**
 * Holds the player data and the live room connection.
 * Online, the server is the source of truth. When the server cannot be reached
 * the game keeps working with a local save so the pond is never blocked.
 */
class GameSession(context: Context) {
    sealed class Event {
        object ConnectionChanged : Event()
        object PlayersChanged : Event()
        data class Caught(val fish: FishCatch, val levelUps: Int) : Event()
        data class CatchFull(val message: String) : Event()
        data class Sold(val amount: Int) : Event()
        data class Toast(val message: String) : Event()
        data class Chat(val from: String, val isGm: Boolean, val text: String) : Event()
        data class GmList(val players: List<GmPlayer>) : Event()
        object AuthExpired : Event()
        object Kicked : Event()
    }

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private val rng = Random()

    val state = PlayerState()
    val others: MutableList<RemotePlayer> = mutableListOf()
    var onlineCount: Int = 1
    var online: Boolean = false
        private set
    var stopped: Boolean = false
        private set
    val serverUrl: String = BuildConfig.SERVER_URL
    var onEvent: ((Event) -> Unit)? = null

    private var token: String? = prefs.getString(KEY_TOKEN, null)
    private var socket: RoomSocket? = null
    private var retryScheduled = false
    private var welcomeReceived = false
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
        savePlayer()
    }

    fun loadSavedPlayer(): Boolean {
        val raw = prefs.getString(KEY_PLAYER, null) ?: return false
        return try {
            state.copyFrom(PlayerState.fromJson(JSONObject(raw)))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun savePlayer() {
        prefs.edit().putString(KEY_PLAYER, state.toJson().toString()).apply()
    }

    /** Starts the room connection. Retries on its own when the network drops. */
    fun start() {
        stopped = false
        loadSavedPlayer()
        if (state.username.isBlank()) state.username = savedUsername()
        tryConnect()
    }

    fun stop() {
        stopped = true
        main.removeCallbacksAndMessages(null)
        socket?.close()
        socket = null
        online = false
    }

    fun logout() {
        stop()
        prefs.edit().remove(KEY_TOKEN).remove(KEY_USER).apply()
    }

    private fun tryConnect() {
        val t = token
        if (t.isNullOrBlank()) {
            online = false
            emit(Event.ConnectionChanged)
            return
        }
        welcomeReceived = false
        socket?.close()
        val s = RoomSocket(serverUrl, t)
        socket = s
        s.connect(object : RoomSocket.Listener {
            override fun onMessage(msg: JSONObject) {
                main.post { handleMessage(msg) }
            }

            override fun onClosed(reason: String, code: Int) {
                main.post { onSocketClosed(code) }
            }
        })
    }

    private fun onSocketClosed(code: Int) {
        if (stopped) return
        online = false
        welcomeReceived = false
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
            if (!stopped && !online) tryConnect()
        }, RETRY_MS)
    }

    private fun handleMessage(msg: JSONObject) {
        when (msg.optString("t")) {
            "welcome" -> {
                val w = Protocol.parseWelcome(msg)
                w.player?.let { state.copyFrom(it) }
                others.clear()
                others.addAll(w.players)
                onlineCount = w.online
                online = true
                welcomeReceived = true
                savePlayer()
                emit(Event.ConnectionChanged)
                emit(Event.PlayersChanged)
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
                    // The server already added the fish to the basket in the player payload.
                    val levels = state.level - oldLevel
                    savePlayer()
                    pendingCatch = false
                    emit(Event.Caught(fish, levels))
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
            }
            "chat" -> {
                val chat = Protocol.parseChat(msg)
                if (chat.text.isNotBlank()) emit(Event.Chat(chat.from, chat.isGm, chat.text))
            }
            "gm_list" -> emit(Event.GmList(Protocol.parseGmList(msg)))
            "gm_denied" -> emit(Event.Toast("Aksi itu khusus moderator."))
            "sys" -> emit(Event.Toast(Protocol.errorMessage(msg)))
            "auth" -> {
                // Token no longer valid: forget it and ask the player to sign in again.
                token = null
                prefs.edit().remove(KEY_TOKEN).apply()
                online = false
                emit(Event.AuthExpired)
            }
        }
    }

    /** Exposed for views that need to show the current online latency-free state. */
    fun isOnline(): Boolean = online

    private fun send(msg: JSONObject): Boolean {
        if (!online) return false
        return socket?.send(msg) ?: false
    }

    fun sendMove(x: Float, y: Float, dir: Int, act: Int) {
        send(Protocol.moveMessage(x, y, dir, act))
    }

    fun sendCast() {
        send(Protocol.castMessage())
    }

    fun sendChat(text: String) {
        val clean = text.trim()
        if (clean.isNotEmpty()) send(Protocol.chatMessage(clean))
    }

    fun requestGmList() {
        send(Protocol.gmMessage("list"))
    }

    fun sendGmAction(action: String, target: String = "", minutes: Int = 0) {
        send(Protocol.gmMessage(action, target, minutes))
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

    /** Used by screenshot tests and previews to show a plausible pond. */
    fun seedForPreview(player: PlayerState, remote: List<RemotePlayer>, onlineFlag: Boolean = true) {
        state.copyFrom(player)
        others.clear()
        others.addAll(remote)
        online = onlineFlag
        onlineCount = remote.size + 1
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
        private const val KICK_CODE = 4001
    }
}
