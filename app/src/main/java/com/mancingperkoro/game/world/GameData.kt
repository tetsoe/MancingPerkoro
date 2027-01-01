package com.mancingperkoro.game.world

import android.graphics.RectF

data class ShopEntry(val id: String, val name: String, val price: Int, val tile: Int = 0, val desc: String = "")

data class SeedInfo(val id: String, val name: String, val price: Int, val growMs: Long, val label: String, val sell: Int)

data class AnimalInfo(val id: String, val name: String, val price: Int, val feedCost: Int, val product: String, val productPrice: Int, val cycleMs: Long)

data class AreaInfo(val id: String, val name: String, val minLevel: Int, val fish: List<String>)

/** Client copy of the server catalog in server/src/game.js. Prices and ids must match. */
object GameData {
    val rods = listOf(
        ShopEntry("bambu", "Joran Bambu", 0),
        ShopEntry("karbon", "Joran Karbon", 300),
        ShopEntry("emas", "Joran Emas", 900)
    )
    val bait = listOf(
        ShopEntry("cacing", "Umpan Cacing", 5),
        ShopEntry("udang", "Umpan Udang", 15),
        ShopEntry("kilat", "Umpan Kilat", 40)
    )
    val shirts = listOf(
        ShopEntry("kaos", "Kaos Polos", 0),
        ShopEntry("biru", "Baju Biru", 80),
        ShopEntry("kuning", "Baju Kuning", 160)
    )
    val hairs = listOf(
        ShopEntry("pendek", "Rambut Pendek", 0),
        ShopEntry("ikal", "Rambut Ikal", 60),
        ShopEntry("panjang", "Rambut Panjang", 120),
        ShopEntry("jambul", "Rambut Jambul", 200)
    )
    val faces = listOf(
        ShopEntry("bulat", "Wajah Bulat", 0),
        ShopEntry("ceria", "Wajah Ceria", 60),
        ShopEntry("kalem", "Wajah Kalem", 120),
        ShopEntry("tegas", "Wajah Tegas", 180)
    )
    val furniture = listOf(
        ShopEntry("kasur", "Kasur", 120, 96),
        ShopEntry("meja", "Meja", 80, 101),
        ShopEntry("kursi", "Kursi", 40, 92),
        ShopEntry("lemari", "Lemari", 150, 54),
        ShopEntry("tanaman", "Pot Bunga", 50, 86),
        ShopEntry("lampu", "Lampu Taman", 70, 48),
        ShopEntry("rak", "Rak Putih", 110, 52),
        ShopEntry("jam", "Jam Dinding", 60, 44)
    )
    val wallpapers = listOf(
        ShopEntry("polos", "Dinding Krem", 0, 93),
        ShopEntry("kayu", "Dinding Kayu", 100, 95),
        ShopEntry("bunga", "Dinding Bunga", 140, 11),
        ShopEntry("hijau", "Dinding Hijau", 120, 91)
    )
    val floors = listOf(
        ShopEntry("kayu", "Lantai Kayu", 0, 95),
        ShopEntry("keramik", "Lantai Keramik", 100, 1),
        ShopEntry("batu", "Lantai Batu", 120, 80),
        ShopEntry("pasir", "Lantai Pasir", 80, 100)
    )
    val seeds = listOf(
        SeedInfo("cabai", "Bibit Cabai", 20, 30000, "Cabai", 50),
        SeedInfo("jagung", "Bibit Jagung", 35, 60000, "Jagung", 90),
        SeedInfo("semangka", "Bibit Semangka", 60, 120000, "Semangka", 180)
    )
    val animals = listOf(
        AnimalInfo("kambing", "Kambing", 250, 10, "Susu Kambing", 60, 60000)
    )

    val areas = listOf(
        AreaInfo("kolam-1", "Kolam 1 - Pemula", 1, listOf("ubur", "guppy", "tompel")),
        AreaInfo("kolam-2", "Kolam 2 - Sungai", 2, listOf("guppy", "tompel", "merah")),
        AreaInfo("kolam-3", "Kolam 3 - Danau", 4, listOf("merah", "cendro", "badut")),
        AreaInfo("kolam-4", "Kolam 4 - Laut", 6, listOf("badut", "todak", "gabus")),
        AreaInfo("kolam-5", "Kolam 5 - Legenda", 10, listOf("todak", "gabus", "hiu"))
    )

    val fishNames = mapOf(
        "ubur" to "Ubur-ubur", "guppy" to "Guppy Kecil", "tompel" to "Ikan Tompel", "merah" to "Ikan Merah",
        "cendro" to "Ikan Cendro", "badut" to "Ikan Badut", "todak" to "Ikan Todak", "gabus" to "Ikan Gabus",
        "hiu" to "Hiu Kolam Perkoro"
    )

    val titles = listOf(
        1 to "Pemancing Pemula",
        3 to "Pemancing Kampung",
        6 to "Jago Nyemplung",
        10 to "Raja Kolam"
    )

    fun titlesFor(level: Int): List<String> = listOf("") + titles.filter { it.first <= level }.map { it.second }

    fun entry(kind: String, id: String): ShopEntry? = when (kind) {
        "rods" -> rods; "bait" -> bait; "shirts" -> shirts; "hairs" -> hairs; "faces" -> faces
        "furniture" -> furniture; "wallpapers" -> wallpapers; "floors" -> floors
        else -> emptyList()
    }.firstOrNull { it.id == id }

    fun seed(id: String): SeedInfo? = seeds.firstOrNull { it.id == id }

    fun animal(id: String): AnimalInfo? = animals.firstOrNull { it.id == id }

    fun area(id: String): AreaInfo? = areas.firstOrNull { it.id == id }

    fun mapName(id: String): String = when (id) {
        "kota" -> "Pusat Kota"
        "ladang" -> "Ladang"
        "rumah" -> "Rumah"
        else -> area(id)?.name ?: id
    }

    val shopTabs = listOf(
        "rods" to "Joran", "bait" to "Umpan", "shirts" to "Baju", "hairs" to "Rambut",
        "faces" to "Wajah", "furniture" to "Perabot", "wallpapers" to "Wallpaper",
        "floors" to "Lantai", "seeds" to "Bibit", "animals" to "Hewan"
    )
}

/** A gate or door zone given by its top-left (x, y) and bottom-right (w, h) corners. */
data class Gate(
    val x: Float, val y: Float, val w: Float, val h: Float,
    val label: String,
    val toMap: String = "",
    val shopKind: String = "",
    val action: String = "travel" // travel | shop | pondgate
) {
    val rect: RectF get() = RectF(x, y, w, h)
    val centerX: Float get() = (x + w) / 2f
    val centerY: Float get() = (y + h) / 2f
    val width: Float get() = w - x
    val height: Float get() = h - y
    fun contains(px: Float, py: Float): Boolean = px >= x && px <= w && py >= y && py <= h
}

data class Building(val x: Float, val y: Float, val w: Float, val h: Float, val asset: String, val label: String, val gate: Gate)

/** Map geometry for all eight rooms. Every map is 1600 x 1024 world units. */
object Maps {
    const val W = 1600f
    const val H = 1024f
    const val TILE = 32
    const val COLS = 50
    const val ROWS = 32

    val POND_WATER = RectF(300f, 150f, 1300f, 650f)
    val POND_DOCK = RectF(752f, 640f, 848f, 980f)
    const val KOTA_SPAWN_X = 800f
    const val KOTA_SPAWN_Y = 880f

    private fun shopGate(bx: Float, by: Float, label: String, kind: String) =
        Gate(bx + 52f, by + 118f, bx + 138f, by + 178f, label, shopKind = kind, action = "shop")

    private fun shopBuilding(x: Float, y: Float, asset: String, label: String, kind: String): Building {
        val gate = shopGate(x, y, label, kind)
        return Building(x, y, 190f, 160f, asset, label, gate)
    }

    val townBuildings = listOf(
        shopBuilding(60f, 80f, "kit/a3/home/19.png", "Toko Joran", "rods"),
        shopBuilding(270f, 80f, "kit/a3/home/7.png", "Toko Baju", "shirts"),
        shopBuilding(480f, 80f, "kit/a3/home/8.png", "Toko Rambut", "hairs"),
        shopBuilding(930f, 80f, "kit/a3/home/9.png", "Toko Wajah", "faces"),
        shopBuilding(1140f, 80f, "kit/a3/home/20.png", "Toko Perabot", "furniture"),
        shopBuilding(1350f, 80f, "kit/a3/home/13.png", "Toko Bibit & Hewan", "seeds"),
        shopBuilding(60f, 640f, "kit/a3/home/11.png", "Toko Umpan", "bait")
    )

    val kotaGates = listOf(
        Gate(720f, 0f, 880f, 44f, "Kolam Mancing", toMap = "pond", action = "pondgate"),
        Gate(0f, 440f, 44f, 580f, "Ladang", toMap = "ladang", action = "travel"),
        Gate(1556f, 440f, 1600f, 580f, "Rumah", toMap = "rumah", action = "travel")
    ) + townBuildings.map { it.gate }

    val pondGates = listOf(
        Gate(720f, 968f, 880f, 1024f, "Pusat Kota", toMap = "kota", action = "travel")
    )

    val ladangGates = listOf(
        Gate(1556f, 440f, 1600f, 580f, "Pusat Kota", toMap = "kota", action = "travel")
    )

    val rumahGates = listOf(
        Gate(720f, 976f, 880f, 1024f, "Keluar ke Kota", toMap = "kota", action = "travel")
    )

    val plotRects = (0 until 9).map { i ->
        val c = i % 3
        val r = i / 3
        RectF(360f + c * 170f, 230f + r * 165f, 360f + c * 170f + 130f, 230f + r * 165f + 120f)
    }

    val houseSlots = listOf(
        RectF(260f, 420f, 380f, 540f), RectF(470f, 420f, 590f, 540f), RectF(680f, 420f, 800f, 540f),
        RectF(900f, 420f, 1020f, 540f), RectF(1110f, 420f, 1230f, 540f), RectF(1310f, 620f, 1430f, 740f)
    )

    val animalPen = RectF(1160f, 230f, 1500f, 560f)

    fun gates(mapId: String): List<Gate> = when {
        mapId == "kota" -> kotaGates
        mapId == "ladang" -> ladangGates
        mapId == "rumah" -> rumahGates
        else -> pondGates
    }

    fun spawnX(mapId: String): Float = when {
        mapId == "kota" -> KOTA_SPAWN_X
        mapId == "ladang" -> 1400f
        mapId == "rumah" -> 800f
        else -> 800f
    }

    fun spawnY(mapId: String): Float = when {
        mapId == "kota" -> KOTA_SPAWN_Y
        mapId == "ladang" -> 510f
        mapId == "rumah" -> 860f
        else -> 900f
    }

    fun isPond(mapId: String): Boolean = mapId.startsWith("kolam-")

    fun inRect(r: RectF, x: Float, y: Float): Boolean = x >= r.left && x <= r.right && y >= r.top && y <= r.bottom

    fun walkable(mapId: String, x: Float, y: Float): Boolean {
        if (x < 24f || x > W - 24f || y < 24f || y > H - 24f) return false
        if (isPond(mapId)) {
            if (inRect(POND_WATER, x, y) && !inRect(POND_DOCK, x, y)) return false
        }
        if (mapId == "rumah") {
            // Walls at the top of the room: do not walk into the wall.
            if (y < 330f) return false
        }
        return true
    }

    fun moved(mapId: String, x: Float, y: Float, dx: Float, dy: Float): Pair<Float, Float> {
        val nx = x + dx
        val ny = y + dy
        if (walkable(mapId, nx, ny)) return nx to ny
        if (walkable(mapId, nx, y)) return nx to y
        if (walkable(mapId, x, ny)) return x to ny
        return x to y
    }

    /** True when the player is close enough to cast a line in the pond. */
    fun canCastFrom(mapId: String, x: Float, y: Float): Boolean {
        if (!isPond(mapId)) return false
        if (inRect(POND_DOCK, x, y)) return true
        val dx = maxOf(POND_WATER.left - x, 0f, x - POND_WATER.right)
        val dy = maxOf(POND_WATER.top - y, 0f, y - POND_WATER.bottom)
        return dx * dx + dy * dy < 90f * 90f
    }

    const val BOB_X = 800f
    const val BOB_Y = 420f
}
