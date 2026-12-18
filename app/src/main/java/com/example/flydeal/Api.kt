package com.example.flydeal

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class FlightDeal(
    val origin: String,
    val destination: String,
    val price: Long,
    val airline: String,
    val flightNumber: String,
    val departureAt: String,
    val returnAt: String,
    val departTime: String,
    val arriveTime: String,
    val durationMin: Int,
    val transfers: Int,
    val roundTrip: Boolean,
    val bookingUrl: String
) {
    val logoUrl: String
        get() = if (airline.isBlank()) "" else "https://pics.avs.io/al_square/80/80/${airline}.png"

    val airlineName: String get() = Api.airlineName(airline)

    val durationText: String
        get() = if (durationMin > 0) "${durationMin / 60}h ${durationMin % 60}m" else ""
}

data class HotelDeal(
    val name: String,
    val stars: Int,
    val price: Long,
    val location: String,
    val photoUrl: String,
    val bookingUrl: String
)

object Api {

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun httpGet(urlStr: String, token: String): String {
        val url = URL(urlStr)
        val c = url.openConnection() as HttpURLConnection
        c.requestMethod = "GET"
        c.connectTimeout = 15000
        c.readTimeout = 20000
        if (token.isNotBlank()) c.setRequestProperty("X-Access-Token", token)
        c.setRequestProperty("Accept", "application/json")
        return try {
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw RuntimeException("HTTP $code: ${body.take(180)}")
            body
        } finally {
            c.disconnect()
        }
    }

    // ---------------- VÉ MÁY BAY (Aviasales Data API v3) ----------------
    fun searchFlights(ctx: Context, origin: String, dest: String, month: String, oneWay: Boolean = true): List<FlightDeal> {
        val token = Store.token(ctx)
        val marker = Store.marker(ctx)
        val cur = Store.currency(ctx)
        if (token.isBlank()) throw RuntimeException("Chưa có API token. Vào Cài đặt để nhập.")

        val url = "https://api.travelpayouts.com/aviasales/v3/prices_for_dates" +
            "?origin=${enc(origin.uppercase())}&destination=${enc(dest.uppercase())}" +
            "&departure_at=${enc(month)}&currency=${enc(cur)}" +
            "&sorting=price&direct=false&one_way=$oneWay&limit=30&page=1" +
            "&token=${enc(token)}"

        val body = httpGet(url, token)
        val root = JSONObject(body)
        if (!root.optBoolean("success", false) && !root.has("data"))
            throw RuntimeException(root.optString("error", "Không lấy được dữ liệu vé."))
        val data = root.optJSONArray("data") ?: JSONArray()
        val out = ArrayList<FlightDeal>()
        for (i in 0 until data.length()) {
            val o = data.getJSONObject(i)
            val link = o.optString("link", "")
            val depRaw = o.optString("departure_at", "")
            val ret = o.optString("return_at", "").take(10)
            val dur = o.optInt("duration", o.optInt("duration_to", 0))
            val depTime = timeOf(depRaw)
            out.add(
                FlightDeal(
                    origin = o.optString("origin", origin),
                    destination = o.optString("destination", dest),
                    price = o.optLong("price", 0L),
                    airline = o.optString("airline", ""),
                    flightNumber = o.optString("flight_number", ""),
                    departureAt = depRaw.take(10),
                    returnAt = ret,
                    departTime = depTime,
                    arriveTime = addMinutes(depTime, dur),
                    durationMin = dur,
                    transfers = o.optInt("transfers", 0),
                    roundTrip = !oneWay && ret.isNotBlank(),
                    bookingUrl = buildFlightUrl(link, marker)
                )
            )
        }
        return out
    }

    private fun timeOf(iso: String): String {
        // "2026-12-26T08:30:00+07:00" -> "08:30"
        val t = iso.indexOf('T')
        return if (t >= 0 && iso.length >= t + 6) iso.substring(t + 1, t + 6) else ""
    }

    private fun addMinutes(hhmm: String, minutes: Int): String {
        if (hhmm.length < 5 || minutes <= 0) return ""
        return try {
            val h = hhmm.substring(0, 2).toInt()
            val m = hhmm.substring(3, 5).toInt()
            val total = h * 60 + m + minutes
            val nh = (total / 60) % 24
            val nm = total % 60
            val next = total >= 24 * 60
            String.format("%02d:%02d", nh, nm) + if (next) " +1" else ""
        } catch (e: Exception) { "" }
    }

    private val AIRLINES = mapOf(
        "VN" to "Vietnam Airlines", "VJ" to "VietJet Air", "QH" to "Bamboo Airways",
        "BL" to "Pacific Airlines", "VU" to "Vietravel Airlines", "TG" to "Thai Airways",
        "FD" to "Thai AirAsia", "AK" to "AirAsia", "SL" to "Thai Lion Air", "PG" to "Bangkok Airways",
        "SQ" to "Singapore Airlines", "MH" to "Malaysia Airlines", "CX" to "Cathay Pacific",
        "KE" to "Korean Air", "OZ" to "Asiana", "JL" to "Japan Airlines", "NH" to "ANA",
        "CI" to "China Airlines", "BR" to "EVA Air", "QR" to "Qatar Airways", "EK" to "Emirates"
    )
    fun airlineName(code: String): String = AIRLINES[code.uppercase()] ?: code

    private fun buildFlightUrl(link: String, marker: String): String {
        if (link.isBlank()) return "https://www.aviasales.com/?marker=${enc(marker)}"
        val base = "https://www.aviasales.com$link"
        val sep = if (base.contains("?")) "&" else "?"
        return if (marker.isBlank()) base else "$base${sep}marker=${enc(marker)}"
    }

    /** Giá rẻ nhất của một tuyến — dùng cho tính năng báo deal. */
    fun cheapestPrice(ctx: Context, origin: String, dest: String, month: String): Long? {
        val deals = searchFlights(ctx, origin, dest, month)
        return deals.minByOrNull { it.price }?.price?.takeIf { it > 0 }
    }

    // ---------------- KHÁCH SẠN (Hotellook cache API) ----------------
    fun searchHotels(ctx: Context, city: String, checkIn: String, checkOut: String): List<HotelDeal> {
        val token = Store.token(ctx)
        val marker = Store.marker(ctx)
        val cur = Store.currency(ctx)
        if (token.isBlank()) throw RuntimeException("Chưa có API token. Vào Cài đặt để nhập.")

        val url = "https://engine.hotellook.com/api/v2/cache.json" +
            "?location=${enc(city)}&currency=${enc(cur)}" +
            "&checkIn=${enc(checkIn)}&checkOut=${enc(checkOut)}" +
            "&adults=2&limit=30&token=${enc(token)}" +
            if (marker.isBlank()) "" else "&marker=${enc(marker)}"

        val body = httpGet(url, token)
        val arr = JSONArray(body)
        val out = ArrayList<HotelDeal>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val name = o.optString("hotelName", "")
            if (name.isBlank()) continue
            val locName = o.optJSONObject("location")?.optString("name") ?: city
            val id = o.optLong("hotelId", 0L)
            val photo = if (id > 0) "https://photo.hotellook.com/image_v2/limit/${id}_0/320/240.auto" else ""
            out.add(
                HotelDeal(
                    name = name,
                    stars = o.optInt("stars", 0),
                    price = o.optDouble("priceFrom", 0.0).toLong(),
                    location = locName,
                    photoUrl = photo,
                    bookingUrl = buildHotelUrl(city, checkIn, checkOut, marker)
                )
            )
        }
        out.sortBy { it.price }
        return out
    }

    private fun buildHotelUrl(city: String, checkIn: String, checkOut: String, marker: String): String {
        return "https://search.hotellook.com/?destination=${enc(city)}" +
            "&checkIn=${enc(checkIn)}&checkOut=${enc(checkOut)}" +
            if (marker.isBlank()) "" else "&marker=${enc(marker)}"
    }
}
