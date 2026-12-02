package org.doubao.chess

import kotlin.math.abs

object P {
    const val EMPTY = 0
    const val KING = 1
    const val ADVISOR = 2
    const val ELEPHANT = 3
    const val HORSE = 4
    const val ROOK = 5
    const val CANNON = 6
    const val PAWN = 7
}

data class Move(
    val from: Int,
    val to: Int,
    val captured: Int = 0,
    val piece: Int = 0,
    val note: String = "",
    val check: Boolean = false
)

class ChessGame {

    val board = IntArray(90)
    var side = 1          // 1 红（下方），-1 黑（上方）
    var result = 0        // 0 未结束，1 红胜，-1 黑胜

    val history = ArrayList<Move>()

    fun reset() {
        board.fill(0)
        val back = intArrayOf(P.ROOK, P.HORSE, P.ELEPHANT, P.ADVISOR, P.KING, P.ADVISOR, P.ELEPHANT, P.HORSE, P.ROOK)
        for (x in 0..8) {
            board[idx(x, 0)] = -back[x]
            board[idx(x, 9)] = back[x]
        }
        board[idx(1, 2)] = -P.CANNON
        board[idx(7, 2)] = -P.CANNON
        board[idx(1, 7)] = P.CANNON
        board[idx(7, 7)] = P.CANNON
        for (x in intArrayOf(0, 2, 4, 6, 8)) {
            board[idx(x, 3)] = -P.PAWN
            board[idx(x, 6)] = P.PAWN
        }
        side = 1
        result = 0
        history.clear()
    }

    fun idx(x: Int, y: Int): Int = y * 9 + x

    fun pieceAt(i: Int): Int = board[i]

    fun signOf(v: Int): Int = if (v > 0) 1 else if (v < 0) -1 else 0

    fun inPalace(x: Int, y: Int, red: Boolean): Boolean =
        x in 3..5 && if (red) y in 7..9 else y in 0..2

    /** 伪合法走法（不检查走完后自己是否被将） */
    fun pseudoMoves(b: IntArray, side: Int): ArrayList<Int> {
        val out = ArrayList<Int>(64)
        for (from in 0 until 90) {
            val p = b[from]
            if (p == 0 || signOf(p) != side) continue
            val x = from % 9
            val y = from / 9
            when (abs(p)) {
                P.KING -> {
                    for (d in DIR4) {
                        val nx = x + d[0]
                        val ny = y + d[1]
                        if (inPalace(nx, ny, side > 0)) addIfOk(out, b, from, nx, ny, side)
                    }
                }
                P.ADVISOR -> {
                    for (d in DIAG4) {
                        val nx = x + d[0]
                        val ny = y + d[1]
                        if (inPalace(nx, ny, side > 0)) addIfOk(out, b, from, nx, ny, side)
                    }
                }
                P.ELEPHANT -> {
                    for (d in DIAG4) {
                        val nx = x + d[0] * 2
                        val ny = y + d[1] * 2
                        if (nx !in 0..8 || ny !in 0..9) continue
                        // 象不过河
                        if (side > 0 && ny < 5) continue
                        if (side < 0 && ny > 4) continue
                        val eye = idx(x + d[0], y + d[1])
                        if (b[eye] != 0) continue
                        addIfOk(out, b, from, nx, ny, side)
                    }
                }
                P.HORSE -> {
                    for (h in HORSE_MOVES) {
                        val nx = x + h[0]
                        val ny = y + h[1]
                        if (nx !in 0..8 || ny !in 0..9) continue
                        val legX = if (abs(h[0]) == 2) x + h[0] / 2 else x
                        val legY = if (abs(h[1]) == 2) y + h[1] / 2 else y
                        if (b[idx(legX, legY)] != 0) continue
                        addIfOk(out, b, from, nx, ny, side)
                    }
                }
                P.ROOK -> {
                    for (d in DIR4) {
                        var nx = x + d[0]
                        var ny = y + d[1]
                        while (nx in 0..8 && ny in 0..9) {
                            val t = b[idx(nx, ny)]
                            if (t == 0) {
                                out.add(from * 90 + idx(nx, ny))
                            } else {
                                if (signOf(t) != side) out.add(from * 90 + idx(nx, ny))
                                break
                            }
                            nx += d[0]
                            ny += d[1]
                        }
                    }
                }
                P.CANNON -> {
                    for (d in DIR4) {
                        var nx = x + d[0]
                        var ny = y + d[1]
                        // 不吃子阶段：只能走空
                        while (nx in 0..8 && ny in 0..9 && b[idx(nx, ny)] == 0) {
                            out.add(from * 90 + idx(nx, ny))
                            nx += d[0]
                            ny += d[1]
                        }
                        // 越过炮架后找第一个子
                        if (nx in 0..8 && ny in 0..9) {
                            var cx = nx + d[0]
                            var cy = ny + d[1]
                            while (cx in 0..8 && cy in 0..9) {
                                val t = b[idx(cx, cy)]
                                if (t != 0) {
                                    if (signOf(t) != side) out.add(from * 90 + idx(cx, cy))
                                    break
                                }
                                cx += d[0]
                                cy += d[1]
                            }
                        }
                    }
                }
                P.PAWN -> {
                    val forward = if (side > 0) -1 else 1
                    addIfOk(out, b, from, x, y + forward, side)
                    val crossed = if (side > 0) y <= 4 else y >= 5
                    if (crossed) {
                        addIfOk(out, b, from, x - 1, y, side)
                        addIfOk(out, b, from, x + 1, y, side)
                    }
                }
            }
        }
        return out
    }

    private fun addIfOk(out: ArrayList<Int>, b: IntArray, from: Int, nx: Int, ny: Int, side: Int) {
        if (nx !in 0..8 || ny !in 0..9) return
        val to = idx(nx, ny)
        val t = b[to]
        if (t == 0 || signOf(t) != side) out.add(from * 90 + to)
    }

    fun findKing(b: IntArray, side: Int): Int {
        for (i in 0 until 90) {
            val v = b[i]
            if (v != 0 && signOf(v) == side && abs(v) == P.KING) return i
        }
        return -1
    }

    /** side 方的将是否正被攻击（含两将照面） */
    fun isChecked(b: IntArray, side: Int): Boolean {
        val kp = findKing(b, side)
        if (kp < 0) return true
        val kx = kp % 9
        val ky = kp / 9
        val opp = -side

        // 车、炮、将照面
        for (d in DIR4) {
            var nx = kx + d[0]
            var ny = ky + d[1]
            var blockers = 0
            while (nx in 0..8 && ny in 0..9) {
                val v = b[idx(nx, ny)]
                if (v != 0) {
                    if (blockers == 0) {
                        if (signOf(v) == opp) {
                            val t = abs(v)
                            if (t == P.ROOK) return true
                            if (t == P.KING && d[0] == 0) return true
                        }
                        blockers = 1
                    } else {
                        if (signOf(v) == opp && abs(v) == P.CANNON) return true
                        break
                    }
                }
                nx += d[0]
                ny += d[1]
            }
        }

        // 马
        for (h in HORSE_MOVES) {
            val mx = kx + h[0]
            val my = ky + h[1]
            if (mx !in 0..8 || my !in 0..9) continue
            val v = b[idx(mx, my)]
            if (v == 0 || signOf(v) != opp || abs(v) != P.HORSE) continue
            // 马腿：从马看向将，长边方向偏一格
            val legX = if (abs(h[0]) == 2) mx + (kx - mx) / 2 else mx
            val legY = if (abs(h[1]) == 2) my + (ky - my) / 2 else my
            if (b[idx(legX, legY)] == 0) return true
        }

        // 兵/卒
        if (side > 0) {
            // 黑卒在将的正上方一格，向下走吃将
            if (ky - 1 >= 0) {
                val v = b[idx(kx, ky - 1)]
                if (v == -P.PAWN) return true
            }
            for (dx in intArrayOf(-1, 1)) {
                val nx = kx + dx
                if (nx in 0..8) {
                    val v = b[idx(nx, ky)]
                    // 黑卒横走要求已过河（y >= 5）
                    if (v == -P.PAWN && ky >= 5) return true
                }
            }
        } else {
            if (ky + 1 <= 9) {
                val v = b[idx(kx, ky + 1)]
                if (v == P.PAWN) return true
            }
            for (dx in intArrayOf(-1, 1)) {
                val nx = kx + dx
                if (nx in 0..8) {
                    val v = b[idx(nx, ky)]
                    if (v == P.PAWN && ky <= 4) return true
                }
            }
        }
        return false
    }

    /** bySide 一方所有伪走法能打到的格子（用于威胁标记） */
    fun attackedSquares(b: IntArray, bySide: Int): BooleanArray {
        val hit = BooleanArray(90)
        val moves = pseudoMoves(b, bySide)
        for (m in moves) hit[m % 90] = true
        return hit
    }

    private val VAL = intArrayOf(0, 10000, 200, 200, 400, 900, 450, 100)

    /**
     * pos 上 side 的子是不是真的危险：被攻击，但吃了不亏才算（有根、对方吃子会被反吃的情况不算）
     */
    fun isReallyThreatened(b: IntArray, pos: Int, side: Int): Boolean {
        val victim = abs(b[pos])
        if (victim == 0) return false
        val opp = -side
        if (!attackedSquares(b, opp)[pos]) return false
        for (m in pseudoMoves(b, opp)) {
            if (m % 90 != pos) continue
            val from = m / 90
            val att = b[from]
            val attackerVal = VAL[abs(att)]
            val cap = b[pos]
            b[pos] = att
            b[from] = 0
            val illegal = isChecked(b, opp)
            val defended = attackedSquares(b, side)[pos]
            b[from] = att
            b[pos] = cap
            if (illegal) continue
            if (!defended) return true
            if (attackerVal < VAL[victim]) return true
        }
        return false
    }

    /** side 一方此前连续将军的步数（用于长将限制） */
    fun checkStreakFor(side: Int): Int {
        var n = 0
        var i = history.size - 1
        while (i >= 0) {
            val mv = history[i]
            val mover = if (mv.piece > 0) 1 else -1
            if (mover != side || !mv.check) break
            n++
            i -= 2
        }
        return n
    }

    /** 这批走法里，哪些落点走完后会立刻处在对方攻击范围内 */
    fun riskyTargets(b: IntArray, moves: List<Int>, side: Int): BooleanArray {
        val out = BooleanArray(90)
        for (m in moves) {
            val from = m / 90
            val to = m % 90
            val p = b[from]
            val cap = b[to]
            b[to] = p
            b[from] = 0
            if (isReallyThreatened(b, to, side)) out[to] = true
            b[from] = p
            b[to] = cap
        }
        return out
    }

    fun legalMoves(b: IntArray, side: Int): ArrayList<Int> {
        val pseudo = pseudoMoves(b, side)
        val ok = ArrayList<Int>(pseudo.size)
        for (m in pseudo) {
            val from = m / 90
            val to = m % 90
            val p = b[from]
            val cap = b[to]
            b[to] = p
            b[from] = 0
            if (!isChecked(b, side)) ok.add(m)
            b[from] = p
            b[to] = cap
        }
        return ok
    }

    fun movesFor(from: Int): ArrayList<Int> {
        val all = legalMoves(board, side)
        val out = ArrayList<Int>()
        for (m in all) if (m / 90 == from) out.add(m)
        return out
    }

    fun applyMove(b: IntArray, m: Int): Int {
        val from = m / 90
        val to = m % 90
        val cap = b[to]
        b[to] = b[from]
        b[from] = 0
        return cap
    }

    fun undoApply(b: IntArray, m: Int, cap: Int) {
        val from = m / 90
        val to = m % 90
        b[from] = b[to]
        b[to] = cap
    }

    /** 真正落子，返回是否结束 */
    fun makeMove(m: Int): Boolean {
        if (result != 0) return true
        val from = m / 90
        val to = m % 90
        val cap = board[to]
        val mover = board[from]
        val note = notationFor(board, from, to, mover)
        board[to] = mover
        board[from] = 0
        side = -side
        history.add(Move(from, to, cap, mover, note, isChecked(board, side)))

        val oppKing = findKing(board, side)
        if (oppKing < 0) {
            result = -side
            return true
        }
        if (legalMoves(board, side).isEmpty()) {
            result = -side
            return true
        }
        return false
    }

    fun undo(): Boolean {
        if (history.isEmpty()) return false
        val m = history.removeAt(history.size - 1)
        board[m.from] = board[m.to]
        board[m.to] = m.captured
        side = -side
        result = 0
        return true
    }

    fun lastMove(): Move? = if (history.isEmpty()) null else history[history.size - 1]

    fun isCheckedNow(): Boolean = isChecked(board, side)

    /** 中文记谱：炮二平五 / 马8进7 */
    fun notationFor(b: IntArray, from: Int, to: Int, piece: Int): String {
        if (piece == 0) return ""
        val red = piece > 0
        val type = abs(piece)
        val fx = from % 9
        val fy = from / 9
        val tx = to % 9
        val ty = to / 9

        val name = if (red) NAMES_RED[type] else NAMES_BOLD[type]

        // 同列同名子用 前/后 区分
        val sameType = ArrayList<Int>()
        for (y in 0..9) {
            val v = b[idx(fx, y)]
            if (v == piece) sameType.add(y)
        }
        val colLabel: String = if (sameType.size >= 2) {
            val front = sameType.minOrNull() ?: fy
            // 红方前 = y 更小；黑方前 = y 更大
            val isFront = if (red) fy == front else fy == sameType.maxOrNull()
            if (isFront) "前" else "后"
        } else {
            colName(fx, red)
        }

        val dir: String
        val num: String
        if (fy == ty) {
            dir = "平"
            num = colName(tx, red)
        } else {
            val forward = if (red) ty < fy else ty > fy
            dir = if (forward) "进" else "退"
            num = when (type) {
                P.HORSE, P.ELEPHANT, P.ADVISOR -> colName(tx, red)
                else -> stepsLabel(abs(ty - fy), red)
            }
        }
        return name + colLabel + dir + num
    }

    private fun colName(x: Int, red: Boolean): String =
        if (red) CN_NUM[9 - x] else (x + 1).toString()

    private fun stepsLabel(n: Int, red: Boolean): String =
        if (red) CN_NUM[n] else n.toString()

    companion object {
        val NAMES_RED = arrayOf("", "帅", "仕", "相", "马", "车", "炮", "兵")
        val NAMES_BOLD = arrayOf("", "将", "士", "象", "马", "车", "炮", "卒")
        val CN_NUM = arrayOf("", "一", "二", "三", "四", "五", "六", "七", "八", "九")
        val DIR4 = arrayOf(intArrayOf(0, -1), intArrayOf(0, 1), intArrayOf(-1, 0), intArrayOf(1, 0))
        val DIAG4 = arrayOf(intArrayOf(-1, -1), intArrayOf(-1, 1), intArrayOf(1, -1), intArrayOf(1, 1))
        val HORSE_MOVES = arrayOf(
            intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(2, -1), intArrayOf(2, 1),
            intArrayOf(-1, -2), intArrayOf(1, -2), intArrayOf(-1, 2), intArrayOf(1, 2)
        )
    }
}
