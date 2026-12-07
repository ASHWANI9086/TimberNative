package com.ashwani.timberconnectnative

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/** ViewModel: holds UI state, survives rotation, calls the Repository. */
class AppVM(app: Application) : AndroidViewModel(app) {
    private val repo = Repo()
    private val prefs = app.getSharedPreferences("tc", 0)

    val districts = loadDistricts(app)
    val shops = loadShops(app)

    var state by mutableStateOf(prefs.getString("st", "Punjab") ?: "Punjab")
    var district by mutableStateOf(prefs.getString("di", "") ?: "")
    fun setLoc(s: String, d: String) {
        state = s; district = d
        prefs.edit().putString("st", s).putString("di", d).apply()
    }

    val listings: StateFlow<List<Listing>> = repo.listings()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    var user by mutableStateOf(repo.auth.currentUser?.email)
    fun login(email: String, pw: String, signUp: Boolean, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                if (signUp) repo.auth.createUserWithEmailAndPassword(email, pw).await()
                else repo.auth.signInWithEmailAndPassword(email, pw).await()
                user = repo.auth.currentUser?.email
            } catch (e: Exception) { onError(e.message ?: "Login failed") }
        }
    }
    fun logout() { repo.auth.signOut(); user = null }

    fun post(l: Listing, done: (String) -> Unit) {
        viewModelScope.launch {
            try {
                repo.add(l.copy(uid = repo.auth.currentUser?.uid ?: ""))
                done("Listing posted. It is live for everyone.")
            } catch (e: Exception) { done("Failed: ${e.message}") }
        }
    }

    // ---------- AI chatbot ----------
    val chat = mutableStateListOf<Pair<String, String>>()
    var busy by mutableStateOf(false)

    fun ask(q: String) {
        chat.add("user" to q)
        busy = true
        viewModelScope.launch {
            val answer = askGemini(chat.toList(), systemPrompt())
            chat.add("model" to answer)
            busy = false
        }
    }

    /** Grounds the AI in real app data (location, rates, live listings, verified shops). */
    private fun systemPrompt(): String {
        val rec = (LOCAL[state] ?: emptyList()).joinToString { "$it ${inr(fair(it, "B", state))}/cft" }
        val ls = listings.value.take(15).joinToString("\n") {
            "- ${it.sp} grade ${it.g} ${inr(it.price)}/cft, ${it.qty.toInt()} cft, ${it.seller}, ${it.city}, ${it.st}, phone ${it.ph}"
        }
        val sh = shops.filter { it.state == state }.take(8).joinToString("\n") { "- ${it.name}, ${it.addr}, ${it.phone}" }
        return """You are TimberConnect Assistant for timber buyers and sellers in India.
User location: ${district.ifBlank { "not set" }}, $state.
Locally common timber with indicative rates (grade B): $rec
Live listings:
${ls.ifBlank { "none yet" }}
Verified shops in this state:
${sh.ifBlank { "none" }}
Rules: answer briefly in the same language the user writes (English, Hindi or Punjabi). Use only the listings and shops above when naming sellers, shops or phone numbers; never invent them. Rates are indicative, so tell the user to confirm by calling. Volume in cft = length(ft) x width(in) x thickness(in) / 144; 1 cft = 0.0283 cubic metres. For budget questions compute the estimated total."""
    }
}
