package com.example.ai

import android.content.Context
import android.media.MediaPlayer
import android.util.Log
import com.example.model.TtsPlaybackState
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.SpeechMetadata
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File

private const val TAG = "GeminiTtsPlayer"
private const val TTS_PRIMARY_TIMEOUT_MS = 25_000L
private const val TTS_FALLBACK_TIMEOUT_MS = 35_000L

@OptIn(PublicPreviewAPI::class)
class GeminiTtsPlayer(private val appContext: Context) {

    private val _playbackState = MutableStateFlow<TtsPlaybackState>(TtsPlaybackState.Idle)
    val playbackState: StateFlow<TtsPlaybackState> = _playbackState.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var activeJob: Job? = null
    private var activeTempFile: File? = null

    private fun createTtsModel(modelName: String): GenerativeModel {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.AUDIO)
            speechConfig = SpeechConfig(
                voice = Voice("Kore"),
                languageCode = "es-MX"
            )
        }
        return Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = modelName,
                generationConfig = config
            )
    }

    private val primaryTtsModel by lazy { createTtsModel("gemini-3.8-flash-lite-tts") }
    private val fallbackTtsModel by lazy { createTtsModel("gemini-3.8-flash-tts") }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                "unavailable" in msg || "overloaded" in msg || "quota" in msg
        }
        return false
    }

    fun speakOrStop(targetId: String, text: String, scope: CoroutineScope) {
        val current = _playbackState.value
        if ((current is TtsPlaybackState.Playing && current.targetId == targetId) ||
            (current is TtsPlaybackState.Generating && current.targetId == targetId)
        ) {
            stop()
            return
        }

        stop()
        val sanitizedText = text
            .replace("*", "")
            .replace("#", "")
            .trim()
            .take(1600)

        if (sanitizedText.isBlank()) return

        activeJob = scope.launch {
            _playbackState.value = TtsPlaybackState.Generating(targetId)
            try {
                val prompt = content {
                    text(
                        text = sanitizedText,
                        speechMetadata = SpeechMetadata(style = "claro, amigable y entusiasta en español mexicano")
                    )
                }

                val response = try {
                    withTimeout(TTS_PRIMARY_TIMEOUT_MS) {
                        primaryTtsModel.generateContent(prompt)
                    }
                } catch (e: TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    Log.w(TAG, "Primary TTS model timed out; trying gemini-3.8-flash-tts", e)
                    withTimeout(TTS_FALLBACK_TIMEOUT_MS) {
                        fallbackTtsModel.generateContent(prompt)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!isTransientFailure(e)) throw e
                    Log.w(TAG, "Primary TTS transient failure; trying gemini-3.8-flash-tts", e)
                    withTimeout(TTS_FALLBACK_TIMEOUT_MS) {
                        fallbackTtsModel.generateContent(prompt)
                    }
                }

                val audioPart = response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<InlineDataPart>()?.firstOrNull()
                    ?: throw IllegalStateException("No se recibió audio WAV de Gemini TTS.")

                val wavBytes = audioPart.inlineData
                playWavBytes(targetId, wavBytes)
            } catch (e: CancellationException) {
                throw e
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini TTS timed out", e)
                _playbackState.value = TtsPlaybackState.Error("La voz IA tardó demasiado. Intenta de nuevo.")
            } catch (e: Exception) {
                Log.e(TAG, "Gemini TTS failed", e)
                _playbackState.value = TtsPlaybackState.Error(
                    e.localizedMessage ?: "No se pudo generar la narración por voz."
                )
            }
        }
    }

    private suspend fun playWavBytes(targetId: String, wavBytes: ByteArray) {
        val tempFile = withContext(Dispatchers.IO) {
            File.createTempFile("neocart_tts_", ".wav", appContext.cacheDir).apply {
                writeBytes(wavBytes)
            }
        }

        withContext(Dispatchers.Main) {
            releasePlayerOnly()
            activeTempFile = tempFile
            val player = MediaPlayer()
            mediaPlayer = player
            player.setDataSource(tempFile.absolutePath)
            player.setOnCompletionListener {
                _playbackState.value = TtsPlaybackState.Idle
                releasePlayerOnly()
            }
            player.setOnErrorListener { _, what, extra ->
                Log.e(TAG, "MediaPlayer error what=$what extra=$extra")
                _playbackState.value = TtsPlaybackState.Error("Error al reproducir el audio.")
                releasePlayerOnly()
                true
            }
            player.prepare()
            player.start()
            _playbackState.value = TtsPlaybackState.Playing(targetId)
        }
    }

    fun stop() {
        activeJob?.cancel()
        activeJob = null
        releasePlayerOnly()
        _playbackState.value = TtsPlaybackState.Idle
    }

    private fun releasePlayerOnly() {
        try {
            mediaPlayer?.apply {
                if (isPlaying) stop()
                reset()
                release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Ignoring MediaPlayer cleanup warning: ${e.message}")
        } finally {
            mediaPlayer = null
        }
        try {
            activeTempFile?.delete()
        } catch (_: Exception) {
        } finally {
            activeTempFile = null
        }
    }

    fun release() {
        stop()
    }
}
