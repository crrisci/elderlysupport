package com.example.elderlysupport.notifications

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

class SintesiVocale(
    context: Context,
    private val onStatoCambiato: ((pronto: Boolean, errore: String?) -> Unit)? = null
) : TextToSpeech.OnInitListener {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = context.applicationContext
        .getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val attributiAudio = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private var tts: TextToSpeech? = null
    private var pronto = false
    private var fraseInAttesa: String? = null
    private var azioneAlTermine: (() -> Unit)? = null
    private var ultimoUtteranceId: String? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var volumePrecedente: Int? = null

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        mainHandler.post {
            if (status != TextToSpeech.SUCCESS) {
                pronto = false
                onStatoCambiato?.invoke(false, "Motore di sintesi vocale non disponibile sul dispositivo.")
                concludiLettura()
                return@post
            }

            val engine = tts ?: return@post
            val risultatoLingua = engine.setLanguage(Locale.ITALIAN)

            if (risultatoLingua == TextToSpeech.LANG_MISSING_DATA ||
                risultatoLingua == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                pronto = false
                onStatoCambiato?.invoke(false, "Voce italiana non installata nelle impostazioni di sistema.")
                concludiLettura()
                return@post
            }

            engine.setSpeechRate(0.85f)
            engine.setAudioAttributes(attributiAudio)

            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}

                override fun onDone(utteranceId: String?) {
                    mainHandler.post {
                        if (utteranceId == ultimoUtteranceId) {
                            concludiLettura()
                        }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post {
                        if (utteranceId == ultimoUtteranceId) {
                            concludiLettura()
                        }
                    }
                }
            })

            pronto = true
            onStatoCambiato?.invoke(true, null)

            fraseInAttesa?.let { frase ->
                fraseInAttesa = null
                eseguiLettura(frase)
            }
        }
    }

    fun leggiPromemoriaFarmaco(nomeFarmaco: String, onFineLettura: (() -> Unit)? = null) {
        val frase = "Promemoria farmaci. È ora di prendere $nomeFarmaco."
        leggiTesto(frase, onFineLettura)
    }

    fun leggiTesto(testo: String, onFineLettura: (() -> Unit)? = null) {
        mainHandler.post {
            azioneAlTermine = onFineLettura
            if (!pronto) {
                fraseInAttesa = testo
                return@post
            }
            eseguiLettura(testo)
        }
    }

    private fun eseguiLettura(testo: String) {
        preparaAudio()

        val utteranceId = UUID.randomUUID().toString()
        ultimoUtteranceId = utteranceId

        val parametri = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM)
        }

        val esito = tts?.speak(testo, TextToSpeech.QUEUE_FLUSH, parametri, utteranceId)
        if (esito != TextToSpeech.SUCCESS) {
            concludiLettura()
        }
    }

    private fun preparaAudio() {
        val am = audioManager ?: return

        // Alza temporaneamente il volume sveglia almeno al 90% se è troppo basso
        if (volumePrecedente == null) {
            val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val attuale = am.getStreamVolume(AudioManager.STREAM_ALARM)
            val target = (maxVol * 0.9f).toInt().coerceAtLeast(1)
            if (attuale < target) {
                try {
                    am.setStreamVolume(AudioManager.STREAM_ALARM, target, 0)
                    volumePrecedente = attuale
                } catch (_: SecurityException) {
                    volumePrecedente = null
                }
            }
        }

        if (audioFocusRequest == null) {
            val focusReq = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributiAudio)
                .build()
            audioFocusRequest = focusReq
            am.requestAudioFocus(focusReq)
        }
    }

    private fun ripristinaAudio() {
        val am = audioManager ?: return
        audioFocusRequest?.let {
            am.abandonAudioFocusRequest(it)
            audioFocusRequest = null
        }
        volumePrecedente?.let { precedente ->
            volumePrecedente = null
            try {
                am.setStreamVolume(AudioManager.STREAM_ALARM, precedente, 0)
            } catch (_: SecurityException) {
            }
        }
    }

    private fun concludiLettura() {
        ultimoUtteranceId = null
        ripristinaAudio()
        val callback = azioneAlTermine
        azioneAlTermine = null
        callback?.invoke()
    }

    fun ferma() {
        mainHandler.post {
            fraseInAttesa = null
            ultimoUtteranceId = null
            azioneAlTermine = null
            tts?.stop()
            ripristinaAudio()
        }
    }

    fun rilascia() {
        fraseInAttesa = null
        ultimoUtteranceId = null
        azioneAlTermine = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        pronto = false
        ripristinaAudio()
    }
}