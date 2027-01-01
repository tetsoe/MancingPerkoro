package com.mancingperkoro.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.view.View
import com.mancingperkoro.game.ui.GameView
import com.mancingperkoro.game.ui.LoginActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import kotlin.math.hypot

/**
 * Renders the real game view and login screen at the target screen sizes and checks
 * that every HUD element stays inside the safe area without overlapping.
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

    private fun renderGame(
        name: String,
        w: Int,
        h: Int,
        insL: Int = 0,
        insT: Int = 0,
        insR: Int = 0,
        insB: Int = 0,
        configure: (GameView) -> Unit = {}
    ): GameView {
        val view = GameView(RuntimeEnvironment.getApplication())
        view.live = false
        view.freezeTimeForPreview()
        view.seedPreviewPlayer()
        view.setPlayerPositionForPreview(848f, 905f)
        view.setSafeInsets(insL, insT, insR, insB)
        configure(view)
        val wSpec = View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY)
        val hSpec = View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        view.measure(wSpec, hSpec)
        view.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        save(bmp, name)
        return view
    }

    private fun assertInside(r: RectF, safeL: Float, safeT: Float, safeR: Float, safeB: Float, w: Int, h: Int, label: String) {
        assertTrue("$label left ${r.left} < safe $safeL", r.left >= safeL - 0.5f)
        assertTrue("$label top ${r.top} < safe $safeT", r.top >= safeT - 0.5f)
        assertTrue("$label right ${r.right} > ${w - safeR}", r.right <= w - safeR + 0.5f)
        assertTrue("$label bottom ${r.bottom} > ${h - safeB}", r.bottom <= h - safeB + 0.5f)
    }

    private fun assertNoOverlap(a: RectF, b: RectF, label: String) {
        val overlap = a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom
        assertFalse("$label overlaps", overlap)
    }

    private fun checkGameLayout(view: GameView, w: Int, h: Int, insL: Int, insT: Int, insR: Int, insB: Int, label: String) {
        val hud = view.hudLayoutForTest()
        val sl = insL.toFloat()
        val st = insT.toFloat()
        val sr = insR.toFloat()
        val sb = insB.toFloat()
        assertInside(hud.profile, sl, st, sr, sb, w, h, "$label profile")
        assertInside(hud.basketBtn, sl, st, sr, sb, w, h, "$label basketBtn")
        assertInside(hud.storageBtn, sl, st, sr, sb, w, h, "$label storageBtn")
        assertInside(hud.chatBtn, sl, st, sr, sb, w, h, "$label chatBtn")
        assertInside(hud.gmBtn, sl, st, sr, sb, w, h, "$label gmBtn")
        assertInside(hud.connPill, sl, st, sr, sb, w, h, "$label connPill")
        assertNoOverlap(hud.profile, hud.chatBtn, "$label profile/chat")
        assertNoOverlap(hud.chatBtn, hud.gmBtn, "$label chat/gm")
        assertNoOverlap(hud.gmBtn, hud.basketBtn, "$label gm/basket")
        assertNoOverlap(hud.profile, hud.basketBtn, "$label profile/basket")
        assertNoOverlap(hud.profile, hud.storageBtn, "$label profile/storage")
        assertNoOverlap(hud.basketBtn, hud.storageBtn, "$label basket/storage")
        assertNoOverlap(hud.profile, hud.connPill, "$label profile/conn")
        assertNoOverlap(hud.basketBtn, hud.connPill, "$label basket/conn")
        assertNoOverlap(hud.storageBtn, hud.connPill, "$label storage/conn")

        // Joystick and action button anchored to the bottom corners.
        assertTrue("$label joystick left", hud.joystick.x - hud.joystickR >= sl - 0.5f)
        assertTrue("$label joystick bottom", hud.joystick.y + hud.joystickR <= h - sb + 0.5f)
        assertTrue("$label action right", hud.action.x + hud.actionR <= w - sr + 0.5f)
        assertTrue("$label action bottom", hud.action.y + hud.actionR <= h - sb + 0.5f)
        val dist = hypot(hud.action.x - hud.joystick.x, hud.action.y - hud.joystick.y)
        assertTrue("$label joystick/action overlap", dist > hud.actionR + hud.joystickR)
        assertTrue("$label controls cover top HUD", hud.joystick.y - hud.joystickR > hud.profile.bottom)

        // Panel stays inside the safe area and its buttons stay inside the panel.
        val p = view.panelBoundsForTest()
        assertInside(p, sl, st, sr, sb, w, h, "$label panel")
        val sell = view.sellBoundsForTest()
        val close = view.closeBoundsForTest()
        val logout = view.logoutBoundsForTest()
        assertTrue("$label sell inside", sell.left > p.left && sell.right < p.right && sell.top > p.top && sell.bottom < p.bottom)
        assertTrue("$label close inside", close.left > p.left && close.right < p.right && close.top > p.top && close.bottom < p.bottom)
        assertTrue("$label logout inside", logout.left > p.left && logout.right < p.right && logout.top > p.top && logout.bottom < p.bottom)
        assertNoOverlap(close, sell, "$label close/sell")
        assertNoOverlap(logout, close, "$label logout/close")
    }

    @Test
    fun layout1280x720() {
        val v = renderGame("game_1280x720.png", 1280, 720)
        checkGameLayout(v, 1280, 720, 0, 0, 0, 0, "1280x720")
        renderGame("game_1280x720_basket.png", 1280, 720) { it.setPanelForPreview(true) }
        renderGame("game_1280x720_storage.png", 1280, 720) { it.setPanelForPreview(false) }
    }

    @Test
    fun gmPanelAndChatFitInsideTheSafeArea() {
        val v = renderGame("game_1280x720_gm.png", 1280, 720) { view ->
            view.seedPreviewPlayer(username = "Ko_Tetsoe", gm = true)
            view.addChatForPreview("Sari_Ngelem", false, "halo semua, ikan lagi galak!")
            view.addChatForPreview("Ko_Tetsoe", true, "siap, mantau kolam dulu ya")
            view.setGmPanelForPreview()
        }
        checkGameLayout(v, 1280, 720, 0, 0, 0, 0, "gm")
        val chatView = renderGame("game_1280x720_chat.png", 1280, 720) { view ->
            view.seedPreviewPlayer()
            view.addChatForPreview("Sari_Ngelem", false, "halo semua, ikan lagi galak!")
            view.addChatForPreview("Ko_Tetsoe", true, "siap, mantau kolam dulu ya")
        }
        checkGameLayout(chatView, 1280, 720, 0, 0, 0, 0, "chat")
    }

    @Test
    fun layout1520x720WithLeftNotch() {
        // 19:9 phone with a camera cutout on the left edge in landscape.
        val v = renderGame("game_1520x720_notch.png", 1520, 720, insL = 84)
        checkGameLayout(v, 1520, 720, 84, 0, 0, 0, "1520x720")
        renderGame("game_1520x720_storage.png", 1520, 720, insL = 84) { it.setPanelForPreview(false) }
    }

    @Test
    fun layout1600x720WithRightNotch() {
        // 20:9 phone, cutout on the right edge when rotated the other way.
        val v = renderGame("game_1600x720_notch.png", 1600, 720, insR = 88)
        checkGameLayout(v, 1600, 720, 0, 0, 88, 0, "1600x720")
        renderGame("game_1600x720_basket.png", 1600, 720, insR = 88) { it.setPanelForPreview(true) }
    }

    @Test
    fun layout2340x1080FullHd() {
        val v = renderGame("game_2340x1080.png", 2340, 1080, insL = 100)
        checkGameLayout(v, 2340, 1080, 100, 0, 0, 0, "2340x1080")
        renderGame("game_2340x1080_basket.png", 2340, 1080, insL = 100) { it.setPanelForPreview(true) }
    }

    @Test
    fun artworkLoadsFromAssets() {
        val ctx = RuntimeEnvironment.getApplication()
        val art = com.mancingperkoro.game.render.Art(ctx.assets)
        val names = listOf(
            "fish_guppy.png", "fish_ubur.png", "fish_gabus.png", "fish_tompel.png", "fish_merah.png",
            "fish_cendro.png", "fish_badut.png", "fish_todak.png", "fish_hiu.png",
            "tree_01.png", "tree_02.png", "bush_01.png"
        )
        for (n in names) {
            val bmp = art.bitmap(n)
            assertTrue("$n must decode", bmp != null && bmp.width > 0 && bmp.height > 0)
        }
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
}
