package pt.martim.solitario

import android.content.Context
import android.media.MediaPlayer

/** Música de fundo: várias faixas originais tocadas umas a seguir às outras. */
class Musica(private val ctx: Context) {
    private val faixas = intArrayOf(R.raw.musica_cafe, R.raw.musica_praia, R.raw.musica_noite)
    private val nomes = arrayOf("Café", "Praia", "Noite calma")
    private val prefs = ctx.getSharedPreferences("solitario", Context.MODE_PRIVATE)
    private var player: MediaPlayer? = null
    private var atual = prefs.getInt("faixa", 0) % faixas.size

    var ligada: Boolean = prefs.getBoolean("musica", true)
        private set

    val nomeAtual: String get() = nomes[atual]

    private fun tocar(i: Int) {
        player?.release()
        atual = i % faixas.size
        prefs.edit().putInt("faixa", atual).apply()
        player = MediaPlayer.create(ctx, faixas[atual])?.apply {
            setVolume(0.45f, 0.45f)
            setOnCompletionListener { tocar(atual + 1) }
            start()
        }
    }

    /** Muda para a faixa seguinte (por exemplo, num jogo novo). */
    fun proxima() { if (ligada) tocar(atual + 1) else atual = (atual + 1) % faixas.size }

    fun alternar(): Boolean {
        ligada = !ligada
        prefs.edit().putBoolean("musica", ligada).apply()
        if (ligada) retomar() else pausar()
        return ligada
    }

    fun retomar() {
        if (!ligada) return
        val p = player
        if (p == null) tocar(atual) else if (!p.isPlaying) p.start()
    }

    fun pausar() { player?.takeIf { it.isPlaying }?.pause() }

    fun libertar() { player?.release(); player = null }
}
