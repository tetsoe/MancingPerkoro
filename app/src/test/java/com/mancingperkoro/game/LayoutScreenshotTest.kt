package com.mancingperkoro.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.view.View
import com.mancingperkoro.game.ui.GameView
import com.mancingperkoro.game.ui.LoginActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

/**
 * Renders every screen of the game with Robolectric, saves a PNG per screen and
 * checks that buttons stay inside the safe area and that no two texts overlap.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LayoutScreenshotTest {

    private fun outDir(): File {
        val dir = File(System.getProperty("screenshot.dir") ?: "build/screenshots")
        dir.mkdirs()
        return dir
    }

    private fun save(bmp: Bitmap, name: String) {
        FileOutputStream(File(outDir(), name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun renderScreen(name: String, w: Int = 1280, h: Int = 720, insL: Int = 0, insT: Int = 0, insR: Int = 0, insB: Int = 0): GameView {
        val view = GameView(RuntimeEnvironment.getApplication())
        view.freezeTimeForPreview()
        view.seedPreviewPlayer(username = if (name == "gm") "Ko_Tetsoe" else "BudiMancing", gm = name == "gm")
        view.setSafeInsets(insL, insT, insR, insB)
        view.setScreenForPreview(name)
        val wSpec = View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY)
        val hSpec = View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        view.measure(wSpec, hSpec)
        view.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        save(bmp, "screen_${name}_${w}x${h}.png")
        return view
    }

    private fun checkLayout(view: GameView, w: Int, h: Int, insL: Int, insT: Int, insR: Int, insB: Int, label: String) {
        val hits = view.hitsForTest()
        assertTrue("$label must have tappable elements", hits.isNotEmpty())
        for ((id, r) in hits) {
            if (id == "joy") continue
            assertTrue("$label hit $id left ${r.left}", r.left >= insL - 1f)
            assertTrue("$label hit $id top ${r.top}", r.top >= insT - 1f)
            assertTrue("$label hit $id right ${r.right}", r.right <= w - insR + 1f)
            assertTrue("$label hit $id bottom ${r.bottom}", r.bottom <= h - insB + 1f)
        }
        val texts = view.textBoundsForTest()
        var overlaps = 0
        val messages = ArrayList<String>()
        for (i in texts.indices) {
            for (j in i + 1 until texts.size) {
                val a = texts[i]
                val b = texts[j]
                val ix = minOf(a.right, b.right) - maxOf(a.left, b.left)
                val iy = minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)
                if (ix > 2f && iy > 2f) {
                    val area = ix * iy
                    if (area > 60f) {
                        overlaps++
                        if (messages.size < 6) messages.add("texts overlap area=$area a=$a b=$b")
                    }
                }
            }
        }
        assertTrue("$label has overlapping texts: ${messages.joinToString("; ")}", overlaps == 0)
    }

    private val screens = listOf(
        "menu", "profile", "look", "friends", "friendprofile", "chat", "dm", "map", "areas",
        "basket", "storage", "shop", "settings", "credits", "gm", "pond", "town", "farm",
        "animalpanel", "house", "housepanel", "world"
    )

    @Test
    fun everyScreenRendersAt1280x720WithoutOverlap() {
        for (name in screens) {
            val v = renderScreen(name)
            checkLayout(v, 1280, 720, 0, 0, 0, 0, name)
        }
    }

    @Test
    fun screensFitNotchedAndFullHdPhones() {
        for (name in listOf("menu", "profile", "friends", "chat", "shop", "gm", "pond", "town")) {
            val v1 = renderScreen(name, 1520, 720, insL = 84)
            checkLayout(v1, 1520, 720, 84, 0, 0, 0, "$name left notch")
            val v2 = renderScreen(name, 1600, 720, insR = 88)
            checkLayout(v2, 1600, 720, 0, 0, 88, 0, "$name right notch")
            val v3 = renderScreen(name, 2340, 1080, insL = 100)
            checkLayout(v3, 2340, 1080, 100, 0, 0, 0, "$name full hd")
        }
    }

    @Test
    fun artworkAndKitDecode() {
        val ctx = RuntimeEnvironment.getApplication()
        val art = com.mancingperkoro.game.render.Art(ctx.assets)
        val names = listOf(
            "fish_guppy.png", "fish_ubur.png", "fish_gabus.png", "fish_tompel.png", "fish_merah.png",
            "fish_cendro.png", "fish_badut.png", "fish_todak.png", "fish_hiu.png",
            "tree_01.png", "tree_02.png", "bush_01.png", "badge_gm.png",
            "char_male.png", "char_female.png", "animal_goat.png", "bg_village.png", "bg_room.png"
        )
        for (n in names) {
            val bmp = art.bitmap(n)
            assertTrue("$n must decode", bmp != null && bmp.width > 0 && bmp.height > 0)
        }
        assertTrue(art.kit("a3/card/cb2.png") != null)
        assertTrue(art.kit("a3/ongame/wood.png") != null)
        assertTrue(art.kit("a3/bg/10.png") != null)
        assertTrue(art.tile(9) != null)
        assertTrue(art.icon(1) != null)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w640dp-h360dp-land-xhdpi")
    fun loginScreen1280x720() {
        val controller = Robolectric.buildActivity(LoginActivity::class.java).setup()
        val activity = controller.get()
        val decor = activity.window.decorView
        val w = 1280
        val h = 720
        decor.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        decor.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        decor.draw(Canvas(bmp))
        save(bmp, "login_1280x720.png")
        assertEquals(w, decor.width)
        assertEquals(h, decor.height)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w780dp-h360dp-land-xxhdpi")
    fun loginScreen2340x1080() {
        val controller = Robolectric.buildActivity(LoginActivity::class.java).setup()
        val activity = controller.get()
        val decor = activity.window.decorView
        val w = 2340
        val h = 1080
        decor.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        decor.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        decor.draw(Canvas(bmp))
        save(bmp, "login_2340x1080.png")
        assertEquals(w, decor.width)
        assertEquals(h, decor.height)
    }

    @Test
    fun backFromWorldGoesToMenuAndBackAtMenuAsksExit() {
        val view = GameView(RuntimeEnvironment.getApplication())
        view.freezeTimeForPreview()
        view.seedPreviewPlayer()
        view.setScreenForPreview("pond")
        assertTrue(view.handleBack()) // world -> menu
        val hits = view.hitsForTest()
        // No panel open after back; a second back opens the exit dialog.
        assertTrue(view.handleBack())
        view.measure(View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, 1280, 720)
        val bmp = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        assertTrue("exit dialog has yes/no", view.hitsForTest().any { it.first == "exit:yes" } && view.hitsForTest().any { it.first == "exit:no" })
    }
}
