package com.assistant.aivoice.voice

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.CalendarContract
import android.provider.MediaStore
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

sealed class VoiceActionResult {
    data class Handled(val message: String) : VoiceActionResult()
    data class NeedsGemini(val query: String) : VoiceActionResult()
}

class VoiceCommandManager(
    private val context: Context,
    private val onTranscript: (String) -> Unit,
    private val onStatus: (String) -> Unit
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(context, this)
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("hi", "IN")
        }
    }

    fun speak(text: String, languageCode: String = "hi-IN") {
        val locale = if (languageCode.startsWith("hi")) Locale("hi", "IN") else Locale("en", "IN")
        tts?.language = locale
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ai_voice_utt")
    }

    fun startListening(languageCode: String = "hi-IN") {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onStatus("वॉयस रिकग्निशन उपलब्ध नहीं है।")
            return
        }
        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
        }
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                onStatus("सुन रहा हूँ... बोलिए")
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
                onStatus("प्रोसेस हो रहा है...")
            }

            override fun onError(error: Int) {
                isListening = false
                onStatus("त्रुटि ($error) — फिर से प्रयास करें")
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spoken = matches?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    onTranscript(spoken)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageCode)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        speechRecognizer?.startListening(intent)
    }

    fun stopListening() {
        if (isListening) {
            speechRecognizer?.stopListening()
            isListening = false
        }
    }

    fun handleCommand(rawText: String): VoiceActionResult {
        val lower = rawText.lowercase(Locale.getDefault())
        return when {
            lower.contains("कैमरा") || lower.contains("camera") -> {
                openCamera()
                VoiceActionResult.Handled("कैमरा खोला जा रहा है।")
            }
            lower.contains("कैलेंडर") || lower.contains("calendar") -> {
                openCalendar()
                VoiceActionResult.Handled("कैलेंडर खोला जा रहा है।")
            }
            lower.contains("कॉल") || lower.contains("call") -> {
                openDialer()
                VoiceActionResult.Handled("डायलर खोला जा रहा है।")
            }
            lower.contains("एसएमएस") || lower.contains("मैसेज") || lower.contains("sms") -> {
                openSms()
                VoiceActionResult.Handled("मैसेज ऐप खोला जा रहा है।")
            }
            else -> VoiceActionResult.NeedsGemini(rawText)
        }
    }

    fun openCamera() {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openCalendar() {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openDialer(number: String = "") {
        val intent = Intent(Intent.ACTION_DIAL).apply {
            data = Uri.parse("tel:$number")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openSms(body: String = "") {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("sms:")
            putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun release() {
        speechRecognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
    }
}
