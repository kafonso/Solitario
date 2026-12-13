package pt.martim.solitario

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.hypot

class GameView(ctx: Context) : View(ctx) {

    var onStatus: ((String) -> Unit)? = null
    private val game = Klondike()

    // medidas (calculadas consoante o tamanho do ecrã)
    private var cw = 0f
    private var ch = 0f
    private var gap = 0f
    private var topY = 0f
    private var tabY = 0f

    // arrastar cartas
    private var dragFrom: PileRef? = null
    private var dragIndex = -1
    private var dragging = false
    private var downX = 0f
    private var downY = 0f
    private var touchX = 0f
    private var touchY = 0f
    private var grabDx = 0f
    private var grabDy = 0f
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop.toFloat()

    private val suits = arrayOf("♠︎", "♥︎", "♦︎", "♣︎")
    private val ranks = arrayOf("", "A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K")
    private val red = Color.rgb(0xC6, 0x28, 0x28)
    private val black = Color.rgb(0x1A, 0x1A, 0x1A)

    private val faceP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Color.rgb(0x9E, 0x9E, 0x9E); strokeWidth = 2f
    }
    private val backP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(0x15, 0x65, 0xC0) }
    private val backLineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Color.argb(150, 255, 255, 255); strokeWidth = 3f
    }
    private val emptyP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Color.argb(110, 255, 255, 255); strokeWidth = 3f
    }
    private val textP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    private val hintP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(110, 255, 255, 255); textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD
    }
    private val overlayP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(200, 0, 0, 0) }
    private val winP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD
    }

    private val autoFinish = Runnable {
        if (game.autoFinishStep()) update()
    }

    init {
        game.newGame()
    }

    /** Muda entre tirar 1 ou 3 cartas; começa um jogo novo. */
    var drawCount: Int
        get() = game.drawCount
        set(v) { game.drawCount = v; newGame() }

    fun newGame() {
        removeCallbacks(autoFinish)
        game.newGame()
        resetDrag()
        update()
    }

    fun undo() {
        removeCallbacks(autoFinish)
        if (game.undo()) update()
    }

    fun refreshStatus() {
        onStatus?.invoke(if (game.isWon()) "Ganhaste! (${game.moves} jogadas)" else "Jogadas: ${game.moves}")
    }

    private fun update() {
        refreshStatus()
        invalidate()
        removeCallbacks(autoFinish)
        if (game.canAutoFinish()) postDelayed(autoFinish, 120)
    }

    private fun resetDrag() {
        dragFrom = null
        dragIndex = -1
        dragging = false
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        gap = w * 0.012f
        cw = (w - gap * 8) / 7
        ch = cw * 1.45f
        topY = gap * 2
        tabY = topY + ch + gap * 3
    }

    // ---------- posições ----------

    private fun pileX(col: Int) = gap + col * (cw + gap)

    // cartas viradas visíveis em leque e posição de cada uma
    private fun fanVisible(): Int = minOf(game.waste.size, maxOf(1, game.wasteFan), if (game.drawCount == 3) 3 else 1)
    private fun fanStep() = (cw + gap) * 0.5f
    private fun wasteX(i: Int): Float {
        val first = game.waste.size - fanVisible()
        return pileX(1) + (i - first).coerceAtLeast(0) * fanStep()
    }

    private fun columnOffsets(t: Int): Pair<Float, Float> {
        val p = game.tableau[t]
        var d = ch * 0.12f
        var u = ch * 0.28f
        val downs = p.count { !it.faceUp }
        val ups = (p.size - downs - 1).coerceAtLeast(0)
        val need = downs * d + ups * u
        val avail = height - tabY - ch - gap
        if (need > avail && need > 0f && avail > 0f) {
            val k = avail / need
            d *= k
            u *= k
        }
        return d to u
    }

    private fun tableauY(t: Int, i: Int): Float {
        val (d, u) = columnOffsets(t)
        val p = game.tableau[t]
        var y = tabY
        for (j in 0 until i) y += if (p[j].faceUp) u else d
        return y
    }

    private fun cardPos(ref: PileRef, i: Int): Pair<Float, Float> = when (ref.type) {
        PileType.STOCK -> pileX(0) to topY
        PileType.WASTE -> wasteX(i) to topY
        PileType.FOUNDATION -> pileX(3 + ref.index) to topY
        PileType.TABLEAU -> pileX(ref.index) to tableauY(ref.index, i)
    }

    private fun columnAt(x: Float): Int {
        for (c in 0 until 7) if (x >= pileX(c) - gap / 2 && x <= pileX(c) + cw + gap / 2) return c
        return -1
    }

    private fun hitTest(x: Float, y: Float): Pair<PileRef, Int>? {
        val col = columnAt(x)
        if (col < 0) return null
        if (y >= topY && y <= topY + ch) {
            return when (col) {
                0 -> PileRef(PileType.STOCK) to -1
                1, 2 -> {
                    val last = game.waste.lastIndex
                    if (last >= 0 && x >= wasteX(last) && x <= wasteX(last) + cw) PileRef(PileType.WASTE) to last else null
                }
                else -> {
                    val f = game.foundations[col - 3]
                    if (f.isNotEmpty()) PileRef(PileType.FOUNDATION, col - 3) to f.lastIndex else null
                }
            }
        }
        val p = game.tableau[col]
        for (i in p.indices.reversed()) {
            val cy = tableauY(col, i)
            if (y >= cy && y <= cy + ch) return PileRef(PileType.TABLEAU, col) to i
        }
        return null
    }

    private fun dropTarget(cx: Float, cy: Float): PileRef? {
        val col = columnAt(cx)
        if (col < 0) return null
        return if (cy < tabY - gap) {
            if (col >= 3) PileRef(PileType.FOUNDATION, col - 3) else null
        } else PileRef(PileType.TABLEAU, col)
    }

    // ---------- desenho ----------

    private fun drawCard(c: Canvas, card: Card, x: Float, y: Float) {
        val r = RectF(x, y, x + cw, y + ch)
        val rad = cw * 0.1f
        if (card.faceUp) {
            c.drawRoundRect(r, rad, rad, faceP)
            c.drawRoundRect(r, rad, rad, borderP)
            textP.color = if (card.isRed) red else black
            textP.textAlign = Paint.Align.LEFT
            textP.textSize = cw * 0.30f
            c.drawText(ranks[card.rank], x + cw * 0.08f, y + cw * 0.32f, textP)
            textP.textAlign = Paint.Align.RIGHT
            textP.textSize = cw * 0.26f
            c.drawText(suits[card.suit], x + cw * 0.93f, y + cw * 0.30f, textP)
            textP.textAlign = Paint.Align.CENTER
            textP.textSize = cw * 0.62f
            c.drawText(suits[card.suit], x + cw / 2, y + ch * 0.74f, textP)
        } else {
            c.drawRoundRect(r, rad, rad, backP)
            val inset = cw * 0.1f
            c.drawRoundRect(RectF(x + inset, y + inset, x + cw - inset, y + ch - inset), rad / 2, rad / 2, backLineP)
            c.drawRoundRect(r, rad, rad, borderP)
        }
    }

    private fun drawEmpty(c: Canvas, x: Float, y: Float, label: String) {
        val rad = cw * 0.1f
        c.drawRoundRect(RectF(x, y, x + cw, y + ch), rad, rad, emptyP)
        if (label.isNotEmpty()) {
            hintP.textSize = cw * 0.45f
            c.drawText(label, x + cw / 2, y + ch / 2 + cw * 0.16f, hintP)
        }
    }

    private fun isDragged(ref: PileRef, i: Int) = dragging && dragFrom == ref && i >= dragIndex

    override fun onDraw(c: Canvas) {
        if (cw <= 0f) return

        // monte
        if (game.stock.isNotEmpty()) drawCard(c, game.stock.last(), pileX(0), topY)
        else drawEmpty(c, pileX(0), topY, if (game.waste.isNotEmpty()) "↻" else "")

        // cartas viradas
        val wasteRef = PileRef(PileType.WASTE)
        if (game.waste.isEmpty()) drawEmpty(c, pileX(1), topY, "")
        else {
            val first = (game.waste.size - fanVisible()).coerceAtLeast(0)
            if (first > 0) drawCard(c, game.waste[first - 1], pileX(1), topY)
            for (i in first until game.waste.size) {
                if (isDragged(wasteRef, i)) break
                drawCard(c, game.waste[i], wasteX(i), topY)
            }
        }

        // pilhas finais
        for (f in 0 until 4) {
            val p = game.foundations[f]
            val ref = PileRef(PileType.FOUNDATION, f)
            val top = if (isDragged(ref, p.lastIndex)) p.lastIndex - 1 else p.lastIndex
            if (top >= 0) drawCard(c, p[top], pileX(3 + f), topY)
            else drawEmpty(c, pileX(3 + f), topY, "A")
        }

        // colunas
        for (t in 0 until 7) {
            val p = game.tableau[t]
            val ref = PileRef(PileType.TABLEAU, t)
            if (p.isEmpty()) drawEmpty(c, pileX(t), tabY, "K")
            for (i in p.indices) {
                if (isDragged(ref, i)) break
                drawCard(c, p[i], pileX(t), tableauY(t, i))
            }
        }

        // cartas a ser arrastadas
        val from = dragFrom
        if (dragging && from != null) {
            val src = game.pile(from)
            val off = ch * 0.28f
            for (i in dragIndex until src.size) {
                drawCard(c, src[i], touchX - grabDx, touchY - grabDy + (i - dragIndex) * off)
            }
        }

        if (game.isWon()) {
            val boxH = cw * 2.2f
            val top = height / 2f - boxH / 2
            c.drawRoundRect(RectF(gap * 4, top, width - gap * 4, top + boxH), cw * 0.2f, cw * 0.2f, overlayP)
            winP.textSize = cw * 0.55f
            c.drawText("Parabéns, ganhaste!", width / 2f, top + boxH * 0.45f, winP)
            winP.textSize = cw * 0.28f
            c.drawText("Toca em «Novo jogo» para jogar outra vez", width / 2f, top + boxH * 0.75f, winP)
        }
    }

    // ---------- toques ----------

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x
                downY = e.y
                dragging = false
                val hit = hitTest(e.x, e.y)
                dragFrom = hit?.first
                dragIndex = hit?.second ?: -1
                if (hit != null) {
                    val (px, py) = cardPos(hit.first, hit.second)
                    grabDx = e.x - px
                    grabDy = e.y - py
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val from = dragFrom
                if (from != null) {
                    if (!dragging && hypot(e.x - downX, e.y - downY) > slop &&
                        from.type != PileType.STOCK && game.canPick(from, dragIndex)
                    ) dragging = true
                    if (dragging) {
                        touchX = e.x
                        touchY = e.y
                        invalidate()
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                val from = dragFrom
                if (from != null) {
                    if (dragging) {
                        val cx = e.x - grabDx + cw / 2
                        val cy = e.y - grabDy + ch / 2
                        val target = dropTarget(cx, cy)
                        if (target != null) game.move(from, dragIndex, target)
                    } else if (from.type == PileType.STOCK) {
                        game.drawFromStock()
                    } else {
                        game.autoMove(from, dragIndex)
                    }
                }
                resetDrag()
                update()
            }
            MotionEvent.ACTION_CANCEL -> {
                resetDrag()
                invalidate()
            }
        }
        return true
    }
}
