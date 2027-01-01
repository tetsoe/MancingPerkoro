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
        .put("species", species).put("name", name).put("weightKg", weightKg)
        .put("value", value).put("xp", xp).put("rarity", rarity)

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

data class Plot(
    val seed: String,
    val plantedAt: Long,
    val wateredAt: Long
)

data class Animal(
    val kind: String,
    val name: String,
    val fed: Boolean,
    val readyAt: Long
)

/** Player data. The server owns this object while online; a local copy is kept for offline play. */
data class PlayerState(
    var username: String = "",
    var level: Int = 1,
    var xp: Int = 0,
    var money: Int = 0,
    val basket: MutableList<FishCatch> = mutableListOf(),
    val items: LinkedHashMap<String, Int> = linkedMapOf("Umpan Cacing" to 20),
    var rodName: String = "Joran Bambu",
    var isGm: Boolean = false,
    var mutedUntil: Long = 0L,
    var map: String = "kota",
    var px: Float = 800f,
    var py: Float = 600f,
    var shirt: String = "kaos",
    var hair: String = "pendek",
    var face: String = "bulat",
    val owned: MutableMap<String, MutableList<String>> = linkedMapOf(
        "rods" to mutableListOf("bambu"),
        "shirts" to mutableListOf("kaos"),
        "hairs" to mutableListOf("pendek"),
        "faces" to mutableListOf("bulat"),
        "wallpapers" to mutableListOf("polos"),
        "floors" to mutableListOf("kayu"),
        "furniture" to mutableListOf()
    ),
    val houseItems: MutableList<String> = mutableListOf(),
    val housePlaced: MutableList<String> = mutableListOf(),
    var wallpaper: String = "polos",
    var floor: String = "kayu",
    val plots: MutableList<Plot?> = MutableList(9) { null },
    val animals: MutableList<Animal> = mutableListOf(),
    val produce: LinkedHashMap<String, Int> = linkedMapOf(),
    val storageFish: MutableList<FishCatch> = mutableListOf(),
    val friends: MutableList<String> = mutableListOf(),
    val requests: MutableList<String> = mutableListOf(),
    val proposals: MutableList<String> = mutableListOf(),
    var partner: String? = null,
    var title: String = "",
    val notices: MutableList<String> = mutableListOf()
) {
    fun basketValue(): Int = basket.sumOf { it.value }

    fun storageFishValue(): Int = storageFish.sumOf { it.value }

    fun produceValue(): Int = produce.entries.sumOf { (label, count) -> GamePrices.producePrice(label) * count }

    fun ownedOf(kind: String): List<String> = owned[kind] ?: emptyList()

    fun toJson(): JSONObject {
        val itemsJson = JSONObject()
        items.forEach { (k, v) -> itemsJson.put(k, v) }
        val basketJson = JSONArray()
        basket.forEach { basketJson.put(it.toJson()) }
        val storageJson = JSONArray()
        storageFish.forEach { storageJson.put(it.toJson()) }
        val ownedJson = JSONObject()
        owned.forEach { (k, list) ->
            val arr = JSONArray()
            list.forEach { arr.put(it) }
            ownedJson.put(k, arr)
        }
        val plotsJson = JSONArray()
        plots.forEach { p -> if (p == null) plotsJson.put(JSONObject.NULL) else plotsJson.put(JSONObject().put("seed", p.seed).put("plantedAt", p.plantedAt).put("wateredAt", p.wateredAt)) }
        val animalsJson = JSONArray()
        animals.forEach { a -> animalsJson.put(JSONObject().put("kind", a.kind).put("name", a.name).put("fed", a.fed).put("readyAt", a.readyAt)) }
        val produceJson = JSONObject()
        produce.forEach { (k, v) -> produceJson.put(k, v) }
        fun strArr(list: List<String>): JSONArray { val a = JSONArray(); list.forEach { a.put(it) }; return a }
        return JSONObject()
            .put("username", username).put("level", level).put("xp", xp).put("money", money)
            .put("basket", basketJson).put("items", itemsJson).put("rodName", rodName)
            .put("gm", isGm).put("mutedUntil", mutedUntil)
            .put("map", map).put("x", px.toDouble()).put("y", py.toDouble())
            .put("look", JSONObject().put("shirt", shirt).put("hair", hair).put("face", face))
            .put("owned", ownedJson)
            .put("house", JSONObject().put("items", strArr(houseItems)).put("placed", strArr(housePlaced)).put("wallpaper", wallpaper).put("floor", floor))
            .put("farm", JSONObject().put("plots", plotsJson))
            .put("animals", animalsJson).put("produce", produceJson).put("storageFish", storageJson)
            .put("friends", strArr(friends)).put("requests", strArr(requests))
            .put("proposals", strArr(proposals)).put("partner", partner ?: JSONObject.NULL)
            .put("title", title).put("notices", strArr(notices))
    }

    fun copyFrom(other: PlayerState) {
        username = other.username
        level = other.level
        xp = other.xp
        money = other.money
        basket.clear(); basket.addAll(other.basket)
        items.clear(); items.putAll(other.items)
        rodName = other.rodName
        isGm = other.isGm
        mutedUntil = other.mutedUntil
        map = other.map
        px = other.px
        py = other.py
        shirt = other.shirt; hair = other.hair; face = other.face
        owned.clear()
        other.owned.forEach { (k, v) -> owned[k] = v.toMutableList() }
        houseItems.clear(); houseItems.addAll(other.houseItems)
        housePlaced.clear(); housePlaced.addAll(other.housePlaced)
        wallpaper = other.wallpaper; floor = other.floor
        plots.clear(); plots.addAll(other.plots)
        animals.clear(); animals.addAll(other.animals)
        produce.clear(); produce.putAll(other.produce)
        storageFish.clear(); storageFish.addAll(other.storageFish)
        friends.clear(); friends.addAll(other.friends)
        requests.clear(); requests.addAll(other.requests)
        proposals.clear(); proposals.addAll(other.proposals)
        partner = other.partner
        title = other.title
        notices.clear(); notices.addAll(other.notices)
    }

    companion object {
        private fun readStringList(o: JSONObject, key: String): MutableList<String> {
            val out = mutableListOf<String>()
            val arr = o.optJSONArray(key) ?: return out
            for (i in 0 until arr.length()) out.add(arr.optString(i))
            return out
        }

        fun fromJson(o: JSONObject): PlayerState {
            val s = PlayerState(username = o.optString("username", ""))
            s.level = o.optInt("level", 1)
            s.xp = o.optInt("xp", 0)
            s.money = o.optInt("money", 0)
            s.rodName = o.optString("rodName", "Joran Bambu")
            s.isGm = o.optBoolean("gm", false)
            s.mutedUntil = o.optLong("mutedUntil", 0L)
            s.map = o.optString("map", "kota").ifBlank { "kota" }
            s.px = o.optDouble("x", 800.0).toFloat()
            s.py = o.optDouble("y", 600.0).toFloat()
            val look = o.optJSONObject("look")
            if (look != null) {
                s.shirt = look.optString("shirt", "kaos")
                s.hair = look.optString("hair", "pendek")
                s.face = look.optString("face", "bulat")
            }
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
            val ownedObj = o.optJSONObject("owned")
            if (ownedObj != null) {
                s.owned.clear()
                val keys = ownedObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    s.owned[k] = readStringList(ownedObj, k)
                }
            }
            val house = o.optJSONObject("house")
            if (house != null) {
                s.houseItems.addAll(readStringList(house, "items"))
                s.housePlaced.addAll(readStringList(house, "placed"))
                s.wallpaper = house.optString("wallpaper", "polos")
                s.floor = house.optString("floor", "kayu")
            }
            val farm = o.optJSONObject("farm")
            val plotsArr = farm?.optJSONArray("plots")
            if (plotsArr != null) {
                for (i in 0 until minOf(9, plotsArr.length())) {
                    val p = plotsArr.optJSONObject(i)
                    s.plots[i] = if (p == null) null else Plot(
                        seed = p.optString("seed", "cabai"),
                        plantedAt = p.optLong("plantedAt", 0L),
                        wateredAt = p.optLong("wateredAt", 0L)
                    )
                }
            }
            val animalsArr = o.optJSONArray("animals")
            if (animalsArr != null) {
                for (i in 0 until animalsArr.length()) {
                    val a = animalsArr.optJSONObject(i) ?: continue
                    s.animals.add(Animal(a.optString("kind", "kambing"), a.optString("name", "Kambing"), a.optBoolean("fed", false), a.optLong("readyAt", 0L)))
                }
            }
            val produceObj = o.optJSONObject("produce")
            if (produceObj != null) {
                val keys = produceObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    s.produce[k] = produceObj.optInt(k, 0)
                }
            }
            val stArr = o.optJSONArray("storageFish")
            if (stArr != null) {
                for (i in 0 until stArr.length()) s.storageFish.add(FishCatch.fromJson(stArr.getJSONObject(i)))
            }
            s.friends.addAll(readStringList(o, "friends"))
            s.requests.addAll(readStringList(o, "requests"))
            s.proposals.addAll(readStringList(o, "proposals"))
            s.partner = if (o.isNull("partner")) null else o.optString("partner", "").ifBlank { null }
            s.title = o.optString("title", "")
            s.notices.addAll(readStringList(o, "notices"))
            return s
        }
    }
}

data class RemotePlayer(
    val name: String,
    var x: Float,
    var y: Float,
    var dir: Int = 1,
    var act: Int = 0,
    val gm: Boolean = false,
    val title: String = "",
    val shirt: String = "kaos",
    val hair: String = "pendek",
    val face: String = "bulat"
)

data class GmPlayer(
    val name: String,
    val online: Boolean,
    val mutedMinutes: Int,
    val banned: Boolean
)

data class FriendInfo(
    val name: String,
    val online: Boolean,
    val level: Int,
    val title: String,
    val gm: Boolean,
    val map: String
)

data class SearchResult(val name: String, val level: Int, val title: String, val gm: Boolean, val relation: String)

data class DmConversation(val name: String, val last: String, val at: Long, val from: String, val unread: Int, val online: Boolean)

data class DmMessage(val from: String, val text: String, val at: Long)

data class ProfileInfo(
    val name: String,
    val level: Int,
    val title: String,
    val gm: Boolean,
    val partner: String?,
    val map: String,
    val shirt: String,
    val hair: String,
    val face: String,
    val basket: Int,
    val online: Boolean
)

data class ChatRecord(val from: String, val isGm: Boolean, val title: String, val text: String, val at: Long)

/** Small price helper mirroring server/src/game.js produce prices. */
object GamePrices {
    fun producePrice(label: String): Int = when (label) {
        "Cabai" -> 50
        "Jagung" -> 90
        "Semangka" -> 180
        "Susu Kambing" -> 60
        else -> 0
    }
}
