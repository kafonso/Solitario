package pt.martim.solitario

// Uma carta: naipe 0..3 (espadas, copas, ouros, paus) e valor 1..13 (Ás a Rei)
class Card(val suit: Int, val rank: Int, var faceUp: Boolean = false) {
    val isRed: Boolean get() = suit == 1 || suit == 2
    fun copy() = Card(suit, rank, faceUp)
}

enum class PileType { STOCK, WASTE, FOUNDATION, TABLEAU }

data class PileRef(val type: PileType, val index: Int = 0)

// Regras do Solitário clássico (Klondike): tirar 1 ou 3 cartas de cada vez
class Klondike {
    val stock = mutableListOf<Card>()        // monte por virar
    val waste = mutableListOf<Card>()        // cartas viradas do monte
    val foundations = List(4) { mutableListOf<Card>() } // pilhas finais (Ás ao Rei)
    val tableau = List(7) { mutableListOf<Card>() }     // as sete colunas

    var moves = 0
        private set

    /** Quantas cartas saem de cada vez que se toca no monte (1 ou 3). */
    var drawCount = 1

    /** Quantas cartas viradas se veem em leque (no modo de 3). */
    var wasteFan = 0
        private set

    private class Snapshot(val piles: List<List<Card>>, val moves: Int, val fan: Int)
    private val history = ArrayDeque<Snapshot>()

    private fun allPiles(): List<MutableList<Card>> = listOf(stock, waste) + foundations + tableau

    fun pile(ref: PileRef): MutableList<Card> = when (ref.type) {
        PileType.STOCK -> stock
        PileType.WASTE -> waste
        PileType.FOUNDATION -> foundations[ref.index]
        PileType.TABLEAU -> tableau[ref.index]
    }

    fun newGame() {
        allPiles().forEach { it.clear() }
        history.clear()
        moves = 0
        wasteFan = 0
        val deck = (0 until 4).flatMap { s -> (1..13).map { r -> Card(s, r) } }.shuffled().toMutableList()
        for (i in 0 until 7) {
            for (j in i until 7) tableau[j].add(deck.removeAt(deck.lastIndex))
        }
        tableau.forEach { it.last().faceUp = true }
        stock.addAll(deck)
    }

    private fun save() {
        history.addLast(Snapshot(allPiles().map { p -> p.map { it.copy() } }, moves, wasteFan))
        if (history.size > 300) history.removeFirst()
    }

    fun undo(): Boolean {
        val s = history.removeLastOrNull() ?: return false
        allPiles().zip(s.piles).forEach { (p, saved) ->
            p.clear()
            p.addAll(saved)
        }
        moves = s.moves
        wasteFan = s.fan
        return true
    }

    // Toque no monte: vira uma carta, ou volta a pôr as cartas viradas no monte
    fun drawFromStock(): Boolean {
        if (stock.isEmpty() && waste.isEmpty()) return false
        save()
        if (stock.isEmpty()) {
            while (waste.isNotEmpty()) {
                val c = waste.removeAt(waste.lastIndex)
                c.faceUp = false
                stock.add(c)
            }
            wasteFan = 0
        } else {
            val n = minOf(drawCount, stock.size)
            repeat(n) {
                val c = stock.removeAt(stock.lastIndex)
                c.faceUp = true
                waste.add(c)
            }
            wasteFan = n
        }
        moves++
        return true
    }

    fun canPick(from: PileRef, index: Int): Boolean {
        val p = pile(from)
        if (index !in p.indices) return false
        return when (from.type) {
            PileType.WASTE, PileType.FOUNDATION -> index == p.lastIndex
            PileType.TABLEAU -> p[index].faceUp
            PileType.STOCK -> false
        }
    }

    fun canPlace(cards: List<Card>, target: PileRef): Boolean {
        if (cards.isEmpty()) return false
        val first = cards.first()
        val dest = pile(target)
        return when (target.type) {
            PileType.FOUNDATION -> cards.size == 1 && (
                if (dest.isEmpty()) first.rank == 1
                else dest.last().suit == first.suit && first.rank == dest.last().rank + 1)
            PileType.TABLEAU ->
                if (dest.isEmpty()) first.rank == 13
                else dest.last().faceUp && dest.last().isRed != first.isRed && first.rank == dest.last().rank - 1
            else -> false
        }
    }

    fun move(from: PileRef, index: Int, to: PileRef): Boolean {
        if (from == to || !canPick(from, index)) return false
        val src = pile(from)
        val cards = src.subList(index, src.size).toList()
        if (!canPlace(cards, to)) return false
        save()
        repeat(cards.size) { src.removeAt(src.lastIndex) }
        pile(to).addAll(cards)
        if (from.type == PileType.WASTE) wasteFan = (wasteFan - 1).coerceAtLeast(if (waste.isEmpty()) 0 else 1)
        if (from.type == PileType.TABLEAU && src.isNotEmpty() && !src.last().faceUp) {
            src.last().faceUp = true
        }
        moves++
        return true
    }

    // Toque numa carta: manda-a para o melhor sítio possível
    fun autoMove(from: PileRef, index: Int): Boolean {
        if (!canPick(from, index)) return false
        val src = pile(from)
        if (index == src.lastIndex && from.type != PileType.FOUNDATION) {
            for (f in 0 until 4) if (move(from, index, PileRef(PileType.FOUNDATION, f))) return true
        }
        val order = (0 until 7).sortedBy { if (tableau[it].isEmpty()) 1 else 0 }
        for (t in order) {
            val to = PileRef(PileType.TABLEAU, t)
            // não vale a pena mudar um Rei de uma coluna vazia para outra coluna vazia
            if (tableau[t].isEmpty() && from.type == PileType.TABLEAU && index == 0) continue
            if (move(from, index, to)) return true
        }
        return false
    }

    fun isWon(): Boolean = foundations.sumOf { it.size } == 52

    // Quando já está tudo à vista, o jogo acaba sozinho
    fun canAutoFinish(): Boolean =
        !isWon() && stock.isEmpty() && waste.isEmpty() && tableau.all { col -> col.all { it.faceUp } }

    fun autoFinishStep(): Boolean {
        for (t in 0 until 7) {
            val col = tableau[t]
            if (col.isEmpty()) continue
            for (f in 0 until 4) {
                if (move(PileRef(PileType.TABLEAU, t), col.lastIndex, PileRef(PileType.FOUNDATION, f))) return true
            }
        }
        return false
    }
}
