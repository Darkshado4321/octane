package com.octane.render

import android.content.Context
import android.content.SharedPreferences

/** Mode d'amelioration d'image. En V1, seul DESACTIVE est effectif avec le
 *  lecteur MediaPlayer ; C4F16 / C4F32 sont prepares pour le moteur Vulkan (V2)
 *  et leurs shaders sont dans render-shaders/. */
enum class UpscalerMode { DESACTIVE, ARTCNN_C4F16, ARTCNN_C4F32 }

/** Reglages propres au module Rendu video. */
class RenderSettings(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("octane_render", Context.MODE_PRIVATE)

    /** Luminosite de l'ecran pendant la lecture, 20..100 %. */
    var brightnessPercent: Int
        get() = prefs.getInt("brightness", 100).coerceIn(20, 100)
        set(v) = prefs.edit().putInt("brightness", v.coerceIn(20, 100)).apply()
    var contrast: Int
        get() = prefs.getInt("contrast", 0).coerceIn(-100, 100)
        set(v) = prefs.edit().putInt("contrast", v.coerceIn(-100, 100)).apply()
    var saturation: Int
        get() = prefs.getInt("saturation", 0).coerceIn(-100, 100)
        set(v) = prefs.edit().putInt("saturation", v.coerceIn(-100, 100)).apply()
    var upscaler: UpscalerMode
        get() = runCatching { UpscalerMode.valueOf(prefs.getString("upscaler", "DESACTIVE")!!) }
            .getOrDefault(UpscalerMode.DESACTIVE)
        set(v) = prefs.edit().putString("upscaler", v.name).apply()
    /** Accentuation (adaptive-sharpen) : preparee, active avec le moteur Vulkan. */
    var sharpen: Boolean
        get() = prefs.getBoolean("sharpen", false)
        set(v) = prefs.edit().putBoolean("sharpen", v).apply()

    fun snapshot(): Map<String, String> = prefs.all.mapValues { it.value.toString() }
    fun restore(values: Map<String, String>) {
        val e = prefs.edit()
        values.forEach { (k, v) ->
            when (k) {
                "brightness", "contrast", "saturation" -> e.putInt(k, v.toIntOrNull() ?: 0)
                "sharpen" -> e.putBoolean(k, v.toBooleanStrictOrNull() ?: false)
                else -> e.putString(k, v)
            }
        }
        e.apply()
    }

    fun diagnostics(): String =
        "Rendu : luminosite $brightnessPercent %, contraste $contrast, saturation $saturation, " +
            "upscaler=$upscaler, accentuation=${if (sharpen) "oui" else "non"}"
}

/** Pipeline de rendu : chaine de shaders et retrogradation thermique (logique pure). */
object RenderPipeline {
    /** Chaine appliquee quand le moteur Vulkan est actif. */
    fun shaderChain(mode: UpscalerMode, sharpen: Boolean): List<String> {
        val chain = mutableListOf("clamp_highlights")
        when (mode) {
            UpscalerMode.ARTCNN_C4F16 -> chain += "artcnn_c4f16"
            UpscalerMode.ARTCNN_C4F32 -> chain += "artcnn_c4f32"
            UpscalerMode.DESACTIVE -> Unit
        }
        if (mode != UpscalerMode.DESACTIVE) chain += "ssim_downscaler"
        if (sharpen) chain += "adaptive_sharpen"
        return chain
    }

    /** Retrogradation en deux paliers quand le telephone chauffe (marge thermique %). */
    fun downgrade(mode: UpscalerMode, thermalMarginPercent: Int): UpscalerMode {
        return when {
            thermalMarginPercent >= 40 -> mode
            thermalMarginPercent >= 20 && mode == UpscalerMode.ARTCNN_C4F32 -> UpscalerMode.ARTCNN_C4F16
            thermalMarginPercent < 20 -> UpscalerMode.DESACTIVE
            else -> mode
        }
    }

    /** L'upscaling n'a de sens que si la video est plus petite que l'ecran. */
    fun shouldUpscale(videoHeight: Int, screenHeight: Int): Boolean =
        videoHeight in 1 until screenHeight
}
