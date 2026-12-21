package de.wildschaden.app.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import de.wildschaden.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.util.Locale

@Serializable
data class WildlifeAnalysisResult(
    val animal: String,
    val damageType: String,
    val severity: String,
    val confidence: String,
    val explanation: String,
    val isFromCloudAi: Boolean
)

object WildlifeDamageAnalyzer {
    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private const val ANALYSIS_PROMPT = """Untersuche dieses Foto eines Wildschadens in Deutschland (Region Baden-Württemberg / Schwäbische Alb).

Klassifiziere präzise:
1. Tierart (wähle genau eine passende Kategorie aus:
   "Schwarzwild (Wildschwein)", "Rehwild", "Rotwild", "Damwild", "Dachs", "Feldhase", "Fuchs / Raubwild", oder "Sonstige Wildart")
2. Schadensart (wähle:
   "Wiesenumbruch (Schwarzwildschaden)", "Feldfraß / Maisschaden", "Getreideschaden (Weizen, Gerste)", "Forstschaden (Verbiss / Schäle)", "Kartoffelumbruch / -fraß", "Rapsfraß", "Silageschaden / Ballenfraß", oder "Sonstiger Wildschaden")
3. Schweregrad (wähle genau eines: "Gering", "Mittel", "Schwer")
4. Begründung / sichtbare Spuren (z.B. Erdtiefe, aufgeworfene Grasnarbe, Fährten, Verbisskanten, Kot/Losung).

Antworte ausschließlich mit einem validen JSON-Objekt ohne Markdown-Backticks:
{
  "animal": "Schwarzwild (Wildschwein)",
  "damageType": "Wiesenumbruch (Schwarzwildschaden)",
  "severity": "Mittel",
  "confidence": "Hoch",
  "explanation": "Typisches Umbrechen der Grasnarbe (Brechen) durch Schwarzwild mit sichtbarer Wurzelsuche."
}"""

    suspend fun analyzeDamagePhoto(
        context: Context,
        imageUri: Uri
    ): WildlifeAnalysisResult = withContext(Dispatchers.IO) {
        val bitmap = loadAndDownscaleBitmap(context, imageUri, maxDimension = 1024)
            ?: return@withContext fallbackOfflineAnalysis("Konnte Bilddatei nicht laden")

        val base64Image = try {
            bitmapToBase64(bitmap)
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
        if (!GeminiClient.isApiKeyConfigured()) {
            return@withContext fallbackOfflineAnalysis("Kein API-Schlüssel konfiguriert (Offline-Modus)")
        }

        val request = GenerateContentRequest(
            contents = listOf(
                Content(
                    parts = listOf(
                        Part(text = ANALYSIS_PROMPT),
                        Part(inlineData = InlineData(mimeType = "image/jpeg", data = base64Image))
                    )
                )
            ),
            generationConfig = GenerationConfig(temperature = 0.2f)
        )

        try {
            val response = GeminiClient.service.generateContent(
                model = BuildConfig.GEMINI_MODEL.ifBlank { "gemini-3.5-flash" },
                apiKey = BuildConfig.GEMINI_API_KEY.trim(),
                request = request
            )
            val candidateText = response.candidates
                ?.firstOrNull()
                ?.content
                ?.parts
                ?.firstOrNull { !it.text.isNullOrBlank() }
                ?.text

            if (candidateText.isNullOrBlank()) {
                fallbackOfflineAnalysis("Keine Textantwort von Gemini erhalten")
            } else {
                parseAiJson(candidateText)
            }
        } catch (e: Exception) {
            val msg = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Offline"
            fallbackOfflineAnalysis("Netzwerkfehler: $msg")
        }
    }

    internal fun parseAiJson(rawText: String): WildlifeAnalysisResult {
        return try {
            val cleaned = rawText
                .replace("```json", "", ignoreCase = true)
                .replace("```", "")
                .trim()
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            val jsonSlice = if (start != -1 && end != -1 && end > start) {
                cleaned.substring(start, end + 1)
            } else {
                cleaned
            }

            val obj = lenientJson.parseToJsonElement(jsonSlice).jsonObject
            val animal = obj["animal"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                ?: "Schwarzwild (Wildschwein)"
            val damageType = obj["damageType"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                ?: "Wiesenumbruch (Schwarzwildschaden)"
            val rawSeverity = obj["severity"]?.jsonPrimitive?.content?.lowercase(Locale.ROOT) ?: "mittel"
            val severity = when (rawSeverity) {
                "gering" -> "Gering"
                "schwer" -> "Schwer"
                else -> "Mittel"
            }
            val confidence = obj["confidence"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                ?: "Mittel"
            val explanation = obj["explanation"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                ?: "Automatische Bilderkennung durch Gemini."

            WildlifeAnalysisResult(
                animal = animal,
                damageType = damageType,
                severity = severity,
                confidence = confidence,
                explanation = explanation,
                isFromCloudAi = true
            )
        } catch (_: Exception) {
            val animal = when {
                rawText.contains("reh", ignoreCase = true) -> "Rehwild"
                rawText.contains("rotwild", ignoreCase = true) -> "Rotwild"
                rawText.contains("dachs", ignoreCase = true) -> "Dachs"
                rawText.contains("hase", ignoreCase = true) -> "Feldhase"
                else -> "Schwarzwild (Wildschwein)"
            }
            val severity = when {
                rawText.contains("gering", ignoreCase = true) -> "Gering"
                rawText.contains("schwer", ignoreCase = true) -> "Schwer"
                else -> "Mittel"
            }
            val damageType = if (animal == "Schwarzwild (Wildschwein)") {
                "Wiesenumbruch (Schwarzwildschaden)"
            } else {
                "Feldfraß / Maisschaden"
            }
            WildlifeAnalysisResult(
                animal = animal,
                damageType = damageType,
                severity = severity,
                confidence = "Mittel (Heuristisch)",
                explanation = rawText.trim().take(200),
                isFromCloudAi = true
            )
        }
    }

    internal fun fallbackOfflineAnalysis(reason: String): WildlifeAnalysisResult {
        return WildlifeAnalysisResult(
            animal = "Schwarzwild (Wildschwein)",
            damageType = "Wiesenumbruch (Schwarzwildschaden)",
            severity = "Mittel",
            confidence = "Offline-Schätzung",
            explanation = "Lokale Heuristik ($reason): Schwarzwildumbruch auf Grünland angenommen. Bitte Angaben prüfen.",
            isFromCloudAi = false
        )
    }

    private fun loadAndDownscaleBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
        return try {
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }
            if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) return null

            var sampleSize = 1
            while (
                boundsOptions.outWidth / sampleSize > maxDimension ||
                boundsOptions.outHeight / sampleSize > maxDimension
            ) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun bitmapToBase64(bitmap: Bitmap): String {
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, output)
        return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }
}
