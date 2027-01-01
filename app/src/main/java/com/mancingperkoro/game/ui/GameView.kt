package com.mancingperkoro.game.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import com.mancingperkoro.game.game.FishingEngine
import com.mancingperkoro.game.game.Phase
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
import com.mancingperkoro.game.net.GameSession
import com.mancingperkoro.game.render.Art
import com.mancingperkoro.game.render.MapArt
import com.mancingperkoro.game.world.GameData
import com.mancingperkoro.game.world.Gate
import com.mancingperkoro.game.world.Maps
import org.json.JSONObject
import kotlin.math.hypot

/**
 * One Canvas view for the whole game: login goes to the main menu, maps are explored
 * with a joystick, and every panel (profile, friends, chat, shop, farm, house, GM...)
 * is drawn from bundled artwork bitmaps. Code only positions images and draws text.
 */
class GameView(context: Context) : View(context) {
    val session = GameSession(context)
    private val art = Art(context.assets)
    private val engine = FishingEngine()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    var live = true
    var onLogoutRequested: (() -> Unit)? = null
    var onAuthExpired: (() -> Unit)? = null
    var onExitApp: (() -> Unit)? = null

    private var safeL = 0f
    private var safeT = 0f
    private var safeR = 0f
    private var safeB = 0f

    private enum class Screen { MENU, WORLD }
    private enum class Panel { NONE, PROFILE, FRIENDS, FRIEND_PROFILE, CHAT, DM, MAP, BASKET, STORAGE, SHOP, SETTINGS, GM, FARM, ANIMAL, HOUSE, CREDITS, LOOK, AREA_PICK }
    private var screen = Screen.MENU
    private var panel = Panel.NONE
    private val stack = ArrayList<Panel>()
    private var exitDialog = false

    private var time = 0f
    private var lastFrameMs = 0L
    private var px = 800f
    private var py = 600f
    private var pDir = 1
    private var moving = false
    private var lastMoveSent = 0L
    private var gateCooldown = 0f
    private var travelling = false
    private var lastPondMap = "kolam-1"

    private var joyPointer = -1
    private var joyVecX = 0f
    private var joyVecY = 0f
    private var joyCX = 0f
    private var joyCY = 0f
    private var joyR = 90f

    private var toastText: String? = null
    private var toastUntil = 0f
    private var popupFish: FishCatch? = null
    private var popupUntil = 0f
    private var catchRequested = false
    private var escapeAt = 0f

    private data class Bubble(val from: String, val isGm: Boolean, val text: String, val title: String, val until: Float)
    private val bubbles = ArrayList<Bubble>()
    private var bobberVisible = false
    private var bobberUntil = 0f

    private val hits = ArrayList<Pair<String, RectF>>()
    private val textBounds = ArrayList<RectF>()

    // Panel data
    private var profileTarget: ProfileInfo? = null
    private var profileSelf = true
    private var friendList: List<FriendInfo> = emptyList()
    private var friendRequests: List<String> = emptyList()
    private var proposals: List<String> = emptyList()
    private var searchResults: List<SearchResult> = emptyList()
    private var searchMode = false
    private var friendPage = 0
    private var chatHistory: List<ChatRecord> = emptyList()
    private var dmConversations: List<DmConversation> = emptyList()
    private var dmTarget: String? = null
    private var dmMessages: List<DmMessage> = emptyList()
    private var gmPlayers: List<GmPlayer> = emptyList()
    private var gmPage = 0
    private var shopKind = "rods"
    private var shopPage = 0
    private var basketPage = 0
    private var storagePage = 0
    private var mapPage = 0
    private var creditPage = 0
    private var farmPlot = 0
    private var seedIndex = 0
    private var houseTab = 0
    private var housePage = 0

    val credits: List<String> = listOf(
        "Mancing Perkoro - developer: Ko Tetsoe",
        "UI kit assets (menus, icons, tiles, buildings and decorations in assets/kit) included with the project. All rights stay with their authors.",
        "OPP 2017 Village and Room tiles - Hapiel and the Open Pixel Project contributors - opengameart.org/content/opp2017-village-and-room - CC0 1.0",
        "OPP 2017 Jungle and Temple set - Hapiel and the Open Pixel Project contributors - opengameart.org/content/opp2017-jungle-and-temple-set - CC0 1.0",
        "OPP 2017 Sprites, Characters, Objects and Effects - Hapiel and the Open Pixel Project contributors - opengameart.org/content/opp2017-sprites-characters-objects-effects - CC0 1.0",
        "LPC House Interior and Decorations - Reemax - opengameart.org/content/lpc-house-interior-and-decorations - CC-BY-SA 3.0 (not bundled)",
        "Fish Pack - William.Thompsonj - opengameart.org/content/fish-pack - CC0 1.0",
        "Fish Pack (cartoon fish) - Andrew Tidey - opengameart.org/content/fish-set - CC0 1.0",
        "Free isometric plants pack - dread-knight / yughues - opengameart.org/content/free-isometric-plants-pack - CC0 1.0",
        "Full asset table with authors, sources and licenses: THIRD_PARTY_ASSETS.md"
    )

    init {
        isFocusable = true
        isClickable = true
    }

    private fun u(): Float = height.coerceAtLeast(1) / 720f

    fun startSession() {
        session.onEvent = { onSessionEvent(it) }
        if (session.loadSavedPlayer()) {
            px = session.state.px
            py = session.state.py
            if (session.state.map != "kota" && Maps.isPond(session.state.map)) lastPondMap = session.state.map
        }
        session.syncFromServer()
    }

    fun setSafeInsets(l: Int, t: Int, r: Int, b: Int) {
        safeL = l.toFloat()
        safeT = t.toFloat()
        safeR = r.toFloat()
        safeB = b.toFloat()
        invalidate()
    }

    // ------------------------------------------------------------------ helpers

    private fun bmp(path: String): Bitmap? =
        if (path.startsWith("kit/")) art.kit(path.removePrefix("kit/")) else art.bitmap(path.removePrefix("art/"))

    private fun nineBorder(bm: Bitmap): Int = when (bm) {
        art.kit("a3/card/cb2.png") -> 7
        art.kit("a3/card/cb.png") -> 16
        art.kit("a1/effect/b_p.png") -> 12
        else -> 0
    }

    /** Draws an asset stretched, or as a 9-patch when it has a border so corners keep their shape. */
    private fun drawImg(c: Canvas, bm: Bitmap?, l: Float, t: Float, r: Float, bt: Float, alpha: Int = 255) {
        if (bm == null || r <= l || bt <= t) return
        val border = nineBorder(bm)
        if (border <= 0 || bm.width > 80) {
            val p = Paint(Paint.FILTER_BITMAP_FLAG)
            p.alpha = alpha
            c.drawBitmap(bm, Rect(0, 0, bm.width, bm.height), RectF(l, t, r, bt), p)
            return
        }
        drawNine(c, bm, l, t, r, bt, border, null, alpha)
    }

    private fun drawTint(c: Canvas, bm: Bitmap?, l: Float, t: Float, r: Float, bt: Float, color: Int, alpha: Int = 255) {
        if (bm == null || r <= l || bt <= t) return
        val border = nineBorder(bm)
        if (border <= 0 || bm.width > 80) {
            val p = Paint(Paint.FILTER_BITMAP_FLAG)
            p.colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.MULTIPLY)
            p.alpha = alpha
            c.drawBitmap(bm, Rect(0, 0, bm.width, bm.height), RectF(l, t, r, bt), p)
            return
        }
        drawNine(c, bm, l, t, r, bt, border, color, alpha)
    }

    private fun drawNine(c: Canvas, bm: Bitmap, l: Float, t: Float, r: Float, bt: Float, border: Int, tint: Int?, alpha: Int) {
        val w = bm.width
        val h = bm.height
        val bd = minOf(border, w / 2, h / 2)
        val p = Paint(Paint.FILTER_BITMAP_FLAG)
        p.alpha = alpha
        if (tint != null) p.colorFilter = PorterDuffColorFilter(tint, PorterDuff.Mode.MULTIPLY)
        val sx = intArrayOf(0, bd, w - bd, w)
        val sy = intArrayOf(0, bd, h - bd, h)
        val dx = floatArrayOf(l, l + bd, r - bd, r)
        val dy = floatArrayOf(t, t + bd, bt - bd, bt)
        for (i in 0..2) for (j in 0..2) {
            val sw = sx[i + 1] - sx[i]
            val sh = sy[j + 1] - sy[j]
            if (sw <= 0 || sh <= 0) continue
            c.drawBitmap(bm, Rect(sx[i], sy[j], sx[i + 1], sy[j + 1]), RectF(dx[i], dy[j], dx[i + 1], dy[j + 1]), p)
        }
    }

    private fun ellipsize(value: String, p: Paint, maxWidth: Float): String {
        if (maxWidth <= 0f || p.measureText(value) <= maxWidth) return value
        var s = value
        while (s.length > 1 && p.measureText("$s…") > maxWidth) s = s.dropLast(1)
        return "$s…"
    }

    private fun text(c: Canvas, value: String, x: Float, y: Float, size: Float, color: Int, align: Paint.Align = Paint.Align.LEFT, bold: Boolean = false, maxWidth: Float = -1f, shadow: Boolean = false) {
        val p = textPaint
        p.textSize = size
        p.color = color
        p.textAlign = align
        p.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        if (shadow) p.setShadowLayer(3f, 1.5f, 1.5f, Color.argb(200, 0, 0, 0)) else p.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
        val t = ellipsize(value, p, maxWidth)
        c.drawText(t, x, y, p)
        if (!live) {
            val w = p.measureText(t)
            val left = when (align) {
                Paint.Align.CENTER -> x - w / 2f
                Paint.Align.RIGHT -> x - w
                else -> x
            }
            textBounds.add(RectF(left, y - size * 0.92f, left + w, y + size * 0.28f))
        }
    }

    private fun hit(id: String, r: RectF) {
        hits.add(id to RectF(r))
    }

    private fun styleColor(style: Int): Int = when (style) {
        1 -> 0xFFF2B134.toInt()
        2 -> 0xFFE05A4F.toInt()
        3 -> 0xFF62B25B.toInt()
        4 -> 0xFFB9C4CC.toInt()
        else -> 0xFF3E9BD6.toInt()
    }

    private fun button(c: Canvas, r: RectF, label: String, hitId: String?, style: Int = 0, size: Float = 15f) {
        val asset = art.kit("a3/card/cb.png") ?: art.kit("a3/card/cb2.png")
        drawTint(c, asset, r.left, r.top, r.right, r.bottom, styleColor(style))
        val fg = if (style == 1 || style == 4) 0xFF2A1A00.toInt() else Color.WHITE
        text(c, label, r.centerX(), r.centerY() + size * 0.34f, size, fg, Paint.Align.CENTER, true, r.width() - 10f)
        if (hitId != null) hit(hitId, r)
    }

    private fun badge(c: Canvas, x: Float, y: Float, size: Float): Float {
        drawImg(c, art.bitmap("badge_gm.png"), x, y, x + size, y + size)
        return size
    }

    private fun nameWithBadgeWidth(name: String, size: Float, gm: Boolean): Float {
        textPaint.textSize = size
        textPaint.typeface = Typeface.DEFAULT_BOLD
        return textPaint.measureText(name) + if (gm) size * 1.25f else 0f
    }

    /** Draws a name, an optional asset badge and optional title, centred on cx. */
    private fun drawNameLine(c: Canvas, cx: Float, y: Float, name: String, gm: Boolean, title: String, size: Float, color: Int, shadow: Boolean = true) {
        val total = nameWithBadgeWidth(name, size, gm)
        val left = cx - total / 2f
        text(c, name, left, y, size, color, Paint.Align.LEFT, true, -1f, shadow)
        if (gm) badge(c, left + total - size * 1.25f, y - size * 0.95f, size * 1.15f)
        if (title.isNotBlank() && !Maps.isPond(session.currentMap)) {
            // Titles are shown on profiles and in chat, not under every name tag.
        }
    }

    private fun faceTile(face: String): Int = when (face) {
        "ceria" -> 70
        "kalem" -> 72
        "tegas" -> 74
        else -> 68
    }

    private fun faceBitmap(face: String): Bitmap? = art.tile(faceTile(face))

    private fun headAsset(name: String): Bitmap? = when (name) {
        "female", "f" -> bmp("art/char_female.png")
        else -> bmp("art/char_male.png")
    }

    private fun toasts(msg: String) {
        toastText = msg
        toastUntil = time + 2.6f
    }

    // ------------------------------------------------------------------ session events

    private fun onSessionEvent(event: GameSession.Event) {
        when (event) {
            is GameSession.Event.StateUpdated -> {
                if (screen == Screen.WORLD && panel == Panel.NONE) {
                    px = session.state.px
                    py = session.state.py
                }
                val notices = session.state.notices.toList()
                if (notices.isNotEmpty()) {
                    toasts(notices.joinToString(" "))
                    session.sendAction("clearNotices")
                }
                invalidate()
            }
            is GameSession.Event.Caught -> {
                engine.markCatch(event.fish)
                engine.reset()
                catchRequested = false
                popupFish = event.fish
                popupUntil = time + 3.6f
                if (event.levelUps > 0) toasts("Naik ke Lv ${session.state.level}!")
            }
            is GameSession.Event.CatchFull -> {
                engine.reset()
                catchRequested = false
                toasts(event.message)
            }
            is GameSession.Event.Sold -> toasts("Laku Rp ${money(event.amount)}")
            is GameSession.Event.Toast -> toasts(event.message)
            is GameSession.Event.Chat -> {
                bubbles.add(Bubble(event.from, event.isGm, event.text, event.title, time + 5f))
                if (panel == Panel.CHAT) loadChatHistory()
            }
            is GameSession.Event.GmList -> {
                gmPlayers = event.players
                invalidate()
            }
            is GameSession.Event.ConnectionChanged -> invalidate()
            is GameSession.Event.PlayersChanged -> invalidate()
            is GameSession.Event.MapChanged -> {
                others.clear()
                engine.reset()
                px = session.state.px
                py = session.state.py
                gateCooldown = 2f
                travelling = false
                if (Maps.isPond(event.map)) lastPondMap = event.map
                toasts("Memasuki ${GameData.mapName(event.map)}")
                invalidate()
            }
            is GameSession.Event.Kicked -> {
                session.leaveWorld()
                screen = Screen.MENU
                panel = Panel.NONE
                stack.clear()
                toasts("Kamu dikeluarkan dari kolam oleh GM.")
                invalidate()
            }
            is GameSession.Event.AuthExpired -> {
                session.logout()
                onAuthExpired?.invoke()
            }
        }
    }

    private val others: MutableList<RemotePlayer> get() = session.others

    // ------------------------------------------------------------------ map navigation

    private fun goMenu() {
        session.leaveWorld()
        screen = Screen.MENU
        panel = Panel.NONE
        stack.clear()
        joyVecX = 0f; joyVecY = 0f; joyPointer = -1
        invalidate()
    }

    private fun enterWorld(map: String) {
        panel = Panel.NONE
        stack.clear()
        screen = Screen.WORLD
        session.travel(map, Maps.spawnX(map), Maps.spawnY(map)) { err ->
            if (err == null) {
                px = Maps.spawnX(map)
                py = Maps.spawnY(map)
                gateCooldown = 2f
                travelling = false
                if (Maps.isPond(map)) lastPondMap = map
                session.enterWorld()
            } else {
                travelling = false
            }
            invalidate()
        }
    }

    private fun useGate(gate: Gate) {
        if (travelling || gateCooldown > 0f) return
        travelling = true
        gateCooldown = 2.5f
        when (gate.action) {
            "shop" -> {
                travelling = false
                shopKind = gate.shopKind
                shopPage = 0
                openPanel(Panel.SHOP)
            }
            "pondgate" -> {
                val target = if (Maps.isPond(session.state.map)) session.state.map else lastPondMap
                session.travel(target, Maps.spawnX(target), Maps.spawnY(target)) { err ->
                    travelling = false
                    if (err == null) {
                        px = Maps.spawnX(target); py = Maps.spawnY(target)
                        gateCooldown = 2f
                        session.enterWorld()
                    }
                }
            }
            else -> {
                val target = gate.toMap
                session.travel(target, Maps.spawnX(target), Maps.spawnY(target)) { err ->
                    travelling = false
                    if (err == null) {
                        px = Maps.spawnX(target); py = Maps.spawnY(target)
                        gateCooldown = 2f
                        session.enterWorld()
                    }
                }
            }
        }
    }

    private fun openPanel(p: Panel) {
        if (panel != Panel.NONE) stack.add(panel)
        panel = p
        when (p) {
            Panel.FRIENDS -> loadFriends()
            Panel.CHAT -> { loadChatHistory(); loadDmList() }
            Panel.GM -> { gmPage = 0; session.requestGmList() }
            Panel.PROFILE -> { profileSelf = true; openSelfProfile() }
            Panel.FARM -> { seedIndex = 0 }
            else -> {}
        }
        invalidate()
    }

    private fun closePanel() {
        if (stack.isNotEmpty()) panel = stack.removeAt(stack.size - 1) else panel = Panel.NONE
        if (panel == Panel.NONE && screen == Screen.WORLD) session.enterWorldIfNeeded()
        invalidate()
    }

    private fun GameSession.enterWorldIfNeeded() {
        if (screen == Screen.WORLD && !online && inWorld) enterWorld()
    }

    fun handleBack(): Boolean {
        if (exitDialog) { exitDialog = false; invalidate(); return true }
        if (panel != Panel.NONE) { closePanel(); return true }
        if (screen == Screen.WORLD) { goMenu(); return true }
        exitDialog = true
        invalidate()
        return true
    }

    // ------------------------------------------------------------------ server data helpers

    private fun loadFriends() {
        session.sendAction("friends", JSONObject()) { err, resp ->
            if (err == null && resp != null) {
                friendList = com.mancingperkoro.game.net.Protocol.parseFriends(resp)
                friendRequests = com.mancingperkoro.game.net.Protocol.parseStringList(resp, "requests")
                proposals = com.mancingperkoro.game.net.Protocol.parseStringList(resp, "proposals")
                if (friendPage * 3 >= friendRequests.size + friendList.size + proposals.size) friendPage = 0
            }
            invalidate()
        }
    }

    private fun loadChatHistory() {
        val map = session.state.map
        session.sendAction("chatHistory", JSONObject().put("map", map)) { err, resp ->
            if (err == null && resp != null) chatHistory = com.mancingperkoro.game.net.Protocol.parseChatHistory(resp)
            invalidate()
        }
    }

    private fun loadDmList() {
        session.sendAction("dmList", JSONObject()) { err, resp ->
            if (err == null && resp != null) dmConversations = com.mancingperkoro.game.net.Protocol.parseDmList(resp)
            invalidate()
        }
    }

    private fun openSelfProfile() {
        val s = session.state
        profileTarget = ProfileInfo(s.username, s.level, s.title, s.isGm, s.partner, s.map, s.shirt, s.hair, s.face, s.basket.size, session.online)
        profileSelf = true
    }

    private fun openFriendProfile(name: String) {
        profileSelf = false
        profileTarget = null
        panel = Panel.FRIEND_PROFILE
        invalidate()
        session.sendAction("profile", JSONObject().put("name", name)) { _, resp ->
            if (resp != null) profileTarget = com.mancingperkoro.game.net.Protocol.parseProfile(resp)
            invalidate()
        }
    }

    private fun openDm(name: String) {
        dmTarget = name
        panel = Panel.DM
        session.sendAction("dmHistory", JSONObject().put("with", name)) { _, resp ->
            if (resp != null) dmMessages = com.mancingperkoro.game.net.Protocol.parseDmHistory(resp)
            invalidate()
        }
        invalidate()
    }

    private fun askText(title: String, hint: String, initial: String = "", onOk: (String) -> Unit) {
        val act = context as? Activity ?: return
        val input = EditText(act).apply {
            this.hint = hint
            setText(initial)
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine(true)
        }
        AlertDialog.Builder(act)
            .setTitle(title)
            .setView(input)
            .setPositiveButton("Kirim") { _, _ -> onOk(input.text.toString().trim()) }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun money(v: Int): String {
        val raw = v.toString()
        val sb = StringBuilder()
        for ((i, ch) in raw.withIndex()) {
            if (i > 0 && (raw.length - i) % 3 == 0) sb.append('.')
            sb.append(ch)
        }
        return "Rp $sb"
    }

    // ------------------------------------------------------------------ draw root

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        hits.clear()
        textBounds.clear()
        val now = System.currentTimeMillis()
        if (live) {
            val dt = if (lastFrameMs == 0L) 0f else ((now - lastFrameMs) / 1000f).coerceAtMost(0.1f)
            lastFrameMs = now
            if (live) {
                time += dt
                updateWorld(dt)
            }
        }
        if (screen == Screen.MENU) drawMenu(canvas) else drawWorldScene(canvas)
        if (panel != Panel.NONE) {
            hits.clear()
            textBounds.clear()
            drawPanel(canvas)
        }
        drawToast(canvas)
        if (exitDialog) drawExitDialog(canvas)
        if (live) postInvalidateDelayed(33)
    }

    private fun drawToast(c: Canvas) {
        val msg = toastText ?: return
        if (time > toastUntil) { toastText = null; return }
        val uu = u()
        val w = width.toFloat()
        val tw = minOf(w - safeL - safeR - 80 * uu, textPaint.measureText(msg) + 70 * uu)
        val r = RectF((w - tw) / 2f, safeT + height * 0.16f, (w + tw) / 2f, safeT + height * 0.16f + 46 * uu)
        drawImg(c, art.kit("a3/card/cb2.png"), r.left, r.top, r.right, r.bottom)
        text(c, msg, r.centerX(), r.centerY() + 6 * uu, 16f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true, r.width() - 20 * uu)
    }

    private fun drawExitDialog(c: Canvas) {
        val uu = u()
        val w = width.toFloat(); val h = height.toFloat()
        val r = RectF(w / 2 - 230 * uu, h / 2 - 130 * uu, w / 2 + 230 * uu, h / 2 + 130 * uu)
        drawImg(c, art.kit("a3/card/cb2.png"), r.left, r.top, r.right, r.bottom)
        drawImg(c, art.kit("a3/ongame/wood.png"), r.left + 14 * uu, r.top + 14 * uu, r.right - 14 * uu, r.top + 64 * uu)
        text(c, "Keluar Aplikasi", r.centerX(), r.top + 48 * uu, 20f * uu, Color.WHITE, Paint.Align.CENTER, true)
        text(c, "Yakin mau keluar dari Mancing Perkoro?", r.centerX(), r.top + 110 * uu, 16f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true, r.width() - 40 * uu)
        val by = r.top + 150 * uu
        button(c, RectF(r.left + 34 * uu, by, r.centerX() - 12 * uu, by + 54 * uu), "Ya, Keluar", "exit:yes", 2, 17f * uu)
        button(c, RectF(r.centerX() + 12 * uu, by, r.right - 34 * uu, by + 54 * uu), "Tidak", "exit:no", 0, 17f * uu)
    }

    // ------------------------------------------------------------------ main menu

    private fun drawMenu(c: Canvas) {
        val uu = u()
        val w = width.toFloat(); val h = height.toFloat()
        drawImg(c, art.kit("a3/bg/10.png"), 0f, 0f, w, h)
        drawImg(c, art.kit("a3/bg/11.png"), 0f, h * 0.55f, w, h, 180)
        drawImg(c, art.kit("a3/ongame/wood.png"), safeL + 30 * uu, safeT + 14 * uu, w - safeR - 30 * uu, safeT + 84 * uu)
        text(c, "MENU UTAMA", w / 2f, safeT + 62 * uu, 34f * uu, 0xFFFFF1C2.toInt(), Paint.Align.CENTER, true)
        text(c, "Mancing Perkoro", safeL + 52 * uu, safeT + 60 * uu, 22f * uu, 0xFFFFE9A8.toInt(), Paint.Align.LEFT, true, -1f, true)

        // Player chip on the right of the title bar.
        val st = session.state
        val chip = RectF(w - safeR - 330 * uu, safeT + 24 * uu, w - safeR - 40 * uu, safeT + 76 * uu)
        drawImg(c, art.kit("a3/card/cb2.png"), chip.left, chip.top, chip.right, chip.bottom)
        drawImg(c, faceBitmap(st.face), chip.left + 6 * uu, chip.top + 4 * uu, chip.left + 46 * uu, chip.top + 44 * uu)
        text(c, st.username.ifBlank { "Pemain" }, chip.left + 54 * uu, chip.top + 30 * uu, 15f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true, 120 * uu)
        if (st.isGm) badge(c, chip.left + 180 * uu, chip.top + 6 * uu, 30 * uu)
        drawImg(c, art.kit("a2/kebun/coin.png"), chip.left + 206 * uu, chip.top + 16 * uu, chip.left + 228 * uu, chip.top + 40 * uu)
        text(c, money(st.money), chip.left + 232 * uu, chip.top + 36 * uu, 14f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true, 70 * uu)

        if (st.isGm) {
            val gr = RectF(safeL + 40 * uu, safeT + 96 * uu, safeL + 250 * uu, safeT + 148 * uu)
            drawImg(c, art.kit("a3/card/cb.png"), gr.left, gr.top, gr.right, gr.bottom)
            badge(c, gr.left + 10 * uu, gr.top + 8 * uu, 34 * uu)
            text(c, "Menu GM", gr.left + 54 * uu, gr.top + 34 * uu, 16f * uu, Color.WHITE, Paint.Align.LEFT, true)
            hit("menu:gm", gr)
        }

        val entries = listOf(
            Triple("Profil", "menu:profile", 1),
            Triple("Teman", "menu:friends", 12),
            Triple("Chat", "menu:chat", 3),
            Triple("Peta/Area", "menu:map", 23),
            Triple("Keranjang", "menu:basket", 7),
            Triple("Gudang", "menu:storage", 15),
            Triple("Toko", "menu:shop", 13),
            Triple("Pengaturan", "menu:settings", 2),
            Triple("Keluar", "menu:exit", 17)
        )
        val cols = 3
        val top = safeT + 168 * uu
        val bottom = h - safeB - 28 * uu
        val cardW = minOf(250 * uu, (w - safeL - safeR - 80 * uu) / 3f)
        val cardH = minOf(160 * uu, (bottom - top - 24 * uu) / 3f)
        val gapX = 16 * uu
        val gapY = 10 * uu
        val gridW = cols * cardW + (cols - 1) * gapX
        val startX = safeL + (w - safeL - safeR - gridW) / 2f
        for ((i, e) in entries.withIndex()) {
            val cx = startX + (i % cols) * (cardW + gapX)
            val cy = top + (i / cols) * (cardH + gapY)
            val r = RectF(cx, cy, cx + cardW, cy + cardH)
            val card = art.kit("a3/card/cb2.png")
            drawImg(c, card, r.left, r.top, r.right, r.bottom)
            val icon = art.icon(e.third)
            val isz = minOf(cardH * 0.56f, 84 * uu)
            drawImg(c, icon, r.centerX() - isz / 2f, r.top + cardH * 0.12f, r.centerX() + isz / 2f, r.top + cardH * 0.12f + isz)
            val labelColor = if (e.second == "menu:exit") 0xFFB03A2E.toInt() else 0xFF24323C.toInt()
            text(c, e.first, r.centerX(), r.bottom - cardH * 0.16f, 17f * uu, labelColor, Paint.Align.CENTER, true, cardW - 12 * uu)
            hit(e.second, r)
        }
        text(c, "Pilih menu. Back di menu ini untuk keluar aplikasi.", w / 2f, h - safeB - 8 * uu, 12f * uu, 0xFF263B22.toInt(), Paint.Align.CENTER, true, -1f, true)
    }

    // ------------------------------------------------------------------ world

    private fun updateWorld(dt: Float) {
        if (gateCooldown > 0f) gateCooldown = maxOf(0f, gateCooldown - dt)
        if (screen != Screen.WORLD) return
        val map = session.state.map
        if (panel == Panel.NONE && !exitDialog) {
            val speed = 190f
            moving = joyVecX != 0f || joyVecY != 0f
            if (moving) {
                val next = Maps.moved(map, px, py, joyVecX * speed * dt, joyVecY * speed * dt)
                px = next.first
                py = next.second
                if (joyVecX != 0f) pDir = if (joyVecX < 0f) -1 else 1
                val nowMs = System.currentTimeMillis()
                if (nowMs - lastMoveSent > 60) {
                    lastMoveSent = nowMs
                    session.sendMove(px, py, pDir, 0)
                }
            }
            // Gates and shop doors.
            if (gateCooldown <= 0f && !travelling) {
                for (g in Maps.gates(map)) {
                    if (g.contains(px, py)) { useGate(g); break }
                }
            }
        }
        // Fishing engine.
        if (Maps.isPond(map) && panel == Panel.NONE) {
            engine.update(dt, session.state.level)
            if (engine.phase == Phase.CAUGHT && !catchRequested) {
                catchRequested = true
                session.finishCatch()
            }
            if (engine.phase == Phase.ESCAPED) {
                if (escapeAt == 0f) {
                    escapeAt = time + 1.6f
                    engine.failReason?.let { toasts(it) }
                } else if (time >= escapeAt) {
                    escapeAt = 0f
                    engine.reset()
                }
            } else escapeAt = 0f
            bobberVisible = engine.phase == Phase.WAITING || engine.phase == Phase.BITE || engine.phase == Phase.REELING || engine.phase == Phase.CAUGHT
            bobberUntil = time
        } else {
            bobberVisible = false
        }
        bubbles.removeAll { it.until < time }
        if (popupFish != null && time > popupUntil) popupFish = null
    }

    private fun drawWorldScene(c: Canvas) {
        val uu = u()
        val w = width.toFloat(); val h = height.toFloat()
        val st = session.state
        val map = st.map
        val bg = MapArt.background(art, map, st.wallpaper, st.floor)
        // Camera follows the player, zooms to cover wide screens and stays inside the map.
        val zoom = maxOf(1f, w / Maps.W, h / Maps.H)
        val viewW = w / zoom
        val viewH = h / zoom
        val camX = (px - viewW / 2f).coerceIn(0f, maxOf(0f, Maps.W - viewW))
        val camY = (py - viewH / 2f).coerceIn(0f, maxOf(0f, Maps.H - viewH))
        c.save()
        c.scale(zoom, zoom)
        c.translate(-camX, -camY)
        c.drawBitmap(bg, 0f, 0f, paint)

        // Farm plots with their crop stage.
        if (map == "ladang") {
            for (i in 0 until Maps.plotRects.size) {
                val p = st.plots[i]
                val r = Maps.plotRects[i]
                when {
                    p == null -> {}
                    p.wateredAt == 0L -> drawImg(c, art.tile(24), r.left + 16f, r.top + 16f, r.right - 16f, r.bottom - 16f)
                    else -> {
                        val seed = GameData.seed(p.seed)
                        val elapsed = System.currentTimeMillis() - p.plantedAt
                        val mature = seed != null && elapsed >= seed.growMs
                        drawImg(c, art.tile(if (mature) 78 else 86), r.centerX() - 32f, r.centerY() - 32f, r.centerX() + 32f, r.centerY() + 32f)
                    }
                }
            }
            // Animals in the pen.
            for ((i, a) in st.animals.withIndex()) {
                val ax = Maps.animalPen.left + 70f + i * 100f
                val ay = Maps.animalPen.top + 150f + (i % 2) * 100f
                drawImg(c, art.bitmap("animal_goat.png"), ax, ay, ax + 84f, ay + 84f)
                text(c, a.name, ax + 42f, ay - 6f, 14f, Color.WHITE, Paint.Align.CENTER, true, -1f, true)
            }
        }
        // House furniture in fixed slots.
        if (map == "rumah") {
            for ((i, id) in st.housePlaced.withIndex()) {
                if (i >= Maps.houseSlots.size) break
                val tile = GameData.entry("furniture", id)?.tile ?: continue
                val r = Maps.houseSlots[i]
                drawImg(c, art.tile(tile), r.left, r.top, r.right, r.bottom)
            }
        }
        // Gate signs with map labels.
        for (g in Maps.gates(map)) {
            val cx = g.centerX
            val cy = g.centerY
            val lw = (g.label.length * 8.5f + 36f).coerceAtLeast(120f)
            val lr = RectF(cx - lw / 2f, cy - 16f, cx + lw / 2f, cy + 16f)
            if (lr.left > camX - 160 && lr.right < camX + viewW + 160) {
                drawImg(c, art.kit("a3/card/cb.png"), lr.left, lr.top, lr.right, lr.bottom)
                text(c, g.label, lr.centerX(), lr.centerY() + 5f, 14f, 0xFF24323C.toInt(), Paint.Align.CENTER, true, lw - 8f)
                if (g.action == "shop") {
                    val icon = art.kit("a1/ongame/room.png")
                    drawImg(c, icon, g.centerX - 14f, g.y + g.height - 30f, g.centerX + 14f, g.y + g.height - 4f)
                }
            }
        }
        // Bobber float in the pond.
        if (Maps.isPond(map)) {
            drawImg(c, art.kit("a3/ongame/cr0.png"), Maps.BOB_X - 12f, Maps.BOB_Y - 12f, Maps.BOB_X + 12f, Maps.BOB_Y + 12f)
            if (bobberVisible) {
                val bob = if (engine.phase == Phase.BITE) (kotlin.math.sin(time * 14f) * 4f) else 0f
                drawImg(c, art.kit("a1/img/p.png"), Maps.BOB_X - 14f, Maps.BOB_Y - 26f + bob, Maps.BOB_X + 14f, Maps.BOB_Y + 6f + bob)
            }
        }
        // Other players on this map.
        for (o in others) {
            drawActor(c, o.name, o.x, o.y, o.dir, o.gm, o.title, o.face, o.shirt, false)
        }
        // Local player.
        drawActor(c, st.username, px, py, pDir, st.isGm, st.title, st.face, st.shirt, true)

        // Chat bubbles above heads.
        for (b in bubbles) {
            val target = if (b.from == st.username) floatArrayOf(px, py) else {
                val o = others.firstOrNull { it.name == b.from }
                if (o == null) floatArrayOf(px, py) else floatArrayOf(o.x, o.y)
            }
            drawBubble(c, b, target[0], target[1] - 92f)
        }
        c.restore()

        // HUD.
        drawWorldHud(c, uu, w, h, map)

        // Catch popup.
        popupFish?.let { fish ->
            val pr = RectF(w / 2 - 190 * uu, safeT + 110 * uu, w / 2 + 190 * uu, safeT + 270 * uu)
            drawImg(c, art.kit("a3/card/cb2.png"), pr.left, pr.top, pr.right, pr.bottom)
            drawImg(c, art.bitmap("fish_${fish.species}.png") ?: art.kit("a3/ongame/star.png"), pr.left + 16 * uu, pr.top + 28 * uu, pr.left + 116 * uu, pr.top + 128 * uu)
            text(c, fish.name, pr.left + 130 * uu, pr.top + 56 * uu, 20f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true, pr.width() - 140 * uu)
            text(c, "${fish.weightKg} kg • ${fish.rarity}", pr.left + 130 * uu, pr.top + 86 * uu, 15f * uu, 0xFF4A5A64.toInt(), Paint.Align.LEFT, false, pr.width() - 140 * uu)
            text(c, "+${fish.xp} XP", pr.left + 130 * uu, pr.top + 112 * uu, 15f * uu, 0xFF2E7D32.toInt(), Paint.Align.LEFT, true)
            text(c, money(fish.value), pr.left + 130 * uu, pr.top + 138 * uu, 15f * uu, 0xFF9A6B16.toInt(), Paint.Align.LEFT, true)
        }
    }

    private fun drawActor(c: Canvas, name: String, x: Float, y: Float, dir: Int, gm: Boolean, title: String, face: String, shirt: String, self: Boolean) {
        val sheet = headAsset("male")
        val walking = self && moving
        val frame = if (walking) ((time * 8f).toInt() % 2) else 0
        val dst = RectF(x - 36f, y - 68f, x + 36f, y + 22f)
        if (sheet != null) {
            val fw = sheet.width / 2
            val src = Rect(fw * frame, 0, fw * (frame + 1), sheet.height)
            val p = Paint(Paint.FILTER_BITMAP_FLAG)
            if (!self) p.alpha = 240
            c.drawBitmap(sheet, src, dst, p)
        } else {
            drawImg(c, faceBitmap(face), x - 24f, y - 56f, x + 24f, y - 8f)
        }
        // Soft shadow under feet: use the focus icon asset as a light oval.
        val total = nameWithBadgeWidth(name, 15f, gm)
        val left = x - total / 2f
        text(c, name, left, y - 74f, 15f, if (self) 0xFFFFF1A8.toInt() else Color.WHITE, Paint.Align.LEFT, true, -1f, true)
        if (gm) badge(c, left + total - 18f, y - 92f, 20f)
        if (title.isNotBlank()) {
            text(c, title, x, y + 36f, 12f, 0xFFFFE9A8.toInt(), Paint.Align.CENTER, true, -1f, true)
        }
    }

    private fun drawBubble(c: Canvas, b: Bubble, x: Float, y: Float) {
        val size = 15f
        textPaint.textSize = size
        val maxText = 230f
        val tw = minOf(maxText, textPaint.measureText(b.text)) + 26f
        val r = RectF(x - tw / 2f, y - 72f, x + tw / 2f, y - 4f)
        drawImg(c, art.kit("a1/effect/b_p.png"), r.left, r.top, r.right, r.bottom)
        val nameLine = if (b.title.isNotBlank()) "${b.from} • ${b.title}" else b.from
        val nl = nameWithBadgeWidth(nameLine, 12f, b.isGm)
        val nleft = r.centerX() - nl / 2f
        text(c, nameLine, nleft, r.top + 20f, 12f, 0xFF8A5A00.toInt(), Paint.Align.LEFT, true, tw - 14f)
        if (b.isGm) badge(c, nleft + nl - 15f, r.top + 7f, 16f)
        text(c, b.text, r.centerX(), r.top + 48f, 14f, 0xFF24323C.toInt(), Paint.Align.CENTER, false, tw - 16f)
    }

    private fun drawWorldHud(c: Canvas, uu: Float, w: Float, h: Float, map: String) {
        val st = session.state
        val top = safeT + 14 * uu
        // Map/area chip top-left. In a pond it is the tappable area label.
        val chip = RectF(safeL + 16 * uu, top, safeL + 16 * uu + 300 * uu, top + 54 * uu)
        drawImg(c, art.kit("a3/card/cb2.png"), chip.left, chip.top, chip.right, chip.bottom)
        val label = if (Maps.isPond(map)) "${GameData.area(map)?.name ?: map}  ▼" else GameData.mapName(map)
        text(c, label, chip.left + 14 * uu, chip.top + 34 * uu, 16f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true, chip.width() - 28 * uu)
        if (Maps.isPond(map)) hit("world:area", chip)

        // Top-right buttons: chat history, GM (owner only), menu.
        var bx = w - safeR - 16 * uu
        val btnSz = 54 * uu
        fun iconBtn(asset: Bitmap?, id: String, badgeIcon: Boolean = false): RectF {
            val r = RectF(bx - btnSz, top, bx, top + btnSz)
            drawImg(c, art.kit("a3/card/cb2.png"), r.left, r.top, r.right, r.bottom)
            if (badgeIcon) drawImg(c, art.bitmap("badge_gm.png"), r.left + 9 * uu, r.top + 7 * uu, r.right - 9 * uu, r.bottom - 7 * uu)
            else drawImg(c, asset, r.left + 10 * uu, r.top + 10 * uu, r.right - 10 * uu, r.bottom - 10 * uu)
            bx -= btnSz + 8 * uu
            hit(id, r)
            return r
        }
        iconBtn(art.kit("a1/main/arW.png") ?: art.kit("a1/main/arF.png"), "world:menu")
        if (st.isGm) iconBtn(null, "world:gm", badgeIcon = true)
        iconBtn(art.kit("a1/ongame/msg0.png"), "world:chat")

        // Money chip under the top-right buttons.
        val mc = RectF(w - safeR - 210 * uu, top + btnSz + 8 * uu, w - safeR - 16 * uu, top + btnSz + 50 * uu)
        drawImg(c, art.kit("a3/card/cb2.png"), mc.left, mc.top, mc.right, mc.bottom)
        drawImg(c, art.kit("a2/kebun/coin.png"), mc.left + 10 * uu, mc.top + 8 * uu, mc.left + 30 * uu, mc.top + 28 * uu)
        text(c, money(st.money), mc.left + 36 * uu, mc.top + 28 * uu, 15f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true, mc.width() - 44 * uu)
        text(c, if (session.online) "Online ${session.onlineCount}" else "Offline", mc.left + 4 * uu, mc.bottom + 18 * uu, 12f * uu, Color.WHITE, Paint.Align.LEFT, true, -1f, true)

        // Joystick bottom-left using bundled circle art.
        joyR = 86 * uu
        joyCX = safeL + 40 * uu + joyR
        joyCY = h - safeB - 34 * uu - joyR
        drawImg(c, art.kit("a1/effect/subIcon.png") ?: art.kit("a3/effect/round.png"), joyCX - joyR, joyCY - joyR, joyCX + joyR, joyCY + joyR, 190)
        val kx = joyCX + joyVecX * joyR * 0.55f
        val ky = joyCY + joyVecY * joyR * 0.55f
        val kr = joyR * 0.42f
        drawImg(c, art.kit("a1/effect/focusIcon.png") ?: art.kit("a1/effect/round.png"), kx - kr, ky - kr, kx + kr, ky + kr)
        hit("joy", RectF(joyCX - joyR * 1.35f, joyCY - joyR * 1.35f, joyCX + joyR * 1.35f, joyCY + joyR * 1.35f))

        // Action buttons bottom-right.
        val ar = 74 * uu
        val ax = w - safeR - 16 * uu - ar * 2f
        val ay = h - safeB - 16 * uu - ar * 2f
        if (Maps.isPond(map)) {
            val phase = engine.phase
            val label = when (phase) {
                Phase.BITE -> "TARIK!"
                Phase.REELING -> "REEL!"
                Phase.CASTING, Phase.WAITING -> "..."
                else -> "Lempar"
            }
            val bgAsset = if (phase == Phase.BITE) art.kit("a1/effect/icon.png") else art.kit("a1/effect/subIcon.png")
            drawImg(c, bgAsset, ax, ay, ax + ar * 2f, ay + ar * 2f)
            text(c, label, ax + ar, ay + ar + 8 * uu, 24f * uu, if (phase == Phase.BITE) 0xFF8A1C12.toInt() else Color.WHITE, Paint.Align.CENTER, true, ar * 1.8f, phase != Phase.BITE)
            hit("world:action", RectF(ax, ay, ax + ar * 2f, ay + ar * 2f))
            // Reel progress as asset bar scaled by engine progress.
            val bar = art.kit("a1/effect/bar.png")
            if (bar != null && (phase == Phase.REELING || phase == Phase.BITE)) {
                val bw = ar * 2f
                drawImg(c, bar, ax, ay - 24 * uu, ax + bw * engine.reelProgress.coerceIn(0.05f, 1f), ay - 8 * uu)
            }
        } else if (map == "ladang") {
            button(c, RectF(ax - 40 * uu, ay + 10 * uu, ax + ar * 2f, ay + ar - 10 * uu), "Ladang", "world:farm", 1, 19f * uu)
            button(c, RectF(ax - 40 * uu, ay + ar + 16 * uu, ax + ar * 2f, ay + ar * 2f - 10 * uu), "Ternak", "world:animal", 3, 19f * uu)
        } else if (map == "rumah") {
            button(c, RectF(ax - 40 * uu, ay + ar * 0.6f, ax + ar * 2f, ay + ar * 1.5f), "Hias Rumah", "world:house", 1, 19f * uu)
        } else {
            button(c, RectF(ax - 40 * uu, ay + ar * 0.6f, ax + ar * 2f, ay + ar * 1.5f), "Toko", "world:shop", 1, 19f * uu)
        }
    }

    // ------------------------------------------------------------------ panels

    private fun panelRect(): RectF {
        val uu = u()
        val w = width.toFloat(); val h = height.toFloat()
        val pw = minOf(w - safeL - safeR - 48 * uu, 1180 * uu)
        val ph = minOf(h - safeT - safeB - 24 * uu, 660 * uu)
        val l = safeL + (w - safeL - safeR - pw) / 2f
        val t = safeT + (h - safeT - safeB - ph) / 2f
        return RectF(l, t, l + pw, t + ph)
    }

    private fun drawPanel(c: Canvas) {
        val uu = u()
        val p = panelRect()
        drawImg(c, art.kit("a3/card/cb2.png"), p.left, p.top, p.right, p.bottom)
        drawImg(c, art.kit("a3/ongame/wood.png"), p.left + 14 * uu, p.top + 12 * uu, p.right - 14 * uu, p.top + 70 * uu)
        val title = when (panel) {
            Panel.PROFILE -> "PROFIL"
            Panel.FRIENDS -> if (searchMode) "CARI PEMAIN" else "TEMAN"
            Panel.FRIEND_PROFILE -> "PROFIL TEMAN"
            Panel.CHAT -> "CHAT & DM"
            Panel.DM -> "DM: ${dmTarget ?: ""}"
            Panel.MAP -> "PETA & AREA"
            Panel.AREA_PICK -> "PILIH AREA KOLAM"
            Panel.BASKET -> "KERANJANG"
            Panel.STORAGE -> "GUDANG"
            Panel.SHOP -> "TOKO"
            Panel.SETTINGS -> "PENGATURAN"
            Panel.GM -> "MENU GM"
            Panel.FARM -> "LADANG"
            Panel.ANIMAL -> "TERNAK"
            Panel.HOUSE -> "HIAS RUMAH"
            Panel.CREDITS -> "KREDIT & ASET"
            Panel.LOOK -> "GANTI PENAMPILAN"
            Panel.NONE -> ""
        }
        text(c, title, p.centerX(), p.top + 50 * uu, 24f * uu, 0xFFFFF1C2.toInt(), Paint.Align.CENTER, true, p.width() - 160 * uu)
        // Close button top-right using the bundled X icon.
        val cr = RectF(p.right - 62 * uu, p.top + 16 * uu, p.right - 22 * uu, p.top + 56 * uu)
        drawImg(c, art.kit("a3/ongame/cr1.png"), cr.left + 4 * uu, cr.top + 8 * uu, cr.right - 4 * uu, cr.bottom - 8 * uu)
        hit("back", RectF(cr.left - 8 * uu, cr.top, cr.right + 8 * uu, cr.bottom + 8 * uu))

        val body = RectF(p.left + 24 * uu, p.top + 84 * uu, p.right - 24 * uu, p.bottom - 20 * uu)
        when (panel) {
            Panel.PROFILE -> drawProfile(c, body, uu)
            Panel.FRIENDS -> drawFriends(c, body, uu)
            Panel.FRIEND_PROFILE -> drawFriendProfile(c, body, uu)
            Panel.CHAT -> drawChat(c, body, uu)
            Panel.DM -> drawDm(c, body, uu)
            Panel.MAP, Panel.AREA_PICK -> drawMapPanel(c, body, uu, onlyPonds = panel == Panel.AREA_PICK)
            Panel.BASKET -> drawBasket(c, body, uu)
            Panel.STORAGE -> drawStorage(c, body, uu)
            Panel.SHOP -> drawShop(c, body, uu)
            Panel.SETTINGS -> drawSettings(c, body, uu)
            Panel.GM -> drawGm(c, body, uu)
            Panel.FARM -> drawFarm(c, body, uu)
            Panel.ANIMAL -> drawAnimal(c, body, uu)
            Panel.HOUSE -> drawHouse(c, body, uu)
            Panel.CREDITS -> drawCredits(c, body, uu)
            Panel.LOOK -> drawLook(c, body, uu)
            Panel.NONE -> {}
        }
    }

    private fun drawProfile(c: Canvas, b: RectF, uu: Float) {
        val st = session.state
        val info = profileTarget ?: run { openSelfProfile(); profileTarget!! }
        val left = b.left + 20 * uu
        val card = RectF(left, b.top, left + 300 * uu, b.bottom)
        drawImg(c, art.kit("a3/card/cb2.png"), card.left, card.top, card.right, card.bottom)
        val av = RectF(card.centerX() - 70 * uu, card.top + 16 * uu, card.centerX() + 70 * uu, card.top + 156 * uu)
        drawImg(c, faceBitmap(info.face), av.left, av.top, av.right, av.bottom)
        // Avatar frame drawn with bundled icon.
        drawImg(c, art.kit("a1/effect/focusIcon.png"), av.right - 34 * uu, av.bottom - 34 * uu, av.right + 6 * uu, av.bottom + 6 * uu, 180)
        drawNameLine(c, card.centerX(), card.top + 196 * uu, info.name, info.gm, "", 22f * uu, 0xFF24323C.toInt(), false)
        text(c, if (info.title.isBlank()) "Title: (belum dipilih)" else "Title: ${info.title}", card.centerX(), card.top + 230 * uu, 15f * uu, 0xFF8A5A00.toInt(), Paint.Align.CENTER, true, card.width() - 24 * uu)
        text(c, "Lv ${info.level} • XP ${st.xp}/${com.mancingperkoro.game.game.Progression.xpForNext(st.level)}", card.centerX(), card.top + 260 * uu, 15f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true)
        val barAsset = art.kit("a1/effect/bar.png")
        val frac = (st.xp.toFloat() / com.mancingperkoro.game.game.Progression.xpForNext(st.level).coerceAtLeast(1)).coerceIn(0.05f, 1f)
        val bw = card.width() - 60 * uu
        if (barAsset != null) drawImg(c, barAsset, card.left + 30 * uu, card.top + 272 * uu, card.left + 30 * uu + bw * frac, card.top + 288 * uu)
        text(c, "Uang: ${money(st.money)}", card.centerX(), card.top + 322 * uu, 16f * uu, 0xFF2E7D32.toInt(), Paint.Align.CENTER, true)
        text(c, "Ikan di keranjang: ${st.basket.size}", card.centerX(), card.top + 352 * uu, 15f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER)
        text(c, "Ikan di gudang: ${st.storageFish.size} • Hasil panen: ${st.produce.values.sum()}", card.centerX(), card.top + 378 * uu, 14f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, false, card.width() - 20 * uu)
        val rel = if (info.partner != null) "Pacaran dengan: ${info.partner}" else "Status: Lajang"
        text(c, rel, card.centerX(), card.top + 408 * uu, 15f * uu, 0xFFB03A2E.toInt(), Paint.Align.CENTER, true, card.width() - 20 * uu)
        text(c, "Pakaian: ${info.shirt} • Rambut: ${info.hair} • Wajah: ${info.face}", card.centerX(), card.top + 436 * uu, 13f * uu, 0xFF4A5A64.toInt(), Paint.Align.CENTER, false, card.width() - 20 * uu)

        // Right column buttons.
        val colX = card.right + 26 * uu
        val colW = b.right - colX
        var y = b.top + 6 * uu
        val bh = 46 * uu
        val gap = 10 * uu
        fun b1(label: String, id: String, style: Int = 0) {
            button(c, RectF(colX, y, colX + colW, y + bh), label, id, style, 16f * uu)
            y += bh + gap
        }
        b1("Ganti Title", "profile:title", 1)
        b1("Ganti Pakaian", "profile:look:shirts")
        b1("Ganti Rambut", "profile:look:hairs")
        b1("Ganti Wajah", "profile:look:faces")
        if (info.partner != null) b1("Putus dengan ${info.partner}", "profile:breakup", 2)
        text(c, "Title yang bisa dipilih: ${GameData.titlesFor(st.level).filter { it.isNotBlank() }.joinToString(", ")}", colX, y + 18 * uu, 13f * uu, 0xFF4A5A64.toInt(), Paint.Align.LEFT, false, colW)
    }

    private fun drawLook(c: Canvas, b: RectF, uu: Float) {
        val st = session.state
        val kind = shopKind.ifBlank { "shirts" }
        val title = when (kind) {
            "shirts" -> "Pilih Pakaian"
            "hairs" -> "Pilih Rambut"
            else -> "Pilih Wajah"
        }
        text(c, title, b.centerX(), b.top + 24 * uu, 20f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true)
        val entries = when (kind) {
            "shirts" -> GameData.shirts
            "hairs" -> GameData.hairs
            else -> GameData.faces
        }
        val current = when (kind) {
            "shirts" -> st.shirt
            "hairs" -> st.hair
            else -> st.face
        }
        val owned = st.ownedOf(kind)
        val rowH = 66 * uu
        var y = b.top + 50 * uu
        for (e in entries) {
            val r = RectF(b.left + 20 * uu, y, b.right - 20 * uu, y + rowH - 8 * uu)
            drawImg(c, art.kit("a3/card/cb2.png"), r.left, r.top, r.right, r.bottom)
            if (kind == "faces") drawImg(c, faceBitmap(e.id), r.left + 8 * uu, r.top + 6 * uu, r.left + 54 * uu, r.top + 52 * uu)
            else drawImg(c, if (kind == "shirts") art.icon(if (e.id == "kaos") 1 else 12) else art.icon(1), r.left + 8 * uu, r.top + 6 * uu, r.left + 54 * uu, r.top + 52 * uu)
            text(c, e.name, r.left + 66 * uu, r.centerY() + 6 * uu, 16f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true, r.width() - 220 * uu)
            val isOwned = owned.contains(e.id)
            val isCurrent = current == e.id
            when {
                isCurrent -> text(c, "Dipakai", r.right - 100 * uu, r.centerY() + 6 * uu, 15f * uu, 0xFF2E7D32.toInt(), Paint.Align.CENTER, true)
                isOwned -> button(c, RectF(r.right - 190 * uu, r.top + 8 * uu, r.right - 10 * uu, r.bottom - 8 * uu), "Pakai", "equip:$kind:${e.id}", 3, 15f * uu)
                else -> button(c, RectF(r.right - 190 * uu, r.top + 8 * uu, r.right - 10 * uu, r.bottom - 8 * uu), "Beli ${money(e.price)}", "buy:$kind:${e.id}", 1, 14f * uu)
            }
            y += rowH
        }
    }

    private fun drawFriends(c: Canvas, b: RectF, uu: Float) {
        if (searchMode) {
            text(c, "Hasil pencarian (ketuk Tambah untuk kirim permintaan)", b.centerX(), b.top + 22 * uu, 15f * uu, 0xFF4A5A64.toInt(), Paint.Align.CENTER, true, b.width())
            val rowH = 56 * uu
            var y = b.top + 36 * uu
            if (searchResults.isEmpty()) text(c, "Tidak ada pemain yang cocok.", b.centerX(), y + 24 * uu, 16f * uu, 0xFF4A5A64.toInt(), Paint.Align.CENTER)
            for (r in searchResults.take(6)) {
                val rr = RectF(b.left + 10 * uu, y, b.right - 10 * uu, y + rowH - 6 * uu)
                drawImg(c, art.kit("a3/card/cb2.png"), rr.left, rr.top, rr.right, rr.bottom)
                val nm = r.name + if (r.gm) "  [GM]" else ""
                text(c, nm, rr.left + 14 * uu, rr.centerY() + 6 * uu, 16f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true, 300 * uu)
                text(c, "Lv ${r.level} ${r.title}", rr.left + 330 * uu, rr.centerY() + 6 * uu, 14f * uu, 0xFF4A5A64.toInt(), Paint.Align.LEFT, false, 240 * uu)
                when (r.relation) {
                    "friend" -> text(c, "Sudah teman", rr.right - 100 * uu, rr.centerY() + 6 * uu, 14f * uu, 0xFF2E7D32.toInt(), Paint.Align.CENTER, true)
                    "request" -> text(c, "Sudah dikirim", rr.right - 100 * uu, rr.centerY() + 6 * uu, 14f * uu, 0xFF8A5A00.toInt(), Paint.Align.CENTER, true)
                    else -> button(c, RectF(rr.right - 170 * uu, rr.top + 6 * uu, rr.right - 8 * uu, rr.bottom - 6 * uu), "Tambah", "friends:add:${r.name}", 3, 15f * uu)
                }
                y += rowH
            }
            button(c, RectF(b.centerX() - 120 * uu, b.bottom - 50 * uu, b.centerX() + 120 * uu, b.bottom - 4 * uu), "Kembali", "friends:searchclose", 0, 16f * uu)
            return
        }
        // Left: requests and proposals; right: friend list.
        val leftW = b.width() * 0.4f
        val left = RectF(b.left, b.top, b.left + leftW - 10 * uu, b.bottom)
        val right = RectF(b.left + leftW + 10 * uu, b.top, b.right, b.bottom)
        text(c, "Permintaan & Lamaran", left.centerX(), left.top + 20 * uu, 17f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true)
        var y = left.top + 34 * uu
        val rowH = 48 * uu
        for (req in friendRequests) {
            text(c, "Teman: $req", left.left + 6 * uu, y + 28 * uu, 14f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true, left.width() * 0.44f)
            button(c, RectF(left.centerX() - 6 * uu, y + 2 * uu, left.centerX() + 58 * uu, y + 40 * uu), "Terima", "friends:accept:$req", 3, 13f * uu)
            button(c, RectF(left.centerX() + 62 * uu, y + 2 * uu, left.right - 2 * uu, y + 40 * uu), "Tolak", "friends:reject:$req", 2, 13f * uu)
            y += rowH
        }
        for (p in proposals) {
            text(c, "Lamaran: $p", left.left + 6 * uu, y + 28 * uu, 14f * uu, 0xFFB03A2E.toInt(), Paint.Align.LEFT, true, left.width() * 0.44f)
            button(c, RectF(left.centerX() - 6 * uu, y + 2 * uu, left.centerX() + 58 * uu, y + 40 * uu), "Terima", "friends:paccept:$p", 3, 13f * uu)
            button(c, RectF(left.centerX() + 62 * uu, y + 2 * uu, left.right - 2 * uu, y + 40 * uu), "Tolak", "friends:preject:$p", 2, 13f * uu)
            y += rowH
        }
        if (friendRequests.isEmpty() && proposals.isEmpty()) {
            text(c, "Belum ada permintaan atau lamaran.", left.centerX(), y + 28 * uu, 14f * uu, 0xFF4A5A64.toInt(), Paint.Align.CENTER, false, left.width())
        }
        button(c, RectF(left.left, left.bottom - 50 * uu, left.right, left.bottom - 4 * uu), "Cari Pemain", "friends:search", 1, 16f * uu)

        text(c, "Daftar Teman (${friendList.size})", right.centerX(), right.top + 20 * uu, 17f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true)
        val perPage = 4
        val pages = maxOf(1, (friendList.size + perPage - 1) / perPage)
        if (friendPage >= pages) friendPage = pages - 1
        val slice = friendList.drop(friendPage * perPage).take(perPage)
        var fy = right.top + 34 * uu
        if (slice.isEmpty()) text(c, "Belum ada teman. Cari pemain dulu ya.", right.centerX(), fy + 30 * uu, 15f * uu, 0xFF4A5A64.toInt(), Paint.Align.CENTER, false, right.width())
        for (f in slice) {
            val rr = RectF(right.left, fy, right.right, fy + 76 * uu)
            drawImg(c, art.kit("a3/card/cb2.png"), rr.left, rr.top, rr.right, rr.bottom)
            val dot = art.kit("a1/ongame/stat.png")
            drawImg(c, dot, rr.left + 6 * uu, rr.top + 6 * uu, rr.left + 30 * uu, rr.top + 34 * uu)
            val nleft = rr.left + 36 * uu
            text(c, f.name, nleft, rr.top + 24 * uu, 16f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true, 170 * uu)
            if (f.gm) badge(c, nleft + 176 * uu, rr.top + 4 * uu, 26 * uu)
            text(c, (if (f.online) "Online" else "Offline") + " • Lv ${f.level} • ${f.title}", nleft, rr.top + 46 * uu, 12.5f * uu, 0xFF4A5A64.toInt(), Paint.Align.LEFT, false, 240 * uu)
            val bx = rr.left + right.width() * 0.52f
            val bw = 64 * uu
            button(c, RectF(bx, rr.top + 16 * uu, bx + bw, rr.bottom - 12 * uu), "Profil", "friends:profile:${f.name}", 0, 13f * uu)
            button(c, RectF(bx + bw + 4 * uu, rr.top + 16 * uu, bx + bw * 2 + 4 * uu, rr.bottom - 12 * uu), "DM", "friends:dm:${f.name}", 3, 13f * uu)
            button(c, RectF(bx + bw * 2 + 8 * uu, rr.top + 16 * uu, bx + bw * 3 + 8 * uu, rr.bottom - 12 * uu), "Kunjungi", "friends:visit:${f.name}", 1, 12f * uu)
            button(c, RectF(bx + bw * 3 + 12 * uu, rr.top + 16 * uu, rr.right - 6 * uu, rr.bottom - 12 * uu), "Hapus", "friends:remove:${f.name}", 2, 12f * uu)
            fy += 84 * uu
        }
        if (pages > 1) {
            button(c, RectF(right.left, right.bottom - 44 * uu, right.left + 130 * uu, right.bottom - 2 * uu), "Sebelumnya", "friends:page:-1", 4, 13f * uu)
            text(c, "${friendPage + 1}/$pages", right.centerX(), right.bottom - 16 * uu, 14f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true)
            button(c, RectF(right.right - 130 * uu, right.bottom - 44 * uu, right.right, right.bottom - 2 * uu), "Berikutnya", "friends:page:1", 4, 13f * uu)
        }
    }

    private fun drawFriendProfile(c: Canvas, b: RectF, uu: Float) {
        val info = profileTarget
        if (info == null) {
            text(c, "Memuat profil...", b.centerX(), b.centerY(), 18f * uu, 0xFF4A5A64.toInt(), Paint.Align.CENTER)
            return
        }
        val card = RectF(b.centerX() - 320 * uu, b.top + 6 * uu, b.centerX() + 320 * uu, b.top + 390 * uu)
        drawImg(c, art.kit("a3/card/cb2.png"), card.left, card.top, card.right, card.bottom)
        drawImg(c, faceBitmap(info.face), card.left + 24 * uu, card.top + 24 * uu, card.left + 144 * uu, card.top + 144 * uu)
        drawNameLine(c, card.left + 300 * uu, card.top + 56 * uu, info.name, info.gm, "", 24f * uu, 0xFF24323C.toInt(), false)
        val lines = listOf(
            "Title: ${info.title.ifBlank { "-" }}",
            "Level ${info.level} • ${if (info.online) "Online" else "Offline"}",
            "Lokasi: ${GameData.mapName(info.map)}",
            "Status: ${if (info.partner != null) "Pacaran dengan ${info.partner}" else "Lajang"}",
            "Penampilan: ${info.shirt}, ${info.hair}, ${info.face}"
        )
        for ((i, line) in lines.withIndex()) {
            text(c, line, card.left + 170 * uu, card.top + 100 * uu + i * 34 * uu, 16f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, i == 0, card.width() - 190 * uu)
        }
        val by = b.bottom - 56 * uu
        val bw = (b.width() - 40 * uu) / 4f
        button(c, RectF(b.left, by, b.left + bw - 6 * uu, b.bottom - 4 * uu), "Kirim Lamaran", "fprofile:propose", 2, 15f * uu)
        button(c, RectF(b.left + bw, by, b.left + bw * 2 - 6 * uu, b.bottom - 4 * uu), "Kirim DM", "fprofile:dm", 0, 15f * uu)
        button(c, RectF(b.left + bw * 2, by, b.left + bw * 3 - 6 * uu, b.bottom - 4 * uu), "Kunjungi", "fprofile:visit", 1, 15f * uu)
        button(c, RectF(b.left + bw * 3, by, b.right, b.bottom - 4 * uu), "Tutup", "back", 4, 15f * uu)
    }

    private fun drawChat(c: Canvas, b: RectF, uu: Float) {
        val left = RectF(b.left, b.top, b.left + b.width() * 0.55f - 10 * uu, b.bottom)
        val right = RectF(b.left + b.width() * 0.55f + 10 * uu, b.top, b.right, b.bottom)
        text(c, "Riwayat Chat ${GameData.mapName(session.state.map)}", left.centerX(), left.top + 18 * uu, 16f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true)
        val recent = chatHistory.takeLast(8)
        var y = left.top + 34 * uu
        if (recent.isEmpty()) text(c, "Belum ada chat di peta ini.", left.centerX(), y + 24 * uu, 14f * uu, 0xFF4A5A64.toInt(), Paint.Align.CENTER)
        for (m in recent) {
            val line = "${m.from}${if (m.isGm) " [GM]" else ""}${if (m.title.isNotBlank()) " • ${m.title}" else ""}: ${m.text}"
            text(c, line, left.left + 6 * uu, y + 22 * uu, 14f * uu, if (m.isGm) 0xFF8A5A00.toInt() else 0xFF24323C.toInt(), Paint.Align.LEFT, m.isGm, left.width() - 12 * uu)
            y += 32 * uu
        }
        button(c, RectF(left.left, left.bottom - 50 * uu, left.left + left.width() * 0.48f, left.bottom - 4 * uu), "Chat Kolam", "chat:say", 0, 15f * uu)
        button(c, RectF(left.left + left.width() * 0.52f, left.bottom - 50 * uu, left.right, left.bottom - 4 * uu), "Muat Ulang", "chat:reload", 4, 15f * uu)

        text(c, "Percakapan DM", right.centerX(), right.top + 18 * uu, 16f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true)
        var dy = right.top + 34 * uu
        if (dmConversations.isEmpty()) text(c, "Belum ada DM. Tambah teman lalu kirim DM.", right.centerX(), dy + 24 * uu, 14f * uu, 0xFF4A5A64.toInt(), Paint.Align.CENTER, false, right.width())
        for (cv in dmConversations.take(6)) {
            val rr = RectF(right.left, dy, right.right, dy + 54 * uu)
            drawImg(c, art.kit("a3/card/cb2.png"), rr.left, rr.top, rr.right, rr.bottom)
            text(c, cv.name + (if (cv.unread > 0) "  (${cv.unread} belum dibaca)" else ""), rr.left + 10 * uu, rr.top + 22 * uu, 15f * uu, if (cv.unread > 0) 0xFFB03A2E.toInt() else 0xFF24323C.toInt(), Paint.Align.LEFT, true, rr.width() - 130 * uu)
            text(c, cv.last, rr.left + 10 * uu, rr.top + 44 * uu, 13f * uu, 0xFF4A5A64.toInt(), Paint.Align.LEFT, false, rr.width() - 130 * uu)
            button(c, RectF(rr.right - 110 * uu, rr.top + 6 * uu, rr.right - 6 * uu, rr.bottom - 6 * uu), "Buka", "chat:dm:${cv.name}", 3, 14f * uu)
            dy += 60 * uu
        }
        button(c, RectF(right.left, right.bottom - 50 * uu, right.right, right.bottom - 4 * uu), "Perbarui DM", "chat:dmreload", 4, 15f * uu)
    }

    private fun drawDm(c: Canvas, b: RectF, uu: Float) {
        val msgs = dmMessages.takeLast(7)
        var y = b.top + 10 * uu
        if (msgs.isEmpty()) text(c, "Belum ada pesan. Mulai ngobrol!", b.centerX(), y + 24 * uu, 15f * uu, 0xFF4A5A64.toInt(), Paint.Align.CENTER)
        for (m in msgs) {
            val mine = m.from == session.state.username
            val line = "${m.from}: ${m.text}"
            text(c, line, if (mine) b.right - 10 * uu else b.left + 10 * uu, y + 24 * uu, 15f * uu, if (mine) 0xFF1D5F72.toInt() else 0xFF24323C.toInt(), if (mine) Paint.Align.RIGHT else Paint.Align.LEFT, mine, b.width() - 20 * uu)
            y += 34 * uu
        }
        button(c, RectF(b.left, b.bottom - 54 * uu, b.centerX() - 10 * uu, b.bottom - 4 * uu), "Kirim Pesan", "dm:send", 0, 16f * uu)
        button(c, RectF(b.centerX() + 10 * uu, b.bottom - 54 * uu, b.right, b.bottom - 4 * uu), "Tutup", "back", 4, 16f * uu)
    }

    private fun drawMapPanel(c: Canvas, b: RectF, uu: Float, onlyPonds: Boolean) {
        val st = session.state
        val entries = ArrayList<Triple<String, String, Int>>()
        for (a in GameData.areas) entries.add(Triple(a.id, a.name, a.minLevel))
        if (!onlyPonds) {
            entries.add(Triple("kota", "Pusat Kota (toko)", 1))
            entries.add(Triple("ladang", "Ladang & Ternak", 1))
            entries.add(Triple("rumah", "Rumah", 1))
        }
        val perPage = 5
        val pages = maxOf(1, (entries.size + perPage - 1) / perPage)
        if (mapPage >= pages) mapPage = pages - 1
        val slice = entries.drop(mapPage * perPage).take(perPage)
        var y = b.top + 8 * uu
        for ((id, name, minLevel) in slice) {
            val rr = RectF(b.left, y, b.right, y + 64 * uu)
            drawImg(c, art.kit("a3/card/cb2.png"), rr.left, rr.top, rr.right, rr.bottom)
            text(c, name, rr.left + 16 * uu, rr.centerY() + 6 * uu, 18f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true, rr.width() - 240 * uu)
            val locked = st.level < minLevel
            val sub = if (Maps.isPond(id)) "Perlu Lv $minLevel" + (if (id == st.map) " • sedang di sini" else "") else GameData.mapName(id)
            text(c, sub, rr.right - 220 * uu, rr.centerY() + 6 * uu, 14f * uu, if (locked) 0xFFB03A2E.toInt() else 0xFF4A5A64.toInt(), Paint.Align.LEFT, false, 140 * uu)
            if (locked) text(c, "Terkunci", rr.right - 60 * uu, rr.centerY() + 6 * uu, 14f * uu, 0xFFB03A2E.toInt(), Paint.Align.CENTER, true)
            else button(c, RectF(rr.right - 110 * uu, rr.top + 10 * uu, rr.right - 8 * uu, rr.bottom - 10 * uu), "Pergi", "map:go:$id", 3, 15f * uu)
            y += 70 * uu
        }
        if (pages > 1) {
            button(c, RectF(b.left, b.bottom - 46 * uu, b.left + 140 * uu, b.bottom - 2 * uu), "Sebelumnya", "map:page:-1", 4, 14f * uu)
            text(c, "${mapPage + 1}/$pages", b.centerX(), b.bottom - 16 * uu, 14f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true)
            button(c, RectF(b.right - 140 * uu, b.bottom - 46 * uu, b.right, b.bottom - 2 * uu), "Berikutnya", "map:page:1", 4, 14f * uu)
        }
    }

    private fun drawBasket(c: Canvas, b: RectF, uu: Float) {
        val st = session.state
        text(c, "Isi keranjang (${st.basket.size}/${com.mancingperkoro.game.game.Progression.basketCapacity(st.level)}) • Nilai ${money(st.basketValue())}", b.centerX(), b.top + 20 * uu, 16f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true)
        val perPage = 5
        val pages = maxOf(1, (st.basket.size + perPage - 1) / perPage)
        if (basketPage >= pages) basketPage = pages - 1
        val slice = st.basket.drop(basketPage * perPage).take(perPage)
        var y = b.top + 36 * uu
        if (slice.isEmpty()) text(c, "Keranjang masih kosong. Ayo mancing!", b.centerX(), y + 40 * uu, 16f * uu, 0xFF4A5A64.toInt(), Paint.Align.CENTER)
        for (f in slice) {
            val rr = RectF(b.left, y, b.right, y + 56 * uu)
            drawImg(c, art.kit("a3/card/cb2.png"), rr.left, rr.top, rr.right, rr.bottom)
            drawImg(c, art.bitmap("fish_${f.species}.png"), rr.left + 8 * uu, rr.top + 4 * uu, rr.left + 56 * uu, rr.top + 52 * uu)
            text(c, f.name, rr.left + 66 * uu, rr.centerY() + 6 * uu, 16f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true, 220 * uu)
            text(c, "${f.weightKg} kg • ${f.rarity}", rr.left + 300 * uu, rr.centerY() + 6 * uu, 14f * uu, 0xFF4A5A64.toInt(), Paint.Align.LEFT, false, 220 * uu)
            text(c, money(f.value), rr.right - 20 * uu, rr.centerY() + 6 * uu, 15f * uu, 0xFF8A5A00.toInt(), Paint.Align.RIGHT, true)
            y += 62 * uu
        }
        val by = b.bottom - 54 * uu
        button(c, RectF(b.left, by, b.left + 200 * uu, b.bottom - 4 * uu), "Jual Semua", "basket:sell", 1, 16f * uu)
        button(c, RectF(b.left + 212 * uu, by, b.left + 452 * uu, b.bottom - 4 * uu), "Simpan ke Gudang", "basket:store", 0, 15f * uu)
        button(c, RectF(b.left + 464 * uu, by, b.left + 604 * uu, b.bottom - 4 * uu), "Sebelum", "basket:page:-1", 4, 13f * uu)
        button(c, RectF(b.left + 616 * uu, by, b.left + 756 * uu, b.bottom - 4 * uu), "Berikut", "basket:page:1", 4, 13f * uu)
        button(c, RectF(b.right - 160 * uu, by, b.right, b.bottom - 4 * uu), "Tutup", "back", 4, 16f * uu)
    }

    private fun drawStorage(c: Canvas, b: RectF, uu: Float) {
        val st = session.state
        val tabs = listOf("Ikan", "Hasil", "Item", "Perabot")
        var y = b.top + 6 * uu
        for ((i, t) in tabs.withIndex()) {
            val r = RectF(b.left + i * 150 * uu, y, b.left + i * 150 * uu + 140 * uu, y + 42 * uu)
            button(c, r, t, "storage:tab:$i", if (i == houseTab) 1 else 4, 15f * uu)
        }
        val bodyTop = y + 54 * uu
        var ly = bodyTop + 22 * uu
        when (houseTab) {
            0 -> {
                text(c, "Ikan di gudang: ${st.storageFish.size} • Nilai ${money(st.storageFishValue())}", b.left + 8 * uu, ly, 16f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true)
                ly += 34 * uu
                for (f in st.storageFish.takeLast(6).reversed()) {
                    text(c, "${f.name} • ${f.weightKg} kg • ${money(f.value)}", b.left + 16 * uu, ly, 15f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, false, b.width() - 40 * uu)
                    ly += 30 * uu
                }
                button(c, RectF(b.left, b.bottom - 54 * uu, b.left + 240 * uu, b.bottom - 4 * uu), "Jual Ikan Gudang", "storage:sellfish", 1, 15f * uu)
            }
            1 -> {
                text(c, "Hasil panen & ternak • Nilai ${money(st.produceValue())}", b.left + 8 * uu, ly, 16f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true)
                ly += 34 * uu
                if (st.produce.isEmpty()) text(c, "Belum ada hasil panen.", b.left + 16 * uu, ly, 15f * uu, 0xFF4A5A64.toInt(), Paint.Align.LEFT)
                for ((label, count) in st.produce) {
                    text(c, "$label x$count • ${money(GameData.animals.firstOrNull { it.product == label }?.productPrice ?: GameData.seeds.firstOrNull { it.label == label }?.sell ?: 0)}", b.left + 16 * uu, ly, 15f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT)
                    ly += 30 * uu
                }
                button(c, RectF(b.left, b.bottom - 54 * uu, b.left + 240 * uu, b.bottom - 4 * uu), "Jual Hasil Panen", "storage:sellproduce", 1, 15f * uu)
            }
            2 -> {
                text(c, "Item & umpan", b.left + 8 * uu, ly, 16f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true)
                ly += 34 * uu
                for ((name, count) in st.items) {
                    if (count <= 0) continue
                    text(c, "$name x$count", b.left + 16 * uu, ly, 15f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT)
                    ly += 30 * uu
                }
            }
            3 -> {
                text(c, "Perabot milikmu (${st.houseItems.size})", b.left + 8 * uu, ly, 16f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true)
                ly += 34 * uu
                if (st.houseItems.isEmpty()) text(c, "Belum punya perabot. Beli di Toko Perabot.", b.left + 16 * uu, ly, 15f * uu, 0xFF4A5A64.toInt(), Paint.Align.LEFT)
                for (id in st.houseItems) {
                    val e = GameData.entry("furniture", id) ?: continue
                    val tile = art.tile(e.tile)
                    drawImg(c, tile, b.left + 16 * uu, ly - 24 * uu, b.left + 48 * uu, ly + 8 * uu)
                    text(c, "${e.name}${if (st.housePlaced.contains(id)) " (terpasang)" else ""}", b.left + 58 * uu, ly, 15f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT)
                    ly += 34 * uu
                }
            }
        }
        button(c, RectF(b.right - 160 * uu, b.bottom - 54 * uu, b.right, b.bottom - 4 * uu), "Tutup", "back", 4, 16f * uu)
    }

    private fun drawShop(c: Canvas, b: RectF, uu: Float) {
        val st = session.state
        val tabs = GameData.shopTabs
        val leftW = 190 * uu
        var ty = b.top + 4 * uu
        for ((i, tab) in tabs.withIndex()) {
            val col = i % 2
            val row = i / 2
            val r = RectF(b.left + col * (leftW / 2 + 2 * uu), ty + row * 50 * uu, b.left + col * (leftW / 2 + 2 * uu) + leftW / 2 - 4 * uu, ty + row * 50 * uu + 44 * uu)
            button(c, r, tab.second, "shop:tab:${tab.first}", if (tab.first == shopKind) 1 else if (st.isGm) 0 else 4, 14f * uu)
        }
        val list = RectF(b.left + leftW + 14 * uu, b.top, b.right, b.bottom)
        val kind = shopKind
        data class Line(val id: String, val name: String, val price: Int, val desc: String, val tile: Int)
        val lines = ArrayList<Line>()
        when (kind) {
            "rods" -> GameData.rods.forEach { lines.add(Line(it.id, it.name, it.price, if (st.ownedOf("rods").contains(it.id)) "Dimiliki" else "Joran", 0)) }
            "bait" -> GameData.bait.forEach { lines.add(Line(it.id, it.name, it.price, "Stok: ${st.items[it.name] ?: 0}", 0)) }
            "shirts" -> GameData.shirts.forEach { lines.add(Line(it.id, it.name, it.price, if (st.shirt == it.id) "Dipakai" else "Pakaian", 0)) }
            "hairs" -> GameData.hairs.forEach { lines.add(Line(it.id, it.name, it.price, if (st.hair == it.id) "Dipakai" else "Rambut", 0)) }
            "faces" -> GameData.faces.forEach { lines.add(Line(it.id, it.name, it.price, if (st.face == it.id) "Dipakai" else "Wajah", faceTile(it.id))) }
            "furniture" -> GameData.furniture.forEach { lines.add(Line(it.id, it.name, it.price, if (st.housePlaced.contains(it.id)) "Terpasang" else if (st.houseItems.contains(it.id)) "Dimiliki" else "Perabot", it.tile)) }
            "wallpapers" -> GameData.wallpapers.forEach { lines.add(Line(it.id, it.name, it.price, if (st.wallpaper == it.id) "Dipakai" else "Wallpaper", it.tile)) }
            "floors" -> GameData.floors.forEach { lines.add(Line(it.id, it.name, it.price, if (st.floor == it.id) "Dipakai" else "Lantai", it.tile)) }
            "seeds" -> GameData.seeds.forEach { lines.add(Line(it.id, it.name, it.price, "Stok: ${st.items[it.name] ?: 0} • jual ${it.sell}", 86)) }
            "animals" -> GameData.animals.forEach { lines.add(Line(it.id, it.name, it.price, "Hasil: ${it.product} ${it.productPrice}", 0)) }
        }
        val perPage = 4
        val pages = maxOf(1, (lines.size + perPage - 1) / perPage)
        if (shopPage >= pages) shopPage = pages - 1
        val slice = lines.drop(shopPage * perPage).take(perPage)
        text(c, "Uangmu: ${money(st.money)}", list.right - 10 * uu, list.top + 20 * uu, 16f * uu, 0xFF2E7D32.toInt(), Paint.Align.RIGHT, true)
        var y = list.top + 32 * uu
        for (line in slice) {
            val rr = RectF(list.left, y, list.right, y + 84 * uu)
            drawImg(c, art.kit("a3/card/cb2.png"), rr.left, rr.top, rr.right, rr.bottom)
            if (line.tile > 0) drawImg(c, art.tile(line.tile), rr.left + 10 * uu, rr.top + 16 * uu, rr.left + 62 * uu, rr.top + 68 * uu)
            else drawImg(c, art.icon(13), rr.left + 10 * uu, rr.top + 16 * uu, rr.left + 62 * uu, rr.top + 68 * uu)
            text(c, line.name, rr.left + 74 * uu, rr.top + 32 * uu, 17f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true, rr.width() - 300 * uu)
            text(c, "${money(line.price)} • ${line.desc}", rr.left + 74 * uu, rr.top + 60 * uu, 14f * uu, 0xFF4A5A64.toInt(), Paint.Align.LEFT, false, rr.width() - 300 * uu)
            val owned = st.ownedOf(kind).contains(line.id)
            if (owned && kind in listOf("rods", "shirts", "hairs", "faces", "wallpapers", "floors")) {
                button(c, RectF(rr.right - 190 * uu, rr.top + 18 * uu, rr.right - 10 * uu, rr.bottom - 18 * uu), if (line.desc == "Dipakai" || line.desc == "Terpasang") "Dipakai" else "Pakai", "equip:$kind:${line.id}", if (line.desc == "Dipakai") 4 else 3, 15f * uu)
            } else {
                button(c, RectF(rr.right - 190 * uu, rr.top + 18 * uu, rr.right - 10 * uu, rr.bottom - 18 * uu), "Beli ${money(line.price)}", "buy:$kind:${line.id}", 1, 14f * uu)
            }
            y += 90 * uu
        }
        if (pages > 1) {
            button(c, RectF(list.left, list.bottom - 46 * uu, list.left + 140 * uu, list.bottom - 2 * uu), "Sebelumnya", "shop:page:-1", 4, 14f * uu)
            text(c, "${shopPage + 1}/$pages", list.centerX(), list.bottom - 16 * uu, 14f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true)
            button(c, RectF(list.right - 140 * uu, list.bottom - 46 * uu, list.right, list.bottom - 2 * uu), "Berikutnya", "shop:page:1", 4, 14f * uu)
        }
        text(c, "Uang hanya dari jual ikan dan hasil panen. Tidak ada top up atau bonus harian.", b.centerX(), b.bottom - 8 * uu, 11f * uu, 0xFF4A5A64.toInt(), Paint.Align.CENTER, false, b.width())
    }

    private fun drawSettings(c: Canvas, b: RectF, uu: Float) {
        val st = session.state
        text(c, "Akun: ${st.username}${if (st.isGm) "  [GM]" else ""}", b.centerX(), b.top + 30 * uu, 18f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true)
        text(c, "Server: ${session.serverUrl}", b.centerX(), b.top + 58 * uu, 13f * uu, 0xFF4A5A64.toInt(), Paint.Align.CENTER, false, b.width() - 20 * uu)
        val bw = 360 * uu
        var y = b.top + 90 * uu
        button(c, RectF(b.centerX() - bw / 2, y, b.centerX() + bw / 2, y + 54 * uu), "Kredit & Aset", "settings:credits", 0, 17f * uu); y += 66 * uu
        button(c, RectF(b.centerX() - bw / 2, y, b.centerX() + bw / 2, y + 54 * uu), "Simpan & Sinkron Profil", "settings:sync", 3, 16f * uu); y += 66 * uu
        button(c, RectF(b.centerX() - bw / 2, y, b.centerX() + bw / 2, y + 54 * uu), "Keluar Akun", "settings:logout", 2, 17f * uu)
    }

    private fun drawCredits(c: Canvas, b: RectF, uu: Float) {
        val perPage = 6
        val pages = maxOf(1, (credits.size + perPage - 1) / perPage)
        if (creditPage >= pages) creditPage = pages - 1
        val slice = credits.drop(creditPage * perPage).take(perPage)
        var y = b.top + 10 * uu
        for (line in slice) {
            val lines = wrap(line, b.width() - 30 * uu, 14f * uu)
            for (ln in lines) {
                text(c, ln, b.left + 12 * uu, y + 20 * uu, 14f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, false)
                y += 24 * uu
            }
            y += 12 * uu
        }
        button(c, RectF(b.left, b.bottom - 46 * uu, b.left + 140 * uu, b.bottom - 2 * uu), "Sebelumnya", "credits:page:-1", 4, 14f * uu)
        text(c, "${creditPage + 1}/$pages", b.centerX(), b.bottom - 16 * uu, 14f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true)
        button(c, RectF(b.right - 140 * uu, b.bottom - 46 * uu, b.right, b.bottom - 2 * uu), "Berikutnya", "credits:page:1", 4, 14f * uu)
    }

    private fun wrap(value: String, maxWidth: Float, size: Float): List<String> {
        textPaint.textSize = size
        val words = value.split(" ")
        val out = ArrayList<String>()
        var cur = ""
        for (w in words) {
            val trial = if (cur.isEmpty()) w else "$cur $w"
            if (textPaint.measureText(trial) > maxWidth && cur.isNotEmpty()) {
                out.add(cur)
                cur = w
            } else cur = trial
        }
        if (cur.isNotEmpty()) out.add(cur)
        return out
    }

    private fun drawGm(c: Canvas, b: RectF, uu: Float) {
        text(c, "Pemain online, dibisukan dan diblokir (${gmPlayers.size})", b.centerX(), b.top + 18 * uu, 15f * uu, 0xFF4A5A64.toInt(), Paint.Align.CENTER, true)
        val perPage = 3
        val pages = maxOf(1, (gmPlayers.size + perPage - 1) / perPage)
        if (gmPage >= pages) gmPage = pages - 1
        val slice = gmPlayers.drop(gmPage * perPage).take(perPage)
        var y = b.top + 32 * uu
        if (slice.isEmpty()) text(c, "Belum ada data. Tekan Muat Ulang.", b.centerX(), y + 30 * uu, 15f * uu, 0xFF4A5A64.toInt(), Paint.Align.CENTER)
        for (p in slice) {
            val rr = RectF(b.left, y, b.right, y + 104 * uu)
            drawImg(c, art.kit("a3/card/cb2.png"), rr.left, rr.top, rr.right, rr.bottom)
            val status = listOf(
                if (p.online) "Online" else "Offline",
                if (p.mutedMinutes > 0) "Bisu ${p.mutedMinutes} mnt" else "Tidak dibisukan",
                if (p.banned) "Diblokir" else "Tidak diblokir"
            ).joinToString(" • ")
            text(c, p.name, rr.left + 14 * uu, rr.top + 30 * uu, 17f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true, rr.width() * 0.35f)
            text(c, status, rr.left + 14 * uu, rr.top + 56 * uu, 13f * uu, 0xFF4A5A64.toInt(), Paint.Align.LEFT, false, rr.width() * 0.5f)
            val bx = rr.left + rr.width() * 0.5f
            val bw = 92 * uu
            val bh = 38 * uu
            button(c, RectF(bx, rr.top + 12 * uu, bx + bw, rr.top + 12 * uu + bh), "Kick", "gm:kick:${p.name}", 2, 13f * uu)
            button(c, RectF(bx + bw + 8 * uu, rr.top + 12 * uu, bx + bw * 2 + 8 * uu, rr.top + 12 * uu + bh), "Bisukan", "gm:mute:${p.name}", 1, 13f * uu)
            button(c, RectF(bx + bw * 2 + 16 * uu, rr.top + 12 * uu, bx + bw * 3 + 16 * uu, rr.top + 12 * uu + bh), "Lepas Bisu", "gm:unmute:${p.name}", 3, 12f * uu)
            button(c, RectF(bx, rr.top + 56 * uu, bx + bw, rr.top + 56 * uu + bh), "Ban", "gm:ban:${p.name}", 2, 13f * uu)
            button(c, RectF(bx + bw + 8 * uu, rr.top + 56 * uu, bx + bw * 2 + 8 * uu, rr.top + 56 * uu + bh), "Lepas Ban", "gm:unban:${p.name}", 3, 13f * uu)
            y += 112 * uu
        }
        val by = b.bottom - 48 * uu
        button(c, RectF(b.left, by, b.left + 170 * uu, b.bottom - 4 * uu), "Muat Ulang", "gm:reload", 0, 15f * uu)
        if (pages > 1) {
            button(c, RectF(b.left + 190 * uu, by, b.left + 330 * uu, b.bottom - 4 * uu), "Sebelumnya", "gm:page:-1", 4, 13f * uu)
            text(c, "${gmPage + 1}/$pages", b.centerX(), b.bottom - 16 * uu, 14f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true)
            button(c, RectF(b.right - 320 * uu, by, b.right - 180 * uu, b.bottom - 4 * uu), "Berikutnya", "gm:page:1", 4, 13f * uu)
        }
        button(c, RectF(b.right - 160 * uu, by, b.right, b.bottom - 4 * uu), "Tutup", "back", 4, 15f * uu)
    }

    private fun drawFarm(c: Canvas, b: RectF, uu: Float) {
        val st = session.state
        val gridW = b.width() * 0.6f
        val cell = minOf((gridW - 24 * uu) / 3f, 126 * uu)
        val startX = b.left + 10 * uu
        val startY = b.top + 16 * uu
        for (i in 0 until 9) {
            val col = i % 3
            val row = i / 3
            val r = RectF(startX + col * (cell + 8 * uu), startY + row * (cell + 36 * uu), startX + col * (cell + 8 * uu) + cell, startY + row * (cell + 36 * uu) + cell)
            drawTint(c, art.tile(24), r.left, r.top, r.right, r.bottom, if (i == farmPlot) 0xFFF8E7A0.toInt() else 0xFFFFFFFF.toInt())
            val p = st.plots[i]
            if (p != null) {
                val seed = GameData.seed(p.seed)
                val ready = seed != null && p.wateredAt > 0 && System.currentTimeMillis() - p.plantedAt >= seed.growMs
                drawImg(c, art.tile(if (ready) 78 else if (p.wateredAt > 0) 86 else 24), r.centerX() - cell * 0.32f, r.centerY() - cell * 0.32f, r.centerX() + cell * 0.32f, r.centerY() + cell * 0.32f)
            }
            text(c, "Petak ${i + 1}", r.centerX(), r.bottom + 20 * uu, 13f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true)
            hit("farm:plot:$i", r)
        }
        val rightX = b.left + gridW + 24 * uu
        val rightW = b.right - rightX
        val p = st.plots[farmPlot]
        val seed = p?.let { GameData.seed(it.seed) }
        text(c, "Petak ${farmPlot + 1}", rightX, b.top + 28 * uu, 18f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true)
        val status = when {
            p == null -> "Kosong. Pilih bibit lalu Tanam."
            seed == null -> "Tanaman tidak dikenal."
            p.wateredAt == 0L -> "${seed.label} sudah ditanam. Siram dulu."
            System.currentTimeMillis() - p.plantedAt >= seed.growMs -> "${seed.label} siap dipanen!"
            else -> "${seed.label} sedang tumbuh (${((System.currentTimeMillis() - p.plantedAt) * 100 / seed.growMs).coerceIn(0, 99)}%)."
        }
        text(c, status, rightX, b.top + 56 * uu, 14f * uu, 0xFF4A5A64.toInt(), Paint.Align.LEFT, false, rightW)
        val ownedSeeds = GameData.seeds.filter { (st.items[it.name] ?: 0) > 0 }
        if (seedIndex >= ownedSeeds.size) seedIndex = 0
        val sel = ownedSeeds.getOrNull(seedIndex)
        text(c, if (sel != null) "Bibit dipilih: ${sel.name} (${st.items[sel.name] ?: 0})" else "Bibit habis. Beli di Toko Bibit & Hewan.", rightX, b.top + 86 * uu, 14f * uu, 0xFF8A5A00.toInt(), Paint.Align.LEFT, true, rightW)
        var y = b.top + 98 * uu
        val bw = rightW
        button(c, RectF(rightX, y, rightX + bw, y + 46 * uu), "Ganti Bibit", "farm:seed", 4, 15f * uu); y += 54 * uu
        button(c, RectF(rightX, y, rightX + bw * 0.48f, y + 46 * uu), "Tanam", "farm:plant", 3, 16f * uu)
        button(c, RectF(rightX + bw * 0.52f, y, rightX + bw, y + 46 * uu), "Siram", "farm:water", 0, 16f * uu); y += 54 * uu
        button(c, RectF(rightX, y, rightX + bw * 0.48f, y + 46 * uu), "Panen", "farm:harvest", 1, 16f * uu)
        button(c, RectF(rightX + bw * 0.52f, y, rightX + bw, y + 46 * uu), "Jual Hasil", "farm:sell", 2, 15f * uu); y += 54 * uu
        text(c, "Hasil di gudang: ${st.produce.entries.joinToString(", ") { "${it.key} x${it.value}" }.ifBlank { "-" }}", rightX, y + 20 * uu, 13f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, false, rightW)
        text(c, "Nilai: ${money(st.produceValue())}", rightX, y + 44 * uu, 14f * uu, 0xFF2E7D32.toInt(), Paint.Align.LEFT, true)
        button(c, RectF(b.right - 150 * uu, b.bottom - 48 * uu, b.right, b.bottom - 4 * uu), "Tutup", "back", 4, 15f * uu)
    }

    private fun drawAnimal(c: Canvas, b: RectF, uu: Float) {
        val st = session.state
        val info = GameData.animals.first()
        text(c, "Kandang (${st.animals.size}/4) • Kambing Rp ${info.price}", b.centerX(), b.top + 22 * uu, 16f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true, b.width())
        var y = b.top + 38 * uu
        if (st.animals.isEmpty()) text(c, "Belum punya hewan. Beli kambing dulu.", b.centerX(), y + 30 * uu, 15f * uu, 0xFF4A5A64.toInt(), Paint.Align.CENTER)
        for ((i, a) in st.animals.withIndex()) {
            val rr = RectF(b.left, y, b.right, y + 84 * uu)
            drawImg(c, art.kit("a3/card/cb2.png"), rr.left, rr.top, rr.right, rr.bottom)
            drawImg(c, art.bitmap("animal_goat.png"), rr.left + 10 * uu, rr.top + 10 * uu, rr.left + 74 * uu, rr.top + 74 * uu)
            val status = when {
                !a.fed -> "Lapar. Beri makan Rp ${info.feedCost}."
                System.currentTimeMillis() < a.readyAt -> "Sedang berproduksi (${((a.readyAt - System.currentTimeMillis()) / 1000).coerceAtLeast(0)} dtk)."
                else -> "Siap dipanen: ${info.product}!"
            }
            text(c, a.name, rr.left + 86 * uu, rr.top + 34 * uu, 18f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true)
            text(c, status, rr.left + 86 * uu, rr.top + 60 * uu, 14f * uu, 0xFF4A5A64.toInt(), Paint.Align.LEFT, false, rr.width() - 430 * uu)
            button(c, RectF(rr.right - 330 * uu, rr.top + 18 * uu, rr.right - 180 * uu, rr.bottom - 18 * uu), "Beri Makan", "animal:feed:$i", 1, 14f * uu)
            button(c, RectF(rr.right - 170 * uu, rr.top + 18 * uu, rr.right - 12 * uu, rr.bottom - 18 * uu), "Panen", "animal:collect:$i", 3, 14f * uu)
            y += 92 * uu
        }
        button(c, RectF(b.left, b.bottom - 52 * uu, b.left + 280 * uu, b.bottom - 4 * uu), "Beli Kambing ${money(info.price)}", "animal:buy", 1, 15f * uu)
        button(c, RectF(b.right - 160 * uu, b.bottom - 52 * uu, b.right, b.bottom - 4 * uu), "Tutup", "back", 4, 15f * uu)
    }

    private fun drawHouse(c: Canvas, b: RectF, uu: Float) {
        val st = session.state
        val tabs = listOf("Wallpaper", "Lantai", "Perabot")
        var y = b.top + 4 * uu
        for ((i, t) in tabs.withIndex()) {
            button(c, RectF(b.left + i * 190 * uu, y, b.left + i * 190 * uu + 180 * uu, y + 44 * uu), t, "house:tab:$i", if (i == houseTab) 1 else 4, 15f * uu)
        }
        val top = y + 58 * uu
        data class Line(val id: String, val name: String, val price: Int, val tile: Int, val desc: String)
        val lines = ArrayList<Line>()
        when (houseTab) {
            0 -> GameData.wallpapers.forEach { lines.add(Line(it.id, it.name, it.price, it.tile, if (st.wallpaper == it.id) "Dipakai" else "Wallpaper")) }
            1 -> GameData.floors.forEach { lines.add(Line(it.id, it.name, it.price, it.tile, if (st.floor == it.id) "Dipakai" else "Lantai")) }
            else -> GameData.furniture.forEach { e ->
                val owned = st.houseItems.contains(e.id)
                val placed = st.housePlaced.contains(e.id)
                if (owned) lines.add(Line(e.id, e.name, e.price, e.tile, if (placed) "Terpasang" else "Lemari"))
            }
        }
        val perPage = 4
        val pages = maxOf(1, (lines.size + perPage - 1) / perPage)
        if (housePage >= pages) housePage = pages - 1
        val slice = lines.drop(housePage * perPage).take(perPage)
        var ly = top
        if (slice.isEmpty()) text(c, "Belum punya perabot. Beli di Toko Perabot.", b.centerX(), ly + 30 * uu, 15f * uu, 0xFF4A5A64.toInt(), Paint.Align.CENTER)
        for (line in slice) {
            val rr = RectF(b.left, ly, b.right, ly + 76 * uu)
            drawImg(c, art.kit("a3/card/cb2.png"), rr.left, rr.top, rr.right, rr.bottom)
            drawImg(c, art.tile(line.tile), rr.left + 10 * uu, rr.top + 12 * uu, rr.left + 62 * uu, rr.top + 64 * uu)
            text(c, line.name, rr.left + 74 * uu, rr.top + 32 * uu, 17f * uu, 0xFF24323C.toInt(), Paint.Align.LEFT, true, rr.width() - 320 * uu)
            text(c, line.desc, rr.left + 74 * uu, rr.top + 58 * uu, 14f * uu, 0xFF4A5A64.toInt(), Paint.Align.LEFT, false, rr.width() - 320 * uu)
            val kind = if (houseTab == 0) "wallpapers" else if (houseTab == 1) "floors" else "furniture"
            val owned = st.ownedOf(kind).contains(line.id)
            if (houseTab == 2) {
                if (st.housePlaced.contains(line.id)) button(c, RectF(rr.right - 190 * uu, rr.top + 14 * uu, rr.right - 10 * uu, rr.bottom - 14 * uu), "Lepas", "house:remove:${line.id}", 2, 15f * uu)
                else button(c, RectF(rr.right - 190 * uu, rr.top + 14 * uu, rr.right - 10 * uu, rr.bottom - 14 * uu), "Pasang", "house:place:${line.id}", 3, 15f * uu)
            } else if (owned) {
                button(c, RectF(rr.right - 190 * uu, rr.top + 14 * uu, rr.right - 10 * uu, rr.bottom - 14 * uu), if (line.desc == "Dipakai") "Dipakai" else "Pakai", "equip:$kind:${line.id}", if (line.desc == "Dipakai") 4 else 3, 15f * uu)
            } else {
                button(c, RectF(rr.right - 190 * uu, rr.top + 14 * uu, rr.right - 10 * uu, rr.bottom - 14 * uu), "Beli ${money(line.price)}", "buy:$kind:${line.id}", 1, 14f * uu)
            }
            ly += 84 * uu
        }
        if (pages > 1) {
            button(c, RectF(b.left, b.bottom - 46 * uu, b.left + 140 * uu, b.bottom - 2 * uu), "Sebelumnya", "house:page:-1", 4, 14f * uu)
            text(c, "${housePage + 1}/$pages", b.centerX(), b.bottom - 16 * uu, 14f * uu, 0xFF24323C.toInt(), Paint.Align.CENTER, true)
            button(c, RectF(b.right - 300 * uu, b.bottom - 46 * uu, b.right - 160 * uu, b.bottom - 2 * uu), "Berikutnya", "house:page:1", 4, 13f * uu)
        }
        button(c, RectF(b.right - 140 * uu, b.bottom - 46 * uu, b.right, b.bottom - 2 * uu), "Tutup", "back", 4, 15f * uu)
    }

    // ------------------------------------------------------------------ touch input

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                for ((id, r) in hits.reversed()) {
                    if (r.contains(x, y)) {
                        if (id == "joy") {
                            joyPointer = event.getPointerId(event.actionIndex)
                            updateJoy(x, y)
                            return true
                        }
                        onHit(id)
                        return true
                    }
                }
                if (screen == Screen.WORLD && panel == Panel.NONE && !exitDialog && x < width * 0.45f && y > height * 0.35f) {
                    joyPointer = event.getPointerId(event.actionIndex)
                    updateJoy(x, y)
                    return true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (joyPointer == event.getPointerId(event.actionIndex)) updateJoy(x, y)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (joyPointer == event.getPointerId(event.actionIndex)) {
                    joyPointer = -1
                    joyVecX = 0f
                    joyVecY = 0f
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun updateJoy(x: Float, y: Float) {
        val dx = x - joyCX
        val dy = y - joyCY
        val dist = hypot(dx, dy)
        val max = joyR.coerceAtLeast(1f)
        if (dist < 0.15f * max) {
            joyVecX = 0f; joyVecY = 0f
            return
        }
        val f = minOf(1f, dist / max)
        joyVecX = dx / dist * f
        joyVecY = dy / dist * f
    }

    private fun onHit(id: String) {
        when {
            id == "back" -> handleBack()
            id == "panel:close" -> handleBack()
            id == "exit:yes" -> { exitDialog = false; onExitApp?.invoke() }
            id == "exit:no" -> { exitDialog = false; invalidate() }
            id.startsWith("menu:") -> onMenuHit(id.removePrefix("menu:"))
            id.startsWith("world:") -> onWorldHit(id.removePrefix("world:"))
            id.startsWith("map:") -> onMapHit(id.removePrefix("map:"))
            id.startsWith("shop:") -> onShopHit(id.removePrefix("shop:"))
            id.startsWith("equip:") -> {
                val parts = id.split(":")
                if (parts.size >= 3) session.sendAction("equip", JSONObject().put("kind", parts[1]).put("id", parts[2]))
            }
            id.startsWith("buy:") -> {
                val parts = id.split(":")
                if (parts.size >= 3) session.sendAction("buy", JSONObject().put("kind", parts[1]).put("id", parts[2]))
            }
            id.startsWith("profile:") -> onProfileHit(id.removePrefix("profile:"))
            id.startsWith("friends:") -> onFriendsHit(id.removePrefix("friends:"))
            id.startsWith("fprofile:") -> onFriendProfileHit(id.removePrefix("fprofile:"))
            id.startsWith("chat:") -> onChatHit(id.removePrefix("chat:"))
            id.startsWith("dm:") -> if (id == "dm:send") promptDmSend()
            id.startsWith("basket:") -> onBasketHit(id.removePrefix("basket:"))
            id.startsWith("storage:") -> onStorageHit(id.removePrefix("storage:"))
            id.startsWith("settings:") -> onSettingsHit(id.removePrefix("settings:"))
            id.startsWith("credits:") -> {
                creditPage = (creditPage + (if (id.endsWith("1")) 1 else -1)).coerceAtLeast(0)
                invalidate()
            }
            id.startsWith("gm:") -> onGmHit(id.removePrefix("gm:"))
            id.startsWith("farm:") -> onFarmHit(id.removePrefix("farm:"))
            id.startsWith("animal:") -> onAnimalHit(id.removePrefix("animal:"))
            id.startsWith("house:") -> onHouseHit(id.removePrefix("house:"))
        }
    }

    private fun onMenuHit(action: String) {
        when (action) {
            "profile" -> { profileSelf = true; openSelfProfile(); openPanel(Panel.PROFILE) }
            "friends" -> openPanel(Panel.FRIENDS)
            "chat" -> openPanel(Panel.CHAT)
            "map" -> openPanel(Panel.MAP)
            "basket" -> openPanel(Panel.BASKET)
            "storage" -> openPanel(Panel.STORAGE)
            "shop" -> { shopKind = "rods"; shopPage = 0; openPanel(Panel.SHOP) }
            "settings" -> openPanel(Panel.SETTINGS)
            "gm" -> openPanel(Panel.GM)
            "exit" -> {
                session.logout()
                onLogoutRequested?.invoke()
            }
        }
        invalidate()
    }

    private fun onWorldHit(action: String) {
        when (action) {
            "menu" -> goMenu()
            "chat" -> openPanel(Panel.CHAT)
            "gm" -> openPanel(Panel.GM)
            "area" -> { mapPage = 0; openPanel(Panel.AREA_PICK) }
            "farm" -> openPanel(Panel.FARM)
            "animal" -> openPanel(Panel.ANIMAL)
            "house" -> openPanel(Panel.HOUSE)
            "shop" -> { shopKind = "rods"; shopPage = 0; openPanel(Panel.SHOP) }
            "action" -> onActionPressed()
        }
    }

    private fun onActionPressed() {
        if (!Maps.isPond(session.state.map)) return
        val phase = engine.phase
        if (phase == Phase.BITE || phase == Phase.REELING) {
            engine.action()
            return
        }
        if (phase == Phase.IDLE || phase == Phase.ESCAPED) {
            if (!Maps.canCastFrom(session.state.map, px, py)) {
                toasts("Dekati kolam atau berdiri di dermaga dulu.")
                return
            }
            if (engine.cast(session.state.level)) {
                session.sendCast()
                catchRequested = false
            }
        }
    }

    private fun onMapHit(action: String) {
        when {
            action == "page:1" -> mapPage++
            action == "page:-1" -> mapPage = (mapPage - 1).coerceAtLeast(0)
            action.startsWith("go:") -> {
                val target = action.removePrefix("go:")
                if (session.state.level < (GameData.area(target)?.minLevel ?: 1)) {
                    toasts("Levelmu belum cukup untuk area itu.")
                    return
                }
                closePanel()
                enterWorld(target)
            }
        }
        invalidate()
    }

    private fun onShopHit(action: String) {
        when {
            action == "page:1" -> shopPage++
            action == "page:-1" -> shopPage = (shopPage - 1).coerceAtLeast(0)
            action.startsWith("tab:") -> { shopKind = action.removePrefix("tab:"); shopPage = 0 }
        }
        invalidate()
    }

    private fun onProfileHit(action: String) {
        val st = session.state
        when {
            action == "title" -> {
                val titles = GameData.titlesFor(st.level)
                val idx = titles.indexOf(st.title).let { if (it < 0) 0 else it }
                val next = titles[(idx + 1) % titles.size]
                session.sendAction("setTitle", JSONObject().put("title", next)) { _, _ ->
                    if (profileSelf) openSelfProfile()
                    invalidate()
                }
            }
            action.startsWith("look:") -> {
                shopKind = action.removePrefix("look:")
                openPanel(Panel.LOOK)
            }
            action == "breakup" -> session.sendAction("breakup") { _, _ -> if (profileSelf) openSelfProfile(); invalidate() }
        }
        invalidate()
    }

    private fun onFriendsHit(action: String) {
        when {
            action == "search" -> {
                askText("Cari Pemain", "Nama pemain") { q ->
                    if (q.isNotBlank()) session.sendAction("friendSearch", JSONObject().put("q", q)) { _, resp ->
                        searchResults = if (resp != null) com.mancingperkoro.game.net.Protocol.parseSearch(resp) else emptyList()
                        searchMode = true
                        invalidate()
                    }
                }
            }
            action == "searchclose" -> { searchMode = false; searchResults = emptyList(); loadFriends() }
            action.startsWith("add:") -> {
                val name = action.removePrefix("add:")
                session.sendAction("friendRequest", JSONObject().put("name", name)) { _, resp ->
                    if (resp != null) loadFriends()
                    invalidate()
                }
                searchResults = searchResults.map { if (it.name == name) it.copy(relation = "request") else it }
            }
            action.startsWith("accept:") -> session.sendAction("friendAccept", JSONObject().put("name", action.removePrefix("accept:"))) { _, _ -> loadFriends() }
            action.startsWith("reject:") -> session.sendAction("friendReject", JSONObject().put("name", action.removePrefix("reject:"))) { _, _ -> loadFriends() }
            action.startsWith("paccept:") -> session.sendAction("respondProposal", JSONObject().put("from", action.removePrefix("paccept:")).put("accept", true)) { _, _ -> loadFriends(); if (profileSelf) openSelfProfile() }
            action.startsWith("preject:") -> session.sendAction("respondProposal", JSONObject().put("from", action.removePrefix("preject:")).put("accept", false)) { _, _ -> loadFriends() }
            action.startsWith("remove:") -> session.sendAction("friendRemove", JSONObject().put("name", action.removePrefix("remove:"))) { _, _ -> loadFriends() }
            action.startsWith("profile:") -> openFriendProfile(action.removePrefix("profile:"))
            action.startsWith("dm:") -> openDm(action.removePrefix("dm:"))
            action.startsWith("visit:") -> visitFriend(action.removePrefix("visit:"))
            action.startsWith("page:") -> { friendPage = (friendPage + action.removePrefix("page:").toInt()).coerceAtLeast(0); invalidate() }
        }
        invalidate()
    }

    private fun visitFriend(name: String) {
        session.sendAction("visit", JSONObject().put("name", name)) { err, resp ->
            if (err == null && resp != null) {
                val t = resp.optJSONObject("target")
                val map = t?.optString("map") ?: "kota"
                val x = t?.optDouble("x", 800.0)?.toFloat() ?: 800f
                val y = t?.optDouble("y", 600.0)?.toFloat() ?: 600f
                if (Maps.isPond(map) && session.state.level < (GameData.area(map)?.minLevel ?: 1)) {
                    toasts("$name ada di ${GameData.mapName(map)}, tapi levelmu belum cukup.")
                    return@sendAction
                }
                panel = Panel.NONE
                stack.clear()
                screen = Screen.WORLD
                session.travel(map, x, y) { e2 ->
                    if (e2 == null) {
                        px = x; py = y
                        gateCooldown = 2.5f
                        travelling = false
                        session.enterWorld()
                        toasts("Mengunjungi $name di ${GameData.mapName(map)}")
                    }
                }
            }
        }
    }

    private fun onFriendProfileHit(action: String) {
        val info = profileTarget ?: return
        when (action) {
            "propose" -> session.sendAction("propose", JSONObject().put("to", info.name)) { _, _ -> }
            "dm" -> openDm(info.name)
            "visit" -> visitFriend(info.name)
        }
        invalidate()
    }

    private fun onChatHit(action: String) {
        when {
            action == "say" -> askText("Chat Kolam", "Tulis pesan...") { m -> if (m.isNotBlank()) session.sendChat(m) }
            action == "reload" -> loadChatHistory()
            action == "dmreload" -> loadDmList()
            action.startsWith("dm:") -> openDm(action.removePrefix("dm:"))
        }
        invalidate()
    }

    private fun promptDmSend() {
        val to = dmTarget ?: return
        askText("DM ke $to", "Tulis pesan...") { m ->
            if (m.isNotBlank()) {
                session.sendAction("dmSend", JSONObject().put("to", to).put("msg", m)) { _, _ ->
                    session.sendAction("dmHistory", JSONObject().put("with", to)) { _, resp ->
                        if (resp != null) dmMessages = com.mancingperkoro.game.net.Protocol.parseDmHistory(resp)
                        invalidate()
                    }
                }
            }
        }
    }

    private fun onBasketHit(action: String) {
        when (action) {
            "sell" -> session.sellBasket()
            "store" -> session.sendAction("storeBasket")
            "page:1" -> basketPage++
            "page:-1" -> basketPage = (basketPage - 1).coerceAtLeast(0)
        }
        invalidate()
    }

    private fun onStorageHit(action: String) {
        when {
            action.startsWith("tab:") -> { houseTab = action.removePrefix("tab:").toIntOrNull() ?: 0; invalidate() }
            action == "sellfish" -> session.sendAction("sellStorage") { _, _ -> invalidate() }
            action == "sellproduce" -> session.sendAction("sellProduce") { _, _ -> invalidate() }
        }
    }

    private fun onSettingsHit(action: String) {
        when (action) {
            "credits" -> { creditPage = 0; openPanel(Panel.CREDITS) }
            "sync" -> { session.syncFromServer(); toasts("Menyinkronkan profil...") }
            "logout" -> { session.logout(); onLogoutRequested?.invoke() }
        }
        invalidate()
    }

    private fun onGmHit(action: String) {
        when {
            action == "reload" -> session.requestGmList()
            action == "page:1" -> gmPage++
            action == "page:-1" -> gmPage = (gmPage - 1).coerceAtLeast(0)
            action.startsWith("kick:") -> session.sendGmAction("kick", action.removePrefix("kick:"))
            action.startsWith("mute:") -> session.sendGmAction("mute", action.removePrefix("mute:"), 5)
            action.startsWith("unmute:") -> session.sendGmAction("unmute", action.removePrefix("unmute:"))
            action.startsWith("ban:") -> session.sendGmAction("ban", action.removePrefix("ban:"))
            action.startsWith("unban:") -> session.sendGmAction("unban", action.removePrefix("unban:"))
        }
        invalidate()
    }

    private fun onFarmHit(action: String) {
        val st = session.state
        when {
            action.startsWith("plot:") -> farmPlot = action.removePrefix("plot:").toIntOrNull() ?: 0
            action == "seed" -> seedIndex++
            action == "plant" -> {
                val owned = GameData.seeds.filter { (st.items[it.name] ?: 0) > 0 }
                val sel = owned.getOrNull(seedIndex)
                if (sel == null) toasts("Bibit habis. Beli di Toko Bibit & Hewan.") else session.sendAction("farmPlant", JSONObject().put("plot", farmPlot).put("seed", sel.id))
            }
            action == "water" -> session.sendAction("farmWater", JSONObject().put("plot", farmPlot))
            action == "harvest" -> session.sendAction("farmHarvest", JSONObject().put("plot", farmPlot))
            action == "sell" -> session.sendAction("sellProduce")
        }
        invalidate()
    }

    private fun onAnimalHit(action: String) {
        when {
            action == "buy" -> session.sendAction("buy", JSONObject().put("kind", "animals").put("id", "kambing"))
            action.startsWith("feed:") -> session.sendAction("animalFeed", JSONObject().put("index", action.removePrefix("feed:").toIntOrNull() ?: 0))
            action.startsWith("collect:") -> session.sendAction("animalCollect", JSONObject().put("index", action.removePrefix("collect:").toIntOrNull() ?: 0))
        }
        invalidate()
    }

    private fun onHouseHit(action: String) {
        when {
            action.startsWith("tab:") -> { houseTab = action.removePrefix("tab:").toIntOrNull() ?: 0; housePage = 0; invalidate() }
            action == "page:1" -> housePage++
            action == "page:-1" -> housePage = (housePage - 1).coerceAtLeast(0)
            action.startsWith("place:") -> session.sendAction("housePlace", JSONObject().put("id", action.removePrefix("place:")))
            action.startsWith("remove:") -> session.sendAction("houseRemove", JSONObject().put("id", action.removePrefix("remove:")))
        }
        invalidate()
    }

    // ------------------------------------------------------------------ preview / tests

    fun seedPreviewPlayer(username: String = "BudiMancing", level: Int = 4, xp: Int = 35, money: Int = 1250, gm: Boolean = false) {
        val p = PlayerState(
            username = username, level = level, xp = xp, money = money, isGm = gm,
            rodName = "Joran Bambu", map = "kota", px = 800f, py = 600f, title = "Pemancing Kampung"
        )
        p.items["Umpan Cacing"] = 18
        p.items["Bibit Cabai"] = 2
        p.basket.add(FishCatch("guppy", "Guppy Kecil", 0.12, 16, 8, "Umum"))
        p.basket.add(FishCatch("tompel", "Ikan Tompel", 0.55, 32, 14, "Umum"))
        p.storageFish.add(FishCatch("merah", "Ikan Merah", 0.8, 52, 20, "Umum"))
        p.produce["Cabai"] = 2
        p.friends.addAll(listOf("Sari_Ngelem", "Andi_Mancing"))
        p.requests.add("Dewi_Kolam")
        p.proposals.add("Sari_Ngelem")
        p.houseItems.addAll(listOf("kasur", "meja", "tanaman"))
        p.housePlaced.add("kasur")
        p.owned["furniture"] = mutableListOf("kasur", "meja", "tanaman")
        p.owned["shirts"] = mutableListOf("kaos", "biru")
        p.owned["hairs"] = mutableListOf("pendek", "ikal")
        p.owned["faces"] = mutableListOf("bulat", "ceria")
        p.plots[0] = com.mancingperkoro.game.model.Plot("cabai", System.currentTimeMillis() - 40000, System.currentTimeMillis() - 30000)
        p.plots[1] = com.mancingperkoro.game.model.Plot("jagung", System.currentTimeMillis() - 5000, 0L)
        p.animals.add(com.mancingperkoro.game.model.Animal("kambing", "Kambing", true, System.currentTimeMillis() + 50000))
        session.seedForPreview(p, listOf(
            RemotePlayer("Sari_Ngelem", 900f, 620f, 1, 0, false, "Pemancing Kampung", "kaos", "panjang", "ceria"),
            RemotePlayer("Ko_Tetsoe", 700f, 680f, -1, 0, true, "Raja Kolam", "biru", "pendek", "tegas")
        ))
        px = 800f
        py = 680f
        lastFrameMs = 0L
    }

    fun setMapForPreview(map: String) {
        session.state.map = map
        px = Maps.spawnX(map)
        py = Maps.spawnY(map)
        if (Maps.isPond(map)) lastPondMap = map
        invalidate()
    }

    /** Opens a named screen for screenshots and layout checks. */
    fun setScreenForPreview(name: String) {
        screen = if (name == "world") Screen.WORLD else Screen.MENU
        panel = Panel.NONE
        stack.clear()
        when (name) {
            "menu" -> {}
            "world", "pond", "town", "farm", "house" -> screen = Screen.WORLD
            "profile" -> { screen = Screen.MENU; profileSelf = true; openSelfProfile(); panel = Panel.PROFILE }
            "friends" -> {
                screen = Screen.MENU; panel = Panel.FRIENDS
                friendList = listOf(
                    FriendInfo("Sari_Ngelem", true, 5, "Pemancing Kampung", false, "kolam-2"),
                    FriendInfo("Andi_Mancing", false, 2, "Pemancing Pemula", false, "kota"),
                    FriendInfo("Ko_Tetsoe", true, 10, "Raja Kolam", true, "kolam-5")
                )
                friendRequests = listOf("Dewi_Kolam")
                proposals = listOf("Sari_Ngelem")
            }
            "friendprofile" -> {
                screen = Screen.MENU; panel = Panel.FRIEND_PROFILE
                profileTarget = ProfileInfo("Sari_Ngelem", 5, "Pemancing Kampung", false, null, "kolam-2", "kaos", "panjang", "ceria", 3, true)
            }
            "chat" -> {
                screen = Screen.MENU; panel = Panel.CHAT
                chatHistory = listOf(
                    ChatRecord("Sari_Ngelem", false, "Pemancing Kampung", "halo semua, ikan lagi galak!", 0L),
                    ChatRecord("Ko_Tetsoe", true, "Raja Kolam", "siap, mantau kolam dulu ya", 0L)
                )
                dmConversations = listOf(
                    DmConversation("Sari_Ngelem", "ayo mancing di kolam 2", 0L, "Sari_Ngelem", 2, true),
                    DmConversation("Andi_Mancing", "besok lagi ya", 0L, "Andi_Mancing", 0, false)
                )
            }
            "dm" -> {
                screen = Screen.MENU; panel = Panel.DM; dmTarget = "Sari_Ngelem"
                dmMessages = listOf(DmMessage("Sari_Ngelem", "halo, lagi di mana?", 0L), DmMessage("BudiMancing", "di kota nih", 0L))
            }
            "map" -> { screen = Screen.MENU; panel = Panel.MAP }
            "areas" -> { screen = Screen.MENU; panel = Panel.AREA_PICK }
            "basket" -> { screen = Screen.MENU; panel = Panel.BASKET }
            "storage" -> { screen = Screen.MENU; panel = Panel.STORAGE; houseTab = 3 }
            "shop" -> { screen = Screen.MENU; panel = Panel.SHOP; shopKind = "rods" }
            "settings" -> { screen = Screen.MENU; panel = Panel.SETTINGS }
            "credits" -> { screen = Screen.MENU; panel = Panel.CREDITS }
            "gm" -> {
                screen = Screen.MENU; panel = Panel.GM
                gmPlayers = listOf(
                    GmPlayer("BudiMancing", true, 0, false),
                    GmPlayer("Sari_Ngelem", true, 5, false),
                    GmPlayer("Andi_Mancing", false, 0, true)
                )
            }
            "farm" -> { screen = Screen.WORLD; session.state.map = "ladang"; px = Maps.spawnX("ladang"); py = Maps.spawnY("ladang"); panel = Panel.FARM; farmPlot = 0 }
            "animalpanel" -> { screen = Screen.WORLD; session.state.map = "ladang"; px = Maps.spawnX("ladang"); py = Maps.spawnY("ladang"); panel = Panel.ANIMAL }
            "housepanel" -> { screen = Screen.WORLD; session.state.map = "rumah"; px = Maps.spawnX("rumah"); py = Maps.spawnY("rumah"); panel = Panel.HOUSE }
            "look" -> { screen = Screen.MENU; panel = Panel.LOOK; shopKind = "faces" }
        }
        if (name == "pond") setMapForPreview("kolam-1")
        if (name == "town") setMapForPreview("kota")
        if (name == "farm") setMapForPreview("ladang")
        if (name == "house") setMapForPreview("rumah")
        time = 0f
        bubbles.clear()
        bubbles.add(Bubble("Sari_Ngelem", false, "halo semua, ikan lagi galak!", "Pemancing Kampung", 999f))
        bubbles.add(Bubble("Ko_Tetsoe", true, "siap, mantau kolam dulu ya", "Raja Kolam", 999f))
        invalidate()
    }

    fun freezeTimeForPreview() {
        live = false
        lastFrameMs = 0L
    }

    fun setPlayerPositionForPreview(x: Float, y: Float, dir: Int = 1) {
        px = x
        py = y
        pDir = dir
        invalidate()
    }

    fun growBubblesForPreview() { /* bubbles are seeded with a long lifetime in previews */ }

    fun hitsForTest(): List<Pair<String, RectF>> = hits.toList()

    fun textBoundsForTest(): List<RectF> = textBounds.toList()
}
