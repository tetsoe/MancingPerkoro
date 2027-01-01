package com.mancingperkoro.game.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.mancingperkoro.game.world.World
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** A character or prop placed in the world, drawn sorted by its ground Y. */
class Actor(
    var name: String,
    var x: Float,
    var y: Float,
    var dir: Int = 0,
    var act: Int = 0,
    var moving: Boolean = false,
    var isLocal: Boolean = false,
    var gm: Boolean = false
)

data class BobberState(
    var visible: Boolean = false,
    var biting: Boolean = false,
    var reeling: Boolean = false,
    var bitePulse: Float = 0f
)

/**
 * Draws the Perkoro pond in an angled 2.5D view.
 *
 * World coordinates are plain top-down floats. Y is squashed by [Y_SQUASH] on screen and
 * all props and characters are painted back-to-front, so the pond reads like a warm
 * village fishing spot. Everything is vector except the CC0 fish, tree and bush
 * bitmaps from assets/art.
 */
class WorldRenderer(private val art: Art) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rect = RectF()
    private val path = Path()

    var viewW = 0f
    private set
    var viewH = 0f
    private set
    var scale = 1f
        private set
    private var camX = World.WIDTH / 2f
    private var camY = 700f
    private var anchorY = 0.54f

    private val props: List<Prop> = listOf(
        Prop(140f, 335f, "tree_01.png", 250f, false),
        Prop(390f, 305f, "tree_02.png", 210f, true),
        Prop(610f, 285f, "tree_01.png", 190f, false),
        Prop(1090f, 288f, "tree_02.png", 200f, false),
        Prop(1330f, 305f, "tree_01.png", 235f, true),
        Prop(1570f, 345f, "tree_02.png", 250f, false),
        Prop(150f, 560f, "tree_01.png", 270f, false),
        Prop(1555f, 585f, "tree_02.png", 270f, true),
        Prop(185f, 930f, "tree_02.png", 240f, true),
        Prop(1525f, 950f, "tree_01.png", 250f, false),
        Prop(310f, 420f, "bush_01.png", 120f, false),
        Prop(1455f, 435f, "bush_01.png", 120f, true),
        Prop(545f, 315f, "bush_01.png", 100f, false),
        Prop(1175f, 325f, "bush_01.png", 100f, true),
        Prop(1585f, 760f, "bush_01.png", 115f, false),
        Prop(120f, 760f, "bush_01.png", 115f, true),
        Prop(1085f, 1020f, "sign", 150f, false)
    )

    private val lilyPads = listOf(
        floatArrayOf(630f, 650f, 34f),
        floatArrayOf(1045f, 610f, 28f),
        floatArrayOf(735f, 385f, 26f),
        floatArrayOf(985f, 705f, 30f),
        floatArrayOf(520f, 565f, 24f),
        floatArrayOf(1185f, 560f, 24f)
    )

    private val drawList = ArrayList<Entry>()

    private class Prop(val x: Float, val y: Float, val asset: String, val width: Float, val flip: Boolean)
    private class Entry(val y: Float, val actor: Actor?, val prop: Prop?)

    fun configure(w: Int, h: Int) {
        viewW = w.toFloat()
        viewH = h.toFloat()
        scale = (h / 720f) * 0.98f
        anchorY = 0.54f
        camY = 700f
    }

    fun follow(x: Float) {
        val visibleW = viewW / scale
        camX = if (visibleW >= World.WIDTH) World.WIDTH / 2f
        else x.coerceIn(visibleW / 2f, World.WIDTH - visibleW / 2f)
    }

    fun toScreenX(wx: Float): Float = (wx - camX) * scale + viewW / 2f
    fun toScreenY(wy: Float): Float = (wy - camY) * scale * Y_SQUASH + viewH * anchorY

    fun draw(canvas: Canvas, time: Float, local: Actor, others: List<Actor>, bobber: BobberState) {
        drawGrass(canvas)
        drawFarBank(canvas)
        drawPond(canvas, time)
        drawDock(canvas)
        drawShoreDetails(canvas)

        drawList.clear()
        for (p in props) drawList.add(Entry(p.y, null, p))
        for (a in others) drawList.add(Entry(a.y, a, null))
        drawList.add(Entry(local.y, local, null))
        drawList.sortBy { it.y }

        for (e in drawList) {
            if (e.prop != null) drawProp(canvas, e.prop)
            else if (e.actor != null) drawCharacter(canvas, e.actor, time)
        }

        drawBobber(canvas, time, bobber)
        drawForeground(canvas, time)
    }

    // ---------------------------------------------------------------- terrain

    private fun drawGrass(canvas: Canvas) {
        paint.shader = android.graphics.LinearGradient(
            0f, 0f, 0f, viewH,
            intArrayOf(Color.parseColor("#67A852"), Color.parseColor("#4E8C3C"), Color.parseColor("#3E7532")),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, viewW, viewH, paint)
        paint.shader = null
        // Soft light streaks so the lawn is not one flat block.
        paint.color = Color.argb(16, 255, 255, 200)
        for (i in 0..5) {
            val y = toScreenY(360f + i * 150f)
            rect.set(-40f, y, viewW + 40f, y + 34f * scale)
            canvas.drawOval(rect, paint)
        }
        // Dirt path from the dock towards the bottom of the map.
        path.reset()
        val x0 = toScreenX(800f)
        val x1 = toScreenX(900f)
        val y0 = toScreenY(995f)
        val y1 = toScreenY(World.HEIGHT + 40f)
        path.moveTo(x0, y0)
        path.lineTo(x1, y0)
        path.lineTo(toScreenX(1030f), y1)
        path.lineTo(toScreenX(690f), y1)
        path.close()
        paint.color = Color.parseColor("#B8926A")
        canvas.drawPath(path, paint)
        paint.color = Color.argb(40, 70, 45, 20)
        canvas.drawPath(path, stroke.apply { strokeWidth = 3f * scale; color = Color.argb(50, 70, 45, 20) })
        stroke.color = Color.WHITE
    }

    private fun drawFarBank(canvas: Canvas) {
        val bankBottom = toScreenY(300f)
        paint.shader = android.graphics.LinearGradient(
            0f, 0f, 0f, bankBottom,
            Color.parseColor("#2F6B47"), Color.parseColor("#4A8A40"), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, viewW, bankBottom, paint)
        paint.shader = null
        paint.color = Color.argb(70, 20, 55, 35)
        canvas.drawRect(0f, bankBottom - 3f * scale, viewW, bankBottom + 2f * scale, paint)
    }

    private fun drawPond(canvas: Canvas, time: Float) {
        val cx = toScreenX(World.POND_CX)
        val cy = toScreenY(World.POND_CY)
        val rx = World.POND_RX * scale
        val ry = World.POND_RY * scale * Y_SQUASH

        // Sandy rim.
        rect.set(cx - rx - 26f * scale, cy - ry - 18f * scale, cx + rx + 26f * scale, cy + ry + 18f * scale)
        paint.color = Color.parseColor("#D9C28A")
        canvas.drawOval(rect, paint)
        rect.set(cx - rx - 12f * scale, cy - ry - 8f * scale, cx + rx + 12f * scale, cy + ry + 8f * scale)
        paint.color = Color.parseColor("#C7A868")
        canvas.drawOval(rect, paint)

        // Water.
        rect.set(cx - rx, cy - ry, cx + rx, cy + ry)
        paint.shader = RadialGradient(
            cx - rx * 0.15f, cy - ry * 0.25f, rx * 1.15f,
            intArrayOf(Color.parseColor("#3FA7BF"), Color.parseColor("#237E9B"), Color.parseColor("#155A76")),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawOval(rect, paint)
        paint.shader = null

        // Foam line.
        stroke.color = Color.argb(150, 225, 246, 250)
        stroke.strokeWidth = 4f * scale
        canvas.drawOval(rect, stroke)

        // Moving ripples.
        stroke.color = Color.argb(55, 230, 250, 255)
        stroke.strokeWidth = 2.5f * scale
        for (i in 0..2) {
            val t = ((time * 0.18f + i * 0.33f) % 1f)
            val rr = t * rx * 0.95f
            rect.set(cx - rr, cy - rr * Y_SQUASH, cx + rr, cy + rr * Y_SQUASH)
            canvas.drawOval(rect, stroke)
        }

        // Sun glints.
        paint.color = Color.argb(60, 255, 255, 255)
        for (i in 0..6) {
            val gx = cx - rx * 0.55f + (i * 137 % 100) / 100f * rx * 1.1f
            val gy = cy - ry * 0.5f + (i * 53 % 100) / 100f * ry
            val wob = sin(time * 1.3f + i) * 5f * scale
            rect.set(gx + wob, gy, gx + 26f * scale + wob, gy + 4f * scale)
            canvas.drawOval(rect, paint)
        }

        // Lily pads.
        for (pad in lilyPads) {
            val px = toScreenX(pad[0])
            val py = toScreenY(pad[1])
            val pr = pad[2] * scale
            paint.color = Color.parseColor("#3F8F4A")
            rect.set(px - pr, py - pr * 0.55f, px + pr, py + pr * 0.55f)
            canvas.drawOval(rect, paint)
            paint.color = Color.parseColor("#5CB05E")
            rect.set(px - pr * 0.75f, py - pr * 0.42f, px + pr * 0.55f, py + pr * 0.35f)
            canvas.drawOval(rect, paint)
            paint.color = Color.parseColor("#F6C6D8")
            canvas.drawCircle(px + pr * 0.1f, py - pr * 0.12f, pr * 0.22f, paint)
        }
    }

    private fun drawDock(canvas: Canvas) {
        val left = toScreenX(World.DOCK_X0)
        val right = toScreenX(World.DOCK_X1)
        val top = toScreenY(World.DOCK_Y0)
        val bottom = toScreenY(World.DOCK_Y1)
        val thick = 16f * scale

        // Shadow on the water.
        paint.color = Color.argb(55, 10, 30, 40)
        rect.set(left + 8f * scale, top + thick * 0.5f, right + 14f * scale, bottom + thick)
        canvas.drawRoundRect(rect, 6f * scale, 6f * scale, paint)

        // Front face.
        paint.color = Color.parseColor("#7A5230")
        rect.set(left, bottom - 4f * scale, right, bottom + thick)
        canvas.drawRect(rect, paint)

        // Top face.
        paint.color = Color.parseColor("#B5804A")
        rect.set(left, top, right, bottom)
        canvas.drawRoundRect(rect, 4f * scale, 4f * scale, paint)

        // Planks.
        stroke.color = Color.argb(110, 90, 55, 25)
        stroke.strokeWidth = 2f * scale
        var y = top + 14f * scale
        while (y < bottom) {
            canvas.drawLine(left + 3f * scale, y, right - 3f * scale, y, stroke)
            y += 22f * scale
        }
        stroke.color = Color.parseColor("#5E3D22")
        stroke.strokeWidth = 3f * scale
        canvas.drawLine(left, top, left, bottom + thick, stroke)
        canvas.drawLine(right, top, right, bottom + thick, stroke)

        // Posts.
        for (py in floatArrayOf(top + 10f * scale, (top + bottom) / 2f, bottom - 10f * scale)) {
            for (px in floatArrayOf(left - 2f * scale, right + 2f * scale)) {
                paint.color = Color.parseColor("#4E3018")
                rect.set(px - 6f * scale, py - 4f * scale, px + 6f * scale, py + 26f * scale)
                canvas.drawRoundRect(rect, 3f * scale, 3f * scale, paint)
                paint.color = Color.parseColor("#8A5F36")
                rect.set(px - 6f * scale, py - 8f * scale, px + 6f * scale, py + 2f * scale)
                canvas.drawRoundRect(rect, 3f * scale, 3f * scale, paint)
            }
        }
    }

    private fun drawShoreDetails(canvas: Canvas) {
        // Reeds around the pond bank.
        val reeds = listOf(
            floatArrayOf(355f, 705f), floatArrayOf(380f, 730f), floatArrayOf(1335f, 690f),
            floatArrayOf(1365f, 720f), floatArrayOf(505f, 800f), floatArrayOf(1215f, 795f),
            floatArrayOf(690f, 285f), floatArrayOf(1010f, 280f), floatArrayOf(445f, 505f)
        )
        for (r in reeds) {
            val sx = toScreenX(r[0])
            val sy = toScreenY(r[1])
            val hgt = 46f * scale
            for (k in -1..1) {
                stroke.color = Color.parseColor(if (k == 0) "#2E6B3A" else "#3F8A45")
                stroke.strokeWidth = 4f * scale
                stroke.strokeCap = Paint.Cap.ROUND
                path.reset()
                path.moveTo(sx + k * 6f * scale, sy)
                path.quadTo(sx + k * 12f * scale, sy - hgt * 0.6f, sx + k * 16f * scale, sy - hgt)
                canvas.drawPath(path, stroke)
                paint.color = Color.parseColor("#8B6B3F")
                canvas.drawOval(
                    sx + k * 16f * scale - 3f * scale, sy - hgt - 8f * scale,
                    sx + k * 16f * scale + 3f * scale, sy - hgt + 4f * scale, paint
                )
            }
        }
        stroke.strokeCap = Paint.Cap.BUTT
    }

    // ---------------------------------------------------------------- props & actors

    private fun drawProp(canvas: Canvas, p: Prop) {
        if (p.asset == "sign") {
            drawSign(canvas, toScreenX(p.x), toScreenY(p.y))
            return
        }
        val bmp: Bitmap = art.bitmap(p.asset) ?: return
        val sx = toScreenX(p.x)
        val sy = toScreenY(p.y)
        val w = p.width * scale
        val h = w * bmp.height / bmp.width
        rect.set(sx - w / 2f, sy - h, sx + w / 2f, sy)
        if (p.flip) {
            canvas.save()
            canvas.scale(-1f, 1f, sx, sy)
            canvas.drawBitmap(bmp, null, rect, paint)
            canvas.restore()
        } else {
            canvas.drawBitmap(bmp, null, rect, paint)
        }
    }

    private fun drawSign(canvas: Canvas, sx: Float, sy: Float) {
        paint.color = Color.parseColor("#5E3D22")
        rect.set(sx - 5f * scale, sy - 70f * scale, sx + 5f * scale, sy)
        canvas.drawRect(rect, paint)
        paint.color = Color.parseColor("#C99257")
        rect.set(sx - 72f * scale, sy - 112f * scale, sx + 72f * scale, sy - 62f * scale)
        canvas.drawRoundRect(rect, 8f * scale, 8f * scale, paint)
        stroke.color = Color.parseColor("#6E4526")
        stroke.strokeWidth = 3f * scale
        canvas.drawRoundRect(rect, 8f * scale, 8f * scale, stroke)
        textPaint.color = Color.parseColor("#3B2412")
        textPaint.textSize = 17f * scale
        canvas.drawText("KOLAM", sx, sy - 84f * scale, textPaint)
        canvas.drawText("PERKORO", sx, sy - 68f * scale, textPaint)
    }

    private fun drawCharacter(canvas: Canvas, a: Actor, time: Float) {
        val s = scale
        val sx = toScreenX(a.x)
        val sy = toScreenY(a.y)
        val h = 118f * s
        val flip = if (a.dir < 0) -1f else 1f
        val step = if (a.moving) sin(time * 11f) else 0f

        // Shadow.
        paint.color = Color.argb(70, 15, 35, 25)
        rect.set(sx - 30f * s, sy - 9f * s, sx + 30f * s, sy + 10f * s)
        canvas.drawOval(rect, paint)

        // Legs.
        val legTop = sy - h * 0.38f
        val legW = 11f * s
        paint.color = Color.parseColor("#2C3B57")
        rect.set(sx - 15f * s + step * 4f * s, legTop, sx - 15f * s + legW + step * 4f * s, sy - 2f * s)
        canvas.drawRoundRect(rect, 4f * s, 4f * s, paint)
        rect.set(sx + 15f * s - legW - step * 4f * s, legTop, sx + 15f * s - step * 4f * s, sy - 2f * s)
        canvas.drawRoundRect(rect, 4f * s, 4f * s, paint)
        // Shoes.
        paint.color = Color.parseColor("#3A2A1D")
        rect.set(sx - 20f * s + step * 4f * s, sy - 7f * s, sx - 4f * s + step * 4f * s, sy + 1f * s)
        canvas.drawRoundRect(rect, 4f * s, 4f * s, paint)
        rect.set(sx + 4f * s - step * 4f * s, sy - 7f * s, sx + 20f * s - step * 4f * s, sy + 1f * s)
        canvas.drawRoundRect(rect, 4f * s, 4f * s, paint)

        // Torso.
        val shirt = shirtColor(a)
        val torsoTop = sy - h * 0.8f
        val torsoBottom = sy - h * 0.34f
        paint.color = shirt
        rect.set(sx - 23f * s, torsoTop, sx + 23f * s, torsoBottom)
        canvas.drawRoundRect(rect, 14f * s, 14f * s, paint)
        // Shirt highlight and belt.
        paint.color = Color.argb(45, 255, 255, 255)
        rect.set(sx - 17f * s, torsoTop + 6f * s, sx - 4f * s, torsoBottom - 8f * s)
        canvas.drawRoundRect(rect, 6f * s, 6f * s, paint)
        paint.color = Color.parseColor("#26354D")
        rect.set(sx - 23f * s, torsoBottom - 8f * s, sx + 23f * s, torsoBottom)
        canvas.drawRoundRect(rect, 4f * s, 4f * s, paint)

        // Arms.
        paint.color = Color.parseColor("#F0C28A")
        val armTop = torsoTop + 8f * s
        val armBottom = torsoBottom - 2f * s
        rect.set(sx - 31f * s, armTop, sx - 21f * s, armBottom)
        canvas.drawRoundRect(rect, 5f * s, 5f * s, paint)
        rect.set(sx + 21f * s, armTop, sx + 31f * s, armBottom)
        canvas.drawRoundRect(rect, 5f * s, 5f * s, paint)

        // Head.
        val headCy = torsoTop - 19f * s
        paint.color = Color.parseColor("#F4C99A")
        canvas.drawCircle(sx, headCy, 20f * s, paint)
        // Hair.
        paint.color = Color.parseColor("#2B1F1A")
        rect.set(sx - 21f * s, headCy - 24f * s, sx + 21f * s, headCy - 2f * s)
        canvas.drawArc(rect, 180f, 180f, true, paint)
        rect.set(sx - 21f * s, headCy - 12f * s, sx - 11f * s * flip, headCy + 3f * s)
        canvas.drawRoundRect(rect, 5f * s, 5f * s, paint)
        // Eyes.
        paint.color = Color.parseColor("#1F2A33")
        canvas.drawCircle(sx - 7f * s * flip, headCy + 2f * s, 2.6f * s, paint)
        canvas.drawCircle(sx + 7f * s * flip, headCy + 2f * s, 2.6f * s, paint)
        // Smile.
        stroke.color = Color.parseColor("#8A4B33")
        stroke.strokeWidth = 2f * s
        rect.set(sx - 7f * s, headCy + 4f * s, sx + 7f * s, headCy + 14f * s)
        canvas.drawArc(rect, 20f, 140f, false, stroke)

        // Cap for the local player.
        if (a.isLocal) {
            paint.color = Color.parseColor("#E4572E")
            rect.set(sx - 22f * s, headCy - 26f * s, sx + 22f * s, headCy - 10f * s)
            canvas.drawRoundRect(rect, 9f * s, 9f * s, paint)
            rect.set(sx - 26f * s * 1f, headCy - 14f * s, sx + 30f * s * flip, headCy - 8f * s)
            canvas.drawRoundRect(rect, 4f * s, 4f * s, paint)
        }

        // Fishing rod.
        if (a.act >= 1) {
            val handX = sx + 26f * s * flip
            val handY = armBottom - 4f * s
            val bend = when (a.act) {
                3 -> -26f * s
                else -> 0f
            }
            val tipX = handX + 56f * s * flip
            val tipY = handY - 84f * s + bend
            stroke.strokeCap = Paint.Cap.ROUND
            stroke.color = Color.parseColor("#8B5A2B")
            stroke.strokeWidth = 4.5f * s
            path.reset()
            path.moveTo(handX, handY + 12f * s)
            path.quadTo(handX + 22f * s * flip, handY - 40f * s, tipX, tipY)
            canvas.drawPath(path, stroke)
            if (a.isLocal) {
                stroke.color = Color.argb(210, 245, 250, 250)
                stroke.strokeWidth = 1.6f * s
                val bx = toScreenX(World.BOB_X)
                val by = toScreenY(World.BOB_Y)
                path.reset()
                path.moveTo(tipX, tipY)
                path.quadTo((tipX + bx) / 2f, maxOf(tipY, by) + 20f * s, bx, by - 4f * s)
                canvas.drawPath(path, stroke)
            }
            stroke.strokeCap = Paint.Cap.BUTT
        }

        // Name tag, with a small badge in front of the name for moderators.
        val tagY = sy - h - 22f * s
        val label = a.name
        textPaint.textSize = 14f * s
        val badgeW = if (a.gm) 26f * s else 0f
        val gap = if (a.gm) 5f * s else 0f
        val tw = textPaint.measureText(label)
        val totalW = badgeW + gap + tw
        rect.set(sx - totalW / 2f - 12f * s, tagY - 15f * s, sx + totalW / 2f + 12f * s, tagY + 7f * s)
        paint.color = if (a.isLocal) Color.argb(215, 20, 70, 95) else Color.argb(160, 18, 32, 40)
        canvas.drawRoundRect(rect, 10f * s, 10f * s, paint)
        if (a.gm) {
            val bx = sx - totalW / 2f
            rect.set(bx, tagY - 9f * s, bx + badgeW, tagY + 5f * s)
            paint.color = Color.parseColor("#F2C14E")
            canvas.drawRoundRect(rect, 4f * s, 4f * s, paint)
            textPaint.color = Color.parseColor("#3A2200")
            textPaint.textSize = 10f * s
            canvas.drawText("GM", bx + badgeW / 2f, tagY + 1.5f * s, textPaint)
            textPaint.textSize = 14f * s
            textPaint.textAlign = Paint.Align.LEFT
            textPaint.color = if (a.isLocal) Color.parseColor("#FFE9A8") else Color.WHITE
            canvas.drawText(label, bx + badgeW + gap, tagY, textPaint)
            textPaint.textAlign = Paint.Align.CENTER
        } else {
            textPaint.color = if (a.isLocal) Color.parseColor("#FFE9A8") else Color.WHITE
            canvas.drawText(label, sx, tagY, textPaint)
        }
    }

    private fun shirtColor(a: Actor): Int {
        if (a.isLocal) return Color.parseColor("#2F9BD6")
        val palette = intArrayOf(
            Color.parseColor("#D96B4B"), Color.parseColor("#7A6FD0"), Color.parseColor("#3FA36B"),
            Color.parseColor("#D9A23F"), Color.parseColor("#C85C8E"), Color.parseColor("#4B86C4")
        )
        val h = a.name.fold(7) { acc, c -> acc * 31 + c.code }
        return palette[abs(h) % palette.size]
    }

    private fun drawBobber(canvas: Canvas, time: Float, b: BobberState) {
        if (!b.visible) return
        val s = scale
        val bx = toScreenX(World.BOB_X)
        val bob = if (b.biting) sin(time * 26f) * 4f * s else sin(time * 2.2f) * 1.6f * s
        val by = toScreenY(World.BOB_Y) + bob

        // Ripples.
        stroke.strokeWidth = 2.2f * s
        for (i in 0..1) {
            val t = ((time * (if (b.biting) 1.6f else 0.6f) + i * 0.5f) % 1f)
            val rr = (8f + t * 34f) * s
            stroke.color = Color.argb((150 * (1f - t)).toInt(), 235, 250, 252)
            rect.set(bx - rr, by - rr * Y_SQUASH, bx + rr, by + rr * Y_SQUASH)
            canvas.drawOval(rect, stroke)
        }
        if (b.biting) {
            paint.color = Color.argb((90 + 80 * sin(time * 18f)).toInt().coerceIn(0, 255), 255, 255, 255)
            rect.set(bx - 16f * s, by - 8f * s, bx + 16f * s, by + 8f * s)
            canvas.drawOval(rect, paint)
        }
        // Float.
        paint.color = Color.parseColor("#F5F5F0")
        canvas.drawCircle(bx, by, 6.2f * s, paint)
        paint.color = Color.parseColor("#E03A3A")
        rect.set(bx - 6.2f * s, by - 6.2f * s, bx + 6.2f * s, by - 0.5f * s)
        canvas.drawArc(rect, 180f, 180f, true, paint)
        paint.color = Color.parseColor("#2B2B2B")
        canvas.drawRect(bx - 1f * s, by - 13f * s, bx + 1f * s, by - 5f * s, paint)

        // Bite bubble.
        if (b.biting) {
            val pulse = 0.8f + 0.2f * sin(time * 14f)
            textPaint.textSize = 30f * s * pulse
            textPaint.color = Color.parseColor("#FFE14D")
            stroke.color = Color.parseColor("#5A3A00")
            stroke.strokeWidth = 5f * s * pulse
            canvas.drawText("!", bx, by - 22f * s, stroke)
            canvas.drawText("!", bx, by - 22f * s, textPaint)
            stroke.strokeWidth = 2f * s
        }
    }

    private fun drawForeground(canvas: Canvas, time: Float) {
        // Grass tufts anchored to the bottom corners of the world.
        val tufts = listOf(
            floatArrayOf(110f, 1235f), floatArrayOf(250f, 1265f), floatArrayOf(1450f, 1240f),
            floatArrayOf(1600f, 1220f), floatArrayOf(1330f, 1270f)
        )
        for (t in tufts) {
            val sx = toScreenX(t[0])
            val sy = toScreenY(t[1])
            val sway = sin(time * 1.6f + t[0] * 0.01f) * 4f * scale
            stroke.color = Color.parseColor("#2F6B33")
            stroke.strokeWidth = 4f * scale
            stroke.strokeCap = Paint.Cap.ROUND
            for (k in -2..2) {
                path.reset()
                path.moveTo(sx + k * 6f * scale, sy)
                path.quadTo(sx + k * 7f * scale, sy - 22f * scale, sx + k * 10f * scale + sway, sy - 36f * scale)
                canvas.drawPath(path, stroke)
            }
        }
        stroke.strokeCap = Paint.Cap.BUTT
    }

    companion object {
        const val Y_SQUASH = 0.62f
    }
}
