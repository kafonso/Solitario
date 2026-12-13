package pt.martim.solitario

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var musica: Musica

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(0x08, 0x45, 0x22)

        musica = Musica(this)
        val game = GameView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(0x0B, 0x5E, 0x2E))
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(16, 8, 24, 8)
        }
        val btnNew = Button(this).apply {
            text = "Novo"
            setOnClickListener { game.newGame(); musica.proxima() }
        }
        val btnUndo = Button(this).apply {
            text = "Desfazer"
            setOnClickListener { game.undo() }
        }
        val prefs = getSharedPreferences("solitario", MODE_PRIVATE)
        game.drawCount = prefs.getInt("tirar", 1)
        val btnTirar = Button(this).apply {
            text = if (game.drawCount == 3) "Tirar 3" else "Tirar 1"
            setOnClickListener {
                val n = if (game.drawCount == 3) 1 else 3
                game.drawCount = n
                prefs.edit().putInt("tirar", n).apply()
                text = if (n == 3) "Tirar 3" else "Tirar 1"
                musica.proxima()
            }
        }
        val btnMusica = Button(this).apply {
            text = if (musica.ligada) "♪" else "Sem ♪"
            setOnClickListener { text = if (musica.alternar()) "♪" else "Sem ♪" }
        }
        val info = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 16f
            gravity = Gravity.END
        }
        bar.addView(btnNew, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        bar.addView(btnUndo, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        bar.addView(btnTirar, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        bar.addView(btnMusica, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        bar.addView(info, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))

        game.onStatus = { info.text = it }
        game.refreshStatus()

        root.addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        root.addView(game, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        setContentView(root)
    }

    override fun onResume() { super.onResume(); musica.retomar() }
    override fun onPause() { musica.pausar(); super.onPause() }
    override fun onDestroy() { musica.libertar(); super.onDestroy() }
}
