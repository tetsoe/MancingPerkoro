package com.mancingperkoro.game.model

import org.json.JSONArray
import org.json.JSONObject

data class FishCatch(
    val species: String,
    val name: String,
    val weightKg: Double,
    val value: Int,
    val xp: Int,
    val rarity: String
) {
    fun toJson(): JSONObject = JSONObject()
        .put("species", species)
        .put("name", name)
        .put("weightKg", weightKg)
        .put("value", value)
        .put("xp", xp)
        .put("rarity", rarity)

    companion object {
        fun fromJson(o: JSONObject): FishCatch = FishCatch(
            species = o.optString("species", "guppy"),
            name = o.optString("name", "Ikan"),
            weightKg = o.optDouble("weightKg", 0.1),
            value = o.optInt("value", 0),
            xp = o.optInt("xp", 0),
            rarity = o.optString("rarity", "Umum")
        )
    }
}

/** Player data. The server owns this object while online; a local copy is kept for offline play. */
data class PlayerState(
    var username: String = "",
    var level: Int = 1,
    var xp: Int = 0,
    var money: Int = 0,
    val basket: MutableList<FishCatch> = mutableListOf(),
    val items: LinkedHashMap<String, Int> = linkedMapOf("Umpan Cacing" to 20, "Joran Bambu" to 1),
    var rodName: String = "Joran Bambu",
    var isGm: Boolean = false,
    var mutedUntil: Long = 0L
) {
    fun basketValue(): Int = basket.sumOf { it.value }

    fun toJson(): JSONObject {
        val itemsJson = JSONObject()
        items.forEach { (k, v) -> itemsJson.put(k, v) }
        val basketJson = JSONArray()
        basket.forEach { basketJson.put(it.toJson()) }
        return JSONObject()
            .put("username", username)
            .put("level", level)
            .put("xp", xp)
            .put("money", money)
            .put("basket", basketJson)
            .put("items", itemsJson)
            .put("rodName", rodName)
            .put("gm", isGm)
            .put("mutedUntil", mutedUntil)
    }

    fun copyFrom(other: PlayerState) {
        username = other.username
        level = other.level
        xp = other.xp
        money = other.money
        basket.clear()
        basket.addAll(other.basket)
        items.clear()
        items.putAll(other.items)
        rodName = other.rodName
        isGm = other.isGm
        mutedUntil = other.mutedUntil
    }

    companion object {
        fun fromJson(o: JSONObject): PlayerState {
            val s = PlayerState(username = o.optString("username", ""))
            s.level = o.optInt("level", 1)
            s.xp = o.optInt("xp", 0)
            s.money = o.optInt("money", 0)
            s.rodName = o.optString("rodName", "Joran Bambu")
            s.isGm = o.optBoolean("gm", false)
            s.mutedUntil = o.optLong("mutedUntil", 0L)
            val arr = o.optJSONArray("basket") ?: JSONArray()
            for (i in 0 until arr.length()) s.basket.add(FishCatch.fromJson(arr.getJSONObject(i)))
            val itemsObj = o.optJSONObject("items")
            if (itemsObj != null) {
                s.items.clear()
                val keys = itemsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    s.items[k] = itemsObj.optInt(k, 0)
                }
            }
            return s
        }
    }
}

data class RemotePlayer(
    val name: String,
    var x: Float,
    var y: Float,
    var dir: Int = 0,
    var act: Int = 0,
    val gm: Boolean = false
)

data class GmPlayer(
    val name: String,
    val online: Boolean,
    val mutedMinutes: Int,
    val banned: Boolean
)
