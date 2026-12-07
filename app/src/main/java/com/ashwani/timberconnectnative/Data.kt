package com.ashwani.timberconnectnative

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

val RATES = mapOf("Teak" to 4500.0, "Sal" to 2800.0, "Sheesham" to 2200.0, "Deodar" to 2400.0,
    "Mango" to 1100.0, "Neem" to 900.0, "Acacia" to 1000.0, "Pine" to 700.0)
val GRADE = mapOf("A" to 1.15, "B" to 1.0, "C" to 0.8)

private fun grp(spec: String, vararg st: String) = st.map { it to spec.split(",") }
val LOCAL: Map<String, List<String>> = (
    grp("Sheesham,Acacia,Mango,Neem", "Punjab", "Haryana", "Delhi", "Chandigarh") +
    grp("Deodar,Pine,Sal", "Himachal Pradesh", "Uttarakhand", "Jammu and Kashmir", "Ladakh") +
    grp("Sheesham,Mango,Sal,Acacia", "Uttar Pradesh", "Bihar") +
    grp("Sal,Teak,Mango,Sheesham", "Jharkhand", "Odisha", "Chhattisgarh", "West Bengal") +
    grp("Teak,Sal,Mango,Neem", "Madhya Pradesh", "Maharashtra") +
    grp("Acacia,Neem,Sheesham,Teak", "Gujarat", "Rajasthan") +
    grp("Teak,Mango,Neem,Acacia", "Karnataka", "Kerala", "Tamil Nadu", "Andhra Pradesh", "Telangana",
        "Puducherry", "Goa", "Lakshadweep", "Dadra and Nagar Haveli", "Daman and Diu") +
    grp("Sal,Teak,Pine,Mango", "Assam", "Arunachal Pradesh", "Manipur", "Meghalaya", "Mizoram",
        "Nagaland", "Tripura", "Sikkim")
    ).toMap()

/** Indicative fair price per cft: base rate x grade x (local timber is cheaper). */
fun fair(sp: String, g: String, st: String): Double =
    (RATES[sp] ?: 0.0) * (GRADE[g] ?: 1.0) * (if (LOCAL[st]?.contains(sp) == true) 0.92 else 1.08)

/** Volume in cubic feet: length(ft) x width(in) x thickness(in) / 144 */
fun cft(l: Double, w: Double, t: Double) = l * w * t / 144.0
fun inr(x: Double) = "₹" + String.format("%,.0f", x)
fun String.d() = toDoubleOrNull() ?: 0.0

data class Listing(
    val id: Long = 0, val sp: String = "", val g: String = "B", val price: Double = 0.0,
    val qty: Double = 0.0, val seller: String = "", val city: String = "", val st: String = "",
    val ph: String = "", val addr: String = "", val note: String = "", val ts: Long = 0, val uid: String = ""
)

data class Shop(
    val name: String, val city: String, val addr: String, val phone: String, val hours: String,
    val rating: Double, val reviews: Int, val placeId: String, val lat: Double, val lng: Double
) {
    val state: String
        get() = when {
            "Mohali" in addr -> "Punjab"
            "Panchkula" in addr -> "Haryana"
            else -> mapOf("Nawanshahr" to "Punjab", "Ludhiana" to "Punjab", "Jalandhar" to "Punjab",
                "Chandigarh" to "Chandigarh", "Yamunanagar" to "Haryana", "Delhi" to "Delhi")[city] ?: ""
        }
}

fun loadDistricts(c: Context): Map<String, List<String>> {
    val o = JSONObject(c.assets.open("districts.json").bufferedReader().use { it.readText() })
    val out = linkedMapOf<String, List<String>>()
    for (k in o.keys()) { val a = o.getJSONArray(k); out[k] = List(a.length()) { i -> a.getString(i) } }
    return out
}

fun loadShops(c: Context): List<Shop> {
    val a = JSONArray(c.assets.open("shops.json").bufferedReader().use { it.readText() })
    return List(a.length()) { i ->
        val r = a.getJSONArray(i)
        Shop(r.getString(0), r.getString(1), r.getString(2), r.getString(3), r.getString(4),
            r.getDouble(5), r.getInt(6), r.getString(7), r.getDouble(9), r.getDouble(10))
    }
}
