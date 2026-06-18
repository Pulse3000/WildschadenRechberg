package com.example

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.api.GeminiApiService
import com.example.api.RetrofitClient
import com.example.api.GenerateContentRequest
import com.example.api.Content
import com.example.api.Part
import com.example.api.GenerationConfig
import com.example.api.ThinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

class ChatViewModel : ViewModel() {
    private val _messages = MutableStateFlow<List<Content>>(emptyList())
    val messages: StateFlow<List<Content>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        _messages.value = listOf(
            Content(role = "model", parts = listOf(Part(text = "Hallo! Ich bin dein Wildschaden-Experte. Frag mich alles zu Spuren, Rechten oder Tierarten.")))
        )
    }

    fun sendMessage(text: String) {
        val userMsg = Content(role = "user", parts = listOf(Part(text = text)))
        _messages.value = _messages.value + userMsg
        _isLoading.value = true

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val apiKey = BuildConfig.GEMINI_API_KEY
                
                val req = GenerateContentRequest(
                    contents = _messages.value,
                    systemInstruction = Content(parts = listOf(Part(text = "Du bist ein erfahrener Experte für Wildschäden in Deutschland (Rechberg und Umgebung). Hilf bei der Identifizierung von Spuren, gib rechtliche Hinweise zum Bundesjagdgesetz und Wildschadensersatz."))),
                    generationConfig = GenerationConfig(thinkingConfig = ThinkingConfig("HIGH"))
                )

                val response = RetrofitClient.service.generateContentStream(apiKey, req)
                
                var currentBotText = ""
                _messages.value = _messages.value + Content(role = "model", parts = listOf(Part(text = currentBotText)))
                
                response.byteStream().bufferedReader().use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        if (line!!.startsWith("data: ")) {
                            val data = line!!.substring(6)
                            if (data == "[DONE]") continue
                            try {
                                val chunk = Json.parseToJsonElement(data).jsonObject
                                val textPart = chunk["candidates"]?.jsonArray
                                    ?.getOrNull(0)?.jsonObject
                                    ?.get("content")?.jsonObject
                                    ?.get("parts")?.jsonArray
                                    ?.getOrNull(0)?.jsonObject
                                    
                                val text = textPart?.get("text")?.jsonPrimitive?.content
                                val outputText = text ?: ""
                                
                                if (outputText.isNotEmpty()) {
                                    currentBotText += outputText
                                    
                                    withContext(Dispatchers.Main) {
                                        val updatedMessages = _messages.value.toMutableList()
                                        updatedMessages[updatedMessages.lastIndex] = Content(role = "model", parts = listOf(Part(text = currentBotText)))
                                        _messages.value = updatedMessages
                                    }
                                }
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                     val updatedMessages = _messages.value.toMutableList()
                     updatedMessages[updatedMessages.lastIndex] = Content(role = "model", parts = listOf(Part(text = "Fehler: ${e.message}")))
                     _messages.value = updatedMessages
                }
            } finally {
                withContext(Dispatchers.Main) {
                    _isLoading.value = false
                }
            }
        }
    }

    fun clearChat() {
        _messages.value = listOf(
            Content(role = "model", parts = listOf(Part(text = "Hallo! Ich bin dein Wildschaden-Experte. Frag mich alles zu Spuren, Rechten oder Tierarten.")))
        )
        _isLoading.value = false
    }
}
