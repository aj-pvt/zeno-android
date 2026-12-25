package com.zeno.assistant.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.TextView
import android.widget.Toast
import com.zeno.assistant.R
import com.zeno.assistant.audio.AudioCapture
import com.zeno.assistant.core.audio.SpectralAnalyzer
import com.zeno.assistant.core.organism.OrganismState
import com.zeno.assistant.core.organism.Theme
import com.zeno.assistant.core.organism.ToolStatus
import com.zeno.assistant.core.organism.ToolStep
import com.zeno.assistant.haptics.HapticEngine
import com.zeno.assistant.organism.OrganismView

class MainActivity : Activity(), AudioCapture.Listener {
    private lateinit var organism: OrganismView
    private lateinit var stateName: TextView
    private lateinit var stateDescription: TextView
    private lateinit var renderStatus: TextView
    private lateinit var shaderStatus: TextView
    private lateinit var qualityStatus: TextView
    private lateinit var micStatus: TextView
    private lateinit var hapticStatus: TextView
    private lateinit var stateGrid: GridLayout
    private lateinit var themeGrid: GridLayout
    private lateinit var micButton: Button
    private lateinit var hapticButton: Button
    private lateinit var pauseButton: Button
    private lateinit var autoButton: Button
    private lateinit var scaleButton: Button
    private lateinit var stepsButton: Button
    private lateinit var input: EditText
    private lateinit var fonts: Fonts
    private lateinit var haptics: HapticEngine
    private lateinit var capture: AudioCapture
    private val buttons = mutableMapOf<OrganismState, Button>()
    private val themeButtons = mutableMapOf<Theme, Button>()
    private val demoHandler = Handler(Looper.getMainLooper())
    private var demoRunning = false
    private var demoIndex = 0
    private var demoDue = 0L
    private var demoRemaining = 0L
    private var hapticsEnabled = true
    private var micFrameCount = 0L
    private val toolHaptics = mutableSetOf<String>()
    private val demoRunnable = Runnable { advanceDemo() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        fonts = Fonts(assets)
        haptics = HapticEngine(this)
        capture = AudioCapture(this, this)
        hapticsEnabled = getPreferences(Context.MODE_PRIVATE).getBoolean("haptics", true)
        haptics.enabled = hapticsEnabled
        organism = findViewById(R.id.organism)
        stateName = findViewById(R.id.state_name)
        stateDescription = findViewById(R.id.state_description)
        renderStatus = findViewById(R.id.render_status)
        shaderStatus = findViewById(R.id.shader_status)
        qualityStatus = findViewById(R.id.quality_status)
        micStatus = findViewById(R.id.mic_status)
        hapticStatus = findViewById(R.id.haptic_status)
        stateGrid = findViewById(R.id.state_grid)
        themeGrid = findViewById(R.id.theme_grid)
        micButton = findViewById(R.id.mic_button)
        hapticButton = findViewById(R.id.haptic_button)
        pauseButton = findViewById(R.id.pause_button)
        autoButton = findViewById(R.id.quality_auto)
        scaleButton = findViewById(R.id.quality_scale)
        stepsButton = findViewById(R.id.quality_steps)
        input = findViewById(R.id.word_input)
        applyFonts(); applyInsets(); configureWindow(); buildStateButtons(); buildThemeButtons()
        organism.onStateChanged = { updateState(it) }
        organism.onFrame = { frameCount, interval -> if (frameCount % 15L == 0L || !organism.isRendering) updateDiagnostics(interval) }
        organism.onBodyTap = {
            if (organism.hasLongReply) ReplySheet.show(this, fonts, organism.replyText)
            else when (organism.controller.state) {
                OrganismState.DORMANT -> selectState(OrganismState.WAKING)
                OrganismState.SPEAKING -> selectState(OrganismState.INTERRUPTED)
                else -> selectState(OrganismState.DISMISSAL)
            }
        }
        organism.onToolEvent = { step ->
            if (toolHaptics.add(step.id)) haptics.play(OrganismState.EXECUTING_TOOLS.haptic)
        }
        findViewById<Button>(R.id.run_demo).setOnClickListener { runDemo() }
        pauseButton.setOnClickListener { togglePause() }
        findViewById<Button>(R.id.say_button).setOnClickListener {
            val text = input.text.toString().trim()
            if (text.isEmpty()) return@setOnClickListener
            stopDemo(); organism.paused = false; updatePause()
            selectState(OrganismState.SPEAKING, playHaptic = false)
            organism.emitReply(text)
        }
        findViewById<Button>(R.id.transcript_button).setOnClickListener {
            val text = input.text.toString().trim()
            if (text.isEmpty()) { Toast.makeText(this, "Type text first; this is a manual transcript preview.", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
            stopDemo(); organism.paused = false; updatePause(); organism.emitTranscript(text)
        }
        micButton.setOnClickListener { toggleMicrophone() }
        hapticButton.setOnClickListener {
            hapticsEnabled = !hapticsEnabled; haptics.enabled = hapticsEnabled
            getPreferences(Context.MODE_PRIVATE).edit().putBoolean("haptics", hapticsEnabled).apply()
            updateHaptics(); if (hapticsEnabled) haptics.play(OrganismState.LISTENING.haptic)
        }
        autoButton.setOnClickListener { organism.setAutomaticQuality(!organism.quality.automatic); updateQuality() }
        scaleButton.setOnClickListener {
            organism.setResolutionScale(when (organism.quality.scale) { 1f -> .75f; .75f -> .5f; else -> 1f }); updateQuality()
        }
        stepsButton.setOnClickListener {
            organism.setMarchSteps(when (organism.quality.marchSteps) { 80 -> 64; 64 -> 48; else -> 80 }); updateQuality()
        }
        updateHaptics(); updateDiagnostics(0f); updateQuality(); updatePause(); updateState(OrganismState.READY)
    }

    override fun onResume() { super.onResume(); organism.resumeRendering(); if (demoRunning && !organism.paused) scheduleDemo(demoRemaining) }
    override fun onPause() { capture.stop(); pauseDemo(); organism.suspendRendering(); super.onPause() }
    override fun onDestroy() {
        stopDemo(); capture.stop(); organism.onStateChanged = null; organism.onFrame = null; organism.onBodyTap = null; organism.onToolEvent = null
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == MIC_PERMISSION) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startMicrophone()
            else Toast.makeText(this, R.string.mic_denied, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onStarted() {
        micButton.isEnabled = true; micStatus.text = getString(R.string.mic_on); micButton.text = getString(R.string.mic_stop); micButton.contentDescription = getString(R.string.mic_stop)
    }

    override fun onSpectrum(spectrum: SpectralAnalyzer.Spectrum) {
        organism.setMicrophoneEnergy(spectrum.low, spectrum.mid, spectrum.high)
        if (++micFrameCount % 4L == 0L) micStatus.text = getString(R.string.mic_levels, spectrum.low, spectrum.mid, spectrum.high)
    }

    override fun onStopped() {
        micButton.isEnabled = true; micStatus.text = getString(R.string.mic_off); micButton.text = getString(R.string.mic_start); micButton.contentDescription = getString(R.string.mic_start)
        organism.setMicrophoneEnergy(0f, 0f, 0f)
    }

    override fun onError(message: String) {
        micButton.isEnabled = true; micStatus.text = getString(R.string.mic_off); micButton.text = getString(R.string.mic_start)
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun toggleMicrophone() { if (capture.isRunning) stopMicrophone() else startMicrophone() }
    private fun stopMicrophone() { micStatus.text = getString(R.string.mic_stopping); micButton.isEnabled = false; capture.stop() }
    private fun startMicrophone() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), MIC_PERMISSION); return
        }
        stopDemo(); selectState(OrganismState.LISTENING); capture.start()
    }

    private fun selectState(state: OrganismState, playHaptic: Boolean = true) {
        stopDemo()
        if (state != OrganismState.LISTENING && capture.isRunning) stopMicrophone()
        if (organism.paused && !organism.physics.reducedMotion) { organism.paused = false; updatePause() }
        organism.setState(state)
        if (playHaptic) haptics.play(state.haptic)
    }

    private fun updateState(state: OrganismState) {
        stateName.text = state.label.uppercase()
        stateDescription.text = if (demoRunning) getString(R.string.demo_preview) else "${getString(R.string.manual_preview)}\n${state.description}"
        for ((key, button) in buttons) { button.isSelected = key == state; button.background = chipBackground(key == state) }
        if (state != OrganismState.EXECUTING_TOOLS) toolHaptics.clear()
        if (state != OrganismState.LISTENING && capture.isRunning) stopMicrophone()
    }

    private fun buildStateButtons() {
        for (state in OrganismState.entries) {
            val button = button(state.label, "Preview ${state.label} state") { selectState(state) }
            addGridButton(stateGrid, button); buttons[state] = button
        }
    }

    private fun buildThemeButtons() {
        for (theme in Theme.entries) {
            val button = button(theme.label, "Use ${theme.label} colour") {
                organism.setTheme(theme); updateThemes(); if (hapticsEnabled) haptics.play(OrganismState.READY.haptic)
            }
            addGridButton(themeGrid, button); themeButtons[theme] = button
        }
        updateThemes()
    }

    private fun button(label: String, description: String, click: () -> Unit): Button = Button(this).apply {
        text = label; contentDescription = description; typeface = fonts.label
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f); isAllCaps = false
        minHeight = dp(48); minimumHeight = dp(48); minWidth = 0; minimumWidth = 0
        setPadding(dp(4), dp(3), dp(4), dp(3)); setTextColor(0xFFF1EEE6.toInt()); background = chipBackground(false)
        setOnClickListener { click() }
    }

    private fun addGridButton(grid: GridLayout, button: Button) {
        val params = GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(GridLayout.UNDEFINED, 1f)).apply {
            width = 0; height = dp(48); setMargins(dp(3), dp(3), dp(3), dp(3))
        }
        grid.addView(button, params)
    }

    private fun chipBackground(selected: Boolean): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(6).toFloat(); setColor(if (selected) 0xFF222222.toInt() else 0xFF17191C.toInt())
        setStroke(dp(1), if (selected) 0xFF555555.toInt() else 0xFF2A2C30.toInt())
    }

    private fun updateThemes() {
        for ((theme, button) in themeButtons) { button.isSelected = theme == organism.physics.theme; button.background = chipBackground(theme == organism.physics.theme) }
    }

    private fun updateDiagnostics(interval: Float) {
        renderStatus.text = if (organism.isRendering && interval > 0f) getString(R.string.render_active, interval) else getString(R.string.render_idle)
        shaderStatus.text = organism.shaderStatus
        updateQuality()
    }

    private fun updateQuality() {
        autoButton.text = getString(if (organism.quality.automatic) R.string.auto_quality else R.string.manual_quality)
        scaleButton.text = "Scale ${String.format("%.2f", organism.quality.scale)}"
        stepsButton.text = "Steps ${organism.quality.marchSteps}"
        qualityStatus.text = "QUALITY / ${if (organism.quality.automatic) "AUTO" else "MANUAL"} / scale ${String.format("%.2f", organism.quality.scale)} / ${organism.quality.marchSteps} steps${if (organism.physics.reducedMotion) " / REDUCED MOTION" else ""}"
    }

    private fun updateHaptics() {
        hapticStatus.text = if (hapticsEnabled) "HAPTICS / ${haptics.primitiveSupport}" else getString(R.string.haptics_off)
        hapticButton.text = getString(if (hapticsEnabled) R.string.haptics_on else R.string.haptics_off)
        hapticButton.contentDescription = if (hapticsEnabled) "Disable haptics" else "Enable haptics"
    }

    private fun togglePause() {
        organism.paused = !organism.paused
        if (organism.paused) pauseDemo() else if (demoRunning) scheduleDemo(demoRemaining)
        updatePause(); updateDiagnostics(organism.lastFrameIntervalMs)
    }

    private fun updatePause() { pauseButton.text = getString(if (organism.paused) R.string.play else R.string.pause) }

    private fun runDemo() {
        if (capture.isRunning) stopMicrophone()
        stopDemo(); demoRunning = true; demoIndex = 0; toolHaptics.clear(); organism.paused = false; updatePause(); demoStep()
    }

    private fun demoStep() {
        val state = demoFlow[demoIndex].first
        organism.setState(state)
        when (state) {
            OrganismState.LISTENING -> organism.emitTranscript("turn on the flashlight and set a ten minute timer")
            OrganismState.EXECUTING_TOOLS -> {
                organism.reportToolStep(ToolStep("demo-flashlight", "Flashlight", ToolStatus.SUCCESS))
                organism.reportToolStep(ToolStep("demo-timer", "Timer", ToolStatus.SUCCESS, "10:00"))
            }
            OrganismState.SPEAKING -> organism.emitReply("Done! Flashlight’s on, and your ten minutes start right now.")
            else -> Unit
        }
        updateState(state)
        scheduleDemo((demoFlow[demoIndex].second * 1000).toLong())
    }

    private fun advanceDemo() {
        if (!demoRunning || organism.paused) return
        if (++demoIndex >= demoFlow.size) { stopDemo(); organism.setState(OrganismState.READY); return }
        demoStep()
    }

    private fun scheduleDemo(delay: Long) {
        demoHandler.removeCallbacks(demoRunnable); demoRemaining = delay.coerceAtLeast(0L); demoDue = SystemClock.uptimeMillis() + demoRemaining
        if (demoRunning && !organism.paused) demoHandler.postDelayed(demoRunnable, demoRemaining)
    }

    private fun pauseDemo() {
        if (!demoRunning) return
        demoRemaining = (demoDue - SystemClock.uptimeMillis()).coerceAtLeast(0L); demoHandler.removeCallbacks(demoRunnable)
    }

    private fun stopDemo() {
        demoHandler.removeCallbacks(demoRunnable); demoRunning = false; demoRemaining = 0L
        if (::stateDescription.isInitialized) stateDescription.text = "${getString(R.string.manual_preview)}\n${organism.controller.state.description}"
    }

    private fun applyFonts() {
        for (id in listOf(R.id.state_name, R.id.state_description, R.id.run_demo, R.id.pause_button, R.id.say_button, R.id.transcript_button, R.id.mic_button, R.id.haptic_button, R.id.quality_auto, R.id.quality_scale, R.id.quality_steps)) findViewById<TextView>(id).typeface = fonts.label
        for (id in listOf(R.id.render_status, R.id.shader_status, R.id.quality_status, R.id.mic_status, R.id.haptic_status)) findViewById<TextView>(id).typeface = fonts.telemetry
        input.typeface = fonts.body
    }

    private fun configureWindow() {
        window.statusBarColor = 0xFF0E0F11.toInt(); window.navigationBarColor = 0xFF0E0F11.toInt()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) window.setDecorFitsSystemWindows(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val attributes = window.attributes; attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES; window.attributes = attributes
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = window.decorView.systemUiVisibility and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
        }
    }

    private fun applyInsets() {
        val root = findViewById<View>(R.id.root)
        root.setOnApplyWindowInsetsListener { view, insets ->
            val top: Int; val bottom: Int; val left: Int; val right: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                top = bars.top; bottom = bars.bottom; left = bars.left; right = bars.right
            } else {
                @Suppress("DEPRECATION")
                top = insets.systemWindowInsetTop
                @Suppress("DEPRECATION")
                bottom = insets.systemWindowInsetBottom
                @Suppress("DEPRECATION")
                left = insets.systemWindowInsetLeft
                @Suppress("DEPRECATION")
                right = insets.systemWindowInsetRight
            }
            view.setPadding(dp(12) + left, dp(12) + top, dp(12) + right, dp(12) + bottom); insets
        }
        root.requestApplyInsets()
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private companion object {
        const val MIC_PERMISSION = 1001
        val demoFlow = listOf(
            OrganismState.DORMANT to .8f, OrganismState.WAKING to .8f, OrganismState.READY to .8f,
            OrganismState.LISTENING to 3.4f, OrganismState.UNDERSTANDING to .7f, OrganismState.PROCESSING to 2f,
            OrganismState.EXECUTING_TOOLS to 2f, OrganismState.SPEAKING to 4f, OrganismState.COMPLETED to 2f,
            OrganismState.DISMISSAL to 1.4f, OrganismState.DORMANT to 1f,
        )
    }
}
