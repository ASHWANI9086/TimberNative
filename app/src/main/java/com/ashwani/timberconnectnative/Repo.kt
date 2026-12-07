package com.ashwani.timberconnectnative

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Repository: the only class that talks to Firebase (Auth + Firestore). */
class Repo {
    private val db = Firebase.firestore
    val auth = Firebase.auth

    /** Real-time stream of listings (Firestore snapshot listener wrapped in a Flow). */
    fun listings(): Flow<List<Listing>> = callbackFlow {
        val reg = db.collection("market").orderBy("ts", Query.Direction.DESCENDING).limit(300)
            .addSnapshotListener { s, _ -> if (s != null) trySend(s.toObjects(Listing::class.java)) }
        awaitClose { reg.remove() }
    }

    suspend fun add(l: Listing) { db.collection("market").add(l).await() }
}

/** Gemini REST call. history = list of (role, text) with role "user" or "model". */
suspend fun askGemini(history: List<Pair<String, String>>, system: String): String = withContext(Dispatchers.IO) {
    val key = BuildConfig.GEMINI_API_KEY
    if (key.isBlank()) return@withContext "AI key missing. Add GEMINI_API_KEY to local.properties and rebuild."
    try {
        val contents = JSONArray()
        history.forEach { (role, text) ->
            contents.put(JSONObject().put("role", role)
                .put("parts", JSONArray().put(JSONObject().put("text", text))))
        }
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", contents)
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/${BuildConfig.GEMINI_MODEL}:generateContent")
        val c = url.openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.setRequestProperty("Content-Type", "application/json")
        c.setRequestProperty("x-goog-api-key", key)
        c.doOutput = true
        c.connectTimeout = 15000
        c.readTimeout = 40000
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val txt = stream.bufferedReader().use { it.readText() }
        if (code !in 200..299) return@withContext "AI error $code. Check the API key, model name and quota."
        JSONObject(txt).getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
    } catch (e: Exception) {
        "AI request failed: ${e.message}"
    }
}
