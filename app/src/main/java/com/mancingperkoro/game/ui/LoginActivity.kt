package com.mancingperkoro.game.ui

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.mancingperkoro.game.model.PlayerState
import com.mancingperkoro.game.net.Api
import com.mancingperkoro.game.net.ApiException
import com.mancingperkoro.game.net.GameSession
import org.json.JSONObject
import java.util.concurrent.Executors

/** Login and registration screen. Accounts live on the Mancing Perkoro server. */
class LoginActivity : Activity() {
    private lateinit var session: GameSession
    private lateinit var usernameInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var errorText: TextView
    private lateinit var loginButton: Button
    private lateinit var registerButton: Button
    private val io = Executors.newSingleThreadExecutor()
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = GameSession(this)
        if (session.hasSavedLogin()) {
            openGame()
            return
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) window.setDecorFitsSystemWindows(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        setContentView(buildContent())
        hideSystemBars()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

    private fun assetDrawable(path: String): BitmapDrawable? {
        return try {
            assets.open(path).use { BitmapFactory.decodeStream(it) }?.let { BitmapDrawable(resources, it) }
        } catch (_: Exception) {
            null
        }
    }

    private fun rounded(color: Int, radiusDp: Int, strokeColor: Int? = null): android.graphics.drawable.Drawable {
        return assetDrawable("kit/a3/card/cb.png")
            ?: assetDrawable("kit/a3/card/cb2.png")
            ?: GradientDrawable().apply { shape = GradientDrawable.RECTANGLE; cornerRadius = dp(radiusDp).toFloat(); setColor(color) }
    }

    private fun buildContent(): View {
        val root = ScrollView(this).apply {
            isFillViewport = true
            background = assetDrawable("kit/a3/bg/10.png")
            setBackgroundColor(Color.parseColor("#BFE6F5"))
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }

        val title = TextView(this).apply {
            text = "Mancing Perkoro"
            textSize = 26f
            setTextColor(Color.parseColor("#5A3A00"))
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        val tagline = TextView(this).apply {
            text = "Mancing bareng di satu kolam. Santai aja."
            textSize = 12.5f
            setTextColor(Color.parseColor("#1D3B2A"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(6))
        }
        column.addView(title)
        column.addView(tagline)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = assetDrawable("kit/a3/card/cb2.png") ?: rounded(Color.argb(235, 255, 252, 240), 18, null)
            setPadding(dp(18), dp(14), dp(18), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { gravity = Gravity.CENTER_HORIZONTAL }
        }

        usernameInput = EditText(this).apply {
            hint = "Username (3-16 huruf, angka, garis bawah)"
            textSize = 14f
            setTextColor(Color.parseColor("#24323C"))
            setHintTextColor(Color.parseColor("#6C7C86"))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            background = assetDrawable("kit/a3/card/cb.png") ?: rounded(Color.WHITE, 10, null)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            isSingleLine = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }
        passwordInput = EditText(this).apply {
            hint = "Password (minimal 4 karakter)"
            textSize = 14f
            setTextColor(Color.parseColor("#24323C"))
            setHintTextColor(Color.parseColor("#6C7C86"))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            background = assetDrawable("kit/a3/card/cb.png") ?: rounded(Color.WHITE, 10, null)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            isSingleLine = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        loginButton = Button(this).apply {
            text = "Login"
            textSize = 15f
            setTextColor(Color.parseColor("#12364A"))
            background = assetDrawable("kit/a3/card/cb.png")
            setOnClickListener { submit(register = false) }
        }
        registerButton = Button(this).apply {
            text = "Daftar"
            textSize = 15f
            setTextColor(Color.parseColor("#3A2200"))
            background = assetDrawable("kit/a3/card/cb2.png")
            setOnClickListener { submit(register = true) }
        }
        buttonRow.addView(loginButton, LinearLayout.LayoutParams(0, dp(40), 1f))
        buttonRow.addView(registerButton, LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginStart = dp(10) })

        errorText = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#B03A2E"))
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        }

        card.addView(usernameInput, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(5) })
        card.addView(passwordInput, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(3) })
        card.addView(errorText, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        card.addView(buttonRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) })

        column.addView(card, LinearLayout.LayoutParams(dp(470), LinearLayout.LayoutParams.WRAP_CONTENT))
        val note = TextView(this).apply {
            text = "Uang hanya didapat dari jual ikan dan hasil ladang. Tidak ada top up, tidak ada judi."
            textSize = 10.5f
            setTextColor(Color.parseColor("#1D3B2A"))
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        }
        column.addView(note)
        root.addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        return root
    }

    private fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                )
        }
    }

    private fun submit(register: Boolean) {
        if (busy) return
        val username = usernameInput.text.toString().trim()
        val password = passwordInput.text.toString()
        val usernameError = validateUsername(username)
        if (usernameError != null) {
            showError(usernameError)
            return
        }
        if (password.length < 4) {
            showError("password minimal 4 karakter")
            return
        }
        setBusy(true, if (register) "Membuat akun..." else "Masuk ke akun...")
        io.execute {
            try {
                val resp: JSONObject = if (register) {
                    Api.register(session.serverUrl, username, password)
                } else {
                    Api.login(session.serverUrl, username, password)
                }
                val token = resp.optString("token")
                val player = resp.optJSONObject("player")?.let { PlayerState.fromJson(it) } ?: PlayerState(username = username)
                if (token.isBlank()) throw ApiException("Server tidak memberi sesi. Coba lagi.")
                runOnUiThread {
                    if (isFinishing) return@runOnUiThread
                    session.adoptSession(username, token, player)
                    setBusy(false, "")
                    openGame()
                }
            } catch (e: ApiException) {
                runOnUiThread {
                    setBusy(false, "")
                    showError(e.message ?: "Gagal terhubung ke server.")
                }
            } catch (e: Exception) {
                runOnUiThread {
                    setBusy(false, "")
                    showError("Terjadi kesalahan saat terhubung. Coba lagi.")
                }
            }
        }
    }

    private fun validateUsername(username: String): String? {
        if (username.length < 3) return "username minimal 3 karakter"
        if (username.length > 16) return "username maksimal 16 karakter"
        if (!username.matches(Regex("[A-Za-z0-9_]+"))) return "username hanya boleh huruf, angka, dan garis bawah"
        return null
    }

    private fun showError(msg: String) {
        errorText.text = msg
    }

    private fun setBusy(value: Boolean, label: String) {
        busy = value
        loginButton.isEnabled = !value
        registerButton.isEnabled = !value
        errorText.text = label
        errorText.setTextColor(if (value) Color.parseColor("#1D5F72") else Color.parseColor("#B03A2E"))
    }

    private fun openGame() {
        startActivity(Intent(this, GameActivity::class.java))
        finish()
    }

    override fun onDestroy() {
        io.shutdownNow()
        super.onDestroy()
    }
}
