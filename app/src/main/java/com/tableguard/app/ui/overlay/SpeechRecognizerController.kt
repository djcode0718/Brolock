package com.tableguard.app.ui.overlay

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.tableguard.app.domain.SpeechNumberParser
import java.util.Locale

interface SpeechRecognizerCallbacks {
    fun onListeningStateChanged(listening: Boolean)
    fun onPartialResult(text: String)
    fun onFinalResult(text: String)
    fun onError(errorCode: Int)
}

interface SpeechRecognizerController {
    fun isAvailable(): Boolean
    fun startListening(callbacks: SpeechRecognizerCallbacks)
    fun stopListening()
    fun destroy()
}

/**
 * Native Android offline-preferred SpeechRecognizer wrapper.
 * All SpeechRecognizer calls are strictly marshalled onto the Main Looper per Android API contract.
 */
class AndroidSpeechRecognizerController(
    context: Context
) : SpeechRecognizerController {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var recognizer: SpeechRecognizer? = null
    private var activeCallbacks: SpeechRecognizerCallbacks? = null

    override fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    override fun startListening(callbacks: SpeechRecognizerCallbacks) {
        runOnMain {
            activeCallbacks = callbacks
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                callbacks.onError(SpeechRecognizer.ERROR_AUDIO)
                return@runOnMain
            }
            val sr = ensureRecognizer()
            val intent = buildRecognizerIntent()
            try {
                sr.startListening(intent)
                callbacks.onListeningStateChanged(true)
            } catch (_: Exception) {
                callbacks.onListeningStateChanged(false)
                callbacks.onError(SpeechRecognizer.ERROR_CLIENT)
            }
        }
    }

    override fun stopListening() {
        runOnMain {
            activeCallbacks?.onListeningStateChanged(false)
            try {
                recognizer?.cancel()
            } catch (_: Exception) {
                // Ignore cancellation exceptions during teardown.
            }
        }
    }

    override fun destroy() {
        runOnMain {
            activeCallbacks?.onListeningStateChanged(false)
            activeCallbacks = null
            try {
                recognizer?.cancel()
                recognizer?.destroy()
            } catch (_: Exception) {
                // Ignore teardown exceptions.
            } finally {
                recognizer = null
            }
        }
    }

    private fun ensureRecognizer(): SpeechRecognizer {
        recognizer?.let { return it }
        return SpeechRecognizer.createSpeechRecognizer(appContext).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    activeCallbacks?.onListeningStateChanged(true)
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    activeCallbacks?.onListeningStateChanged(false)
                }

                override fun onError(error: Int) {
                    activeCallbacks?.onListeningStateChanged(false)
                    activeCallbacks?.onError(error)
                }

                override fun onResults(results: Bundle?) {
                    activeCallbacks?.onListeningStateChanged(false)
                    val best = pickBestHypothesis(results)
                    activeCallbacks?.onFinalResult(best)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val best = pickBestHypothesis(partialResults)
                    if (best.isNotBlank()) {
                        activeCallbacks?.onPartialResult(best)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            recognizer = this
        }
    }

    private fun pickBestHypothesis(bundle: Bundle?): String {
        val matches = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?: return ""
        if (matches.isEmpty()) return ""
        // Prefer the first hypothesis that actually contains a parseable integer.
        return matches.firstOrNull { SpeechNumberParser.parseLastNumber(it) != null }
            ?: matches.first()
    }

    private fun buildRecognizerIntent(): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                1200L
            )
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}
