package org.doubao.chess

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

class BoardView @JvmOverloads constructor(
    ctx: Context,
    attrs: AttributeSet? = null
) : View(ctx, attrs) {

    var game: ChessGame? = null
    var selected: Int = -1
    var hints: List<Int> = emptyList()
    var onTap: ((Int) -> Unit)? = null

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
    private val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#66FF8A3D")
        style = Paint.Style.STROKE
        strokeWidth = 2f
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

        // 最后一步标记
        val lm = g.lastMove()
        if (lm != null) {
            corner(lm.from, canvas)
            corner(lm.to, canvas)
        }

        // 棋子
        for (i in 0 until 90) {
            val v = g.pieceAt(i)
            if (v == 0) continue
            drawPiece(canvas, i % 9, i / 9, v)
        }

        // 选中
        if (selected >= 0) {
            val x = selected % 9
            val y = selected / 9
            canvas.drawCircle(px(x), py(y), cellPx * 0.47f, selPaint)
        }

        // 可走点
        for (m in hints) {
            val to = m % 90
            val x = to % 9
            val y = to / 9
            if (g.pieceAt(to) != 0) {
                canvas.drawCircle(px(x), py(y), cellPx * 0.46f, hintRing)
            } else {
                canvas.drawCircle(px(x), py(y), cellPx * 0.11f, hintPaint)
            }
        }
    }

    private fun corner(i: Int, canvas: Canvas) {
        val x = i % 9
        val y = i / 9
        val r = cellPx * 0.46f
        val len = cellPx * 0.16f
        val l = px(x) - r
        val t = py(y) - r
        val rr = px(x) + r
        val b = py(y) + r
        canvas.drawLine(l, t, l + len, t, markPaint)
        canvas.drawLine(l, t, l, t + len, markPaint)
        canvas.drawLine(rr, t, rr - len, t, markPaint)
        canvas.drawLine(rr, t, rr, t + len, markPaint)
        canvas.drawLine(l, b, l + len, b, markPaint)
        canvas.drawLine(l, b, l, b - len, markPaint)
        canvas.drawLine(rr, b, rr - len, b, markPaint)
        canvas.drawLine(rr, b, rr, b - len, markPaint)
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

    override fun onTouchEvent(e: MotionEvent): Boolean {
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
