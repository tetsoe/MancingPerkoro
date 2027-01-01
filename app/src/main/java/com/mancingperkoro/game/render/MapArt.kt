package com.mancingperkoro.game.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import com.mancingperkoro.game.world.GameData
import com.mancingperkoro.game.world.Maps

/**
 * Paints each map once into a bitmap using the bundled 24x24 artwork tiles from
 * kit/a2/perabot_dekorasi_siang, scaled to 32 px. Nothing is drawn with Canvas shapes.
 */
object MapArt {
    private val cache = HashMap<String, Bitmap>()
    private val scaledTiles = HashMap<Int, Bitmap>()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    private fun tileBitmap(art: Art, index: Int): Bitmap? {
        scaledTiles[index]?.let { return it }
        val src = art.tile(index) ?: return null
        val scaled = Bitmap.createScaledBitmap(src, Maps.TILE, Maps.TILE, false)
        scaledTiles[index] = scaled
        return scaled
    }

    private fun drawTile(canvas: Canvas, art: Art, index: Int, col: Int, row: Int) {
        val b = tileBitmap(art, index) ?: return
        canvas.drawBitmap(b, (col * Maps.TILE).toFloat(), (row * Maps.TILE).toFloat(), paint)
    }

    private fun drawTileAt(canvas: Canvas, art: Art, index: Int, x: Float, y: Float, size: Float) {
        val b = tileBitmap(art, index) ?: return
        canvas.drawBitmap(b, Rect(0, 0, b.width, b.height), android.graphics.RectF(x, y, x + size, y + size), paint)
    }

    private fun hash(c: Int, r: Int, seed: Int): Int =
        ((c * 73856093) xor (r * 19349663) xor (seed * 83492791)) and 0x7fffffff

    private fun pick(list: List<Int>, c: Int, r: Int, seed: Int): Int = list[hash(c, r, seed) % list.size]

    private fun grassBase(canvas: Canvas, art: Art, seed: Int) {
        val grass = listOf(9, 9, 9, 57, 103, 105, 11, 21, 9, 57)
        for (r in 0 until Maps.ROWS) for (c in 0 until Maps.COLS) {
            drawTile(canvas, art, pick(grass, c, r, seed), c, r)
        }
    }

    fun background(art: Art, mapId: String, wallpaper: String = "polos", floor: String = "kayu"): Bitmap {
        val key = "$mapId|$wallpaper|$floor"
        cache[key]?.let { return it }
        val bmp = Bitmap.createBitmap(Maps.W.toInt(), Maps.H.toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        when {
            Maps.isPond(mapId) -> paintPond(canvas, art)
            mapId == "kota" -> paintTown(canvas, art)
            mapId == "ladang" -> paintFarm(canvas, art)
            else -> paintHouse(canvas, art, wallpaper, floor)
        }
        cache[key] = bmp
        return bmp
    }

    private fun paintPond(canvas: Canvas, art: Art) {
        grassBase(canvas, art, 11)
        val water = listOf(88, 90, 29, 31, 33, 88, 90)
        val sand = listOf(85, 97, 98, 99, 100, 109, 85, 100)
        for (r in 0 until Maps.ROWS) for (c in 0 until Maps.COLS) {
            val x = c * Maps.TILE + 16f
            val y = r * Maps.TILE + 16f
            val inWater = Maps.inRect(Maps.POND_WATER, x, y)
            val nearWater = x >= Maps.POND_WATER.left - 64f && x <= Maps.POND_WATER.right + 64f &&
                y >= Maps.POND_WATER.top - 64f && y <= Maps.POND_WATER.bottom + 64f
            if (inWater) drawTile(canvas, art, pick(water, c, r, 5), c, r)
            else if (nearWater) drawTile(canvas, art, pick(sand, c, r, 6), c, r)
        }
        // Wooden dock from the south shore into the pond.
        val dockCols = 23..26
        val dockRows = 20..31
        for (r in dockRows) for (c in dockCols) drawTile(canvas, art, if ((c + r) % 2 == 0) 16 else 95, c, r)
        // Trees and bushes around the pond.
        val trees = listOf(
            intArrayOf(2, 2, 23), intArrayOf(6, 3, 63), intArrayOf(11, 2, 23), intArrayOf(17, 2, 65),
            intArrayOf(31, 2, 23), intArrayOf(37, 2, 65), intArrayOf(42, 3, 23), intArrayOf(46, 2, 63),
            intArrayOf(1, 9, 63), intArrayOf(47, 9, 23), intArrayOf(1, 15, 23), intArrayOf(47, 15, 65),
            intArrayOf(1, 22, 65), intArrayOf(47, 22, 23), intArrayOf(4, 28, 23), intArrayOf(11, 29, 63),
            intArrayOf(16, 28, 65), intArrayOf(33, 28, 23), intArrayOf(39, 29, 63), intArrayOf(45, 27, 23)
        )
        for (t in trees) drawTile(canvas, art, t[2], t[0], t[1])
        // Fence pieces along the pond corners.
        for (c in listOf(9, 10, 11, 38, 39, 40)) {
            drawTile(canvas, art, 77, c, 4)
            drawTile(canvas, art, 77, c, 20)
        }
        // Path to the gate at the south.
        for (r in 30..31) for (c in 22..27) drawTile(canvas, art, pick(listOf(80, 1, 80, 7), c, r, 4), c, r)
    }

    private fun paintTown(canvas: Canvas, art: Art) {
        grassBase(canvas, art, 21)
        val path = listOf(80, 1, 80, 7, 84)
        for (r in 0 until Maps.ROWS) for (c in 22..27) drawTile(canvas, art, pick(path, c, r, 3), c, r)
        for (r in 13..18) for (c in 0 until Maps.COLS) drawTile(canvas, art, pick(path, c, r, 4), c, r)
        val plaza = listOf(80, 1, 84, 80)
        for (r in 13..18) for (c in 22..27) drawTile(canvas, art, pick(plaza, c, r, 8), c, r)
        val trees = listOf(
            intArrayOf(2, 2, 23), intArrayOf(2, 8, 63), intArrayOf(2, 22, 23), intArrayOf(6, 29, 65),
            intArrayOf(14, 29, 23), intArrayOf(18, 28, 63), intArrayOf(35, 29, 23), intArrayOf(41, 28, 65),
            intArrayOf(46, 2, 23), intArrayOf(47, 10, 23), intArrayOf(47, 22, 63), intArrayOf(45, 29, 23),
            intArrayOf(8, 10, 65), intArrayOf(16, 20, 63), intArrayOf(38, 20, 65), intArrayOf(44, 10, 63)
        )
        for (t in trees) drawTile(canvas, art, t[2], t[0], t[1])
        for (c in listOf(10, 20, 30, 40)) for (r in listOf(12, 19)) drawTile(canvas, art, 11, c, r)
        // Buildings painted from the bundled town artwork.
        for (b in Maps.townBuildings) {
            art.kit(b.asset.removePrefix("kit/"))?.let { img ->
                canvas.drawBitmap(img, Rect(0, 0, img.width, img.height),
                    android.graphics.RectF(b.x, b.y, b.x + b.w, b.y + b.h), paint)
            }
            // Door mat in front of each shop.
            val g = b.gate
            drawTileAt(canvas, art, 93, g.x + 12f, g.y + 6f, minOf(g.width - 24f, g.height - 12f).coerceAtLeast(28f))
        }
        val deco = listOf(
            arrayOf("a3/home/21.png", 300f, 660f, 190f, 160f),
            arrayOf("a3/home/5.png", 1160f, 660f, 190f, 160f),
            arrayOf("a3/home/3.png", 1360f, 680f, 130f, 140f),
            arrayOf("a3/home/6.png", 20f, 330f, 110f, 90f),
            arrayOf("a3/home/12.png", 900f, 40f, 70f, 100f),
            arrayOf("a3/home/2.png", 700f, 600f, 50f, 110f)
        )
        for (d in deco) {
            art.kit(d[0] as String)?.let { img ->
                canvas.drawBitmap(img, Rect(0, 0, img.width, img.height),
                    android.graphics.RectF(d[1] as Float, d[2] as Float, d[1] as Float + d[3] as Float, d[2] as Float + d[4] as Float), paint)
            }
        }
    }

    private fun paintFarm(canvas: Canvas, art: Art) {
        grassBase(canvas, art, 31)
        val path = listOf(80, 1, 7, 84)
        for (r in 13..18) for (c in 0 until Maps.COLS) drawTile(canvas, art, pick(path, c, r, 9), c, r)
        // Soil plots.
        for (rect in Maps.plotRects) {
            var y = rect.top
            while (y < rect.bottom) {
                var x = rect.left
                var c = 0
                while (x < rect.right) {
                    drawTileAt(canvas, art, if ((c + (y / 32).toInt()) % 2 == 0) 24 else 26, x, y, 32f)
                    x += 32f; c++
                }
                y += 32f
            }
        }
        // Fence around the animal pen.
        val pen = Maps.animalPen
        var x = pen.left
        while (x <= pen.right) {
            drawTileAt(canvas, art, 77, x, pen.top, 32f)
            drawTileAt(canvas, art, 77, x, pen.bottom - 32f, 32f)
            x += 32f
        }
        var y = pen.top
        while (y <= pen.bottom) {
            drawTileAt(canvas, art, 77, pen.left, y, 32f)
            drawTileAt(canvas, art, 77, pen.right - 32f, y, 32f)
            y += 32f
        }
        for (tx in 0 until 6) for (ty in 0 until 5) {
            drawTileAt(canvas, art, pick(listOf(100, 85, 109, 100), tx, ty, 3), pen.left + 24f + tx * 48f, pen.top + 32f + ty * 56f, 48f)
        }
        val trees = listOf(intArrayOf(2, 2, 23), intArrayOf(8, 2, 63), intArrayOf(15, 3, 23), intArrayOf(44, 2, 23), intArrayOf(47, 8, 65), intArrayOf(2, 28, 23), intArrayOf(14, 29, 63), intArrayOf(30, 29, 23), intArrayOf(47, 27, 23))
        for (t in trees) drawTile(canvas, art, t[2], t[0], t[1])
        drawTileAt(canvas, art, 86, 1160f, 600f, 48f)
        drawTileAt(canvas, art, 86, 1420f, 600f, 48f)
    }

    private fun paintHouse(canvas: Canvas, art: Art, wallpaper: String, floor: String) {
        val wallId = GameData.entry("wallpapers", wallpaper)?.tile ?: 93
        val floorId = GameData.entry("floors", floor)?.tile ?: 16
        for (c in 0 until Maps.COLS) drawTile(canvas, art, wallId, c, 0)
        for (r in 0 until Maps.ROWS) for (c in 0 until Maps.COLS) {
            if (r < 7) drawTile(canvas, art, wallId, c, r)
            else drawTile(canvas, art, floorId, c, r)
        }
        // Baseboard strip between wall and floor.
        for (c in 0 until Maps.COLS) drawTile(canvas, art, 80, c, 7)
        // Door mat at the exit.
        for (c in 23..26) drawTile(canvas, art, 93, c, 30)
        for (c in 23..26) drawTile(canvas, art, 80, c, 31)
        // Windows on the wall.
        for (c in listOf(6, 16, 34, 44)) drawTile(canvas, art, 46, c, 2)
        drawTile(canvas, art, 44, 25, 1)
    }
}
