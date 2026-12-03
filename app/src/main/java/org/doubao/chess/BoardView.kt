package org.doubao.chess

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.View
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class BoardView @JvmOverloads constructor(
    ctx: Context,
    attrs: AttributeSet? = null
) : View(ctx, attrs) {

    var game: ChessGame? = null
    var selected: Int = -1
    var hints: List<Int> = emptyList()
    var mineDanger: BooleanArray = BooleanArray(90)
    var theirDanger: BooleanArray = BooleanArray(90)
    var risky: BooleanArray = BooleanArray(90)
    var onTap: ((Int) -> Unit)? = null

    // 走子动画
    private var animator: ValueAnimator? = null
    private val animating: Boolean get() = animator != null
    private var aFrom = -1
    private var aTo = -1
    private var aPiece = 0
    private var aCaptured = 0
    private var aP = 0f
    private var aDone: (() -> Unit)? = null

    /** 棋子从 from 滑到 to；captured 是被吃掉的子（0 表示没吃） */
    fun animateMove(from: Int, to: Int, piece: Int, captured: Int, done: (() -> Unit)? = null) {
        animator?.cancel()
        aFrom = from
        aTo = to
        aPiece = piece
        aCaptured = captured
        aP = 0f
        aDone = done
        val va = ValueAnimator.ofFloat(0f, 1f)
        va.duration = 240
        va.interpolator = AccelerateDecelerateInterpolator()
        va.addUpdateListener {
            aP = it.animatedValue as Float
            invalidate()
        }
        va.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                animator = null
                aFrom = -1
                aTo = -1
                aP = 0f
                invalidate()
                val cb = aDone
                aDone = null
                cb?.invoke()
            }
        })
        animator = va
        va.start()
    }

    /** 撤销/重开时调用：不触发动画结束回调 */
    fun cancelMoveAnim() {
        aDone = null
        animator?.cancel()
        animator = null
        aFrom = -1
        aTo = -1
        invalidate()
    }

    private var cellPx = 0f
    private var ox = 0f
    private var oy = 0f

    private val boardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EFDDBB")
    }
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#B78E5D")
        style = Paint.Style.STROKE
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#9C7A52")
        strokeWidth = 1.2f
    }
    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#9C7A52")
        strokeWidth = 2f
        style = Paint.Style.STROKE
    }
    private val pieceBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FBF4E4")
    }
    private val pieceRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#B98552")
        style = Paint.Style.STROKE
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#33000000")
    }
    private val redPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#B3261E")
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val blackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#22252B")
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val selPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3E8BFF")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3E8BFF")
    }
    private val hintRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3E8BFF")
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF7A2F")
        strokeWidth = 2f
    }
    private val arrowFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF7A2F")
        style = Paint.Style.FILL
    }
    private val fromRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF7A2F")
        style = Paint.Style.STROKE
    }
    private val toDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF7A2F")
        style = Paint.Style.FILL
    }
    private val myDangerRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF4D4D")
        style = Paint.Style.STROKE
    }
    private val theirDangerRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3DDC84")
        style = Paint.Style.STROKE
    }
    private val riskyDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF4D4D")
    }
    private val riskyRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF4D4D")
        style = Paint.Style.STROKE
    }
    private val riverPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#9C7A52")
        textAlign = Paint.Align.CENTER
        textSize = 16f
    }

    private val namesRed = arrayOf("", "帅", "仕", "相", "马", "车", "炮", "兵")
    private val namesBlack = arrayOf("", "将", "士", "象", "马", "车", "炮", "卒")

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        cellPx = minOf(w / 9f, h / 10f)
        ox = (w - cellPx * 8) / 2f
        oy = (h - cellPx * 9) / 2f
        riverPaint.textSize = cellPx * 0.42f
        redPaint.textSize = cellPx * 0.52f
        blackPaint.textSize = cellPx * 0.52f
    }

    private fun px(x: Int) = ox + x * cellPx
    private fun py(y: Int) = oy + y * cellPx

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.parseColor("#12100E"))
        if (cellPx <= 0f) return

        // 木色面板
        val pad = cellPx * 0.52f
        val rf = RectF(px(0) - pad, py(0) - pad, px(8) + pad, py(9) + pad)
        canvas.drawRoundRect(rf, cellPx * 0.12f, cellPx * 0.12f, boardPaint)
        canvas.drawRoundRect(rf, cellPx * 0.12f, cellPx * 0.12f, framePaint)

        linePaint.strokeWidth = maxOf(1.2f, cellPx * 0.018f)

        // 横线
        for (y in 0..9) {
            canvas.drawLine(px(0), py(y), px(8), py(y), linePaint)
        }
        // 竖线（中间楚河汉界断开，两侧连到底）
        for (x in 0..8) {
            if (x == 0 || x == 8) {
                canvas.drawLine(px(x), py(0), px(x), py(9), linePaint)
            } else {
                canvas.drawLine(px(x), py(0), px(x), py(4), linePaint)
                canvas.drawLine(px(x), py(5), px(x), py(9), linePaint)
            }
        }
        // 九宫斜线
        canvas.drawLine(px(3), py(0), px(5), py(2), linePaint)
        canvas.drawLine(px(5), py(0), px(3), py(2), linePaint)
        canvas.drawLine(px(3), py(7), px(5), py(9), linePaint)
        canvas.drawLine(px(5), py(7), px(3), py(9), linePaint)

        // 兵/炮位小标记
        val stars = arrayOf(
            intArrayOf(1, 2), intArrayOf(7, 2), intArrayOf(1, 7), intArrayOf(7, 7),
            intArrayOf(0, 3), intArrayOf(2, 3), intArrayOf(4, 3), intArrayOf(6, 3), intArrayOf(8, 3),
            intArrayOf(0, 6), intArrayOf(2, 6), intArrayOf(4, 6), intArrayOf(6, 6), intArrayOf(8, 6)
        )
        val tick = cellPx * 0.1f
        val gap = cellPx * 0.12f
        starPaint.strokeWidth = maxOf(1.5f, cellPx * 0.02f)
        for (s in stars) {
            val cx = px(s[0])
            val cy = py(s[1])
            for (sx in intArrayOf(-1, 1)) {
                for (sy in intArrayOf(-1, 1)) {
                    val bx = cx + sx * gap
                    val by = cy + sy * gap
                    canvas.drawLine(bx, by, bx + sx * tick, by, starPaint)
                    canvas.drawLine(bx, by, bx, by + sy * tick, starPaint)
                }
            }
        }

        // 楚河汉界
        val ry = (py(4) + py(5)) / 2f + riverPaint.textSize * 0.36f
        canvas.drawText("楚  河", px(2), ry, riverPaint)
        canvas.drawText("漢  界", px(6), ry, riverPaint)

        val g = game ?: return

        // 威胁标记：红圈＝我的子可能被吃；绿圈＝对方的子我能吃
        myDangerRing.strokeWidth = maxOf(2f, cellPx * 0.03f)
        theirDangerRing.strokeWidth = maxOf(2f, cellPx * 0.03f)
        val anim = animating
        for (i in 0 until 90) {
            if (g.pieceAt(i) == 0) continue
            if (anim && (i == aFrom || i == aTo)) continue
            val cx = px(i % 9)
            val cy = py(i / 9)
            if (mineDanger[i]) canvas.drawCircle(cx, cy, cellPx * 0.5f, myDangerRing)
            if (theirDanger[i]) canvas.drawCircle(cx, cy, cellPx * 0.5f, theirDangerRing)
        }

        // 最后一步：起点圈 + 箭头 + 终点实心点
        val lm = g.lastMove()
        if (lm != null && !anim) {
            lastMoveArrow(canvas, lm.from, lm.to)
        }

        // 棋子（动画中的起点/终点先不画）
        for (i in 0 until 90) {
            val v = g.pieceAt(i)
            if (v == 0) continue
            if (anim && (i == aFrom || i == aTo)) continue
            drawPiece(canvas, i % 9, i / 9, v)
        }

        // 走子动画：先画被吃子的淡出，再画飞行中的棋子
        if (anim && aFrom >= 0) {
            val fx = px(aFrom % 9)
            val fy = py(aFrom / 9)
            val tx = px(aTo % 9)
            val ty = py(aTo / 9)

            if (aCaptured != 0) {
                val shrink = 1f - 0.35f * aP
                val alpha = (255 * (1f - aP)).roundToInt().coerceIn(0, 255)
                drawPieceFaded(canvas, tx, ty, aCaptured, shrink, alpha)
            }

            // 起点残影，防止棋子"凭空飞走"
            fromRing.alpha = (110 * (1f - aP)).roundToInt().coerceIn(0, 255)
            fromRing.strokeWidth = maxOf(2f, cellPx * 0.03f)
            canvas.drawCircle(fx, fy, cellPx * 0.42f, fromRing)
            fromRing.alpha = 255

            val cx = fx + (tx - fx) * aP
            val cy = fy + (ty - fy) * aP
            // 中段略微抬起并放大，像被拿起来挪过去
            val lift = sin(aP * Math.PI.toFloat()) * cellPx * 0.10f
            val scale = 1f + 0.06f * sin(aP * Math.PI.toFloat())
            drawPieceFaded(canvas, cx, cy - lift, aPiece, scale, 255)
        }

        // 选中
        if (selected >= 0) {
            val x = selected % 9
            val y = selected / 9
            canvas.drawCircle(px(x), py(y), cellPx * 0.47f, selPaint)
        }

        // 可走点：蓝色安全，红色＝走完会被吃
        for (m in hints) {
            val to = m % 90
            val x = to % 9
            val y = to / 9
            val bad = risky[to]
            if (g.pieceAt(to) != 0) {
                val ring = if (bad) riskyRing else hintRing
                ring.strokeWidth = maxOf(2.5f, cellPx * 0.04f)
                canvas.drawCircle(px(x), py(y), cellPx * 0.46f, ring)
            } else {
                canvas.drawCircle(
                    px(x), py(y),
                    if (bad) cellPx * 0.14f else cellPx * 0.11f,
                    if (bad) riskyDot else hintPaint
                )
            }
        }
    }

    private fun lastMoveArrow(canvas: Canvas, from: Int, to: Int) {
        val fx = from % 9
        val fy = from / 9
        val tx = to % 9
        val ty = to / 9
        val x1 = px(fx)
        val y1 = py(fy)
        val x2 = px(tx)
        val y2 = py(ty)

        // 起点：粗圈
        fromRing.strokeWidth = maxOf(3f, cellPx * 0.055f)
        canvas.drawCircle(x1, y1, cellPx * 0.42f, fromRing)

        val dx = x2 - x1
        val dy = y2 - y1
        val dist = kotlin.math.sqrt(dx * dx + dy * dy)
        if (dist < 1f) return

        // 线从圈边画到终点前一点，避免盖住棋子
        val ux = dx / dist
        val uy = dy / dist
        val sx = x1 + ux * cellPx * 0.42f
        val sy = y1 + uy * cellPx * 0.42f
        val head = min(cellPx * 0.3f, dist * 0.55f)
        val ex = x2 - ux * head * 0.85f
        val ey = y2 - uy * head * 0.85f

        arrowPaint.strokeWidth = maxOf(2f, cellPx * 0.045f)
        canvas.drawLine(sx, sy, ex, ey, arrowPaint)

        val ang = atan2(dy.toDouble(), dx.toDouble())
        val p1x = (x2 - head * cos(ang - 0.45)).toFloat()
        val p1y = (y2 - head * sin(ang - 0.45)).toFloat()
        val p2x = (x2 - head * cos(ang + 0.45)).toFloat()
        val p2y = (y2 - head * sin(ang + 0.45)).toFloat()
        val path = Path()
        path.moveTo(x2, y2)
        path.lineTo(p1x, p1y)
        path.lineTo(p2x, p2y)
        path.close()
        canvas.drawPath(path, arrowFill)

        // 终点小实心点
        canvas.drawCircle(x2, y2, cellPx * 0.1f, toDot)
    }

    private fun drawPiece(canvas: Canvas, x: Int, y: Int, v: Int) {
        val cx = px(x)
        val cy = py(y)
        val r = cellPx * 0.44f
        canvas.drawCircle(cx + r * 0.07f, cy + r * 0.07f, r, shadowPaint)
        canvas.drawCircle(cx, cy, r, pieceBg)

        pieceRim.strokeWidth = maxOf(1.5f, cellPx * 0.035f)
        canvas.drawCircle(cx, cy, r - pieceRim.strokeWidth / 2f, pieceRim)
        canvas.drawCircle(cx, cy, r * 0.82f, pieceRim)

        val t = abs(v)
        val name = if (v > 0) namesRed[t] else namesBlack[t]
        val p = if (v > 0) redPaint else blackPaint
        val base = cy - (p.descent() + p.ascent()) / 2f
        canvas.drawText(name, cx, base, p)
    }

    private fun drawPieceFaded(canvas: Canvas, cx: Float, cy: Float, v: Int, scale: Float, alpha: Int) {
        val r = cellPx * 0.44f * scale
        shadowPaint.alpha = (0x33.toFloat() * alpha / 255f).roundToInt()
        pieceBg.alpha = alpha
        pieceRim.alpha = alpha

        canvas.drawCircle(cx + r * 0.07f, cy + r * 0.07f, r, shadowPaint)
        canvas.drawCircle(cx, cy, r, pieceBg)

        pieceRim.strokeWidth = maxOf(1.5f, cellPx * 0.035f)
        canvas.drawCircle(cx, cy, r - pieceRim.strokeWidth / 2f, pieceRim)
        canvas.drawCircle(cx, cy, r * 0.82f, pieceRim)

        val t = abs(v)
        val name = if (v > 0) namesRed[t] else namesBlack[t]
        val p = if (v > 0) redPaint else blackPaint
        p.alpha = alpha
        val base = cy - (p.descent() + p.ascent()) / 2f * scale - (1f - scale) * cellPx * 0.4f
        canvas.drawText(name, cx, base, p)

        shadowPaint.alpha = 255
        pieceBg.alpha = 255
        pieceRim.alpha = 255
        p.alpha = 255
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (animating) return true
        if (e.action == MotionEvent.ACTION_DOWN) {
            if (cellPx <= 0f) return false
            val gx = ((e.x - ox) / cellPx)
            val gy = ((e.y - oy) / cellPx)
            if (gx < -0.35f || gx > 8.35f || gy < -0.35f || gy > 9.35f) return false
            val x = Math.round(gx)
            val y = Math.round(gy)
            if (x < 0 || x > 8 || y < 0 || y > 9) return false
            val dx = e.x - px(x)
            val dy = e.y - py(y)
            if (dx * dx + dy * dy > (cellPx * 0.55f) * (cellPx * 0.55f)) return false
            onTap?.invoke(y * 9 + x)
            return true
        }
        return super.onTouchEvent(e)
    }
}
