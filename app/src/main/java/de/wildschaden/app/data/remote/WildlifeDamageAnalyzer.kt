package de.wildschaden.app.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import de.wildschaden.app.BuildConfig
import de.wildschaden.app.data.local.WildlifeCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Locale
import kotlin.math.max

@Serializable
data class WildlifeAnalysisResult(
    val animal: String,
    val damageType: String,
    val severity: String,
    val confidence: String,
    val explanation: String,
    val isFromCloudAi: Boolean
)

internal data class ExifTransform(
    val rotationDegrees: Float,
    val flipHorizontal: Boolean
)

object WildlifeDamageAnalyzer {
    private const val MAX_IMAGE_DIMENSION = 1024
    private const val JPEG_QUALITY = 80
    private const val EXIF_HEADER_MAX_BYTES = 131_072

    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    internal val ANALYSIS_RESPONSE_SCHEMA = ResponseSchema(
        type = "OBJECT",
        properties = mapOf(
            "animal" to ResponseSchema(
                type = "STRING",
                description = "Identifizierte Wildtierart in Deutschland",
                enumValues = WildlifeCatalog.WILDLIFE_SPECIES
            ),
            "damageType" to ResponseSchema(
                type = "STRING",
                description = "Kategorie des Wildschadens",
                enumValues = WildlifeCatalog.DAMAGE_TYPES
            ),
            "severity" to ResponseSchema(
                type = "STRING",
                description = "Schweregrad des Schadens",
                enumValues = listOf("Gering", "Mittel", "Schwer")
            ),
            "confidence" to ResponseSchema(
                type = "STRING",
                description = "Sicherheit der Einschätzung",
                enumValues = listOf("Hoch", "Mittel", "Gering")
            ),
            "explanation" to ResponseSchema(
                type = "STRING",
                description = "Kurze fachliche Begründung anhand sichtbarer Spuren"
            )
        ),
        required = listOf("animal", "damageType", "severity", "confidence", "explanation")
    )

    private const val ANALYSIS_PROMPT = """Untersuche dieses Foto eines Wildschadens in Deutschland (Region Baden-Württemberg / Schwäbische Alb).

Klassifiziere präzise:
1. Tierart (wähle genau eine passende Kategorie aus:
   "Schwarzwild (Wildschwein)", "Rehwild", "Rotwild", "Damwild", "Dachs", "Feldhase", "Fuchs / Raubwild", oder "Sonstige Wildart")
2. Schadensart (wähle:
   "Wiesenumbruch (Schwarzwildschaden)", "Feldfraß / Maisschaden", "Getreideschaden (Weizen, Gerste)", "Forstschaden (Verbiss / Schäle)", "Kartoffelumbruch / -fraß", "Rapsfraß", "Silageschaden / Ballenfraß", oder "Sonstiger Wildschaden")
3. Schweregrad (wähle genau eines: "Gering", "Mittel", "Schwer")
4. Konfidenz (wähle genau eines: "Hoch", "Mittel", "Gering")
5. Begründung / sichtbare Spuren (z.B. Erdtiefe, aufgeworfene Grasnarbe, Fährten, Verbisskanten, Kot/Losung).

Antworte ausschließlich mit einem validen JSON-Objekt gemäß dem vorgegebenen Schema."""

    suspend fun analyzeDamagePhoto(
        context: Context,
        imageUri: Uri
    ): WildlifeAnalysisResult = withContext(Dispatchers.IO) {
        if (!GeminiClient.isApiKeyConfigured()) {
            return@withContext fallbackOfflineAnalysis("Kein API-Schlüssel konfiguriert (Offline-Modus)")
        }

        val bitmap = loadAndDownscaleBitmap(context, imageUri, maxDimension = MAX_IMAGE_DIMENSION)
            ?: return@withContext fallbackOfflineAnalysis("Konnte Bilddatei nicht laden")

        val base64Image = try {
            bitmapToBase64(bitmap)
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }

        val request = buildAnalysisRequest(base64Image)
        val models = GeminiClient.resolveModelFallbackChain(BuildConfig.GEMINI_MODEL)
        val apiKey = BuildConfig.GEMINI_API_KEY.trim()

        executeWithModelFallback(
            models = models,
            request = request
        ) { model, req ->
            GeminiClient.service.generateContent(
                model = model,
                apiKey = apiKey,
                request = req
            )
        }
    }

    internal fun buildAnalysisRequest(
        base64Image: String,
        includeSchema: Boolean = true
    ): GenerateContentRequest {
        return GenerateContentRequest(
            contents = listOf(
                Content(
                    role = "user",
                    parts = listOf(
                        Part(text = ANALYSIS_PROMPT),
                        Part(inlineData = InlineData(mimeType = "image/jpeg", data = base64Image))
                    )
                )
            ),
            generationConfig = GenerationConfig(
                temperature = 0.2f,
                responseMimeType = "application/json",
                responseSchema = if (includeSchema) ANALYSIS_RESPONSE_SCHEMA else null
            )
        )
    }

    internal suspend fun executeWithModelFallback(
        models: List<String>,
        request: GenerateContentRequest,
        invoke: suspend (model: String, request: GenerateContentRequest) -> GenerateContentResponse
    ): WildlifeAnalysisResult {
        val candidates = models.ifEmpty { GeminiClient.FALLBACK_MODELS }
        var lastReason = "Keine Textantwort von Gemini erhalten"

        for (index in candidates.indices) {
            val model = candidates[index]
            val hasMoreModels = index < candidates.lastIndex

            try {
                val response = invoke(model, request)
                val candidateText = response.extractVisibleText()
                if (!candidateText.isNullOrBlank()) {
                    return parseAiJson(candidateText)
                }

                val blockReason = response.promptFeedback?.blockReason
                if (!blockReason.isNullOrBlank()) {
                    return fallbackOfflineAnalysis("Anfrage durch Sicherheitsfilter blockiert ($blockReason)")
                }

                lastReason = "Keine Textantwort von Gemini ($model) erhalten"
                if (!hasMoreModels) {
                    return fallbackOfflineAnalysis(lastReason)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val parsedError = GeminiErrorParser.fromThrowable(e)

                // If a custom endpoint or model rejects responseSchema with HTTP 400, retry once with JSON MIME type only.
                if (
                    parsedError.category == GeminiErrorCategory.INVALID_REQUEST &&
                    request.generationConfig?.responseSchema != null
                ) {
                    val schemaFreeRequest = request.copy(
                        generationConfig = request.generationConfig.copy(responseSchema = null)
                    )
                    try {
                        val retryResponse = invoke(model, schemaFreeRequest)
                        val retryText = retryResponse.extractVisibleText()
                        if (!retryText.isNullOrBlank()) {
                            return parseAiJson(retryText)
                        }
                    } catch (retryCancelled: CancellationException) {
                        throw retryCancelled
                    } catch (retryError: Exception) {
                        return fallbackOfflineAnalysis(GeminiErrorParser.fromThrowable(retryError).userMessageDe)
                    }
                }

                lastReason = parsedError.userMessageDe
                if (!parsedError.isRetryableWithFallbackModel || !hasMoreModels) {
                    return fallbackOfflineAnalysis(lastReason)
                }
            }
        }

        return fallbackOfflineAnalysis(lastReason)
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
            val rawSeverity = obj["severity"]?.jsonPrimitive?.content?.trim()?.lowercase(Locale.ROOT) ?: "mittel"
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
                rawText.contains("damwild", ignoreCase = true) -> "Damwild"
                rawText.contains("dachs", ignoreCase = true) -> "Dachs"
                rawText.contains("hase", ignoreCase = true) -> "Feldhase"
                rawText.contains("fuchs", ignoreCase = true) -> "Fuchs / Raubwild"
                else -> "Schwarzwild (Wildschwein)"
            }
            val severity = when {
                rawText.contains("gering", ignoreCase = true) -> "Gering"
                rawText.contains("schwer", ignoreCase = true) -> "Schwer"
                else -> "Mittel"
            }
            val damageType = when {
                rawText.contains("verbiss", ignoreCase = true) || rawText.contains("forst", ignoreCase = true) ->
                    "Forstschaden (Verbiss / Schäle)"
                rawText.contains("mais", ignoreCase = true) ->
                    "Feldfraß / Maisschaden"
                rawText.contains("getreide", ignoreCase = true) || rawText.contains("weizen", ignoreCase = true) ->
                    "Getreideschaden (Weizen, Gerste)"
                rawText.contains("kartoffel", ignoreCase = true) ->
                    "Kartoffelumbruch / -fraß"
                rawText.contains("raps", ignoreCase = true) ->
                    "Rapsfraß"
                rawText.contains("silage", ignoreCase = true) || rawText.contains("ballen", ignoreCase = true) ->
                    "Silageschaden / Ballenfraß"
                animal == "Schwarzwild (Wildschwein)" ->
                    "Wiesenumbruch (Schwarzwildschaden)"
                else ->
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
        val cleanReason = reason.trim().ifEmpty { "Offline" }
        return WildlifeAnalysisResult(
            animal = "Schwarzwild (Wildschwein)",
            damageType = "Wiesenumbruch (Schwarzwildschaden)",
            severity = "Mittel",
            confidence = "Offline-Schätzung",
            explanation = "Lokale Heuristik ($cleanReason): Schwarzwildumbruch auf Grünland angenommen. Bitte Angaben prüfen.",
            isFromCloudAi = false
        )
    }

    internal fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        if (width <= 0 || height <= 0 || maxDimension <= 0) return 1
        var sampleSize = 1
        while (
            width / (sampleSize * 2) >= maxDimension ||
            height / (sampleSize * 2) >= maxDimension
        ) {
            sampleSize *= 2
        }
        return sampleSize
    }

    internal fun exifOrientationToTransform(orientation: Int): ExifTransform {
        return when (orientation) {
            2 -> ExifTransform(rotationDegrees = 0f, flipHorizontal = true)
            3 -> ExifTransform(rotationDegrees = 180f, flipHorizontal = false)
            4 -> ExifTransform(rotationDegrees = 180f, flipHorizontal = true)
            5 -> ExifTransform(rotationDegrees = 270f, flipHorizontal = true)
            6 -> ExifTransform(rotationDegrees = 90f, flipHorizontal = false)
            7 -> ExifTransform(rotationDegrees = 90f, flipHorizontal = true)
            8 -> ExifTransform(rotationDegrees = 270f, flipHorizontal = false)
            else -> ExifTransform(rotationDegrees = 0f, flipHorizontal = false)
        }
    }

    internal fun readJpegExifOrientation(bytes: ByteArray): Int {
        if (bytes.size < 12) return 1
        // Verify JPEG SOI marker (0xFF 0xD8)
        if ((bytes[0].toInt() and 0xFF) != 0xFF || (bytes[1].toInt() and 0xFF) != 0xD8) {
            return 1
        }

        var pos = 2
        while (pos + 4 <= bytes.size) {
            if ((bytes[pos].toInt() and 0xFF) != 0xFF) return 1
            while (pos < bytes.size && (bytes[pos].toInt() and 0xFF) == 0xFF) {
                pos++
            }
            if (pos >= bytes.size) return 1
            val marker = bytes[pos].toInt() and 0xFF
            pos++

            // Stop at Start of Scan (0xDA) or End of Image (0xD9)
            if (marker == 0xDA || marker == 0xD9) return 1
            // Standalone markers without payload length
            if (marker == 0x01 || marker in 0xD0..0xD8) continue

            if (pos + 2 > bytes.size) return 1
            val segmentLength = ((bytes[pos].toInt() and 0xFF) shl 8) or (bytes[pos + 1].toInt() and 0xFF)
            if (segmentLength < 2 || pos + segmentLength > bytes.size) return 1

            val payloadStart = pos + 2
            val payloadEnd = pos + segmentLength

            if (marker == 0xE1 && payloadEnd - payloadStart >= 14) {
                val hasExifHeader =
                    bytes[payloadStart] == 'E'.code.toByte() &&
                        bytes[payloadStart + 1] == 'x'.code.toByte() &&
                        bytes[payloadStart + 2] == 'i'.code.toByte() &&
                        bytes[payloadStart + 3] == 'f'.code.toByte() &&
                        bytes[payloadStart + 4] == 0.toByte() &&
                        bytes[payloadStart + 5] == 0.toByte()

                if (hasExifHeader) {
                    return parseTiffOrientation(bytes, tiffStart = payloadStart + 6, tiffEnd = payloadEnd)
                }
            }

            pos += segmentLength
        }
        return 1
    }

    private fun parseTiffOrientation(bytes: ByteArray, tiffStart: Int, tiffEnd: Int): Int {
        if (tiffStart + 8 > tiffEnd) return 1
        val littleEndian = when {
            bytes[tiffStart] == 'I'.code.toByte() && bytes[tiffStart + 1] == 'I'.code.toByte() -> true
            bytes[tiffStart] == 'M'.code.toByte() && bytes[tiffStart + 1] == 'M'.code.toByte() -> false
            else -> return 1
        }

        val magic = readUInt16(bytes, tiffStart + 2, littleEndian)
        if (magic != 42) return 1

        val firstIfdOffset = readUInt32(bytes, tiffStart + 4, littleEndian)
        if (firstIfdOffset < 8L || firstIfdOffset > (tiffEnd - tiffStart).toLong()) return 1

        val ifdStart = tiffStart + firstIfdOffset.toInt()
        if (ifdStart + 2 > tiffEnd) return 1

        val entryCount = readUInt16(bytes, ifdStart, littleEndian)
        for (i in 0 until entryCount) {
            val entryOffset = ifdStart + 2 + i * 12
            if (entryOffset + 12 > tiffEnd) break
            val tag = readUInt16(bytes, entryOffset, littleEndian)
            if (tag == 0x0112) {
                val orientation = readUInt16(bytes, entryOffset + 8, littleEndian)
                return if (orientation in 1..8) orientation else 1
            }
        }
        return 1
    }

    private fun readUInt16(bytes: ByteArray, offset: Int, littleEndian: Boolean): Int {
        val b0 = bytes[offset].toInt() and 0xFF
        val b1 = bytes[offset + 1].toInt() and 0xFF
        return if (littleEndian) b0 or (b1 shl 8) else (b0 shl 8) or b1
    }

    private fun readUInt32(bytes: ByteArray, offset: Int, littleEndian: Boolean): Long {
        val b0 = (bytes[offset].toInt() and 0xFF).toLong()
        val b1 = (bytes[offset + 1].toInt() and 0xFF).toLong()
        val b2 = (bytes[offset + 2].toInt() and 0xFF).toLong()
        val b3 = (bytes[offset + 3].toInt() and 0xFF).toLong()
        return if (littleEndian) {
            b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
        } else {
            (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
        }
    }

    private fun readHeaderBytes(stream: InputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        var remaining = maxBytes
        while (remaining > 0) {
            val read = stream.read(buffer, 0, minOf(buffer.size, remaining))
            if (read <= 0) break
            output.write(buffer, 0, read)
            remaining -= read
        }
        return output.toByteArray()
    }

    private fun loadAndDownscaleBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
        return try {
            val exifOrientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                readJpegExifOrientation(readHeaderBytes(stream, EXIF_HEADER_MAX_BYTES))
            } ?: 1

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }
            if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) return null

            val sampleSize = calculateInSampleSize(
                width = boundsOptions.outWidth,
                height = boundsOptions.outHeight,
                maxDimension = maxDimension
            )

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return null

            val transform = exifOrientationToTransform(exifOrientation)
            val largestSide = max(decoded.width, decoded.height)
            val scale = if (largestSide > maxDimension) {
                maxDimension.toFloat() / largestSide.toFloat()
            } else {
                1f
            }

            val needsTransform = scale < 1f || transform.rotationDegrees != 0f || transform.flipHorizontal
            if (!needsTransform) {
                return decoded
            }

            val matrix = Matrix().apply {
                if (scale < 1f) {
                    postScale(scale, scale)
                }
                if (transform.flipHorizontal) {
                    postScale(-1f, 1f)
                }
                if (transform.rotationDegrees != 0f) {
                    postRotate(transform.rotationDegrees)
                }
            }

            try {
                val transformed = Bitmap.createBitmap(
                    decoded,
                    0,
                    0,
                    decoded.width,
                    decoded.height,
                    matrix,
                    true
                )
                if (transformed !== decoded && !decoded.isRecycled) {
                    decoded.recycle()
                }
                transformed
            } catch (t: Throwable) {
                if (!decoded.isRecycled) {
                    decoded.recycle()
                }
                throw t
            }
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun bitmapToBase64(bitmap: Bitmap): String {
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
        return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }
}
