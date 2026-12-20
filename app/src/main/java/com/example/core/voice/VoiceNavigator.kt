package com.example.core.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import com.example.core.model.AppLanguage
import com.example.core.model.DistanceUnit
import com.example.core.model.RouteStep
import com.example.core.routing.GeoMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class VoiceNavigator(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var isReady = false
    private var currentLanguage: AppLanguage = AppLanguage.ENGLISH
    private var lastAnnouncedKey: String? = null
    private val _languageFallbackToEnglish = MutableStateFlow(false)
    val languageFallbackToEnglish: StateFlow<Boolean> = _languageFallbackToEnglish.asStateFlow()

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) { isReady = true; applyLanguage(currentLanguage) }
    }

    fun setLanguage(language: AppLanguage) { currentLanguage = language; if (isReady) applyLanguage(language) }

    private fun applyLanguage(language: AppLanguage) {
        val engine = tts ?: return
        val locale = when (language) {
            AppLanguage.ENGLISH -> Locale.US
            AppLanguage.RUSSIAN -> Locale.forLanguageTag("ru-RU")
            AppLanguage.UZBEK -> Locale.forLanguageTag("uz-UZ")
        }
        val res = engine.setLanguage(locale)
        val missing = res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED
        if (missing) engine.setLanguage(Locale.US)
        _languageFallbackToEnglish.value = missing && language != AppLanguage.ENGLISH
        engine.setSpeechRate(1.0f)
    }

    fun resetTracking() { lastAnnouncedKey = null }

    fun announceStepIfNeeded(stepIndex: Int, step: RouteStep, distanceMeters: Double, unit: DistanceUnit, enabled: Boolean) {
        if (!enabled || !isReady) return
        val threshold = when {
            distanceMeters <= 45.0 -> "now"
            distanceMeters <= 220.0 -> "200"
            distanceMeters <= 550.0 -> "500"
            else -> return
        }
        val key = "${stepIndex}_$threshold"
        if (key == lastAnnouncedKey) return
        lastAnnouncedKey = key
        val formatted = GeoMath.formatDistance(distanceMeters, unit)
        val phrase = if (threshold == "now") step.instruction else when (currentLanguage) {
            AppLanguage.RUSSIAN -> "Через $formatted, ${step.instruction}"
            AppLanguage.UZBEK -> "$formatted dan keyin, ${step.instruction}"
            AppLanguage.ENGLISH -> "In $formatted, ${step.instruction}"
        }
        speak(phrase)
    }

    fun announceRecalculating(enabled: Boolean) {
        if (!enabled || !isReady) return
        speak(when (currentLanguage) {
            AppLanguage.RUSSIAN -> "Пересчитываю маршрут"
            AppLanguage.UZBEK -> "Marshrut qayta hisoblanmoqda"
            AppLanguage.ENGLISH -> "Recalculating route"
        })
    }

    fun announceArrival(enabled: Boolean) {
        if (!enabled || !isReady) return
        speak(when (currentLanguage) {
            AppLanguage.RUSSIAN -> "Вы прибыли в пункт назначения"
            AppLanguage.UZBEK -> "Manzilga yetib keldingiz"
            AppLanguage.ENGLISH -> "You have arrived at your destination"
        })
    }

    fun speak(message: String) {
        if (!isReady || message.isBlank()) return
        runCatching { tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "javigation_nav_${System.currentTimeMillis()}") }
    }

    fun shutdown() { runCatching { tts?.stop(); tts?.shutdown() }; tts = null; isReady = false }
}
