package de.wildschaden.app.data.remote

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import de.wildschaden.app.BuildConfig
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Streaming
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit

@Serializable
data class GenerateContentRequest(
    val contents: List<Content>,
    val systemInstruction: Content? = null,
    val generationConfig: GenerationConfig? = null
)

@Serializable
data class GenerateContentResponse(
    val candidates: List<Candidate>? = null,
    val promptFeedback: PromptFeedback? = null,
    val usageMetadata: UsageMetadata? = null
)

@Serializable
data class PromptFeedback(
    val blockReason: String? = null,
    val blockReasonMessage: String? = null
)

@Serializable
data class UsageMetadata(
    val promptTokenCount: Int? = null,
    val candidatesTokenCount: Int? = null,
    val totalTokenCount: Int? = null
)

@Serializable
data class Candidate(
    val content: Content? = null,
    val finishReason: String? = null
)

@Serializable
data class Content(
    val parts: List<Part>,
    val role: String? = null
)

@Serializable
data class Part(
    val text: String? = null,
    val inlineData: InlineData? = null,
    val thought: Boolean? = null
)

@Serializable
data class InlineData(
    val mimeType: String,
    val data: String
)

@Serializable
data class ResponseSchema(
    val type: String,
    val description: String? = null,
    @SerialName("enum")
    val enumValues: List<String>? = null,
    val properties: Map<String, ResponseSchema>? = null,
    val required: List<String>? = null,
    val items: ResponseSchema? = null,
    val nullable: Boolean? = null
)

@Serializable
data class GenerationConfig(
    val temperature: Float? = null,
    val topP: Float? = null,
    val maxOutputTokens: Int? = null,
    val responseMimeType: String? = null,
    val responseSchema: ResponseSchema? = null,
    val thinkingConfig: ThinkingConfig? = null
)

@Serializable
data class ThinkingConfig(
    val thinkingLevel: String
)

@Serializable
data class GeminiErrorEnvelope(
    val error: GeminiErrorDetail? = null
)

@Serializable
data class GeminiErrorDetail(
    val code: Int? = null,
    val message: String? = null,
    val status: String? = null
)

enum class GeminiErrorCategory {
    AUTH_ERROR,
    MODEL_NOT_FOUND,
    RATE_LIMITED,
    INVALID_REQUEST,
    SERVER_ERROR,
    NETWORK_ERROR,
    UNKNOWN
}

data class GeminiApiError(
    val httpCode: Int?,
    val category: GeminiErrorCategory,
    val apiStatus: String? = null,
    val apiMessage: String? = null,
    val userMessageDe: String,
    val isRetryableWithFallbackModel: Boolean = false
)

fun GenerateContentResponse.extractVisibleText(): String? {
    val combined = candidates
        ?.firstOrNull()
        ?.content
        ?.parts
        ?.filter { it.thought != true }
        ?.mapNotNull { it.text }
        ?.joinToString("")
        ?.trim()
    return combined?.takeIf { it.isNotEmpty() }
}

object GeminiErrorParser {
    private const val MAX_API_DETAIL_LENGTH = 120

    fun parseHttpError(httpCode: Int, rawErrorBody: String? = null): GeminiApiError {
        val parsed = rawErrorBody
            ?.takeIf { it.isNotBlank() }
            ?.let { body ->
                runCatching {
                    GeminiClient.json.decodeFromString(GeminiErrorEnvelope.serializer(), body).error
                }.getOrNull()
            }

        val apiStatus = parsed?.status?.trim()?.takeIf { it.isNotEmpty() }
        val apiMessage = parsed?.message
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.take(MAX_API_DETAIL_LENGTH)
            ?.takeIf { it.isNotEmpty() }

        return when (httpCode) {
            401 -> GeminiApiError(
                httpCode = httpCode,
                category = GeminiErrorCategory.AUTH_ERROR,
                apiStatus = apiStatus,
                apiMessage = apiMessage,
                userMessageDe = "Gemini API-Schlüssel ungültig oder abgelaufen (HTTP 401). Bitte Schlüssel in local.properties prüfen.",
                isRetryableWithFallbackModel = false
            )

            403 -> GeminiApiError(
                httpCode = httpCode,
                category = GeminiErrorCategory.AUTH_ERROR,
                apiStatus = apiStatus,
                apiMessage = apiMessage,
                userMessageDe = "Zugriff auf die Gemini API verweigert (HTTP 403). Bitte API-Schlüssel-Berechtigungen prüfen.",
                isRetryableWithFallbackModel = false
            )

            404 -> GeminiApiError(
                httpCode = httpCode,
                category = GeminiErrorCategory.MODEL_NOT_FOUND,
                apiStatus = apiStatus,
                apiMessage = apiMessage,
                userMessageDe = "Angefordertes Gemini-Modell nicht verfügbar (HTTP 404).",
                isRetryableWithFallbackModel = true
            )

            429 -> GeminiApiError(
                httpCode = httpCode,
                category = GeminiErrorCategory.RATE_LIMITED,
                apiStatus = apiStatus,
                apiMessage = apiMessage,
                userMessageDe = "Gemini-Anfragelimit erreicht (HTTP 429). Bitte kurz warten oder später erneut versuchen.",
                isRetryableWithFallbackModel = true
            )

            400 -> {
                val detailSuffix = apiMessage?.let { ": $it" }.orEmpty()
                GeminiApiError(
                    httpCode = httpCode,
                    category = GeminiErrorCategory.INVALID_REQUEST,
                    apiStatus = apiStatus,
                    apiMessage = apiMessage,
                    userMessageDe = "Ungültige Anfrage an die Gemini API (HTTP 400)$detailSuffix.",
                    isRetryableWithFallbackModel = false
                )
            }

            in 500..599 -> GeminiApiError(
                httpCode = httpCode,
                category = GeminiErrorCategory.SERVER_ERROR,
                apiStatus = apiStatus,
                apiMessage = apiMessage,
                userMessageDe = "Gemini-Server vorübergehend nicht erreichbar (HTTP $httpCode). Bitte später erneut versuchen.",
                isRetryableWithFallbackModel = true
            )

            else -> {
                val detailSuffix = apiMessage?.let { ": $it" }.orEmpty()
                GeminiApiError(
                    httpCode = httpCode,
                    category = GeminiErrorCategory.UNKNOWN,
                    apiStatus = apiStatus,
                    apiMessage = apiMessage,
                    userMessageDe = "Gemini API-Fehler (HTTP $httpCode)$detailSuffix.",
                    isRetryableWithFallbackModel = false
                )
            }
        }
    }

    fun fromThrowable(throwable: Throwable): GeminiApiError {
        return when (throwable) {
            is HttpException -> {
                val body = runCatching { throwable.response()?.errorBody()?.string() }.getOrNull()
                parseHttpError(throwable.code(), body)
            }

            is SocketTimeoutException -> GeminiApiError(
                httpCode = null,
                category = GeminiErrorCategory.NETWORK_ERROR,
                userMessageDe = "Zeitüberschreitung bei der Verbindung zu Gemini. Bitte Empfang prüfen.",
                isRetryableWithFallbackModel = false
            )

            is UnknownHostException -> GeminiApiError(
                httpCode = null,
                category = GeminiErrorCategory.NETWORK_ERROR,
                userMessageDe = "Keine Internetverbindung zu Gemini (Offline-Revier).",
                isRetryableWithFallbackModel = false
            )

            is IOException -> GeminiApiError(
                httpCode = null,
                category = GeminiErrorCategory.NETWORK_ERROR,
                userMessageDe = "Netzwerkfehler bei der Verbindung zu Gemini.",
                isRetryableWithFallbackModel = false
            )

            else -> GeminiApiError(
                httpCode = null,
                category = GeminiErrorCategory.UNKNOWN,
                userMessageDe = "Unerwarteter Fehler bei der Gemini-Anfrage.",
                isRetryableWithFallbackModel = false
            )
        }
    }
}

interface GeminiApiService {
    @POST("v1beta/models/{model}:generateContent")
    suspend fun generateContent(
        @Path("model") model: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body request: GenerateContentRequest
    ): GenerateContentResponse

    @POST("v1beta/models/{model}:streamGenerateContent?alt=sse")
    @Streaming
    suspend fun generateContentStream(
        @Path("model") model: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body request: GenerateContentRequest
    ): ResponseBody
}

object GeminiClient {
    const val DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com/"
    const val DEFAULT_MODEL = "gemini-4-hydrogen"

    val FALLBACK_MODELS: List<String> = listOf(
        DEFAULT_MODEL,
        "gemini-3.8-flash",
        "gemini-3.5-flash-lite",
        "gemini-flash-latest"
    )

    private val placeholderValues = setOf(
        "",
        "YOUR_GEMINI_API_KEY",
        "MY_GEMINI_API_KEY",
        "YOUR_API_KEY",
        "PLACEHOLDER"
    )

    fun isApiKeyConfigured(apiKey: String = BuildConfig.GEMINI_API_KEY): Boolean {
        val trimmed = apiKey.trim()
        val normalized = trimmed.uppercase(Locale.ROOT)
        return trimmed.isNotEmpty() &&
            normalized !in placeholderValues &&
            !normalized.startsWith("YOUR_")
    }

    fun normalizeModelId(model: String): String {
        val cleaned = model.trim().removePrefix("models/").trim()
        return cleaned.ifEmpty { DEFAULT_MODEL }
    }

    fun resolveModelFallbackChain(primaryModel: String = BuildConfig.GEMINI_MODEL): List<String> {
        val primary = normalizeModelId(primaryModel)
        return buildList {
            add(primary)
            FALLBACK_MODELS.forEach { fallback ->
                if (fallback !in this) {
                    add(fallback)
                }
            }
        }
    }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .callTimeout(90, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    val json: Json by lazy {
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = false
            explicitNulls = false
        }
    }

    val service: GeminiApiService by lazy {
        val configuredUrl = BuildConfig.GEMINI_BASE_URL.trim().ifEmpty { DEFAULT_BASE_URL }
        val baseUrl = if (configuredUrl.endsWith("/")) configuredUrl else "$configuredUrl/"
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GeminiApiService::class.java)
    }
}
