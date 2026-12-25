package com.assistant.aivoice.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class GeminiApiClient {
    suspend fun generateText(apiKey: String, prompt: String): Result<String> =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("कृपया पहले सेटिंग्स में Gemini API Key जोड़ें।")
                )
            }
            try {
                val url = URL(
                    "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=$apiKey"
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

                Result.success(text.trim())
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun generateCode(apiKey: String, taskDescription: String): Result<String> {
        val prompt = "Write clean, well-commented code for the following task. " +
            "Explain briefly in Hindi:\n$taskDescription"
        return generateText(apiKey, prompt)
    }

    suspend fun generateVideoScript(apiKey: String, topic: String): Result<String> {
        val prompt = "Create a short video generation storyboard and scene-by-scene prompt script " +
            "in Hindi + English for: $topic"
        return generateText(apiKey, prompt)
    }
}
