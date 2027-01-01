package com.mancingperkoro.game.render

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.IOException

/** Loads the bundled CC0 artwork from assets/art once and keeps it in memory. */
class Art(private val assets: AssetManager) {
    private val cache = HashMap<String, Bitmap?>()

    fun bitmap(name: String): Bitmap? {
        if (cache.containsKey(name)) return cache[name]
        val bmp = try {
            assets.open("art/$name").use { BitmapFactory.decodeStream(it) }
        } catch (_: IOException) {
            null
        }
        cache[name] = bmp
        return bmp
    }
}
