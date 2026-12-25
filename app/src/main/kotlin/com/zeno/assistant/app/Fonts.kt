package com.zeno.assistant.app

import android.content.res.AssetManager
import android.graphics.Typeface
import android.os.Build

/** Instrument Sans and Azeret Mono are bundled under SIL OFL 1.1; licenses are shipped in assets. */
class Fonts(assets: AssetManager) {
    val display = variable(assets, "fonts/instrument_sans.ttf", 620)
    val body = variable(assets, "fonts/instrument_sans.ttf", 430)
    val label = variable(assets, "fonts/instrument_sans.ttf", 560)
    val word = variable(assets, "fonts/instrument_sans.ttf", 500)
    val telemetry = variable(assets, "fonts/azeret_mono.ttf", 400)

    private fun variable(assets: AssetManager, path: String, weight: Int): Typeface = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        try { Typeface.Builder(assets, path).setFontVariationSettings("'wght' $weight").build() }
        catch (_: Exception) { Typeface.createFromAsset(assets, path) }
    } else Typeface.createFromAsset(assets, path)
}
