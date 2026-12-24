package com.zeno.assistant.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.Button
import android.widget.GridLayout
import android.widget.TextView
import android.widget.Toast
import com.zeno.assistant.R
import com.zeno.assistant.audio.AudioCapture
import com.zeno.assistant.core.audio.SpectralAnalyzer
import com.zeno.assistant.core.organism.OrganismState
import com.zeno.assistant.haptics.HapticEngine
import com.zeno.assistant.organism.OrganismView

class MainActivity : Activity(), AudioCapture.Listener {
    private lateinit var organism: OrganismView
    private lateinit var stateName: TextView
    private lateinit var stateDescription: TextView
    private lateinit var renderStatus: TextView
    private lateinit var micStatus: TextView
    private lateinit var hapticStatus: TextView
    private lateinit var stateGrid: GridLayout
    private lateinit var micButton: Button
    private lateinit var hapticButton: Button
    private lateinit var fonts: Fonts
    private lateinit var haptics: HapticEngine
    private lateinit var capture: AudioCapture
    private val buttons = mutableMapOf<OrganismState, Button>()
    private var hapticsEnabled = true
    private var micFrameCount = 0L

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
        micStatus = findViewById(R.id.mic_status)
        hapticStatus = findViewById(R.id.haptic_status)
        stateGrid = findViewById(R.id.state_grid)
        micButton = findViewById(R.id.mic_button)
        hapticButton = findViewById(R.id.haptic_button)
        applyFonts()
        applyInsets()
        configureWindow()
        buildStateButtons()
        organism.onStateChanged = { updateState(it) }
        organism.onFrame = { frameCount, interval ->
            if (frameCount % 15L == 0L || !organism.isRendering) updateRenderStatus(interval)
        }
        micButton.setOnClickListener { toggleMicrophone() }
        hapticButton.setOnClickListener {
            hapticsEnabled = !hapticsEnabled
            haptics.enabled = hapticsEnabled
            getPreferences(Context.MODE_PRIVATE).edit().putBoolean("haptics", hapticsEnabled).apply()
            updateHaptics()
            if (hapticsEnabled) haptics.play(OrganismState.LISTENING.haptic)
        }
        organism.setOnClickListener {
            if (organism.controller.state == OrganismState.DORMANT) selectState(OrganismState.WAKING)
            else if (organism.controller.state == OrganismState.SPEAKING) selectState(OrganismState.INTERRUPTED)
            else selectState(OrganismState.DISMISSAL)
        }
        updateHaptics()
        updateRenderStatus(0f)
        selectState(OrganismState.READY, playHaptic = false)
    }

    override fun onResume() {
        super.onResume()
        organism.resumeRendering()
    }

    override fun onPause() {
        capture.stop()
        organism.suspendRendering()
        super.onPause()
    }

    override fun onDestroy() {
        capture.stop()
        organism.onStateChanged = null
        organism.onFrame = null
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
        micButton.isEnabled = true
        micStatus.text = getString(R.string.mic_on)
        micButton.text = getString(R.string.mic_stop)
        micButton.contentDescription = getString(R.string.mic_stop)
    }

    override fun onSpectrum(spectrum: SpectralAnalyzer.Spectrum) {
        organism.setMicrophoneEnergy(spectrum.low, spectrum.mid, spectrum.high)
        if (++micFrameCount % 4L == 0L) micStatus.text = getString(R.string.mic_levels, spectrum.low, spectrum.mid, spectrum.high)
    }

    override fun onStopped() {
        micButton.isEnabled = true
        micStatus.text = getString(R.string.mic_off)
        micButton.text = getString(R.string.mic_start)
        micButton.contentDescription = getString(R.string.mic_start)
    }

    override fun onError(message: String) {
        micButton.isEnabled = true
        micStatus.text = getString(R.string.mic_off)
        micButton.text = getString(R.string.mic_start)
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun toggleMicrophone() {
        if (capture.isRunning) stopMicrophone() else startMicrophone()
    }

    private fun stopMicrophone() {
        micStatus.text = getString(R.string.mic_stopping)
        micButton.isEnabled = false
        capture.stop()
    }

    private fun startMicrophone() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), MIC_PERMISSION)
            return
        }
        selectState(OrganismState.LISTENING)
        capture.start()
    }

    private fun selectState(state: OrganismState, playHaptic: Boolean = true) {
        if (state != OrganismState.LISTENING && capture.isRunning) stopMicrophone()
        organism.setState(state)
        if (playHaptic) haptics.play(state.haptic)
    }

    private fun updateState(state: OrganismState) {
        stateName.text = state.label.uppercase()
        stateDescription.text = state.description
        for ((key, button) in buttons) {
            button.isSelected = key == state
            button.setTextColor(if (key == state) 0xFF080B0A.toInt() else 0xFFBEBFB2.toInt())
            button.background = chipBackground(key == state)
        }
        if (state != OrganismState.LISTENING && capture.isRunning) stopMicrophone()
    }

    private fun buildStateButtons() {
        stateGrid.removeAllViews()
        for (state in OrganismState.entries) {
            val button = Button(this).apply {
                text = state.label
                contentDescription = "Preview ${state.label} state"
                typeface = fonts.label
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                isAllCaps = false
                minHeight = dp(48)
                minimumHeight = dp(48)
                minWidth = 0
                minimumWidth = 0
                setPadding(dp(4), dp(3), dp(4), dp(3))
                background = chipBackground(false)
                setOnClickListener { selectState(state) }
            }
            val params = GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(GridLayout.UNDEFINED, 1f)).apply {
                width = 0
                height = dp(48)
                setMargins(dp(3), dp(3), dp(3), dp(3))
            }
            stateGrid.addView(button, params)
            buttons[state] = button
        }
    }

    private fun chipBackground(selected: Boolean): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(6).toFloat()
        setColor(if (selected) 0xFFC5DF74.toInt() else 0xFF111614.toInt())
        setStroke(dp(1), if (selected) 0xFFC5DF74.toInt() else 0xFF273229.toInt())
    }

    private fun updateRenderStatus(interval: Float) {
        renderStatus.text = if (organism.isRendering) getString(R.string.render_active, interval) else getString(R.string.render_idle)
    }

    private fun updateHaptics() {
        hapticStatus.text = if (hapticsEnabled) haptics.primitiveSupport else getString(R.string.haptics_off)
        hapticButton.text = if (hapticsEnabled) getString(R.string.haptics_on) else getString(R.string.haptics_off)
        hapticButton.contentDescription = if (hapticsEnabled) "Disable haptics" else "Enable haptics"
    }

    private fun applyFonts() {
        findViewById<TextView>(R.id.title).typeface = fonts.display
        findViewById<TextView>(R.id.subtitle).typeface = fonts.body
        findViewById<TextView>(R.id.eyebrow).typeface = fonts.label
        findViewById<TextView>(R.id.header_status).typeface = fonts.telemetry
        findViewById<TextView>(R.id.stage_label).typeface = fonts.telemetry
        findViewById<TextView>(R.id.stage_hint).typeface = fonts.telemetry
        findViewById<TextView>(R.id.state_name).typeface = fonts.label
        findViewById<TextView>(R.id.state_description).typeface = fonts.body
        findViewById<TextView>(R.id.render_status).typeface = fonts.telemetry
        findViewById<TextView>(R.id.mic_status).typeface = fonts.telemetry
        findViewById<TextView>(R.id.haptic_status).typeface = fonts.telemetry
        findViewById<TextView>(R.id.lab_label).typeface = fonts.label
        micButton.typeface = fonts.label
        hapticButton.typeface = fonts.label
    }

    private fun configureWindow() {
        window.statusBarColor = 0xFF080B0A.toInt()
        window.navigationBarColor = 0xFF080B0A.toInt()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) window.setDecorFitsSystemWindows(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val attributes = window.attributes
            attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = attributes
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = window.decorView.systemUiVisibility and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
        }
    }

    private fun applyInsets() {
        val root = findViewById<View>(R.id.root)
        root.setOnApplyWindowInsetsListener { view, insets ->
            val top: Int
            val bottom: Int
            val left: Int
            val right: Int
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
            view.setPadding(dp(18) + left, dp(14) + top, dp(18) + right, dp(12) + bottom)
            insets
        }
        root.requestApplyInsets()
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private companion object { const val MIC_PERMISSION = 1001 }
}
