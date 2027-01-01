package com.mancingperkoro.game.net

import com.mancingperkoro.game.model.FishCatch
import com.mancingperkoro.game.model.GmPlayer
import com.mancingperkoro.game.model.PlayerState
import com.mancingperkoro.game.model.RemotePlayer
import org.json.JSONArray
import org.json.JSONObject

/** JSON wire format shared with the Cloudflare Worker in server/src. */
object Protocol {
    fun moveMessage(x: Float, y: Float, dir: Int, act: Int): JSONObject = JSONObject()
        .put("t", "move")
        .put("x", Math.round(x).toInt())
        .put("y", Math.round(y).toInt())
        .put("d", dir)
        .put("a", act)

    fun castMessage(): JSONObject = JSONObject().put("t", "cast")
    fun catchMessage(): JSONObject = JSONObject().put("t", "catch")
    fun sellMessage(): JSONObject = JSONObject().put("t", "sell")
    fun syncMessage(): JSONObject = JSONObject().put("t", "sync")
    fun chatMessage(text: String): JSONObject = JSONObject().put("t", "say").put("msg", text)
    fun gmMessage(action: String, target: String = "", minutes: Int = 0): JSONObject {
        val msg = JSONObject().put("t", "gm").put("action", action)
        if (target.isNotBlank()) msg.put("target", target)
        if (minutes > 0) msg.put("minutes", minutes)
        return msg
    }

    fun parsePlayers(arr: JSONArray?): List<RemotePlayer> {
        val out = ArrayList<RemotePlayer>()
        if (arr == null) return out
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                RemotePlayer(
                    name = o.optString("n", "Pemancing"),
                    x = o.optDouble("x", 850.0).toFloat(),
                    y = o.optDouble("y", 1055.0).toFloat(),
                    dir = o.optInt("d", 0),
                    act = o.optInt("a", 0),
                    gm = o.optBoolean("g", false)
                )
            )
        }
        return out
    }

    fun parseWelcome(msg: JSONObject): Welcome {
        val you = msg.optJSONObject("you")
        return Welcome(
            player = if (you != null) PlayerState.fromJson(you) else null,
            players = parsePlayers(msg.optJSONArray("players")),
            online = msg.optInt("online", 1)
        )
    }

    fun parseFish(msg: JSONObject): FishCatch? {
        val fish = msg.optJSONObject("fish") ?: return null
        return FishCatch.fromJson(fish)
    }

    fun parsePlayer(msg: JSONObject): PlayerState? {
        val p = msg.optJSONObject("player") ?: return null
        return PlayerState.fromJson(p)
    }

    fun errorMessage(msg: JSONObject): String =
        msg.optString("msg", "Ada masalah koneksi. Coba lagi ya.")

    fun parseChat(msg: JSONObject): Chat {
        return Chat(
            from = msg.optString("from", "Pemancing"),
            isGm = msg.optBoolean("gm", false),
            text = msg.optString("msg", "")
        )
    }

    fun parseGmList(msg: JSONObject): List<GmPlayer> {
        val arr = msg.optJSONArray("players") ?: return emptyList()
        val out = ArrayList<GmPlayer>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                GmPlayer(
                    name = o.optString("n", ""),
                    online = o.optBoolean("online", false),
                    mutedMinutes = o.optInt("muted", 0),
                    banned = o.optBoolean("banned", false)
                )
            )
        }
        return out
    }

    data class Chat(val from: String, val isGm: Boolean, val text: String)

    data class Welcome(
        val player: PlayerState?,
        val players: List<RemotePlayer>,
        val online: Int
    )
}
