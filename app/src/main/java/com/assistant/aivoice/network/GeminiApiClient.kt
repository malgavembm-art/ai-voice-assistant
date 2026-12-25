package com.assistant.aivoice.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class GeminiApiClient {
    suspend fun generateText(
        apiKey: String,
        prompt: String,
        preferredModel: String = "auto"
    ): Result<String> =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("कृपया पहले सेटिंग्स में Gemini API Key जोड़ें।")
                )
            }
            val models = if (preferredModel == "auto" || preferredModel.isBlank()) {
                val discovered = fetchAvailableModels(apiKey)
                (discovered + AVAILABLE_MODELS.filter { it != "auto" }).distinct()
            } else {
                val discovered = fetchAvailableModels(apiKey)
                (listOf(preferredModel) + discovered + AVAILABLE_MODELS.filter { it != "auto" && it != preferredModel }).distinct()
            }
            var lastError: Exception? = null
            for (model in models) {
                try {
                    val url = URL(
                        "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
                    )
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        setRequestProperty("Content-Type", "application/json")
                        connectTimeout = 15000
                        readTimeout = 25000
                        doOutput = true
                    }

                    val body = JSONObject().apply {
                        put(
                            "contents",
                            JSONArray().put(
                                JSONObject().put(
                                    "parts",
                                    JSONArray().put(JSONObject().put("text", prompt))
                                )
                            )
                        )
                    }

                    OutputStreamWriter(conn.outputStream).use { writer ->
                        writer.write(body.toString())
                        writer.flush()
                    }

                    val code = conn.responseCode
                    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                    val responseText = stream.bufferedReader().use { it.readText() }
                    conn.disconnect()

                    if (code == 404) {
                        lastError = RuntimeException("API त्रुटि (404): मॉडल $model उपलब्ध नहीं है।")
                        continue
                    }

                    if (code !in 200..299) {
                        return@withContext Result.failure(
                            RuntimeException("API त्रुटि ($code): $responseText")
                        )
                    }

                    val json = JSONObject(responseText)
                    val text = json
                        .getJSONArray("candidates")
                        .getJSONObject(0)
                        .getJSONObject("content")
                        .getJSONArray("parts")
                        .getJSONObject(0)
                        .getString("text")

                    return@withContext Result.success(text.trim())
                } catch (e: Exception) {
                    lastError = e
                }
            }
            Result.failure(lastError ?: RuntimeException("API से कोई जवाब नहीं मिला।"))
        }

    private fun fetchAvailableModels(apiKey: String): List<String> {
        return try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 10000
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return emptyList()
            }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val arr = JSONObject(text).optJSONArray("models") ?: return emptyList()
            val result = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val methods = obj.optJSONArray("supportedGenerationMethods") ?: continue
                var supportsGenerate = false
                for (j in 0 until methods.length()) {
                    if (methods.optString(j) == "generateContent") {
                        supportsGenerate = true
                        break
                    }
                }
                if (supportsGenerate) {
                    val name = obj.optString("name").removePrefix("models/")
                    val lower = name.lowercase()
                    val isExcluded = listOf(
                        "tts", "audio", "image", "imagen", "veo", "embedding",
                        "aqa", "robotics", "computer-use", "live", "native-audio",
                        "dialog", "exp-image", "thinking"
                    ).any { lower.contains(it) }
                    if (name.isNotBlank() && lower.contains("gemini") && !isExcluded) {
                        result.add(name)
                    }
                }
            }
            result.sortedWith(
                compareByDescending<String> { it == "gemini-2.5-flash" }
                    .thenByDescending { it == "gemini-2.0-flash" }
                    .thenByDescending { it.contains("flash") && !it.contains("preview") && !it.contains("exp") }
                    .thenByDescending { it.contains("flash") }
            )
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun generateCode(apiKey: String, taskDescription: String, preferredModel: String = "auto"): Result<String> {
        val prompt = "Write clean, well-commented code for the following task. " +
            "Explain briefly in Hindi:\n$taskDescription"
        return generateText(apiKey, prompt, preferredModel)
    }

    suspend fun generateVideoScript(apiKey: String, topic: String, preferredModel: String = "auto"): Result<String> {
        val prompt = "Create a short video generation storyboard and scene-by-scene prompt script " +
            "in Hindi + English for: $topic"
        return generateText(apiKey, prompt, preferredModel)
    }

    companion object {
        val AVAILABLE_MODELS = listOf(
            "auto",
            "gemini-2.5-flash",
            "gemini-2.5-pro",
            "gemini-2.0-flash",
            "gemini-2.0-flash-lite",
            "gemini-2.0-pro-exp-02-05"
        )
    }
}
