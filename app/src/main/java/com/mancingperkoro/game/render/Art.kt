package com.mancingperkoro.game.render

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.IOException

/** Loads bundled artwork from assets/art and assets/kit once and keeps it in memory. */
class Art(private val assets: AssetManager) {
    private val cache = HashMap<String, Bitmap?>()

    fun bitmap(name: String): Bitmap? = load("art/$name")

    fun kit(path: String): Bitmap? = load("kit/$path")

    /** One of the 24x24 day tiles: kit/a2/perabot_dekorasi_siang/NNN.png. */
    fun tile(index: Int): Bitmap? = load("kit/a2/perabot_dekorasi_siang/%03d.png".format(index))

    /** One of the 24x24 command icons: kit/a2/ikon_perintah/NNN.png. */
    fun icon(index: Int): Bitmap? = load("kit/a2/ikon_perintah/%03d.png".format(index))

    private fun load(path: String): Bitmap? {
        if (cache.containsKey(path)) return cache[path]
        val bmp = try {
            assets.open(path).use { BitmapFactory.decodeStream(it) }
        } catch (_: IOException) {
            null
        }
        cache[path] = bmp
        return bmp
    }
}
