package org.doubao.chess

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var game: ChessGame
    private lateinit var boardView: BoardView
    private lateinit var statusText: TextView
    private lateinit var diffBtn: TextView
    private lateinit var historyText: TextView
    private lateinit var soundBtn: TextView

    private var thinking = false
    private var token = 0
    private var difficulty = 1        // 0 简单 1 普通 2 困难
    private var selected = -1
    private var hints: List<Int> = emptyList()

    private val mineDanger = BooleanArray(90)
    private val theirDanger = BooleanArray(90)
    private val risky = BooleanArray(90)

    private val bg = "#12100E"
    private val card = "#1D1B18"
    private val accent = "#D9622B"
    private val textColor = "#F2EDE4"
    private val muted = "#9C948A"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor(bg)
        window.navigationBarColor = Color.parseColor(bg)

        difficulty = getSharedPreferences("chess", MODE_PRIVATE).getInt("difficulty", 1)
        Sfx.enabled = getSharedPreferences("chess", MODE_PRIVATE).getBoolean("sfx", true)

        game = ChessGame()
        game.reset()

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Color.parseColor(bg))

        root.addView(buildHeader())
        root.addView(buildBoard())
        root.addView(buildLegendRow())
        root.addView(buildHistoryRow())
        root.addView(buildFooter())

        setContentView(root)
        applyInsets(root)
        refreshHistoryText()
        updateStatus()
        recomputeDanger()
    }

    private fun dp(v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    private fun buildHeader(): View {
        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(dp(18f), dp(14f), dp(14f), dp(8f))

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)

        val title = TextView(this)
        title.text = "中国象棋"
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
        title.setTextColor(Color.parseColor(textColor))
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD)
        col.addView(title)

        statusText = TextView(this)
        statusText.text = "轮到你走（红方）"
        statusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        statusText.setTextColor(Color.parseColor(muted))
        statusText.setPadding(0, dp(3f), 0, 0)
        col.addView(statusText)
        top.addView(col)

        diffBtn = pill("难度：普通", card, textColor)
        diffBtn.text = "难度：" + when (difficulty) {
            0 -> "简单"
            2 -> "困难"
            else -> "普通"
        }
        diffBtn.setOnClickListener { cycleDifficulty() }
        top.addView(diffBtn)

        soundBtn = pill(if (Sfx.enabled) "🔊" else "🔇", card, textColor)
        val slp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        slp.leftMargin = dp(8f)
        soundBtn.layoutParams = slp
        soundBtn.setOnClickListener { toggleSound() }
        top.addView(soundBtn)

        return top
    }

    private fun buildBoard(): View {
        boardView = BoardView(this)
        boardView.game = game
        boardView.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        )
        boardView.onTap = { i -> onTapCell(i) }
        return boardView
    }

    private fun buildLegendRow(): View {
        val row = LinearLayout(this)
        row.setPadding(dp(16f), dp(4f), dp(16f), 0)
        val t = TextView(this)
        t.text = "红圈 = 我的子可能被吃   绿圈 = 对方的子我能吃   红点 = 这一步落地会被吃（有根的子和保护好的不算）"
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
        t.setTextColor(Color.parseColor(muted))
        t.setTextColor(Color.parseColor("#B0A79B"))
        row.addView(t)
        return row
    }

    private fun buildHistoryRow(): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(dp(16f), dp(6f), dp(16f), 0)

        historyText = TextView(this)
        historyText.text = "红方先行"
        historyText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        historyText.setTextColor(Color.parseColor(muted))
        historyText.gravity = Gravity.CENTER_VERTICAL
        historyText.setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
        historyText.background = Ui.rounded(card, 10f, this)
        historyText.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        historyText.isClickable = true
        historyText.setOnClickListener { showHistory() }
        row.addView(historyText)
        return row
    }

    private fun buildFooter(): View {
        val bottom = LinearLayout(this)
        bottom.orientation = LinearLayout.HORIZONTAL
        bottom.setPadding(dp(14f), dp(10f), dp(14f), dp(16f))

        val newBtn = pill("新局", accent, "#FFFFFF")
        newBtn.layoutParams = LinearLayout.LayoutParams(0, dp(44f), 1f)
        newBtn.setOnClickListener { newGame() }
        bottom.addView(newBtn)

        val undoBtn = pill("悔棋", card, textColor)
        val ulp = LinearLayout.LayoutParams(0, dp(44f), 1f)
        ulp.leftMargin = dp(10f)
        undoBtn.layoutParams = ulp
        undoBtn.setOnClickListener { undoMove() }
        bottom.addView(undoBtn)

        val hintBtn = pill("提示", card, textColor)
        val hlp = LinearLayout.LayoutParams(0, dp(44f), 1f)
        hlp.leftMargin = dp(10f)
        hintBtn.layoutParams = hlp
        hintBtn.setOnClickListener { showHint() }
        bottom.addView(hintBtn)

        return bottom
    }

    private fun pill(label: String, bgColor: String, fgColor: String): TextView {
        val t = TextView(this)
        t.text = label
        t.gravity = Gravity.CENTER
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        t.setTextColor(Color.parseColor(fgColor))
        t.background = Ui.rounded(bgColor, 22f, this)
        t.setPadding(dp(14f), dp(10f), dp(14f), dp(10f))
        t.isClickable = true
        return t
    }

    private fun applyInsets(root: LinearLayout) {
        Ui.onSystemBarInsets(root) { top, bottom ->
            root.setPadding(0, top, 0, bottom)
        }
    }

    private fun onTapCell(i: Int) {
        if (thinking || game.result != 0 || game.side != 1) return

        if (selected >= 0) {
            val mv = hints.firstOrNull { it % 90 == i }
            if (mv != null) {
                play(mv)
                return
            }
        }

        val p = game.pieceAt(i)
        if (p > 0) {
            selected = i
            hints = game.movesFor(i)
            computeRisky()
            refreshBoard()
            updateStatus()
        } else {
            clearSelection()
            updateStatus()
        }
    }

    private fun recomputeDanger() {
        val g = ChessGame()
        for (i in 0 until 90) {
            val v = game.board[i]
            // 有根的子（吃了会被反吃、换子不亏）不算危险
            mineDanger[i] = v > 0 && g.isReallyThreatened(game.board, i, 1)
            theirDanger[i] = v < 0 && g.isReallyThreatened(game.board, i, -1)
        }
        boardView.mineDanger = mineDanger
        boardView.theirDanger = theirDanger
        boardView.invalidate()
    }

    private fun computeRisky() {
        val flags = ChessGame().riskyTargets(game.board, hints, 1)
        flags.copyInto(risky)
        boardView.risky = risky
    }

    private fun clearSelection() {
        risky.fill(false)
        boardView.risky = risky

        selected = -1
        hints = emptyList()
        boardView.selected = -1
        boardView.hints = emptyList()
        boardView.invalidate()
    }

    private fun refreshBoard() {
        boardView.selected = selected
        boardView.hints = hints
        boardView.invalidate()
    }

    private fun play(m: Int) {
        clearSelection()
        val from = m / 90
        val to = m % 90
        val piece = game.board[from]
        val captured = game.board[to]
        val over = game.makeMove(m)
        hideDangerForAnim()
        boardView.animateMove(from, to, piece, captured) {
            afterMove()
            if (!over) aiTurn()
        }
    }

    /** 动画期间先不用旧局面的危险标记，落子后再重算 */
    private fun hideDangerForAnim() {
        mineDanger.fill(false)
        theirDanger.fill(false)
        boardView.mineDanger = mineDanger
        boardView.theirDanger = theirDanger
        boardView.invalidate()
    }

    private fun afterMove() {
        val m = game.lastMove()
        if (m != null) {
            when {
                game.result != 0 -> Sfx.play(if (game.result == 1) Sfx.WIN else Sfx.LOSE)
                m.captured != 0 -> Sfx.play(Sfx.CAPTURE)
                game.isCheckedNow() -> Sfx.play(Sfx.CHECK)
                else -> Sfx.play(Sfx.CLICK)
            }
        }
        refreshHistoryText()
        updateStatus()
        recomputeDanger()
    }

    private fun refreshHistoryText() {
        val lm = game.lastMove()
        historyText.text = if (lm == null) {
            "红方先行"
        } else {
            val who = if (lm.piece > 0) "红" else "黑"
            val name = if (lm.piece > 0) {
                ChessGame.NAMES_RED[Math.abs(lm.piece)]
            } else {
                ChessGame.NAMES_BOLD[Math.abs(lm.piece)]
            }
            "第 ${game.history.size} 步 · $who$name  " +
                coordText(lm.from) + " → " + coordText(lm.to) +
                "   （${lm.note}）"
        }
    }

    /** 玩家视角坐标：从左往右第几列，从下往上第几行 */
    private fun coordText(i: Int): String {
        val x = i % 9
        val y = i / 9
        return "第${x + 1}列第${10 - y}行"
    }

    private fun showHistory() {
        if (game.history.isEmpty()) {
            Toast.makeText(this, "还没走过棋", Toast.LENGTH_SHORT).show()
            return
        }
        val sb = StringBuilder()
        for ((i, m) in game.history.withIndex()) {
            val who = if (m.piece > 0) "红" else "黑"
            sb.append((i + 1).toString().padStart(2, ' ')).append(".  ")
                .append(who).append("  ").append(m.note).append("\n")
        }
        AlertDialog.Builder(this)
            .setTitle("棋谱（${game.history.size} 步）")
            .setMessage(sb.toString())
            .setPositiveButton("好", null)
            .show()
    }

    private fun toggleSound() {
        Sfx.enabled = !Sfx.enabled
        getSharedPreferences("chess", MODE_PRIVATE).edit()
            .putBoolean("sfx", Sfx.enabled).apply()
        soundBtn.text = if (Sfx.enabled) "🔊" else "🔇"
        if (Sfx.enabled) Sfx.play(Sfx.CLICK)
        Toast.makeText(this, if (Sfx.enabled) "音效已开" else "音效已关", Toast.LENGTH_SHORT).show()
    }

    private fun aiTurn() {
        if (game.result != 0) return
        thinking = true
        updateStatus()

        val myToken = ++token
        val snap = game.board.copyOf()
        val depth = when (difficulty) {
            0 -> 2
            2 -> 4
            else -> 3
        }
        val limit = when (difficulty) {
            0 -> 300L
            2 -> 1600L
            else -> 800L
        }

        Thread {
            val streak = game.checkStreakFor(-1)
            val mv = Ai.think(snap, -1, depth, limit, streak)
            runOnUiThread {
                if (myToken != token) return@runOnUiThread
                thinking = false
                if (mv >= 0) {
                    val from = mv / 90
                    val to = mv % 90
                    val piece = game.board[from]
                    val captured = game.board[to]
                    val over = game.makeMove(mv)
                    hideDangerForAnim()
                    boardView.animateMove(from, to, piece, captured) {
                        afterMove()
                    }
                } else {
                    updateStatus()
                }
            }
        }.start()
    }

    private fun newGame() {
        boardView.cancelMoveAnim()
        token++
        thinking = false
        game.reset()
        clearSelection()
        boardView.invalidate()
        refreshHistoryText()
        updateStatus()
        recomputeDanger()
    }

    private fun undoMove() {
        boardView.cancelMoveAnim()
        if (thinking) {
            Toast.makeText(this, "等电脑走完这一步", Toast.LENGTH_SHORT).show()
            return
        }
        if (game.history.isEmpty()) {
            Toast.makeText(this, "还没走过棋", Toast.LENGTH_SHORT).show()
            return
        }
        token++
        game.undo()
        if (game.side == -1 && game.history.isNotEmpty()) game.undo()
        clearSelection()
        boardView.invalidate()
        Sfx.play(Sfx.UNDO)
        refreshHistoryText()
        updateStatus()
        recomputeDanger()
    }

    private fun showHint() {
        if (thinking) {
            Toast.makeText(this, "电脑正在思考", Toast.LENGTH_SHORT).show()
            return
        }
        if (game.result != 0) return
        if (game.side != 1) return

        thinking = true
        statusText.text = "正在算建议…"
        val myToken = ++token
        val snap = game.board.copyOf()

        Thread {
            val mv = Ai.think(snap, 1, 3, 700, game.checkStreakFor(1))
            runOnUiThread {
                if (myToken != token) return@runOnUiThread
                thinking = false
                if (mv >= 0) {
                    selected = mv / 90
                    hints = listOf(mv)
                    refreshBoard()
                    Toast.makeText(this, "蓝圈是建议的落点", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "没有可走的棋了", Toast.LENGTH_SHORT).show()
                }
                updateStatus()
            }
        }.start()
    }

    private fun cycleDifficulty() {
        difficulty = (difficulty + 1) % 3
        getSharedPreferences("chess", MODE_PRIVATE).edit()
            .putInt("difficulty", difficulty).apply()
        val name = when (difficulty) {
            0 -> "简单"
            2 -> "困难"
            else -> "普通"
        }
        diffBtn.text = "难度：$name"
        Toast.makeText(this, "难度：$name", Toast.LENGTH_SHORT).show()
    }

    private fun updateStatus() {
        val t = when {
            game.result == 1 -> "你赢了 🎉"
            game.result == -1 -> "你输了，再来一局？"
            thinking -> "电脑思考中…"
            game.isCheckedNow() -> "将军！轮到你走"
            game.side == 1 -> "轮到你走（红方）"
            else -> "轮到电脑（黑方）"
        }
        statusText.text = t
        statusText.setTextColor(
            Color.parseColor(if (game.result != 0) "#FF8A65" else muted)
        )
    }
}
