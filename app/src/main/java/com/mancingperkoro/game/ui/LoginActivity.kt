package com.mancingperkoro.game.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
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
import android.widget.CheckBox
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
    private lateinit var gmInput: EditText
    private lateinit var termsCheck: CheckBox
    private lateinit var errorText: TextView
    private lateinit var serverButton: Button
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

    private fun rounded(color: Int, radiusDp: Int, strokeColor: Int? = null): GradientDrawable {
        val d = GradientDrawable()
        d.shape = GradientDrawable.RECTANGLE
        d.cornerRadius = dp(radiusDp).toFloat()
        d.setColor(color)
        if (strokeColor != null) d.setStroke(dp(1.5f.toInt()), strokeColor)
        return d
    }

    private fun buildContent(): View {
        val root = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.parseColor("#0F3B4A"))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#0F3B4A"), Color.parseColor("#1D5F72"), Color.parseColor("#3E7532"))
            )
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }

        val title = TextView(this).apply {
            text = "Mancing Perkoro"
            textSize = 26f
            setTextColor(Color.parseColor("#FFE08A"))
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        val tagline = TextView(this).apply {
            text = "Mancing bareng di satu kolam. Santai aja, kayak zaman dulu."
            textSize = 12.5f
            setTextColor(Color.parseColor("#D6EEF6"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(6))
        }
        column.addView(title)
        column.addView(tagline)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.argb(225, 10, 36, 48), 18, Color.argb(70, 255, 255, 255))
            setPadding(dp(18), dp(10), dp(18), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { gravity = Gravity.CENTER_HORIZONTAL }
        }

        usernameInput = EditText(this).apply {
            hint = "Nama pancing (3-16 huruf/angka)"
            textSize = 14f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#9CC7D6"))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            background = rounded(Color.argb(210, 8, 34, 46), 10, Color.argb(90, 255, 255, 255))
            setPadding(dp(12), dp(6), dp(12), dp(6))
            isSingleLine = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }
        passwordInput = EditText(this).apply {
            hint = "Sandi (minimal 6 karakter)"
            textSize = 14f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#9CC7D6"))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            background = rounded(Color.argb(210, 8, 34, 46), 10, Color.argb(90, 255, 255, 255))
            setPadding(dp(12), dp(6), dp(12), dp(6))
            isSingleLine = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }
        gmInput = EditText(this).apply {
            hint = "Kode GM (khusus pemilik Ko_Tetsoe)"
            textSize = 14f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#9CC7D6"))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            background = rounded(Color.argb(210, 8, 34, 46), 10, Color.argb(90, 255, 255, 255))
            setPadding(dp(12), dp(6), dp(12), dp(6))
            isSingleLine = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }

        val termsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        termsCheck = CheckBox(this).apply {
            setTextColor(Color.parseColor("#D6EEF6"))
            buttonTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#FFD86B"))
        }
        val termsLabel = TextView(this).apply {
            text = "Saya setuju dengan syarat & ketentuan"
            textSize = 12.5f
            setTextColor(Color.parseColor("#D6EEF6"))
            setOnClickListener { showTerms() }
        }
        termsRow.addView(termsCheck, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(30)))
        termsRow.addView(termsLabel)

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        loginButton = Button(this).apply {
            text = "Masuk"
            textSize = 15f
            setTextColor(Color.WHITE)
            background = rounded(Color.parseColor("#2F9BD6"), 12)
            setOnClickListener { submit(register = false) }
        }
        registerButton = Button(this).apply {
            text = "Daftar"
            textSize = 15f
            setTextColor(Color.parseColor("#3A2200"))
            background = rounded(Color.parseColor("#F2B134"), 12)
            setOnClickListener { submit(register = true) }
        }
        val lpBtn = LinearLayout.LayoutParams(0, dp(40), 1f)
        buttonRow.addView(loginButton, lpBtn)
        buttonRow.addView(registerButton, LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginStart = dp(10) })

        errorText = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#FFB4A8"))
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        }

        serverButton = Button(this).apply {
            stateListAnimator = null
            text = "Server: ${session.serverUrl}"
            textSize = 10.5f
            setTextColor(Color.parseColor("#A9D8EA"))
            background = rounded(Color.argb(90, 255, 255, 255), 10)
            minimumHeight = 0
            setOnClickListener { showServerDialog() }
        }

        card.addView(usernameInput, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(5) })
        card.addView(passwordInput, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(5) })
        card.addView(gmInput, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(3) })
        card.addView(termsRow)
        card.addView(errorText, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        card.addView(buttonRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) })
        card.addView(serverButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(4)
        })

        column.addView(card, LinearLayout.LayoutParams(dp(470), LinearLayout.LayoutParams.WRAP_CONTENT))
        val note = TextView(this).apply {
            text = "Uang cuma didapat dari jual ikan dan hasil ladang. Gak ada top up, gak ada judi."
            textSize = 10.5f
            setTextColor(Color.parseColor("#BFE3F0"))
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

    private fun showTerms() {
        AlertDialog.Builder(this)
            .setTitle("Syarat & Ketentuan Mancing Perkoro")
            .setMessage(
                "1. Satu akun untuk satu orang. Nama Ko_Tetsoe khusus pemilik game.\n\n" +
                    "2. Uang cuma bisa didapat dari jual ikan dan jual hasil ladang. Gak ada top up, gak ada beli koin, gak ada bonus harian.\n\n" +
                    "3. Gak ada judi, kartu, atau permainan uang di game ini.\n\n" +
                    "4. Jaga sopan santun di chat. GM bisa mute, kick, atau ban akun yang bikin rusuh.\n\n" +
                    "5. Data akun (level, uang, ikan, item, teman, chat) disimpan di server game.\n\n" +
                    "6. Akun yang melanggar bisa dibanned tanpa pemberitahuan dulu.\n\n" +
                    "Main santai aja, bro. Ikan di kolam gak ke mana-mana."
            )
            .setPositiveButton("Ngerti") { d, _ ->
                termsCheck.isChecked = true
                d.dismiss()
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun showServerDialog() {
        val input = EditText(this).apply {
            setText(session.serverUrl)
            setHint("https://nama-worker.workers.dev")
            setSingleLine()
        }
        AlertDialog.Builder(this)
            .setTitle("Alamat server")
            .setMessage("Isi alamat server Mancing Perkoro yang sudah di-deploy.")
            .setView(input)
            .setPositiveButton("Simpan") { _, _ ->
                session.updateServerUrl(input.text.toString())
                serverButton.text = "Server: ${session.serverUrl}"
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun submit(register: Boolean) {
        if (busy) return
        val username = usernameInput.text.toString().trim()
        val password = passwordInput.text.toString()
        if (username.length < 3 || username.length > 16 || !username.matches(Regex("[A-Za-z0-9_]+"))) {
            showError("Nama pancing 3-16 karakter, cuma huruf, angka, dan underscore.")
            return
        }
        if (password.length < 6) {
            showError("Sandi minimal 6 karakter ya.")
            return
        }
        if (register && !termsCheck.isChecked) {
            showError("Centang dulu syarat & ketentuannya, bro.")
            return
        }
        setBusy(true, if (register) "Bikin akun dulu..." else "Masuk ke kolam...")
        val gmCode = gmInput.text.toString()
        io.execute {
            try {
                val resp: JSONObject = if (register) {
                    Api.register(session.serverUrl, username, password, termsCheck.isChecked, gmCode)
                } else {
                    Api.login(session.serverUrl, username, password)
                }
                val token = resp.optString("token")
                val player = resp.optJSONObject("player")?.let { PlayerState.fromJson(it) } ?: PlayerState(username = username)
                if (token.isBlank()) throw ApiException("Server gak ngasih sesi. Coba lagi ya.")
                runOnUiThread {
                    if (isFinishing) return@runOnUiThread
                    session.adoptSession(username, token, player)
                    setBusy(false, "")
                    openGame()
                }
            } catch (e: ApiException) {
                runOnUiThread {
                    setBusy(false, "")
                    showError(e.message ?: "Gagal nyambung ke server.")
                }
            } catch (e: Exception) {
                runOnUiThread {
                    setBusy(false, "")
                    showError("Ada yang aneh pas nyambung. Coba lagi ya.")
                }
            }
        }
    }

    private fun showError(msg: String) {
        errorText.text = msg
    }

    private fun setBusy(value: Boolean, label: String) {
        busy = value
        loginButton.isEnabled = !value
        registerButton.isEnabled = !value
        errorText.text = label
        errorText.setTextColor(if (value) Color.parseColor("#CFEAF5") else Color.parseColor("#FFB4A8"))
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
