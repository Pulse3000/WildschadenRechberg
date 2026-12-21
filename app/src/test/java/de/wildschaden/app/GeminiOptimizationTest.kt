package de.wildschaden.app

import de.wildschaden.app.data.remote.Candidate
import de.wildschaden.app.data.remote.Content
import de.wildschaden.app.data.remote.GeminiClient
import de.wildschaden.app.data.remote.GeminiErrorCategory
import de.wildschaden.app.data.remote.GeminiErrorParser
import de.wildschaden.app.data.remote.GenerateContentRequest
import de.wildschaden.app.data.remote.GenerateContentResponse
import de.wildschaden.app.data.remote.GenerationConfig
import de.wildschaden.app.data.remote.Part
import de.wildschaden.app.data.remote.PromptFeedback
import de.wildschaden.app.data.remote.WildlifeDamageAnalyzer
import de.wildschaden.app.data.remote.extractVisibleText
import de.wildschaden.app.ui.viewmodel.ChatViewModel
import de.wildschaden.app.ui.viewmodel.HubertusExpertKnowledge
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class GeminiOptimizationTest {

    @Test
    fun `generation config serializes responseMimeType and structured responseSchema cleanly`() {
        val simpleConfig = GenerationConfig(responseMimeType = "application/json")
        val simpleJson = GeminiClient.json.encodeToString(GenerationConfig.serializer(), simpleConfig)
        assertEquals("{\"responseMimeType\":\"application/json\"}", simpleJson)

        val request = WildlifeDamageAnalyzer.buildAnalysisRequest(base64Image = "ZmFrZUJhc2U2NA==")
        val requestJson = GeminiClient.json.encodeToString(GenerateContentRequest.serializer(), request)

        assertTrue(requestJson.contains("\"responseMimeType\":\"application/json\""))
        assertTrue(requestJson.contains("\"responseSchema\""))
        assertTrue(requestJson.contains("\"type\":\"OBJECT\""))
        assertTrue(requestJson.contains("\"enum\""))
        assertTrue(requestJson.contains("\"Schwarzwild (Wildschwein)\""))
        assertTrue(requestJson.contains("\"required\""))

        val decoded = GeminiClient.json.decodeFromString(GenerateContentRequest.serializer(), requestJson)
        assertEquals("application/json", decoded.generationConfig?.responseMimeType)
        assertEquals("OBJECT", decoded.generationConfig?.responseSchema?.type)
        assertEquals(
            listOf("animal", "damageType", "severity", "confidence", "explanation"),
            decoded.generationConfig?.responseSchema?.required
        )
    }

    @Test
    fun `error parser maps 401 403 404 429 5xx and network failures to German diagnostics`() {
        val err401 = GeminiErrorParser.parseHttpError(
            httpCode = 401,
            rawErrorBody = """{"error":{"code":401,"message":"API key not valid","status":"UNAUTHENTICATED"}}"""
        )
        assertEquals(GeminiErrorCategory.AUTH_ERROR, err401.category)
        assertFalse(err401.isRetryableWithFallbackModel)
        assertTrue(err401.userMessageDe.contains("HTTP 401"))
        assertEquals("UNAUTHENTICATED", err401.apiStatus)

        val err403 = GeminiErrorParser.parseHttpError(httpCode = 403)
        assertEquals(GeminiErrorCategory.AUTH_ERROR, err403.category)
        assertFalse(err403.isRetryableWithFallbackModel)
        assertTrue(err403.userMessageDe.contains("HTTP 403"))

        val err404 = GeminiErrorParser.parseHttpError(httpCode = 404)
        assertEquals(GeminiErrorCategory.MODEL_NOT_FOUND, err404.category)
        assertTrue(err404.isRetryableWithFallbackModel)
        assertTrue(err404.userMessageDe.contains("HTTP 404"))

        val err429 = GeminiErrorParser.fromThrowable(
            httpException(429, """{"error":{"code":429,"message":"Quota exceeded","status":"RESOURCE_EXHAUSTED"}}""")
        )
        assertEquals(GeminiErrorCategory.RATE_LIMITED, err429.category)
        assertTrue(err429.isRetryableWithFallbackModel)
        assertTrue(err429.userMessageDe.contains("HTTP 429"))
        assertEquals("RESOURCE_EXHAUSTED", err429.apiStatus)

        val err503 = GeminiErrorParser.parseHttpError(httpCode = 503)
        assertEquals(GeminiErrorCategory.SERVER_ERROR, err503.category)
        assertTrue(err503.isRetryableWithFallbackModel)
        assertTrue(err503.userMessageDe.contains("HTTP 503"))

        val timeoutErr = GeminiErrorParser.fromThrowable(SocketTimeoutException("timeout"))
        assertEquals(GeminiErrorCategory.NETWORK_ERROR, timeoutErr.category)
        assertFalse(timeoutErr.isRetryableWithFallbackModel)
        assertTrue(timeoutErr.userMessageDe.contains("Zeitüberschreitung"))

        val offlineErr = GeminiErrorParser.fromThrowable(UnknownHostException("offline"))
        assertEquals(GeminiErrorCategory.NETWORK_ERROR, offlineErr.category)
        assertTrue(offlineErr.userMessageDe.contains("Offline"))
    }

    @Test
    fun `wildlife analyzer retries fallback models on 404 and 429 and fails fast on 401`() = runTest {
        val request = WildlifeDamageAnalyzer.buildAnalysisRequest("ZmFrZQ==")
        val triedModels = mutableListOf<String>()

        val recovered = WildlifeDamageAnalyzer.executeWithModelFallback(
            models = listOf("legacy-model", "busy-model", "gemini-4-hydrogen"),
            request = request
        ) { model, _ ->
            triedModels += model
            when (model) {
                "legacy-model" -> throw httpException(404, """{"error":{"code":404,"message":"Not found"}}""")
                "busy-model" -> throw httpException(429, """{"error":{"code":429,"message":"Rate limited"}}""")
                else -> GenerateContentResponse(
                    candidates = listOf(
                        Candidate(
                            content = Content(
                                role = "model",
                                parts = listOf(
                                    Part(text = "Internes Denken", thought = true),
                                    Part(
                                        text = """{"animal":"Rehwild","damageType":"Forstschaden (Verbiss / Schäle)","severity":"Mittel","confidence":"Hoch","explanation":"Klarer Knospenverbiss."}"""
                                    )
                                )
                            )
                        )
                    )
                )
            }
        }

        assertEquals(listOf("legacy-model", "busy-model", "gemini-4-hydrogen"), triedModels)
        assertTrue(recovered.isFromCloudAi)
        assertEquals("Rehwild", recovered.animal)
        assertEquals("Forstschaden (Verbiss / Schäle)", recovered.damageType)

        // 401 auth failure should NOT retry fallback models
        val authAttempts = mutableListOf<String>()
        val authFallback = WildlifeDamageAnalyzer.executeWithModelFallback(
            models = listOf("gemini-4-hydrogen", "gemini-3.8-flash"),
            request = request
        ) { model, _ ->
            authAttempts += model
            throw httpException(401, """{"error":{"code":401,"message":"Invalid key"}}""")
        }

        assertEquals(listOf("gemini-4-hydrogen"), authAttempts)
        assertFalse(authFallback.isFromCloudAi)
        assertTrue(authFallback.explanation.contains("HTTP 401"))

        // 400 with responseSchema retries once without schema while preserving responseMimeType
        var sawSchemaFreeRetry = false
        val schemaRetryResult = WildlifeDamageAnalyzer.executeWithModelFallback(
            models = listOf("gemini-4-hydrogen"),
            request = request
        ) { _, req ->
            if (req.generationConfig?.responseSchema != null) {
                throw httpException(400, """{"error":{"code":400,"message":"Schema unsupported"}}""")
            }
            sawSchemaFreeRetry = req.generationConfig?.responseMimeType == "application/json"
            GenerateContentResponse(
                candidates = listOf(
                    Candidate(
                        content = Content(
                            role = "model",
                            parts = listOf(
                                Part(text = """{"animal":"Dachs","damageType":"Sonstiger Wildschaden","severity":"Gering","confidence":"Mittel","explanation":"Trichterförmige Löcher."}""")
                            )
                        )
                    )
                )
            )
        }
        assertTrue(sawSchemaFreeRetry)
        assertTrue(schemaRetryResult.isFromCloudAi)
        assertEquals("Dachs", schemaRetryResult.animal)

        // Safety block returns clear offline fallback
        val safetyResult = WildlifeDamageAnalyzer.executeWithModelFallback(
            models = listOf("gemini-4-hydrogen"),
            request = request
        ) { _, _ ->
            GenerateContentResponse(
                candidates = emptyList(),
                promptFeedback = PromptFeedback(blockReason = "SAFETY")
            )
        }
        assertFalse(safetyResult.isFromCloudAi)
        assertTrue(safetyResult.explanation.contains("SAFETY"))
    }

    @Test
    fun `model fallback chain normalizes model ids and preserves priority order`() {
        val chainFromBlank = GeminiClient.resolveModelFallbackChain("")
        assertEquals(GeminiClient.DEFAULT_MODEL, chainFromBlank.first())
        assertEquals(chainFromBlank.distinct(), chainFromBlank)

        val chainFromPrefixed = GeminiClient.resolveModelFallbackChain("models/gemini-4-neon")
        assertEquals("gemini-4-neon", chainFromPrefixed.first())
        assertTrue(chainFromPrefixed.contains("gemini-4-hydrogen"))
        assertTrue(chainFromPrefixed.contains("gemini-3.5-flash-lite"))
    }

    @Test
    fun `chat history window excludes synthetic greeting caps to 16 messages and starts on user turn`() {
        val conversation = mutableListOf(
            Content(role = "model", parts = listOf(Part(text = HubertusExpertKnowledge.WELCOME_MESSAGE)))
        )
        for (turn in 1..12) {
            conversation += Content(role = "user", parts = listOf(Part(text = "Frage $turn")))
            conversation += Content(role = "model", parts = listOf(Part(text = "Antwort $turn")))
        }
        conversation += Content(role = "user", parts = listOf(Part(text = "Aktuelle Frage 13")))
        conversation += Content(role = "model", parts = listOf(Part(text = "")))

        val trimmed = ChatViewModel.buildRequestHistory(conversation, maxMessages = ChatViewModel.MAX_HISTORY_MESSAGES)

        assertTrue("Expected <= 16 messages, got ${trimmed.size}", trimmed.size <= ChatViewModel.MAX_HISTORY_MESSAGES)
        assertEquals("user", trimmed.first().role)
        assertEquals("user", trimmed.last().role)
        assertEquals("Aktuelle Frage 13", trimmed.last().parts.first().text)
        assertFalse(trimmed.any { it.parts.firstOrNull()?.text == HubertusExpertKnowledge.WELCOME_MESSAGE })
        assertFalse(trimmed.any { it.parts.all { p -> p.text.isNullOrBlank() } })

        val greetingOnly = listOf(
            Content(role = "model", parts = listOf(Part(text = HubertusExpertKnowledge.WELCOME_MESSAGE)))
        )
        assertTrue(ChatViewModel.buildRequestHistory(greetingOnly).isEmpty())
    }

    @Test
    fun `sse delta parser and response extractor ignore thought parts and sentinel markers`() {
        val payload = """
            {"candidates":[{"content":{"parts":[{"text":"Gedanke","thought":true},{"text":"Waidmannsheil!"}]}}]}
        """.trimIndent()
        assertEquals("Waidmannsheil!", ChatViewModel.extractSseDeltaText(payload))
        assertEquals("", ChatViewModel.extractSseDeltaText("[DONE]"))
        assertEquals("", ChatViewModel.extractSseDeltaText("not-json"))

        val response = GenerateContentResponse(
            candidates = listOf(
                Candidate(
                    content = Content(
                        role = "model",
                        parts = listOf(
                            Part(text = "Hidden reasoning", thought = true),
                            Part(text = "Teil 1 "),
                            Part(text = "Teil 2")
                        )
                    )
                )
            )
        )
        assertEquals("Teil 1 Teil 2", response.extractVisibleText())
    }

    @Test
    fun `exif orientation parser and sample size calculator handle portrait photos safely`() {
        val littleEndianOrientation6 = buildMinimalJpegWithExifOrientation(orientation = 6, littleEndian = true)
        assertEquals(6, WildlifeDamageAnalyzer.readJpegExifOrientation(littleEndianOrientation6))
        assertEquals(90f, WildlifeDamageAnalyzer.exifOrientationToTransform(6).rotationDegrees, 0.001f)
        assertFalse(WildlifeDamageAnalyzer.exifOrientationToTransform(6).flipHorizontal)

        val bigEndianOrientation8 = buildMinimalJpegWithExifOrientation(orientation = 8, littleEndian = false)
        assertEquals(8, WildlifeDamageAnalyzer.readJpegExifOrientation(bigEndianOrientation8))
        assertEquals(270f, WildlifeDamageAnalyzer.exifOrientationToTransform(8).rotationDegrees, 0.001f)

        val transposeTransform = WildlifeDamageAnalyzer.exifOrientationToTransform(5)
        assertEquals(270f, transposeTransform.rotationDegrees, 0.001f)
        assertTrue(transposeTransform.flipHorizontal)

        assertEquals(1, WildlifeDamageAnalyzer.readJpegExifOrientation(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)))

        assertEquals(1, WildlifeDamageAnalyzer.calculateInSampleSize(800, 600, 1024))
        assertEquals(2, WildlifeDamageAnalyzer.calculateInSampleSize(4032, 3024, 1024))
        assertEquals(4, WildlifeDamageAnalyzer.calculateInSampleSize(8000, 6000, 1024))
    }

    private fun httpException(code: Int, body: String): HttpException {
        val errorBody = body.toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<String>(code, errorBody))
    }

    private fun buildMinimalJpegWithExifOrientation(orientation: Int, littleEndian: Boolean): ByteArray {
        val tiff = if (littleEndian) {
            byteArrayOf(
                'I'.code.toByte(), 'I'.code.toByte(),
                0x2A, 0x00,
                0x08, 0x00, 0x00, 0x00,
                0x01, 0x00, // 1 IFD entry
                0x12, 0x01, // Tag 0x0112 (Orientation)
                0x03, 0x00, // Type SHORT
                0x01, 0x00, 0x00, 0x00, // Count 1
                orientation.toByte(), 0x00, 0x00, 0x00
            )
        } else {
            byteArrayOf(
                'M'.code.toByte(), 'M'.code.toByte(),
                0x00, 0x2A,
                0x00, 0x00, 0x00, 0x08,
                0x00, 0x01, // 1 IFD entry
                0x01, 0x12, // Tag 0x0112 (Orientation)
                0x00, 0x03, // Type SHORT
                0x00, 0x00, 0x00, 0x01, // Count 1
                0x00, orientation.toByte(), 0x00, 0x00
            )
        }
        val exifHeader = byteArrayOf('E'.code.toByte(), 'x'.code.toByte(), 'i'.code.toByte(), 'f'.code.toByte(), 0x00, 0x00)
        val segmentLength = 2 + exifHeader.size + tiff.size
        return byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(), // SOI
            0xFF.toByte(), 0xE1.toByte(), // APP1
            ((segmentLength ushr 8) and 0xFF).toByte(),
            (segmentLength and 0xFF).toByte()
        ) + exifHeader + tiff + byteArrayOf(0xFF.toByte(), 0xD9.toByte())
    }
}
