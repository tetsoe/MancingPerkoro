package com.mancingperkoro.game

import com.mancingperkoro.game.model.FishCatch
import com.mancingperkoro.game.model.PlayerState
import com.mancingperkoro.game.model.RemotePlayer
import com.mancingperkoro.game.net.Api
import com.mancingperkoro.game.net.Protocol
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolTest {
    @Test
    fun playerStateSurvivesJsonRoundTrip() {
        val s = PlayerState(username = "Budi_01", level = 4, xp = 33, money = 1240)
        s.basket.add(FishCatch("badut", "Ikan Badut", 1.05, 112, 40, "Langka"))
        s.items["Umpan Cacing"] = 18
        s.items["Joran Bambu"] = 1
        val copy = PlayerState.fromJson(JSONObject(s.toJson().toString()))
        assertEquals(s.username, copy.username)
        assertEquals(s.level, copy.level)
        assertEquals(s.xp, copy.xp)
        assertEquals(s.money, copy.money)
        assertEquals(1, copy.basket.size)
        assertEquals("Ikan Badut", copy.basket[0].name)
        assertEquals(1.05, copy.basket[0].weightKg, 0.0001)
        assertEquals(18, copy.items["Umpan Cacing"])
    }

    @Test
    fun serverWelcomePayloadParses() {
        val you = PlayerState(username = "Budi", level = 2, xp = 10, money = 300).toJson()
        val players = JSONArray()
            .put(JSONObject().put("n", "Sari").put("x", 800).put("y", 900).put("d", 1).put("a", 0))
            .put(JSONObject().put("n", "Andi_Mancing").put("x", 850).put("y", 1000).put("d", -1).put("a", 2).put("g", true))
        val msg = JSONObject().put("t", "welcome").put("you", you).put("players", players).put("online", 3)
        val w = Protocol.parseWelcome(msg)
        assertNotNull(w.player)
        assertEquals("Budi", w.player!!.username)
        assertEquals(3, w.online)
        assertEquals(2, w.players.size)
        val other = w.players.first { it.name == "Andi_Mancing" }
        assertEquals(2, other.act)
        assertEquals(-1, other.dir)
        assertTrue(other.gm)
        assertFalse(w.players.first { it.name == "Sari" }.gm)
    }

    @Test
    fun moveMessageIsCompact() {
        val m = Protocol.moveMessage(850.4f, 1001.6f, -1, 2)
        assertEquals("move", m.getString("t"))
        assertEquals(850, m.getInt("x"))
        assertEquals(1002, m.getInt("y"))
        assertEquals(-1, m.getInt("d"))
        assertEquals(2, m.getInt("a"))
    }

    @Test
    fun caughtPayloadReadsFishAndPlayer() {
        val fish = FishCatch("todak", "Ikan Todak", 3.2, 210, 75, "Langka")
        val player = PlayerState(username = "Budi", level = 3, xp = 20, money = 0)
        player.basket.add(fish)
        val msg = JSONObject().put("t", "caught").put("fish", fish.toJson()).put("player", player.toJson())
        val parsedFish = Protocol.parseFish(msg)
        assertEquals("todak", parsedFish!!.species)
        val parsedPlayer = Protocol.parsePlayer(msg)
        assertEquals(3, parsedPlayer!!.level)
        assertEquals(1, parsedPlayer.basket.size)
        assertEquals(210, parsedPlayer.basket[0].value)
    }

    @Test
    fun remotePlayerDefaultsAreSafe() {
        val list = Protocol.parsePlayers(JSONArray().put(JSONObject()))
        assertEquals(1, list.size)
        assertEquals("Pemancing", list[0].name)
        assertTrue(list[0].y > 0f)
        assertEquals(RemotePlayer("x", 1f, 2f).name, list[0].let { "x" })
    }

    @Test
    fun gmFlagAndMuteRoundTripInPlayerState() {
        val s = PlayerState(username = "Ko_Tetsoe", isGm = true, mutedUntil = 123456L)
        val copy = PlayerState.fromJson(JSONObject(s.toJson().toString()))
        assertTrue(copy.isGm)
        assertEquals(123456L, copy.mutedUntil)
        assertFalse(PlayerState.fromJson(JSONObject()).isGm)
    }

    @Test
    fun chatAndGmListPayloadsParse() {
        val chat = Protocol.parseChat(JSONObject().put("from", "Ko_Tetsoe").put("gm", true).put("msg", "halo"))
        assertEquals("Ko_Tetsoe", chat.from)
        assertTrue(chat.isGm)
        assertEquals("halo", chat.text)
        val list = Protocol.parseGmList(
            JSONObject().put(
                "players",
                JSONArray()
                    .put(JSONObject().put("n", "Budi").put("online", true).put("muted", 0).put("banned", false))
                    .put(JSONObject().put("n", "Sari").put("online", false).put("muted", 5).put("banned", true))
            )
        )
        assertEquals(2, list.size)
        assertTrue(list[0].online)
        assertFalse(list[0].banned)
        assertEquals(5, list[1].mutedMinutes)
        assertTrue(list[1].banned)
        assertEquals("ban", Protocol.gmMessage("ban", "Sari").getString("action"))
        assertEquals("Sari", Protocol.gmMessage("ban", "Sari").getString("target"))
        assertEquals("halo", Protocol.chatMessage("halo").getString("msg"))
    }

    @Test
    fun serverUrlsAreNormalized() {
        assertEquals("https://contoh.workers.dev", Api.normalizeBase(" contoh.workers.dev/ "))
        assertEquals("https://contoh.workers.dev", Api.normalizeBase("https://contoh.workers.dev/"))
        assertEquals("http://127.0.0.1:8787", Api.normalizeBase("http://127.0.0.1:8787/"))
        assertEquals("wss://contoh.workers.dev/ws?token=abc&map=kota", Api.wsUrl("https://contoh.workers.dev", "abc"))
        assertEquals("wss://contoh.workers.dev/ws?token=abc&map=kolam-2", Api.wsUrl("https://contoh.workers.dev", "abc", "kolam-2"))
        assertEquals("ws://127.0.0.1:8787/ws?token=abc&map=kota", Api.wsUrl("http://127.0.0.1:8787", "abc"))
    }
}
