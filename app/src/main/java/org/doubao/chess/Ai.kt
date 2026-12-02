package org.doubao.chess

import kotlin.math.abs

object Ai {

    private const val MATE = 30000

    private val G = ChessGame()

    private val VALUE = intArrayOf(0, 10000, 200, 200, 400, 900, 450, 100)

    private var nodes = 0L
    private var deadline = 0L
    private var aborted = false

    /**
     * @param board 棋盘快照（会被修改，调用方传拷贝）
     * @return 走法编码 from*90+to，无棋可走返回 -1
     */
    fun think(board: IntArray, side: Int, maxDepth: Int, timeMs: Long, checkStreak: Int = 0): Int {
        nodes = 0
        aborted = false
        deadline = System.currentTimeMillis() + timeMs

        var best = -1
        var root = G.legalMoves(board, side)
        if (root.isEmpty()) return -1

        // 长将限制：已经连着将了好几手，就不再靠继续将军拖着
        if (checkStreak >= 3) {
            val calm = ArrayList<Int>()
            for (m in root) {
                val cap = G.applyMove(board, m)
                val gives = G.isChecked(board, -side)
                G.undoApply(board, m, cap)
                if (!gives) calm.add(m)
            }
            if (calm.isNotEmpty()) root = calm
        }

        for (depth in 1..maxDepth) {
            val r = rootSearch(board, side, depth)
            if (aborted) break
            if (r >= 0) best = r
        }
        return if (best >= 0) best else root[0]
    }

    private fun rootSearch(board: IntArray, side: Int, depth: Int): Int {
        val moves = orderMoves(board, G.legalMoves(board, side), side)
        var bestMove = -1
        var alpha = -MATE - 1
        val beta = MATE + 1
        for (m in moves) {
            if (aborted) return bestMove
            val cap = G.applyMove(board, m)
            val score = -negamax(board, -side, depth - 1, -beta, -alpha)
            G.undoApply(board, m, cap)
            if (score > alpha) {
                alpha = score
                bestMove = m
            }
        }
        return bestMove
    }

    private fun negamax(board: IntArray, side: Int, depth: Int, alpha0: Int, beta0: Int): Int {
        nodes++
        if ((nodes and 1023L) == 0L && System.currentTimeMillis() > deadline) {
            aborted = true
            return 0
        }

        var alpha = alpha0
        var beta = beta0
        if (G.findKing(board, side) < 0) return -MATE
        if (depth <= 0) return evaluate(board, side)

        val moves = orderMoves(board, G.legalMoves(board, side), side)
        if (moves.isEmpty()) return -MATE + (10 - depth)

        for (m in moves) {
            val cap = G.applyMove(board, m)
            val score = -negamax(board, -side, depth - 1, -beta, -alpha)
            G.undoApply(board, m, cap)
            if (score >= beta) return beta
            if (score > alpha) alpha = score
        }
        return alpha
    }

    private fun orderMoves(board: IntArray, moves: ArrayList<Int>, side: Int): ArrayList<Int> {
        moves.sortWith { a, b ->
            h(b, board) - h(a, board)
        }
        return moves
    }

    private fun h(m: Int, board: IntArray): Int {
        val to = m % 90
        val cap = board[to]
        if (cap == 0) return 0
        return VALUE[abs(cap)] * 10
    }

    private fun evaluate(b: IntArray, side: Int): Int {
        var s = 0
        for (i in 0 until 90) {
            val p = b[i]
            if (p == 0) continue
            val sg = if (p > 0) 1 else -1
            val type = abs(p)
            var v = VALUE[type]
            val y = i / 9
            val x = i % 9
            when (type) {
                P.PAWN -> {
                    if (sg > 0 && y <= 4) v += 80 + (4 - y) * 12
                    if (sg < 0 && y >= 5) v += 80 + (y - 5) * 12
                }
                P.HORSE, P.CANNON -> v += (4 - abs(x - 4)) * 4
                P.ROOK -> v += (4 - abs(x - 4)) * 2
                else -> {}
            }
            s += sg * v
        }
        return s * side
    }
}
