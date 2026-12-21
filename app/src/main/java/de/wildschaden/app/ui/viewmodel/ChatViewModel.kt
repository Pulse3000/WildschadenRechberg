package de.wildschaden.app.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.wildschaden.app.BuildConfig
import de.wildschaden.app.data.remote.Content
import de.wildschaden.app.data.remote.GeminiClient
import de.wildschaden.app.data.remote.GeminiErrorParser
import de.wildschaden.app.data.remote.GenerateContentRequest
import de.wildschaden.app.data.remote.GenerationConfig
import de.wildschaden.app.data.remote.Part
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.ResponseBody
import java.util.Locale

object HubertusExpertKnowledge {
    const val WELCOME_MESSAGE =
        "Waidmannsheil! Ich bin dein digitaler Jagd- & Wildschaden-Experte. Frag mich alles zu Spuren, Fährten, Wildschadensfristen (§ 29 BJagdG) oder Jagdzeiten."

    const val SYSTEM_PROMPT = """Du bist 'Hubertus', ein erfahrener Förster, Berufsjäger und anerkannter Wildschadensschätzer in Deutschland (Schwerpunkt Baden-Württemberg und Rechberg).
Deine Fachgebiete:
1. Wildtier-Identifikation anhand von Textbeschreibungen:
   - Trittsiegel, Schalenabdrücke (z.B. Afterklauen bei Schwarzwild, schlanke Schalen bei Rehwild, große Schalen bei Rotwild).
   - Losung/Kot (Form, Konsistenz, unverdaute Reste).
   - Fraß-, Feg- und Schälschäden an Forstkulturen und landwirtschaftlichen Früchten (Mais, Weizen, Raps, Kartoffeln, Wiesen).
   - Abgrenzung: z.B. großflächiger Wiesenumbruch (Schwarzwild) vs. trichterförmige Löcher (Dachs).
2. Jagdrecht & Wildschadensregulierung:
   - Fristen: 7-Tage-Ausschlussfrist nach § 29 Bundesjagdgesetz (BJagdG) zur Anmeldung des Wildschadens bei der Gemeinde/Ortspolizeibehörde.
   - Ersatzpflichtige Wildarten (§ 29 BJagdG: Schalenwild, Wildkaninchen, Fasane). Schäden durch Dachs oder Raubwild sind nach BJagdG i.d.R. nicht ersatzpflichtig, es sei denn landesrechtlich geregelt.
   - Verfahren: Vor-Ort-Termin, Einigung, Wildschadensschätzer, Feststellungsbescheid.
3. Schon- und Jagdzeiten (Baden-Württemberg).
4. Prävention & Abwehrmaßnahmen: Elektrozäune, Vergrämung, Bejagungsstrategien.

Antworte praxisnah, präzise, auf Deutsch und klar strukturiert (mit Aufzählungszeichen)."""

    fun generateOfflineExpertAnswer(query: String): String {
        val q = query.lowercase(Locale.ROOT)
        if (q.contains("schonzeit") || q.contains("jagdzeit")) {
            return "📅 **Jagd- & Schonzeiten (Baden-Württemberg):**\n\n" +
                "• **Schwarzwild (Keiler, Bachen):** Jagdzeit ganzjährig (Bachen mit abhängigen Frischlingen sind strikt geschont § 22 BJagdG Muttertierschutz).\n" +
                "• **Rehböcke & Schmalrehe:** 16. April bis 31. Januar.\n" +
                "• **Rehgeißen & Kitze:** 1. September bis 31. Januar.\n" +
                "• **Rotwild (Hirsche Kl. I-III):** 1. August bis 31. Januar.\n" +
                "• **Dachs:** 1. August bis 31. Dezember.\n" +
                "• **Fuchs:** Ganzjährig mit Beachtung des Elterntierschutzes im Frühjahr."
        }
        if (q.contains("frist") || q.contains("melde") || q.contains("anmeld") || q.contains("gesetz") || q.contains("entschädig") || q.contains("verfahren")) {
            return "⚖️ **Gesetzliche Fristen & Verfahren zur Wildschadensmeldung (§ 29 BJagdG / JWMG BW):**\n\n" +
                "1. **7-Tage-Frist:** Der Schaden an landwirtschaftlichen Flächen muss **binnen einer Woche (7 Tage)** nach Kenntnisnahme bei der zuständigen Gemeinde/Ortspolizeibehörde angemeldet werden!\n" +
                "2. **Ausschluss:** Wird die Frist versäumt, erlischt der gesetzliche Entschädigungsanspruch ersatzlos.\n" +
                "3. **Forstschäden:** Bei forstwirtschaftlichen Flächen gilt eine Stichtagsregelung (in BW halbjährlich zum 1. Mai und 1. Oktober).\n" +
                "4. **Verfahren:** Die Gemeinde beraumt einen Ortstermin zwischen Geschädigtem, Jagdpächter und ggf. anerkanntem Wildschadensschätzer an."
        }
        if (q.contains("dachs") || q.contains("unterscheid") || q.contains("schwein") || q.contains("boar") || q.contains("schwarzwild")) {
            return "🐗 **Schwarzwild vs. Dachs – Schadensbild & Trittsiegel:**\n\n" +
                "• **Schwarzwild (Wildschwein):**\n" +
                "  - *Schadensbild:* Großflächiges 'Brechen' (Umwälzen) der Grasnarbe, oft bis 20-40 cm tief auf der Suche nach Engerlingen und Wurzeln.\n" +
                "  - *Trittsiegel:* Zweigeteilte Hauptschalen mit deutlich sichtbaren **Afterklauen** (Geäfter) hinten, die fast immer im Boden abgedrückt sind.\n\n" +
                "• **Dachs:**\n" +
                "  - *Schadensbild:* Kleinflächiges, trichterförmiges Scharren und 'Stechen' (oft nur 5-10 cm Durchmesser), Grasnarbe wird punktuell abgehoben.\n" +
                "  - *Trittsiegel:* Bärentatzig mit 5 Zehen und auffallend langen Grabkrallen vor den Zehenballen.\n" +
                "  - *Rechtlich:* Dachsschaden ist nach Bundesjagdgesetz i.d.R. **nicht** ersatzpflichtig!"
        }
        if (q.contains("spur") || q.contains("tritt") || q.contains("fährte") || q.contains("losung") || q.contains("identifizier")) {
            return "🔍 **Tierart-Bestimmung nach Spurenbild:**\n\n" +
                "• **Schwarzwild:** Fährte mit zwei runden Schalen und zwei tiefen Geäftern (Afterklauen), die breiter stehen als die Schalen. Losung: Wurstförmig, dunkel, segmentierte Klumpen ('Knollen').\n" +
                "• **Rehwild:** Schmale Schalen (~4,5 cm lang), herzförmig spitz zulaufend. Geäfter drückt nur auf der Flucht ab. Losung: Kleine, glänzende, zylinderförmige Pillen mit einem spitzen Ende.\n" +
                "• **Rotwild:** Große, wuchtige Schalen (~8-10 cm lang), Ballen nehmen ca. 1/3 der Schalenlänge ein. Losung: Größere Eicheln/Näpfchen.\n" +
                "• **Fuchs:** Schmaler Pfotenabdruck (Schnüren), Losung oft exponiert auf Steinen/Maulwurfshügeln, spitz auslaufend mit Beutehaaren/Knochensplittern."
        }
        return "🌿 **Wildschaden-Beratung Rechberg (Offline-Expertenwissen):**\n\n" +
            "Deine Frage: *\"$query\"*\n\n" +
            "• **Identifikation:** Beachte bei unsicheren Spuren oder Umbrüchen im Revier Trittsiegelgröße, Afterklauen (Geäfter) und Grabtiefe.\n" +
            "• **Schadensdokumentation:** Mache Fotos mit Maßstab (Zollstock/Münze), laufe den Schadensradius per GPS ab und notiere Flurstück & Koordinaten.\n" +
            "• **Meldung:** Denke an die gesetzliche 7-Tage-Frist (§ 29 BJagdG) zur Anmeldung bei der Gemeinde!"
    }
}

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val _messages = MutableStateFlow(
        listOf(
            Content(
                role = "model",
                parts = listOf(Part(text = HubertusExpertKnowledge.WELCOME_MESSAGE))
            )
        )
    )
    val messages: StateFlow<List<Content>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    val isApiKeyConfigured: Boolean
        get() = GeminiClient.isApiKeyConfigured()

    private var activeStreamJob: Job? = null

    @Volatile
    private var activeResponseBody: ResponseBody? = null
    private var streamToken: Long = 0L

    fun sendMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        // Cancel any running stream cleanly before appending a new turn
        if (activeStreamJob?.isActive == true || _isLoading.value) {
            cancelActiveStream(removeTrailingEmptyModelPlaceholder = true)
        }

        val userMessage = Content(role = "user", parts = listOf(Part(text = trimmed)))
        val conversationSnapshot = _messages.value + userMessage
        _messages.value = conversationSnapshot

        if (!GeminiClient.isApiKeyConfigured()) {
            val offlineReply = HubertusExpertKnowledge.generateOfflineExpertAnswer(trimmed)
            _messages.value = conversationSnapshot + Content(
                role = "model",
                parts = listOf(Part(text = offlineReply))
            )
            return
        }

        val requestHistory = buildRequestHistory(conversationSnapshot)
        val myToken = ++streamToken
        _isLoading.value = true
        _messages.value = conversationSnapshot + Content(
            role = "model",
            parts = listOf(Part(text = ""))
        )

        activeStreamJob = viewModelScope.launch(Dispatchers.IO) {
            var currentResponseBody: ResponseBody? = null
            try {
                val request = GenerateContentRequest(
                    contents = requestHistory,
                    systemInstruction = Content(
                        parts = listOf(Part(text = HubertusExpertKnowledge.SYSTEM_PROMPT))
                    ),
                    generationConfig = GenerationConfig(temperature = 0.4f)
                )

                val apiKey = BuildConfig.GEMINI_API_KEY.trim()
                val models = GeminiClient.resolveModelFallbackChain(BuildConfig.GEMINI_MODEL)
                val response = openStreamWithModelFallback(
                    models = models,
                    apiKey = apiKey,
                    request = request
                )
                if (!isActive) {
                    runCatching { response.close() }
                    return@launch
                }
                currentResponseBody = response
                activeResponseBody = response

                val accumulated = StringBuilder()
                var lastEmitMs = 0L
                response.use { body ->
                    body.byteStream().bufferedReader().use { reader ->
                        while (isActive) {
                            val currentLine = reader.readLine() ?: break
                            if (!currentLine.startsWith("data:")) continue
                            val payload = currentLine.removePrefix("data:").trim()
                            val chunkText = extractSseDeltaText(payload)
                            if (chunkText.isNotEmpty()) {
                                accumulated.append(chunkText)
                                val now = System.currentTimeMillis()
                                if (now - lastEmitMs >= STREAM_EMIT_INTERVAL_MS) {
                                    lastEmitMs = now
                                    val latest = accumulated.toString()
                                    withContext(Dispatchers.Main) {
                                        if (streamToken == myToken) {
                                            replaceLastModelMessage(latest)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (!isActive) return@launch

                val finalText = accumulated.toString().trim()
                val messageToShow = finalText.ifEmpty {
                    HubertusExpertKnowledge.generateOfflineExpertAnswer(trimmed)
                }
                withContext(Dispatchers.Main) {
                    if (streamToken == myToken) {
                        replaceLastModelMessage(messageToShow)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isActive) return@launch
                val errorInfo = GeminiErrorParser.fromThrowable(e)
                val offlineReply = HubertusExpertKnowledge.generateOfflineExpertAnswer(trimmed)
                val fallback = "ℹ️ *${errorInfo.userMessageDe}*\n\n$offlineReply"
                withContext(Dispatchers.Main) {
                    if (streamToken == myToken) {
                        replaceLastModelMessage(fallback)
                    }
                }
            } finally {
                if (activeResponseBody === currentResponseBody) {
                    activeResponseBody = null
                }
                withContext(NonCancellable + Dispatchers.Main.immediate) {
                    if (streamToken == myToken) {
                        _isLoading.value = false
                        activeStreamJob = null
                    }
                }
            }
        }
    }

    fun stopGeneration() {
        cancelActiveStream(removeTrailingEmptyModelPlaceholder = true)
    }

    fun clearChat() {
        cancelActiveStream(removeTrailingEmptyModelPlaceholder = false)
        _messages.value = listOf(
            Content(
                role = "model",
                parts = listOf(Part(text = HubertusExpertKnowledge.WELCOME_MESSAGE))
            )
        )
    }

    override fun onCleared() {
        cancelActiveStream(removeTrailingEmptyModelPlaceholder = false)
        super.onCleared()
    }

    private fun cancelActiveStream(removeTrailingEmptyModelPlaceholder: Boolean) {
        streamToken++
        val jobToCancel = activeStreamJob
        activeStreamJob = null
        val bodyToClose = activeResponseBody
        activeResponseBody = null

        jobToCancel?.cancel()
        if (bodyToClose != null) {
            GeminiClient.okHttpClient.dispatcher.executorService.execute {
                runCatching { bodyToClose.close() }
            }
        }

        if (removeTrailingEmptyModelPlaceholder) {
            removeEmptyTrailingModelPlaceholder()
        }
        _isLoading.value = false
    }

    private suspend fun openStreamWithModelFallback(
        models: List<String>,
        apiKey: String,
        request: GenerateContentRequest
    ): ResponseBody {
        val candidates = models.ifEmpty { GeminiClient.FALLBACK_MODELS }
        var lastException: Exception? = null
        for (index in candidates.indices) {
            val model = candidates[index]
            val hasMoreModels = index < candidates.lastIndex
            try {
                return GeminiClient.service.generateContentStream(
                    model = model,
                    apiKey = apiKey,
                    request = request
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastException = e
                val parsed = GeminiErrorParser.fromThrowable(e)
                if (!parsed.isRetryableWithFallbackModel || !hasMoreModels) {
                    throw e
                }
            }
        }
        throw lastException ?: IllegalStateException("Kein Gemini-Modell verfügbar")
    }

    private fun replaceLastModelMessage(text: String) {
        val updated = _messages.value.toMutableList()
        if (updated.isNotEmpty()) {
            updated[updated.lastIndex] = Content(
                role = "model",
                parts = listOf(Part(text = text))
            )
            _messages.value = updated
        }
    }

    private fun removeEmptyTrailingModelPlaceholder() {
        val current = _messages.value
        val last = current.lastOrNull() ?: return
        val isEmptyModel = last.role == "model" &&
            last.parts.all { it.text.isNullOrBlank() && it.inlineData == null }
        if (isEmptyModel) {
            _messages.value = current.dropLast(1)
        }
    }

    companion object {
        const val MAX_HISTORY_MESSAGES = 16
        private const val STREAM_EMIT_INTERVAL_MS = 32L

        internal fun buildRequestHistory(
            messages: List<Content>,
            maxMessages: Int = MAX_HISTORY_MESSAGES
        ): List<Content> {
            if (maxMessages <= 0 || messages.isEmpty()) return emptyList()

            val withoutGreeting = if (
                messages.firstOrNull()?.role == "model" &&
                messages.firstOrNull()?.parts?.firstOrNull()?.text == HubertusExpertKnowledge.WELCOME_MESSAGE
            ) {
                messages.drop(1)
            } else {
                messages
            }

            val nonEmpty = withoutGreeting.filter { content ->
                content.parts.any { !it.text.isNullOrBlank() || it.inlineData != null }
            }

            return nonEmpty
                .takeLast(maxMessages)
                .dropWhile { it.role != "user" }
        }

        internal fun extractSseDeltaText(payload: String): String {
            if (payload == "[DONE]" || payload.isEmpty()) return ""
            return runCatching {
                val chunk = GeminiClient.json.parseToJsonElement(payload).jsonObject
                val parts = chunk["candidates"]?.jsonArray
                    ?.firstOrNull()?.jsonObject
                    ?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray

                parts
                    ?.filter { el -> el.jsonObject["thought"]?.jsonPrimitive?.content != "true" }
                    ?.joinToString("") { el ->
                        el.jsonObject["text"]?.jsonPrimitive?.content.orEmpty()
                    }
                    .orEmpty()
            }.getOrDefault("")
        }
    }
}
