package com.ashwani.timberconnectnative

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

fun Context.go(i: Intent) {
    try { startActivity(i) } catch (e: Exception) { Toast.makeText(this, "No app found", Toast.LENGTH_SHORT).show() }
}
fun Context.view(url: String) = go(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
fun Context.dial(num: String) = go(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + num.filter { it.isDigit() || it == '+' })))

// ---------- reusable widgets ----------
@Composable
fun Pick(label: String, value: String, options: List<String>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text(if (value.isBlank()) label else "$label: $value", Modifier.weight(1f))
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o -> DropdownMenuItem(text = { Text(o) }, onClick = { onPick(o); open = false }) }
        }
    }
}

@Composable
fun Field(label: String, v: String, kb: KeyboardType = KeyboardType.Text, pw: Boolean = false,
          modifier: Modifier = Modifier.fillMaxWidth(), on: (String) -> Unit) {
    OutlinedTextField(value = v, onValueChange = on, modifier = modifier, label = { Text(label) },
        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = kb),
        visualTransformation = if (pw) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None)
}

@Composable
fun LocPicker(vm: AppVM) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Pick("State", vm.state, vm.districts.keys.toList()) { vm.setLoc(it, "") }
        Pick("District", vm.district, vm.districts[vm.state].orEmpty()) { vm.setLoc(vm.state, it) }
    }
}

// ---------- 1. Home: recommendations + live listings ----------
@Composable
fun Home(vm: AppVM, open: (Listing) -> Unit) {
    val all by vm.listings.collectAsState()
    val key = vm.district.take(5)
    val list = all.sortedBy { if (it.st == vm.state) (if (key.isNotBlank() && it.city.startsWith(key, true)) 0 else 1) else 2 }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { LocPicker(vm) }
        item { Text("Recommended timber for ${vm.state}", style = MaterialTheme.typography.titleMedium) }
        items(LOCAL[vm.state] ?: listOf("Sheesham", "Mango", "Neem")) { sp ->
            val f = fair(sp, "B", vm.state)
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(sp, fontWeight = FontWeight.Bold)
                    Text("${inr(f * .95)} – ${inr(f * 1.05)} /cft")
                }
            }
        }
        item { Text("Indicative rates (grade B). Confirm by calling.", style = MaterialTheme.typography.bodySmall) }
        item { Text("Timber for sale (live)", style = MaterialTheme.typography.titleMedium) }
        if (list.isEmpty()) item { Text("No listings yet. Log in and use the Sell tab to post the first one.") }
        items(list) { l ->
            Card(Modifier.fillMaxWidth().clickable { open(l) }) {
                Column(Modifier.padding(14.dp)) {
                    Text("${l.sp} (${l.g}) – ${inr(l.price)}/cft", fontWeight = FontWeight.Bold)
                    Text("${l.seller} · ${l.city}, ${l.st} · ${l.qty.toInt()} cft")
                }
            }
        }
    }
}

// ---------- listing detail + bargain meter ----------
@Composable
fun Detail(l: Listing, back: () -> Unit) {
    val ctx = LocalContext.current
    BackHandler(onBack = back)
    var pct by remember { mutableStateOf(0.9f) }
    var qty by remember { mutableStateOf("50") }
    val f = fair(l.sp, l.g, l.st)
    val p = l.price * pct.toDouble()
    val n = qty.d()
    val verdict = when {
        p >= l.price * .97 -> "Seller will likely agree to this price."
        p >= f * .95 -> "Seller may come down to about ${inr((p + l.price) / 2)}."
        else -> "Too low – seller will likely refuse."
    }
    Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton(onClick = back) { Text("← Back") }
        Text("${l.sp} (Grade ${l.g})", style = MaterialTheme.typography.headlineSmall)
        Text("${inr(l.price)}/cft · fair estimate ≈ ${inr(f)}/cft", fontWeight = FontWeight.Bold)
        Text("${l.qty.toInt()} cft available. ${l.note}")
        Text("${l.seller}\n${if (l.addr.isNotBlank()) l.addr + ", " else ""}${l.city}, ${l.st}\nPhone: +91 ${l.ph}")
        Button(onClick = { ctx.dial("+91${l.ph}") }, modifier = Modifier.fillMaxWidth()) { Text("Call seller") }
        Button(onClick = {
            val msg = "Hello ${l.seller}, I found your ${l.sp} listing on TimberConnect. I want ${n.toInt()} cft at ${inr(p)}/cft. Is it available?"
            ctx.view("https://wa.me/91${l.ph}?text=" + Uri.encode(msg))
        }, modifier = Modifier.fillMaxWidth()) { Text("Order on WhatsApp") }
        Text("Bargain meter", style = MaterialTheme.typography.titleMedium)
        Slider(value = pct, onValueChange = { pct = it }, valueRange = 0.6f..1.1f)
        Text("Your offer: ${inr(p)}/cft  ·  total ${inr(n * p)}", fontWeight = FontWeight.Bold)
        Text(verdict)
        Field("Quantity (cft)", qty, KeyboardType.Number) { qty = it }
    }
}

// ---------- 2. Shops ----------
@Composable
fun Shops(vm: AppVM) {
    val ctx = LocalContext.current
    val s = vm.shops.filter { it.state == vm.state }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { LocPicker(vm) }
        item {
            Button(modifier = Modifier.fillMaxWidth(), onClick = {
                ctx.view("https://www.google.com/maps/search/" + Uri.encode("timber merchants in ${vm.district.ifBlank { vm.state }}, ${vm.state}"))
            }) { Text("Find timber shops in this district (Google Maps)") }
        }
        if (s.isEmpty()) item { Text("No checked shops for this state yet. Use the Maps button above; it works for every district.") }
        items(s) { sh ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(sh.name, fontWeight = FontWeight.Bold)
                    Text("${sh.addr}\n${sh.hours}\nRating ${sh.rating} (${sh.reviews})")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { ctx.dial(sh.phone) }) { Text("Call") }
                        OutlinedButton(onClick = {
                            ctx.view("https://www.google.com/maps/dir/?api=1&destination=${sh.lat},${sh.lng}&destination_place_id=${sh.placeId}")
                        }) { Text("Directions") }
                    }
                }
            }
        }
    }
}

// ---------- 3. AI chatbot ----------
@Composable
fun Chat(vm: AppVM) {
    var q by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (vm.chat.isEmpty()) item {
                Text("Ask me anything about timber. Example: \"I need 500 sq ft of teak under 2 lakh\" or \"Which wood is best for a door frame?\"")
            }
            items(vm.chat) { (role, text) ->
                Box(Modifier.fillMaxWidth(), contentAlignment = if (role == "user") Alignment.CenterEnd else Alignment.CenterStart) {
                    Card(colors = CardDefaults.cardColors(
                        containerColor = if (role == "user") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                        Text(text, Modifier.padding(10.dp))
                    }
                }
            }
            if (vm.busy) item { CircularProgressIndicator() }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = q, onValueChange = { q = it }, modifier = Modifier.weight(1f),
                placeholder = { Text("Ask the assistant…") })
            Button(onClick = { if (q.isNotBlank() && !vm.busy) { vm.ask(q.trim()); q = "" } }) { Text("Send") }
        }
    }
}

// ---------- 4. Tools: rate guide + wood calculator ----------
@Composable
fun Tools(vm: AppVM) {
    var sp by remember { mutableStateOf("Teak") }
    var g by remember { mutableStateOf("B") }
    var l by remember { mutableStateOf("6") }
    var w by remember { mutableStateOf("8") }
    var t by remember { mutableStateOf("2") }
    var n by remember { mutableStateOf("1") }
    val v = cft(l.d(), w.d(), t.d()) * n.d()
    val f = fair(sp, g, vm.state)
    Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Rate guide and wood calculator", style = MaterialTheme.typography.titleMedium)
        Pick("Timber", sp, RATES.keys.toList()) { sp = it }
        Pick("Quality", g, listOf("A", "B", "C")) { g = it }
        Field("Length (feet)", l, KeyboardType.Number) { l = it }
        Field("Width (inch)", w, KeyboardType.Number) { w = it }
        Field("Thickness (inch)", t, KeyboardType.Number) { t = it }
        Field("Number of pieces", n, KeyboardType.Number) { n = it }
        Text("Volume: ${"%.3f".format(v)} cft = ${"%.4f".format(v * 0.0283168)} m³", fontWeight = FontWeight.Bold)
        Text("Fair rate in ${vm.state}: ${inr(f * .95)} – ${inr(f * 1.05)} per cft")
        Text("Estimated value: ${inr(v * f)}")
        Text("Formula: cft = length(ft) × width(in) × thickness(in) ÷ 144. Rates are indicative estimates, not live market prices.",
            style = MaterialTheme.typography.bodySmall)
    }
}

// ---------- 5. Sell (needs login) ----------
@Composable
fun Sell(vm: AppVM) {
    if (vm.user == null) { Login(vm); return }
    var sp by remember { mutableStateOf("Teak") }
    var g by remember { mutableStateOf("B") }
    var price by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var ph by remember { mutableStateOf("") }
    var addr by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Logged in as ${vm.user}", style = MaterialTheme.typography.bodySmall)
        Pick("Timber", sp, RATES.keys.toList()) { sp = it }
        Pick("Quality", g, listOf("A", "B", "C")) { g = it }
        Field("Price per cft (₹)", price, KeyboardType.Number) { price = it }
        Field("Quantity (cft)", qty, KeyboardType.Number) { qty = it }
        Field("Shop / your name", name) { name = it }
        Field("Mobile number (10 digits)", ph, KeyboardType.Phone) { ph = it }
        LocPicker(vm)
        Field("Address (optional)", addr) { addr = it }
        Field("Note (optional)", note) { note = it }
        Button(modifier = Modifier.fillMaxWidth(), onClick = {
            val phone = ph.filter { it.isDigit() }.takeLast(10)
            if (price.d() <= 0 || price.d() >= 1e6 || qty.d() <= 0 || name.isBlank() || phone.length != 10 || vm.district.isBlank()) {
                msg = "Please fill price, quantity, name, a 10-digit mobile number and choose a district."
            } else {
                val now = System.currentTimeMillis()
                vm.post(Listing(now, sp, g, price.d(), qty.d(), name.trim().take(80), vm.district, vm.state, phone,
                    addr.trim().take(120), note.trim().take(120), now)) { msg = it }
            }
        }) { Text("Post listing") }
        if (msg.isNotBlank()) Text(msg)
        TextButton(onClick = { vm.logout() }) { Text("Log out") }
    }
}

@Composable
fun Login(vm: AppVM) {
    var email by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Log in to sell timber", style = MaterialTheme.typography.titleMedium)
        Text("An account lets you manage your own listings and keeps fake listings away.")
        Field("Email", email, KeyboardType.Email) { email = it }
        Field("Password (min 6 characters)", pw, KeyboardType.Password, pw = true) { pw = it }
        Button(modifier = Modifier.fillMaxWidth(), onClick = { vm.login(email.trim(), pw, false) { err = it } }) { Text("Log in") }
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { vm.login(email.trim(), pw, true) { err = it } }) { Text("Create account") }
        if (err.isNotBlank()) Text(err, color = MaterialTheme.colorScheme.error)
    }
}
