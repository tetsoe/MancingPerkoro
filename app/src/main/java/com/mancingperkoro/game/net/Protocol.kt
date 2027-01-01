package com.mancingperkoro.game.net

import com.mancingperkoro.game.model.ChatRecord
import com.mancingperkoro.game.model.DmConversation
import com.mancingperkoro.game.model.DmMessage
import com.mancingperkoro.game.model.FishCatch
import com.mancingperkoro.game.model.FriendInfo
import com.mancingperkoro.game.model.GmPlayer
import com.mancingperkoro.game.model.PlayerState
import com.mancingperkoro.game.model.ProfileInfo
import com.mancingperkoro.game.model.RemotePlayer
import com.mancingperkoro.game.model.SearchResult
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
            val lk = o.optJSONObject("lk")
            out.add(
                RemotePlayer(
                    name = o.optString("n", "Pemancing"),
                    x = o.optDouble("x", 800.0).toFloat(),
                    y = o.optDouble("y", 600.0).toFloat(),
                    dir = o.optInt("d", 1),
                    act = o.optInt("a", 0),
                    gm = o.optBoolean("g", false),
                    title = o.optString("title", ""),
                    shirt = lk?.optString("shirt", "kaos") ?: "kaos",
                    hair = lk?.optString("hair", "pendek") ?: "pendek",
                    face = lk?.optString("face", "bulat") ?: "bulat"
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
            online = msg.optInt("online", 1),
            map = msg.optString("map", "")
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

    fun parseChat(msg: JSONObject): Chat = Chat(
        from = msg.optString("from", "Pemancing"),
        isGm = msg.optBoolean("gm", false),
        text = msg.optString("msg", ""),
        title = msg.optString("title", "")
    )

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

    fun parseChatHistory(resp: JSONObject): List<ChatRecord> {
        val arr = resp.optJSONArray("messages") ?: return emptyList()
        val out = ArrayList<ChatRecord>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                ChatRecord(
                    from = o.optString("from", ""),
                    isGm = o.optBoolean("gm", false),
                    title = o.optString("title", ""),
                    text = o.optString("msg", ""),
                    at = o.optLong("at", 0L)
                )
            )
        }
        return out
    }

    fun parseFriends(resp: JSONObject): List<FriendInfo> {
        val arr = resp.optJSONArray("friends") ?: return emptyList()
        val out = ArrayList<FriendInfo>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                FriendInfo(
                    name = o.optString("n", ""),
                    online = o.optBoolean("online", false),
                    level = o.optInt("level", 0),
                    title = o.optString("title", ""),
                    gm = o.optBoolean("gm", false),
                    map = o.optString("map", "kota")
                )
            )
        }
        return out
    }

    fun parseStringList(resp: JSONObject, key: String): List<String> {
        val arr = resp.optJSONArray(key) ?: return emptyList()
        val out = ArrayList<String>()
        for (i in 0 until arr.length()) out.add(arr.optString(i))
        return out
    }

    fun parseSearch(resp: JSONObject): List<SearchResult> {
        val arr = resp.optJSONArray("results") ?: return emptyList()
        val out = ArrayList<SearchResult>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(SearchResult(o.optString("n", ""), o.optInt("level", 0), o.optString("title", ""), o.optBoolean("gm", false), o.optString("relation", "none")))
        }
        return out
    }

    fun parseProfile(resp: JSONObject): ProfileInfo? {
        val o = resp.optJSONObject("profile") ?: return null
        val lk = o.optJSONObject("look")
        return ProfileInfo(
            name = o.optString("n", ""),
            level = o.optInt("level", 1),
            title = o.optString("title", ""),
            gm = o.optBoolean("gm", false),
            partner = if (o.isNull("partner")) null else o.optString("partner", "").ifBlank { null },
            map = o.optString("map", "kota"),
            shirt = lk?.optString("shirt", "kaos") ?: "kaos",
            hair = lk?.optString("hair", "pendek") ?: "pendek",
            face = lk?.optString("face", "bulat") ?: "bulat",
            basket = o.optInt("basket", 0),
            online = o.optBoolean("online", false)
        )
    }

    fun parseDmList(resp: JSONObject): List<DmConversation> {
        val arr = resp.optJSONArray("conversations") ?: return emptyList()
        val out = ArrayList<DmConversation>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                DmConversation(
                    name = o.optString("n", ""),
                    last = o.optString("last", ""),
                    at = o.optLong("at", 0L),
                    from = o.optString("from", ""),
                    unread = o.optInt("unread", 0),
                    online = o.optBoolean("online", false)
                )
            )
        }
        return out
    }

    fun parseDmHistory(resp: JSONObject): List<DmMessage> {
        val arr = resp.optJSONArray("messages") ?: return emptyList()
        val out = ArrayList<DmMessage>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(DmMessage(o.optString("from", ""), o.optString("text", ""), o.optLong("at", 0L)))
        }
        return out
    }

    data class Chat(val from: String, val isGm: Boolean, val text: String, val title: String = "")

    data class Welcome(
        val player: PlayerState?,
        val players: List<RemotePlayer>,
        val online: Int,
        val map: String = ""
    )
}
