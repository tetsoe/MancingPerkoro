package com.mancingperkoro.game.ui

import android.app.AlertDialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import com.mancingperkoro.game.game.FishingEngine
import com.mancingperkoro.game.game.FishTable
import com.mancingperkoro.game.game.Phase
import com.mancingperkoro.game.game.Progression
import com.mancingperkoro.game.model.FishCatch
import com.mancingperkoro.game.model.GmPlayer
import com.mancingperkoro.game.model.PlayerState
import com.mancingperkoro.game.model.RemotePlayer
import com.mancingperkoro.game.net.GameSession
import com.mancingperkoro.game.render.Actor
import com.mancingperkoro.game.render.Art
import com.mancingperkoro.game.render.BobberState
import com.mancingperkoro.game.render.WorldRenderer
import com.mancingperkoro.game.world.World
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Full-screen game view: 2.5D pond plus the whole HUD, drawn on one Canvas.
 * Every HUD element is anchored to a screen edge and scaled from the screen height,
 * so the layout holds on 720p phones, tall 19:9 screens and tablets alike.
 */
class GameView(context: Context) : View(context) {
    val session = GameSession(context)
    private val art = Art(context.assets)
    private val renderer = WorldRenderer(art)
    private val engine = FishingEngine()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    private val textRegular = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val rect2 = RectF()
    private val linePath = Path()

    // Safe area (cutout / rounded corners), in pixels.
    private var safeL = 0f
    private var safeT = 0f
    private var safeR = 0f
    private var safeB = 0f

    // Player world state.
    private var px = World.SPAWN_X
    private var py = World.SPAWN_Y
    private var pDir = 1
    private var pMoving = false
    private var time = 0f
    private var lastFrameMs = 0L
    private var previewFrozen = false

    // Input.
    private var joyPointer = -1
    private var joyVecX = 0f
    private var joyVecY = 0f
    private var lastMoveSent = 0L
    private var lastSentX = -999f
    private var lastSentY = -999f
    private var lastSentAct = -1

    // Remote smoothing.
    private val remotePos = HashMap<String, FloatArray>()

    // UI state.
    private enum class Panel { NONE, BASKET, STORAGE, GM }
    private var panel = Panel.NONE
    private var toastText: String? = null
    private var toastUntil = 0f
    private var popupFish: FishCatch? = null
    private var popupUntil = 0f
    private var popupLevelUps = 0
    private var catchRequested = false
    private var escapeHandled = false
    private var escapeResetAt = 0f

    private data class ChatLine(val from: String, val isGm: Boolean, val text: String, val until: Float)

    private val chatLines = ArrayList<ChatLine>()
    private val remoteScreenPos = HashMap<String, FloatArray>()
    private var gmPlayers: List<GmPlayer> = emptyList()
    private var profileTarget: RemotePlayer? = null
    private var profileUntil = 0f

    private val bobber = BobberState()
    private val localActor = Actor("", px, py, pDir, 0, false, true)

    var live = true
    var onLogoutRequested: (() -> Unit)? = null
    var onAuthExpired: (() -> Unit)? = null

    init {
        isFocusable = true
        isClickable = true
        session.onEvent = { event -> onSessionEvent(event) }
        session.loadSavedPlayer()
        px = World.SPAWN_X
        py = World.SPAWN_Y
        localActor.name = session.state.username.ifBlank { "Pemancing" }
    }

    /** Called by the activity once the window is ready. */
    fun startSession() {
        session.start()
        session.onEvent = { event -> onSessionEvent(event) }
        if (session.state.username.isNotBlank()) localActor.name = session.state.username
        if (session.hasSavedLogin()) {
            toast("Nyambung ke kolam Perkoro...")
        } else {
            toast("Mode offline. Main dulu, nanti bisa login lagi.")
        }
    }

    fun setSafeInsets(l: Int, t: Int, r: Int, b: Int) {
        safeL = l.toFloat()
        safeT = t.toFloat()
        safeR = r.toFloat()
        safeB = b.toFloat()
        invalidate()
    }

    private fun u(): Float = height.coerceAtLeast(1) / 720f

    // ------------------------------------------------------------ events

    private fun onSessionEvent(event: GameSession.Event) {
        val s = session.state
        localActor.name = s.username.ifBlank { localActor.name }
        localActor.gm = s.isGm
        when (event) {
            is GameSession.Event.ConnectionChanged -> {
                if (session.online) toast("Nyambung! Selamat mancing, ${s.username}.")
                invalidate()
            }
            is GameSession.Event.Caught -> {
                val fish = event.fish
                popupFish = fish
                popupLevelUps = event.levelUps
                popupUntil = time + 2.6f
                catchRequested = false
                engine.markCatch(fish)
                engine.reset()
                toast(if (event.levelUps > 0) "Wih, naik level! Sekarang Lv ${s.level}." else "Masuk keranjang! +${fish.xp} XP")
                invalidate()
            }
            is GameSession.Event.CatchFull -> {
                catchRequested = false
                engine.reset()
                toast(event.message)
                invalidate()
            }
            is GameSession.Event.Sold -> {
                toast(if (event.amount > 0) "Laku ${Progression.formatRupiah(event.amount)}! Uang kamu sekarang ${Progression.formatRupiah(s.money)}." else "Keranjang masih kosong, bro.")
                invalidate()
            }
            is GameSession.Event.Toast -> toast(event.message)
            is GameSession.Event.Chat -> {
                chatLines.add(ChatLine(event.from, event.isGm, event.text, time + 9f))
                while (chatLines.size > 6) chatLines.removeAt(0)
                invalidate()
            }
            is GameSession.Event.GmList -> {
                gmPlayers = event.players
                invalidate()
            }
            is GameSession.Event.AuthExpired -> onAuthExpired?.invoke()
            is GameSession.Event.Kicked -> onAuthExpired?.invoke()
            else -> invalidate()
        }
    }

    private fun toast(msg: String) {
        toastText = msg
        toastUntil = time + 2.8f
        invalidate()
    }

    // ------------------------------------------------------------ layout helpers

    class HudLayout(
        val profile: RectF,
        val basketBtn: RectF,
        val storageBtn: RectF,
        val connPill: RectF,
        val joystick: PointF,
        val joystickR: Float,
        val action: PointF,
        val actionR: Float,
        val chatBtn: RectF,
        val gmBtn: RectF
    )

    private fun hudLayout(): HudLayout {
        val u = u()
        val w = width.toFloat()
        val h = height.toFloat()
        val profile = RectF(safeL + 14f * u, safeT + 12f * u, safeL + 344f * u, safeT + 96f * u)
        val right = w - safeR - 14f * u
        val storage = RectF(right - 132f * u, safeT + 12f * u, right, safeT + 58f * u)
        val basket = RectF(right - 274f * u, safeT + 12f * u, right - 142f * u, safeT + 58f * u)
        val pill = RectF(right - 200f * u, safeT + 66f * u, right, safeT + 96f * u)
        val chat = RectF(right - 406f * u, safeT + 12f * u, right - 284f * u, safeT + 58f * u)
        val gm = RectF(right - 538f * u, safeT + 12f * u, right - 416f * u, safeT + 58f * u)
        val joy = PointF(safeL + 128f * u, h - safeB - 124f * u)
        val action = PointF(w - safeR - 128f * u, h - safeB - 124f * u)
        return HudLayout(profile, basket, storage, pill, joy, 84f * u, action, 76f * u, chat, gm)
    }

    private fun panelRect(): RectF {
        val u = u()
        val w = width.toFloat()
        val h = height.toFloat()
        val pw = min(660f * u, w - safeL - safeR - 60f * u)
        val ph = min(470f * u, h - safeT - safeB - 56f * u)
        val left = (w - pw) / 2f
        val top = (h - ph) / 2f
        return RectF(left, top, left + pw, top + ph)
    }

    private fun sellBtnRect(p: RectF): RectF {
        val u = u()
        return RectF(p.right - 262f * u, p.bottom - 58f * u, p.right - 20f * u, p.bottom - 14f * u)
    }

    private fun closeBtnRect(p: RectF): RectF {
        val u = u()
        return RectF(p.left + 20f * u, p.bottom - 58f * u, p.left + 140f * u, p.bottom - 14f * u)
    }

    private fun logoutBtnRect(p: RectF): RectF {
        val u = u()
        return RectF(p.right - 140f * u, p.bottom - 58f * u, p.right - 20f * u, p.bottom - 14f * u)
    }

    // ------------------------------------------------------------ game loop

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        if (previewFrozen || lastFrameMs == 0L) {
            lastFrameMs = now
        }
        val dt = if (previewFrozen) 0f else ((now - lastFrameMs).coerceIn(0L, 60L) / 1000f)
        lastFrameMs = now
        if (dt > 0f) time += dt

        val state = session.state
        // Movement.
        if (panel == Panel.NONE && (joyVecX != 0f || joyVecY != 0f)) {
            val speed = 235f
            val len = hypot(joyVecX, joyVecY)
            val nx = joyVecX / len
            val ny = joyVecY / len
            val moved = World.moved(px, py, nx * speed * dt, ny * speed * dt)
            pMoving = abs(moved.first - px) > 0.01f || abs(moved.second - py) > 0.01f
            px = moved.first
            py = moved.second
            if (nx < -0.2f) pDir = -1 else if (nx > 0.2f) pDir = 1
        } else {
            pMoving = false
        }

        // Fishing state machine.
        engine.update(dt, state.level)
        if (engine.phase == Phase.CAUGHT && !catchRequested) {
            catchRequested = true
            session.finishCatch()
        }
        if (engine.phase == Phase.ESCAPED && !escapeHandled) {
            escapeHandled = true
            escapeResetAt = time + 1.0f
            engine.failReason?.let { toast(it) }
        }
        if (engine.phase == Phase.ESCAPED && escapeHandled && time >= escapeResetAt) {
            engine.reset()
            escapeHandled = false
        }
        if (engine.phase == Phase.IDLE) escapeHandled = false

        val act = when (engine.phase) {
            Phase.CASTING, Phase.WAITING -> 1
            Phase.BITE -> 2
            Phase.REELING -> 3
            else -> 0
        }

        // Send our state to the room at ~9 Hz when something changed.
        if (session.online && now - lastMoveSent > 110 && (px != lastSentX || py != lastSentY || act != lastSentAct)) {
            lastMoveSent = now
            lastSentX = px
            lastSentY = py
            lastSentAct = act
            session.sendMove(px, py, pDir, act)
        }

        renderer.configure(width, height)
        renderer.follow(px + (if (pDir > 0) 40f else -40f) * 0.3f)

        localActor.x = px
        localActor.y = py
        localActor.dir = pDir
        localActor.act = act
        localActor.moving = pMoving
        localActor.isLocal = true
        localActor.name = state.username.ifBlank { localActor.name }
        localActor.gm = state.isGm

        val remoteActors = ArrayList<Actor>(session.others.size)
        for (rp in session.others) {
            if (rp.name.equals(state.username, ignoreCase = true)) continue
            var pos = remotePos[rp.name]
            if (pos == null) {
                pos = floatArrayOf(rp.x, rp.y)
                remotePos[rp.name] = pos
            }
            val k = if (dt > 0f) (1f - kotlin.math.exp(-12f * dt)) else 1f
            val dx = rp.x - pos[0]
            val dy = rp.y - pos[1]
            pos[0] += dx * k
            pos[1] += dy * k
            val moving = hypot(dx, dy) > 1.5f
            remoteActors.add(Actor(rp.name, pos[0], pos[1], rp.dir, rp.act, moving, false, rp.gm))
            remoteScreenPos[rp.name] = floatArrayOf(renderer.toScreenX(pos[0]), renderer.toScreenY(pos[1]))
        }

        bobber.visible = engine.phase == Phase.WAITING || engine.phase == Phase.BITE || engine.phase == Phase.REELING || engine.phase == Phase.CAUGHT
        bobber.biting = engine.phase == Phase.BITE || engine.phase == Phase.REELING
        bobber.reeling = engine.phase == Phase.REELING

        chatLines.removeAll { time >= it.until }
        renderer.draw(canvas, time, localActor, remoteActors, bobber)
        drawHud(canvas, state)

        if (live && isAttachedToWindow) postInvalidateOnAnimation()
    }

    // ------------------------------------------------------------ HUD

    private fun drawHud(canvas: Canvas, state: PlayerState) {
        val u = u()
        val w = width.toFloat()
        val h = height.toFloat()
        val hud = hudLayout()

        // ---- profile card (top-left, anchored)
        drawCard(canvas, hud.profile, 18f * u, Color.argb(214, 12, 40, 52))
        val p = hud.profile
        fill.color = Color.parseColor("#F2B134")
        canvas.drawCircle(p.left + 38f * u, p.top + 42f * u, 25f * u, fill)
        stroke.color = Color.parseColor("#FFF3C4")
        stroke.strokeWidth = 2.5f * u
        canvas.drawCircle(p.left + 38f * u, p.top + 42f * u, 25f * u, stroke)
        text.color = Color.parseColor("#4A2E00")
        text.textAlign = Paint.Align.CENTER
        text.textSize = 20f * u
        canvas.drawText(state.level.toString(), p.left + 38f * u, p.top + 49f * u, text)

        text.textAlign = Paint.Align.LEFT
        val name = state.username.ifBlank { "Pemancing" }
        text.color = Color.WHITE
        text.textSize = 17f * u
        var nameX = p.left + 72f * u
        if (state.isGm) {
            drawGmBadge(canvas, nameX, p.top + 12f * u, u)
            nameX += 38f * u
        }
        canvas.drawText(ellipsize(name, text, p.right - 150f * u - nameX), nameX, p.top + 26f * u, text)
        textRegular.color = Color.parseColor("#A9D8EA")
        textRegular.textSize = 12.5f * u
        canvas.drawText(Progression.titleFor(state.level), p.left + 72f * u, p.top + 44f * u, textRegular)

        text.textAlign = Paint.Align.RIGHT
        text.color = Color.parseColor("#FFD86B")
        text.textSize = 15.5f * u
        canvas.drawText(Progression.formatRupiah(state.money), p.right - 14f * u, p.top + 28f * u, text)

        // XP bar.
        val barLeft = p.left + 72f * u
        val barRight = p.right - 14f * u
        val barTop = p.top + 60f * u
        val barH = 8f * u
        rect.set(barLeft, barTop, barRight, barTop + barH)
        fill.color = Color.argb(90, 255, 255, 255)
        canvas.drawRoundRect(rect, barH / 2f, barH / 2f, fill)
        val need = Progression.xpForNext(state.level).coerceAtLeast(1)
        val ratio = (state.xp.toFloat() / need).coerceIn(0f, 1f)
        rect.set(barLeft, barTop, barLeft + (barRight - barLeft) * ratio, barTop + barH)
        fill.color = Color.parseColor("#59D08B")
        canvas.drawRoundRect(rect, barH / 2f, barH / 2f, fill)
        text.textAlign = Paint.Align.RIGHT
        textRegular.color = Color.parseColor("#CFEAF5")
        textRegular.textSize = 10.5f * u
        canvas.drawText("${state.xp}/$need XP", barRight, barTop - 4f * u, textRegular)

        // ---- top-right buttons
        drawButton(canvas, hud.basketBtn, "Keranjang (${state.basket.size})", 14.5f * u, Color.argb(214, 22, 72, 94), Color.WHITE)
        drawButton(canvas, hud.storageBtn, "Gudang", 14.5f * u, Color.argb(214, 22, 72, 94), Color.WHITE)
        drawButton(canvas, hud.chatBtn, "Chat", 14.5f * u, Color.argb(214, 22, 72, 94), Color.WHITE)
        if (state.isGm) drawButton(canvas, hud.gmBtn, "GM", 14.5f * u, Color.parseColor("#9A6B16"), Color.parseColor("#FFF3C4"))

        // ---- connection pill
        val online = session.online
        rect.set(hud.connPill.left, hud.connPill.top, hud.connPill.right, hud.connPill.bottom)
        fill.color = Color.argb(190, 10, 30, 40)
        canvas.drawRoundRect(rect, 15f * u, 15f * u, fill)
        fill.color = if (online) Color.parseColor("#4BD37B") else Color.parseColor("#F2A65A")
        canvas.drawCircle(hud.connPill.left + 16f * u, hud.connPill.centerY(), 5.5f * u, fill)
        text.textAlign = Paint.Align.LEFT
        text.textSize = 12.5f * u
        text.color = Color.parseColor("#DCEFF7")
        val connLabel = if (online) "Online • ${maxOf(session.onlineCount, session.others.size + 1)} pemain" else "Offline • server belum nyambung"
        canvas.drawText(ellipsize(connLabel, text, hud.connPill.width() - 34f * u), hud.connPill.left + 28f * u, hud.connPill.centerY() + 4.5f * u, text)

        // ---- panel
        if (panel != Panel.NONE) {
            drawPanel(canvas, state)
        } else {
            drawJoystick(canvas, hud, u)
            drawActionButton(canvas, hud, u, state)
            drawChat(canvas, u, h)
            val pt = profileTarget
            if (pt != null) {
                if (time < profileUntil) drawProfileCard(canvas, pt, u, w, h)
                else profileTarget = null
            }
        }

        // ---- popup catch
        val fish = popupFish
        if (fish != null && time < popupUntil) {
            drawCatchPopup(canvas, fish, state, u, w, h)
        } else if (fish != null && time >= popupUntil) {
            popupFish = null
            popupLevelUps = 0
        }

        // ---- toast
        val msg = toastText
        if (msg != null && time < toastUntil && panel == Panel.NONE) {
            text.textSize = 15f * u
            text.textAlign = Paint.Align.LEFT
            val maxW = w - safeL - safeR - 460f * u
            val shown = ellipsize(msg, text, maxW)
            val tw = text.measureText(shown)
            val cy = safeT + 136f * u
            rect.set(w / 2f - tw / 2f - 18f * u, cy - 18f * u, w / 2f + tw / 2f + 18f * u, cy + 16f * u)
            fill.color = Color.argb(200, 12, 34, 44)
            canvas.drawRoundRect(rect, 17f * u, 17f * u, fill)
            text.color = Color.parseColor("#FFF4D6")
            canvas.drawText(shown, w / 2f - tw / 2f, cy + 5f * u, text)
        }
    }

    private fun drawGmBadge(canvas: Canvas, x: Float, y: Float, u: Float) {
        val prevAlign = text.textAlign
        val prevSize = text.textSize
        val prevColor = text.color
        rect.set(x, y, x + 32f * u, y + 17f * u)
        fill.color = Color.parseColor("#F2C14E")
        canvas.drawRoundRect(rect, 5f * u, 5f * u, fill)
        text.textAlign = Paint.Align.CENTER
        text.textSize = 10.5f * u
        text.color = Color.parseColor("#3A2200")
        canvas.drawText("GM", rect.centerX(), rect.centerY() + 3.7f * u, text)
        text.textAlign = prevAlign
        text.textSize = prevSize
        text.color = prevColor
    }

    private fun drawChat(canvas: Canvas, u: Float, h: Float) {
        if (chatLines.isEmpty()) return
        val shown = chatLines.takeLast(4)
        var y = h - safeB - 218f * u
        for (i in shown.indices.reversed()) {
            val line = shown[i]
            text.textAlign = Paint.Align.LEFT
            text.textSize = 12f * u
            val badgeW = if (line.isGm) 28f * u else 0f
            val prefix = if (line.isGm) "" else "${line.from}: "
            val body = if (line.isGm) ": ${line.text}" else line.text
            val maxW = min(420f * u, width - safeL - safeR - 320f * u)
            val full = ellipsize(prefix + line.text, text, maxW - badgeW)
            val namePart = if (line.isGm) ellipsize(line.from, text, 110f * u) else ""
            val msgPart = if (line.isGm) ": " + ellipsize(line.text, text, maxW - badgeW - text.measureText(namePart) - 8f * u) else ""
            val w = if (line.isGm) badgeW + text.measureText(namePart + msgPart) else text.measureText(full)
            rect.set(safeL + 10f * u, y - 15f * u, safeL + 10f * u + w + 18f * u, y + 6f * u)
            fill.color = Color.argb(150, 10, 30, 40)
            canvas.drawRoundRect(rect, 9f * u, 9f * u, fill)
            var x = safeL + 19f * u
            if (line.isGm) {
                drawGmBadge(canvas, x, y - 12f * u, u)
                x += badgeW + 4f * u
                text.color = Color.parseColor("#FFE9A8")
                canvas.drawText(namePart + msgPart, x, y, text)
            } else {
                text.color = Color.parseColor("#DCEFF7")
                canvas.drawText(full, x, y, text)
            }
            y -= 24f * u
        }
    }

    private fun drawProfileCard(canvas: Canvas, p: RemotePlayer, u: Float, w: Float, h: Float) {
        val cardW = 300f * u
        val cardH = 92f * u
        rect.set(w / 2f - cardW / 2f, h * 0.24f, w / 2f + cardW / 2f, h * 0.24f + cardH)
        fill.color = Color.argb(240, 13, 45, 58)
        canvas.drawRoundRect(rect, 16f * u, 16f * u, fill)
        stroke.color = Color.argb(120, 180, 230, 245)
        stroke.strokeWidth = 2f * u
        canvas.drawRoundRect(rect, 16f * u, 16f * u, stroke)
        text.textAlign = Paint.Align.LEFT
        text.textSize = 17f * u
        var x = rect.left + 18f * u
        if (p.gm) {
            drawGmBadge(canvas, x, rect.top + 16f * u, u)
            x += 38f * u
        }
        text.color = Color.WHITE
        canvas.drawText(ellipsize(p.name, text, rect.right - 18f * u - x), x, rect.top + 33f * u, text)
        textRegular.color = Color.parseColor("#A9D8EA")
        textRegular.textAlign = Paint.Align.LEFT
        textRegular.textSize = 12.5f * u
        canvas.drawText(if (p.act == 0) "Pemancing • lagi santai" else "Pemancing • lagi mancing", rect.left + 18f * u, rect.top + 64f * u, textRegular)
    }

    private fun drawCard(canvas: Canvas, r: RectF, radius: Float, color: Int) {
        fill.color = color
        canvas.drawRoundRect(r, radius, radius, fill)
        stroke.color = Color.argb(60, 255, 255, 255)
        stroke.strokeWidth = 1.5f
        canvas.drawRoundRect(r, radius, radius, stroke)
    }

    private fun drawButton(canvas: Canvas, r: RectF, label: String, size: Float, bg: Int, fg: Int) {
        fill.color = bg
        canvas.drawRoundRect(r, 14f * (size / 14.5f), 14f * (size / 14.5f), fill)
        stroke.color = Color.argb(70, 255, 255, 255)
        stroke.strokeWidth = 1.5f
        canvas.drawRoundRect(r, 14f * (size / 14.5f), 14f * (size / 14.5f), stroke)
        text.color = fg
        text.textAlign = Paint.Align.CENTER
        text.textSize = size
        canvas.drawText(label, r.centerX(), r.centerY() + size * 0.36f, text)
    }

    private fun drawJoystick(canvas: Canvas, hud: HudLayout, u: Float) {
        val c = hud.joystick
        val r = hud.joystickR
        fill.color = Color.argb(70, 10, 30, 40)
        canvas.drawCircle(c.x, c.y, r, fill)
        stroke.color = Color.argb(130, 255, 255, 255)
        stroke.strokeWidth = 3f * u
        canvas.drawCircle(c.x, c.y, r, stroke)
        stroke.color = Color.argb(60, 255, 255, 255)
        stroke.strokeWidth = 2f * u
        canvas.drawCircle(c.x, c.y, r * 0.45f, stroke)
        val kx = c.x + joyVecX * (r * 0.55f)
        val ky = c.y + joyVecY * (r * 0.55f) * 0.62f
        fill.color = Color.argb(225, 255, 255, 255)
        canvas.drawCircle(kx, ky, r * 0.42f, fill)
        fill.color = Color.argb(120, 47, 155, 214)
        canvas.drawCircle(kx, ky, r * 0.26f, fill)
        text.color = Color.argb(190, 255, 255, 255)
        text.textAlign = Paint.Align.CENTER
        text.textSize = 11f * u
        canvas.drawText("geser buat jalan", c.x, c.y + r + 20f * u, textRegular.apply { color = Color.argb(190, 255, 255, 255); textAlign = Paint.Align.CENTER; textSize = 11f * u })
    }

    private fun drawActionButton(canvas: Canvas, hud: HudLayout, u: Float, state: PlayerState) {
        val c = hud.action
        val r = hud.actionR
        val phase = engine.phase
        val canCast = World.canCastFrom(px, py)
        val label: String
        val bg: Int
        val enabled: Boolean
        when (phase) {
            Phase.CASTING -> { label = "Lempar..."; bg = Color.parseColor("#3E7C93"); enabled = false }
            Phase.WAITING -> { label = "Tunggu"; bg = Color.parseColor("#3E7C93"); enabled = false }
            Phase.BITE -> { label = "TARIK!"; bg = Color.parseColor("#F2A93B"); enabled = true }
            Phase.REELING -> { label = "REEL!"; bg = Color.parseColor("#E4572E"); enabled = true }
            Phase.CAUGHT -> { label = "Dapet!"; bg = Color.parseColor("#3FA36B"); enabled = false }
            Phase.ESCAPED -> { label = "Lempar"; bg = if (canCast) Color.parseColor("#3FA36B") else Color.parseColor("#55707A"); enabled = canCast }
            Phase.IDLE -> { label = "Lempar"; bg = if (canCast) Color.parseColor("#3FA36B") else Color.parseColor("#55707A"); enabled = canCast }
        }
        val pulse = if (phase == Phase.BITE) 1f + 0.06f * sin(time * 16f) else 1f
        fill.color = Color.argb(70, 10, 30, 40)
        canvas.drawCircle(c.x, c.y + 4f * u, r * 1.06f, fill)

        // Reel progress ring.
        if (phase == Phase.REELING) {
            stroke.color = Color.argb(120, 255, 255, 255)
            stroke.strokeWidth = 9f * u
            canvas.drawCircle(c.x, c.y, r + 9f * u, stroke)
            rect.set(c.x - r - 9f * u, c.y - r - 9f * u, c.x + r + 9f * u, c.y + r + 9f * u)
            stroke.color = Color.parseColor("#FFD86B")
            stroke.strokeWidth = 9f * u
            stroke.strokeCap = Paint.Cap.ROUND
            canvas.drawArc(rect, -90f, 360f * engine.reelProgress.coerceIn(0f, 1f), false, stroke)
            stroke.strokeCap = Paint.Cap.BUTT
        }
        if (phase == Phase.BITE) {
            stroke.color = Color.argb((150 * (0.5f + 0.5f * sin(time * 16f))).toInt().coerceIn(0, 255), 255, 226, 120)
            stroke.strokeWidth = 6f * u
            canvas.drawCircle(c.x, c.y, r + 10f * u, stroke)
        }

        fill.color = bg
        canvas.drawCircle(c.x, c.y, r * pulse, fill)
        stroke.color = Color.argb(200, 255, 255, 255)
        stroke.strokeWidth = 3f * u
        canvas.drawCircle(c.x, c.y, r * pulse, stroke)

        text.textAlign = Paint.Align.CENTER
        if (!enabled && (phase == Phase.IDLE || phase == Phase.ESCAPED)) {
            text.color = Color.WHITE
            text.textSize = 16f * u
            canvas.drawText(label, c.x, c.y - 4f * u, text)
            textRegular.color = Color.parseColor("#E6F3F8")
            textRegular.textAlign = Paint.Align.CENTER
            textRegular.textSize = 11f * u
            canvas.drawText("Deketin kolam", c.x, c.y + 16f * u, textRegular)
        } else {
            text.color = if (phase == Phase.BITE) Color.parseColor("#3A2200") else Color.WHITE
            text.textSize = if (phase == Phase.BITE || phase == Phase.REELING) 21f * u else 18f * u
            canvas.drawText(label, c.x, c.y + text.textSize * 0.36f, text)
        }
    }

    private fun drawCatchPopup(canvas: Canvas, fish: FishCatch, state: PlayerState, u: Float, w: Float, h: Float) {
        val left = w / 2f - 195f * u
        val top = h * 0.30f - 64f * u
        val r = RectF(left, top, left + 390f * u, top + 128f * u)
        fill.color = Color.argb(232, 14, 46, 58)
        canvas.drawRoundRect(r, 22f * u, 22f * u, fill)
        stroke.color = Color.parseColor("#FFD86B")
        stroke.strokeWidth = 2.5f * u
        canvas.drawRoundRect(r, 22f * u, 22f * u, stroke)

        val bmp: Bitmap? = art.bitmap(FishTable.assetFor(fish.species))
        if (bmp != null) {
            rect.set(r.left + 18f * u, r.top + 18f * u, r.left + 118f * u, r.bottom - 18f * u)
            val scale = min(rect.width() / bmp.width, rect.height() / bmp.height)
            val bw = bmp.width * scale
            val bh = bmp.height * scale
            rect2.set(rect.centerX() - bw / 2f, rect.centerY() - bh / 2f, rect.centerX() + bw / 2f, rect.centerY() + bh / 2f)
            canvas.drawBitmap(bmp, null, rect2, fill)
        }

        text.textAlign = Paint.Align.LEFT
        text.color = Color.parseColor("#8FE3B0")
        text.textSize = 14f * u
        canvas.drawText("DAPET IKAN!", r.left + 136f * u, r.top + 34f * u, text)
        text.color = Color.WHITE
        text.textSize = 22f * u
        canvas.drawText(ellipsize(fish.name, text, r.width() - 150f * u), r.left + 136f * u, r.top + 64f * u, text)
        text.color = Color.parseColor("#BFE3F0")
        textRegular.textAlign = Paint.Align.LEFT
        textRegular.textSize = 13.5f * u
        textRegular.color = Color.parseColor("#CFEAF5")
        canvas.drawText("${String.format(java.util.Locale.US, "%.2f", fish.weightKg)} kg  •  ${Progression.formatRupiah(fish.value)}  •  +${fish.xp} XP", r.left + 136f * u, r.top + 88f * u, textRegular)
        val rarityColor = when (fish.rarity) {
            "Legendaris" -> Color.parseColor("#FFB347")
            "Langka" -> Color.parseColor("#7FD4FF")
            else -> Color.parseColor("#A8D8A0")
        }
        text.color = rarityColor
        text.textSize = 13f * u
        canvas.drawText(fish.rarity.uppercase(), r.left + 136f * u, r.top + 110f * u, text)

        if (popupLevelUps > 0) {
            rect.set(w / 2f - 190f * u, r.bottom + 10f * u, w / 2f + 190f * u, r.bottom + 50f * u)
            fill.color = Color.argb(228, 242, 177, 52)
            canvas.drawRoundRect(rect, 20f * u, 20f * u, fill)
            text.color = Color.parseColor("#4A2E00")
            text.textAlign = Paint.Align.CENTER
            text.textSize = 17f * u
            canvas.drawText("NAIK LEVEL! Sekarang Lv ${state.level} — ${Progression.titleFor(state.level)}", w / 2f, r.bottom + 36f * u, text)
        }
    }

    private fun drawPanel(canvas: Canvas, state: PlayerState) {
        val u = u()
        fill.color = Color.argb(150, 5, 20, 26)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)

        val p = panelRect()
        drawCard(canvas, p, 22f * u, Color.argb(244, 13, 45, 58))
        stroke.color = Color.argb(90, 180, 230, 245)
        stroke.strokeWidth = 2f * u
        canvas.drawRoundRect(p, 22f * u, 22f * u, stroke)

        val title = when (panel) {
            Panel.BASKET -> "Keranjang Ikan (${state.basket.size}/${Progression.basketCapacity(state.level)})"
            Panel.STORAGE -> "Gudang"
            else -> "Menu GM"
        }
        text.textAlign = Paint.Align.LEFT
        text.color = Color.parseColor("#FFE9A8")
        text.textSize = 21f * u
        canvas.drawText(title, p.left + 24f * u, p.top + 38f * u, text)

        val rowTop0 = p.top + 60f * u
        val rowH = 56f * u
        val maxRows = (((p.bottom - 72f * u) - rowTop0) / rowH).toInt().coerceAtLeast(1)
        val listEnd = p.bottom - 72f * u

        if (panel == Panel.BASKET) {
            if (state.basket.isEmpty()) {
                textRegular.color = Color.parseColor("#CFEAF5")
                textRegular.textAlign = Paint.Align.CENTER
                textRegular.textSize = 17f * u
                canvas.drawText("Keranjang masih kosong, bro. Ayo lempar pancing dulu!", p.centerX(), p.top + 130f * u, textRegular)
            } else {
                var y = rowTop0
                for (i in 0 until min(maxRows, state.basket.size)) {
                    val fish = state.basket[i]
                    val row = RectF(p.left + 16f * u, y + 3f * u, p.right - 16f * u, y + rowH - 3f * u)
                    fill.color = Color.argb(60, 255, 255, 255)
                    canvas.drawRoundRect(row, 12f * u, 12f * u, fill)
                    val bmp = art.bitmap(FishTable.assetFor(fish.species))
                    if (bmp != null) {
                        rect.set(row.left + 8f * u, y + 8f * u, row.left + 60f * u, y + rowH - 8f * u)
                        val sc = min(rect.width() / bmp.width, rect.height() / bmp.height)
                        val bw = bmp.width * sc
                        val bh = bmp.height * sc
                        rect2.set(rect.centerX() - bw / 2f, rect.centerY() - bh / 2f, rect.centerX() + bw / 2f, rect.centerY() + bh / 2f)
                        canvas.drawBitmap(bmp, null, rect2, fill)
                    }
                    text.textAlign = Paint.Align.LEFT
                    text.color = Color.WHITE
                    text.textSize = 16f * u
                    canvas.drawText(ellipsize(fish.name, text, p.width() - 240f * u), row.left + 70f * u, row.top + 23f * u, text)
                    textRegular.textAlign = Paint.Align.LEFT
                    textRegular.color = Color.parseColor("#A9D8EA")
                    textRegular.textSize = 12.5f * u
                    canvas.drawText("${String.format(java.util.Locale.US, "%.2f", fish.weightKg)} kg • ${fish.rarity}", row.left + 70f * u, row.top + 41f * u, textRegular)
                    text.textAlign = Paint.Align.RIGHT
                    text.color = Color.parseColor("#FFD86B")
                    text.textSize = 16f * u
                    canvas.drawText(Progression.formatRupiah(fish.value), row.right - 14f * u, row.top + 32f * u, text)
                    y += rowH
                }
                val hidden = state.basket.size - min(maxRows, state.basket.size)
                if (hidden > 0) {
                    textRegular.color = Color.parseColor("#A9D8EA")
                    textRegular.textAlign = Paint.Align.LEFT
                    textRegular.textSize = 13f * u
                    canvas.drawText("+$hidden ikan lain ikut dijual semua.", p.left + 28f * u, listEnd - 8f * u, textRegular)
                }
            }
            val sell = sellBtnRect(p)
            val canSell = state.basket.isNotEmpty()
            text.color = Color.WHITE
            text.textAlign = Paint.Align.LEFT
            text.textSize = 13.5f * u
            canvas.drawText("Total: ${Progression.formatRupiah(state.basketValue())}", p.left + 152f * u, sell.centerY() + 5f * u, text)
            drawButton(canvas, sell, "Jual Semua", 15f * u, if (canSell) Color.parseColor("#3FA36B") else Color.parseColor("#4C6570"), Color.WHITE)
            drawButton(canvas, closeBtnRect(p), "Tutup", 15f * u, Color.argb(200, 60, 90, 102), Color.WHITE)
        } else if (panel == Panel.GM) {
            drawGmPanel(canvas, state, p)
        } else {
            val entries = state.items.entries.toList()
            if (entries.isEmpty()) {
                textRegular.color = Color.parseColor("#CFEAF5")
                textRegular.textAlign = Paint.Align.CENTER
                textRegular.textSize = 17f * u
                canvas.drawText("Gudang kamu masih kosong.", p.centerX(), p.top + 130f * u, textRegular)
            } else {
                var y = rowTop0
                for (i in 0 until min(maxRows, entries.size)) {
                    val (name, count) = entries[i]
                    val row = RectF(p.left + 16f * u, y + 3f * u, p.right - 16f * u, y + rowH - 3f * u)
                    fill.color = Color.argb(60, 255, 255, 255)
                    canvas.drawRoundRect(row, 12f * u, 12f * u, fill)
                    fill.color = Color.parseColor("#F2B134")
                    canvas.drawCircle(row.left + 30f * u, row.centerY(), 8f * u, fill)
                    text.textAlign = Paint.Align.LEFT
                    text.color = Color.WHITE
                    text.textSize = 16f * u
                    canvas.drawText(ellipsize(name, text, p.width() - 220f * u), row.left + 54f * u, row.centerY() + 5.5f, text)
                    text.textAlign = Paint.Align.RIGHT
                    text.color = Color.parseColor("#FFD86B")
                    canvas.drawText("x$count", row.right - 16f * u, row.centerY() + 5.5f, text)
                    y += rowH
                }
                val hidden = entries.size - min(maxRows, entries.size)
                if (hidden > 0) {
                    textRegular.color = Color.parseColor("#A9D8EA")
                    textRegular.textAlign = Paint.Align.LEFT
                    textRegular.textSize = 13f * u
                    canvas.drawText("+$hidden barang lain di gudang.", p.left + 28f * u, listEnd - 8f * u, textRegular)
                }
            }
            drawButton(canvas, closeBtnRect(p), "Tutup", 15f * u, Color.argb(200, 60, 90, 102), Color.WHITE)
            val logout = logoutBtnRect(p)
            drawButton(canvas, logout, "Keluar", 15f * u, Color.argb(200, 150, 70, 60), Color.WHITE)
            textRegular.color = Color.parseColor("#A9D8EA")
            textRegular.textAlign = Paint.Align.RIGHT
            textRegular.textSize = 12.5f * u
            canvas.drawText("Ikan hasil tangkapan disimpan di Keranjang.", logout.left - 16f * u, p.bottom - 30f * u, textRegular)
        }
    }

    private class GmRowLayout(
        val row: RectF,
        val kick: RectF?,
        val mute: RectF?,
        val unmute: RectF?,
        val ban: RectF?,
        val unban: RectF?
    )

    private fun gmRows(p: RectF): List<Pair<GmPlayer, GmRowLayout>> {
        val u = u()
        val rowTop0 = p.top + 60f * u
        val rowH = 56f * u
        val maxRows = (((p.bottom - 96f * u) - rowTop0) / rowH).toInt().coerceAtLeast(1)
        val btnH = 32f * u
        val out = ArrayList<Pair<GmPlayer, GmRowLayout>>()
        for (i in 0 until min(maxRows, gmPlayers.size)) {
            val e = gmPlayers[i]
            val y = rowTop0 + i * rowH
            val row = RectF(p.left + 16f * u, y + 3f * u, p.right - 16f * u, y + rowH - 3f * u)
            val top = row.centerY() - btnH / 2f
            var kick: RectF? = null
            var mute: RectF? = null
            var unmute: RectF? = null
            var ban: RectF? = null
            var unban: RectF? = null
            var r = row.right - 8f * u
            if (e.banned) {
                unban = RectF(r - 104f * u, top, r, top + btnH)
            } else {
                ban = RectF(r - 58f * u, top, r, top + btnH)
                r -= 64f * u
                if (e.mutedMinutes > 0) {
                    unmute = RectF(r - 104f * u, top, r, top + btnH)
                    r -= 110f * u
                } else {
                    mute = RectF(r - 104f * u, top, r, top + btnH)
                    r -= 110f * u
                }
                if (e.online) {
                    kick = RectF(r - 58f * u, top, r, top + btnH)
                }
            }
            out.add(e to GmRowLayout(row, kick, mute, unmute, ban, unban))
        }
        return out
    }

    private fun drawGmPanel(canvas: Canvas, state: PlayerState, p: RectF) {
        val u = u()
        val listEnd = p.bottom - 72f * u
        if (gmPlayers.isEmpty()) {
            textRegular.color = Color.parseColor("#CFEAF5")
            textRegular.textAlign = Paint.Align.CENTER
            textRegular.textSize = 16f * u
            canvas.drawText("Belum ada pemain online.", p.centerX(), p.top + 130f * u, textRegular)
        } else {
            for ((e, l) in gmRows(p)) {
                fill.color = Color.argb(60, 255, 255, 255)
                canvas.drawRoundRect(l.row, 12f * u, 12f * u, fill)
                text.textAlign = Paint.Align.LEFT
                text.color = Color.WHITE
                text.textSize = 15f * u
                val status = when {
                    e.banned -> "diblokir"
                    e.mutedMinutes > 0 -> "bisu ${e.mutedMinutes}m"
                    e.online -> "online"
                    else -> "offline"
                }
                val statusW = 88f * u
                canvas.drawText(ellipsize(e.name, text, l.row.width() - statusW - 180f * u), l.row.left + 12f * u, l.row.top + 20f * u, text)
                textRegular.textAlign = Paint.Align.LEFT
                textRegular.textSize = 11.5f * u
                textRegular.color = if (e.banned) Color.parseColor("#FF9E8E") else if (e.mutedMinutes > 0) Color.parseColor("#FFD08A") else Color.parseColor("#A9D8EA")
                canvas.drawText(status, l.row.left + 12f * u, l.row.top + 38f * u, textRegular)
                l.kick?.let { drawButton(canvas, it, "Kick", 11f * u, Color.parseColor("#2F7FA8"), Color.WHITE) }
                l.mute?.let { drawButton(canvas, it, "Bisukan", 11f * u, Color.parseColor("#C98A1E"), Color.WHITE) }
                l.unmute?.let { drawButton(canvas, it, "Lepas Bisu", 11f * u, Color.parseColor("#3FA36B"), Color.WHITE) }
                l.ban?.let { drawButton(canvas, it, "Ban", 11f * u, Color.parseColor("#C7483C"), Color.WHITE) }
                l.unban?.let { drawButton(canvas, it, "Lepas Ban", 11f * u, Color.parseColor("#3FA36B"), Color.WHITE) }
            }
            val maxRows = (((p.bottom - 96f * u) - (p.top + 60f * u)) / (56f * u)).toInt().coerceAtLeast(1)
            val hidden = gmPlayers.size - min(maxRows, gmPlayers.size)
            if (hidden > 0) {
                textRegular.color = Color.parseColor("#A9D8EA")
                textRegular.textAlign = Paint.Align.LEFT
                textRegular.textSize = 12.5f * u
                canvas.drawText("+$hidden pemain lain.", p.left + 24f * u, listEnd - 4f * u, textRegular)
            }
        }
        drawButton(canvas, closeBtnRect(p), "Tutup", 15f * u, Color.argb(200, 60, 90, 102), Color.WHITE)
    }

    private fun ellipsize(value: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 0f || paint.measureText(value) <= maxWidth) return value
        var end = value.length
        while (end > 1 && paint.measureText(value.substring(0, end) + "…") > maxWidth) end--
        return value.substring(0, end) + "…"
    }

    // ------------------------------------------------------------ touch

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val u = u()
        val hud = hudLayout()
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val x = event.x
                val y = event.y
                if (panel != Panel.NONE) {
                    val p = panelRect()
                    if (panel == Panel.BASKET && sellBtnRect(p).contains(x, y)) {
                        session.sellBasket()
                        return true
                    }
                    if (panel == Panel.STORAGE && logoutBtnRect(p).contains(x, y)) {
                        onLogoutRequested?.invoke()
                        return true
                    }
                    if (panel == Panel.GM) {
                        val hit = gmRows(p).firstOrNull { (_, l) ->
                            l.kick?.contains(x, y) == true || l.mute?.contains(x, y) == true || l.unmute?.contains(x, y) == true ||
                                l.ban?.contains(x, y) == true || l.unban?.contains(x, y) == true
                        }
                        if (hit != null) {
                            val (e, l) = hit
                            when {
                                l.kick?.contains(x, y) == true -> session.sendGmAction("kick", e.name)
                                l.mute?.contains(x, y) == true -> session.sendGmAction("mute", e.name, 5)
                                l.unmute?.contains(x, y) == true -> session.sendGmAction("unmute", e.name)
                                l.ban?.contains(x, y) == true -> session.sendGmAction("ban", e.name)
                                l.unban?.contains(x, y) == true -> session.sendGmAction("unban", e.name)
                            }
                            invalidate()
                            return true
                        }
                    }
                    if (closeBtnRect(p).contains(x, y) || !p.contains(x, y)) {
                        panel = Panel.NONE
                        invalidate()
                        return true
                    }
                    return true
                }
                if (hud.basketBtn.contains(x, y)) {
                    panel = Panel.BASKET
                    invalidate()
                    return true
                }
                if (hud.storageBtn.contains(x, y)) {
                    panel = Panel.STORAGE
                    invalidate()
                    return true
                }
                if (hud.chatBtn.contains(x, y)) {
                    showChatDialog()
                    return true
                }
                if (session.state.isGm && hud.gmBtn.contains(x, y)) {
                    panel = Panel.GM
                    session.requestGmList()
                    invalidate()
                    return true
                }
                if (hypot(x - hud.action.x, y - hud.action.y) <= hud.actionR + 18f * u) {
                    onActionPressed()
                    return true
                }
                if (x < width * 0.5f) {
                    joyPointer = event.getPointerId(0)
                    updateJoystick(x, y, hud)
                    return true
                }
                var best: RemotePlayer? = null
                var bestD = 76f * u
                for (rp in session.others) {
                    val sp = remoteScreenPos[rp.name] ?: continue
                    val d = hypot(x - sp[0], y - (sp[1] - 60f * u))
                    if (d < bestD) {
                        bestD = d
                        best = rp
                    }
                }
                if (best != null) {
                    profileTarget = best
                    profileUntil = time + 5f
                    invalidate()
                    return true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (joyPointer >= 0) {
                    val idx = event.findPointerIndex(joyPointer)
                    if (idx >= 0) updateJoystick(event.getX(idx), event.getY(idx), hud)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (joyPointer >= 0 && event.getPointerId(0) == joyPointer) {
                    joyPointer = -1
                    joyVecX = 0f
                    joyVecY = 0f
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) == joyPointer) {
                    joyPointer = -1
                    joyVecX = 0f
                    joyVecY = 0f
                }
            }
        }
        return true
    }

    private fun updateJoystick(x: Float, y: Float, hud: HudLayout) {
        val r = hud.joystickR
        var dx = (x - hud.joystick.x) / r
        var dy = (y - hud.joystick.y) / r
        val len = hypot(dx, dy)
        if (len > 1f) {
            dx /= len
            dy /= len
        }
        joyVecX = dx
        joyVecY = dy
    }

    private fun onActionPressed() {
        val phase = engine.phase
        when (phase) {
            Phase.BITE, Phase.REELING -> {
                engine.action()
            }
            Phase.IDLE, Phase.ESCAPED, Phase.CAUGHT -> {
                if (phase == Phase.CAUGHT) return
                if (!World.canCastFrom(px, py)) {
                    toast("Deketin dulu ke kolam atau ke dermaga, bro.")
                    return
                }
                if (engine.cast(session.state.level)) {
                    session.sendCast()
                    if (session.online) {
                        // Server only stores presence; fish rolls happen on catch.
                    }
                }
            }
            else -> Unit
        }
        invalidate()
    }

    private fun showChatDialog() {
        val input = EditText(context).apply {
            hint = "Tulis pesan..."
            inputType = InputType.TYPE_CLASS_TEXT
            isSingleLine = true
        }
        AlertDialog.Builder(context)
            .setTitle("Chat Kolam")
            .setView(input)
            .setPositiveButton("Kirim") { _, _ ->
                val text = input.text.toString().trim()
                if (text.isNotEmpty()) session.sendChat(text.take(200))
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    /** Back button: closes an open panel. Returns true when handled. */
    fun handleBack(): Boolean {
        if (panel != Panel.NONE) {
            panel = Panel.NONE
            invalidate()
            return true
        }
        return false
    }

    // ------------------------------------------------------------ test hooks

    fun setPanelForPreview(openBasket: Boolean) {
        panel = if (openBasket) Panel.BASKET else Panel.STORAGE
        invalidate()
    }

    fun setGmPanelForPreview() {
        panel = Panel.GM
        gmPlayers = listOf(
            GmPlayer("BudiMancing", true, 0, false),
            GmPlayer("Sari_Ngelem", true, 5, false),
            GmPlayer("JuraganLele", false, 0, true)
        )
        invalidate()
    }

    fun addChatForPreview(from: String, isGm: Boolean, text: String) {
        chatLines.add(ChatLine(from, isGm, text, time + 100f))
        invalidate()
    }

    fun freezeTimeForPreview() {
        previewFrozen = true
    }

    fun setPlayerPositionForPreview(x: Float, y: Float, dir: Int = 1) {
        px = x
        py = y
        pDir = dir
    }

    fun setToastForPreview(msg: String) {
        toastText = msg
        toastUntil = time + 100f
    }

    fun hudLayoutForTest(): HudLayout = hudLayout()
    fun panelBoundsForTest(): RectF = panelRect()
    fun sellBoundsForTest(): RectF = sellBtnRect(panelRect())
    fun closeBoundsForTest(): RectF = closeBtnRect(panelRect())
    fun logoutBoundsForTest(): RectF = logoutBtnRect(panelRect())

    fun seedPreviewPlayer(username: String = "BudiMancing", level: Int = 4, xp: Int = 35, money: Int = 1250, gm: Boolean = false) {
        val state = PlayerState(username = username, level = level, xp = xp, money = money, isGm = gm)
        state.basket.addAll(
            listOf(
                FishCatch("guppy", "Guppy Kecil", 0.18, 18, 8, "Umum"),
                FishCatch("badut", "Ikan Badut", 1.05, 112, 40, "Langka"),
                FishCatch("tompel", "Ikan Tompel", 0.72, 34, 14, "Umum"),
                FishCatch("merah", "Ikan Merah", 0.91, 55, 20, "Umum")
            )
        )
        state.items["Umpan Cacing"] = 20
        state.items["Joran Bambu"] = 1
        state.items["Keranjang Rotan"] = 1
        val remote = listOf(
            RemotePlayer("Sari_Ngelem", 760f, 880f, 1, 1),
            RemotePlayer("JuraganLele", 930f, 990f, -1, 0),
            RemotePlayer("Andi_Mancing", 620f, 1010f, 1, 2),
            RemotePlayer("Ko_Tetsoe", 700f, 950f, 1, 1, true)
        )
        session.seedForPreview(state, remote, onlineFlag = true)
        localActor.name = username
        localActor.gm = gm
    }
}
