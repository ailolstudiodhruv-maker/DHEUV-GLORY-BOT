package com.dhruv.glorybot

import android.Manifest
import android.animation.Animator
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.OpenableColumns
import android.text.SpannableStringBuilder
import android.util.TypedValue
import android.view.KeyEvent
import android.view.View
import android.graphics.Color
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Toast
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView
import java.io.File

class MainActivity : Activity(), ConsoleBus.Listener {
    private lateinit var scroll: ScrollView
    private lateinit var console: TextView
    private lateinit var input: EditText
    private lateinit var btnStop: Button
    private lateinit var panelHome: View
    private lateinit var panelBots: View
    private lateinit var panelGuild: View
    private lateinit var panelConsole: View
    private lateinit var etGuild: EditText

    private val sb = SpannableStringBuilder()
    private var parser = AnsiParser()
    private var sizeSp = 8.5f
    private val anims = mutableListOf<Animator>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        scroll = findViewById(R.id.scroll)
        console = findViewById(R.id.console)
        input = findViewById(R.id.input)
        btnStop = findViewById(R.id.btnStop)
        panelHome = findViewById(R.id.panelHome)
        panelBots = findViewById(R.id.panelBots)
        panelGuild = findViewById(R.id.panelGuild)
        panelConsole = findViewById(R.id.panelConsole)
        etGuild = findViewById(R.id.etGuild)

        findViewById<Button>(R.id.btnStart).setOnClickListener { show(panelBots) }
        findViewById<Button>(R.id.btnImport).setOnClickListener { pickFiles() }
        findViewById<Button>(R.id.btnBotsBack).setOnClickListener { show(panelHome) }
        findViewById<Button>(R.id.btnContinue).setOnClickListener { onContinue() }
        findViewById<Button>(R.id.btnGuildBack).setOnClickListener { show(panelBots) }
        findViewById<Button>(R.id.btnGo).setOnClickListener { onGo() }
        btnStop.setOnClickListener {
            if (ConsoleBus.running) confirmStop() else show(panelHome)
        }
        findViewById<Button>(R.id.btnSend).setOnClickListener { sendLine() }
        findViewById<Button>(R.id.btnMinus).setOnClickListener { setSize(sizeSp - 0.5f) }
        findViewById<Button>(R.id.btnPlus).setOnClickListener { setSize(sizeSp + 0.5f) }
        input.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_SEND ||
                (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            ) {
                sendLine()
                true
            } else false
        }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        startAnimations()
        animateIn(panelHome)
    }

    private fun loop(a: ValueAnimator): ValueAnimator {
        a.repeatCount = ValueAnimator.INFINITE
        anims.add(a)
        a.start()
        return a
    }

    private fun startAnimations() {
        // spinning logo ring
        val ring = ObjectAnimator.ofFloat(findViewById<View>(R.id.logoRing), View.ROTATION, 0f, 360f)
        ring.duration = 9000
        ring.interpolator = LinearInterpolator()
        loop(ring)

        // neon glow on the title
        val title = findViewById<TextView>(R.id.tvTitle)
        val glowColor = Color.parseColor("#FFB300")
        val glow = ValueAnimator.ofFloat(4f, 26f)
        glow.duration = 1400
        glow.repeatMode = ValueAnimator.REVERSE
        glow.addUpdateListener { title.setShadowLayer(it.animatedValue as Float, 0f, 0f, glowColor) }
        loop(glow)

        // breathing START button
        val pulse = ObjectAnimator.ofPropertyValuesHolder(
            findViewById<View>(R.id.btnStart),
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.04f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.04f)
        )
        pulse.duration = 1100
        pulse.repeatMode = ValueAnimator.REVERSE
        loop(pulse)

        // soft blink on the subtitle and the LIVE label
        val sub = ObjectAnimator.ofFloat(findViewById<View>(R.id.tvSub), View.ALPHA, 1f, 0.45f)
        sub.duration = 1600
        sub.repeatMode = ValueAnimator.REVERSE
        loop(sub)
        val live = ObjectAnimator.ofFloat(findViewById<View>(R.id.tvLive), View.ALPHA, 1f, 0.35f)
        live.duration = 800
        live.repeatMode = ValueAnimator.REVERSE
        loop(live)
    }

    private fun animateIn(p: View) {
        p.animate().cancel()
        p.alpha = 0f
        p.translationY = 48f
        p.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(320)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    override fun onDestroy() {
        for (a in anims) a.cancel()
        anims.clear()
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        ConsoleBus.attach(this)
    }

    override fun onStop() {
        ConsoleBus.detach()
        super.onStop()
    }

    // ---- ConsoleBus.Listener (always on the main thread) ----
    override fun onReplay(history: String) {
        sb.clear()
        sb.clearSpans()
        parser = AnsiParser()
        render(history, true)
    }

    override fun onText(text: String) {
        render(text, false)
    }

    override fun onState(running: Boolean) {
        btnStop.text = if (running) "STOP" else "HOME"
        findViewById<TextView>(R.id.tvLive).text = if (running) "● LIVE" else "○ IDLE"
        if (running) show(panelConsole)
    }

    private fun show(p: View) {
        val wasVisible = p.visibility == View.VISIBLE
        for (v in listOf(panelHome, panelBots, panelGuild, panelConsole)) {
            v.visibility = if (v === p) View.VISIBLE else View.GONE
        }
        if (!wasVisible) animateIn(p)
    }

    private fun onContinue() {
        if (findViewById<RadioButton>(R.id.rbExisting).isChecked) {
            startBot(true, "")
        } else {
            show(panelGuild)
        }
    }

    private fun onGo() {
        val guild = etGuild.text.toString().trim()
        if (guild.isNotEmpty() && !guild.all { it.isDigit() }) {
            Toast.makeText(this, "Guild ID me sirf numbers", Toast.LENGTH_SHORT).show()
            return
        }
        val bots = findViewById<RadioGroup>(R.id.rgBots).checkedRadioButtonId
        val choice = when (bots) {
            R.id.rb1 -> "5"
            R.id.rb8 -> "2"
            R.id.rb16 -> "3"
            else -> "1"
        }
        val server = if (findViewById<RadioGroup>(R.id.rgServer).checkedRadioButtonId == R.id.rbIND) "2" else "1"
        startBot(false, "$choice\n$server\n${if (guild.isEmpty()) "0" else guild}")
    }

    private fun render(text: String, forceBottom: Boolean) {
        val child = scroll.getChildAt(0)
        val atBottom = forceBottom || child == null ||
            child.bottom - (scroll.height + scroll.scrollY) < 120
        parser.feed(sb, text) {
            sb.clear()
            sb.clearSpans()
        }
        if (sb.length > MAX_VIEW_CHARS) {
            var cut = sb.length - MAX_VIEW_CHARS / 2
            while (cut < sb.length && sb[cut] != '\n') cut++
            sb.delete(0, minOf(cut + 1, sb.length))
        }
        console.text = sb
        if (atBottom) scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    // ---- actions ----
    private fun startBot(autoload: Boolean, answers: String) {
        if (ConsoleBus.running) {
            show(panelConsole)
            return
        }
        ConsoleBus.write("\u001b[2J\u001b[H")
        show(panelConsole)
        val i = Intent(this, BotService::class.java)
            .putExtra("autoload", autoload)
            .putExtra("answers", answers)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
    }

    private fun confirmStop() {
        AlertDialog.Builder(this)
            .setTitle("Stop DHRUV?")
            .setMessage("Bot band hoga aur app close ho jayegi.")
            .setPositiveButton("STOP") { _, _ ->
                stopService(Intent(this, BotService::class.java))
                finishAndRemoveTask()
                Process.killProcess(Process.myPid())
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun sendLine() {
        val line = input.text.toString()
        input.setText("")
        if (!ConsoleBus.running) {
            ConsoleBus.write("[not running] press START first\n")
            return
        }
        BotService.sendInput(line)
    }

    private fun setSize(v: Float) {
        sizeSp = v.coerceIn(5f, 16f)
        console.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    }

    private fun pickFiles() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        startActivityForResult(i, REQ_IMPORT)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_IMPORT || resultCode != RESULT_OK || data == null) return
        val uris = mutableListOf<Uri>()
        data.clipData?.let { c -> for (k in 0 until c.itemCount) uris.add(c.getItemAt(k).uri) }
        data.data?.let { uris.add(it) }
        val home = BotService.homeDir(this)
        for (u in uris.distinct()) {
            val name = displayName(u)
            if (name == null || !name.endsWith(".json")) {
                ConsoleBus.write("[import] skipped ${name ?: u} (only .json files)\n")
                continue
            }
            try {
                contentResolver.openInputStream(u)?.use { ins ->
                    File(home, name).outputStream().use { out -> ins.copyTo(out) }
                }
                ConsoleBus.write("[import] OK  $name\n")
            } catch (t: Throwable) {
                ConsoleBus.write("[import] FAILED $name: $t\n")
            }
        }
    }

    private fun displayName(u: Uri): String? {
        var name: String? = null
        contentResolver.query(u, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) name = c.getString(idx)
        }
        return name?.substringAfterLast('/')
    }

    companion object {
        private const val REQ_IMPORT = 42
        private const val MAX_VIEW_CHARS = 60_000
    }
}
