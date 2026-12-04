package com.example.domain

import com.example.model.CityLocation
import com.example.model.PrayerTimesSummary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

object PrayerTimeCalculator {
    val supportedCities = listOf(
        CityLocation("dhaka", "Dhaka, BD", "ঢাকা, বাংলাদেশ", 23.8103, 90.4125, 6.0),
        CityLocation("chattogram", "Chattogram, BD", "চট্টগ্রাম, বাংলাদেশ", 22.3569, 91.7832, 6.0),
        CityLocation("sylhet", "Sylhet, BD", "সিলেট, বাংলাদেশ", 24.8949, 91.8687, 6.0),
        CityLocation("rajshahi", "Rajshahi, BD", "রাজশাহী, বাংলাদেশ", 24.3745, 88.6042, 6.0),
        CityLocation("riyadh", "Riyadh, KSA", "রিয়াদ, সৌদি আরব", 24.7136, 46.6753, 3.0),
        CityLocation("jeddah", "Jeddah, KSA", "জেদ্দা, সৌদি আরব", 21.4858, 39.1925, 3.0),
        CityLocation("makkah", "Makkah, KSA", "মক্কা, সৌদি আরব", 21.3891, 39.8579, 3.0),
        CityLocation("madinah", "Madinah, KSA", "মদিনা, সৌদি আরব", 24.5247, 39.5692, 3.0),
        CityLocation("dubai", "Dubai, UAE", "দুবাই, আমিরাত", 25.2048, 55.2708, 4.0),
        CityLocation("london", "London, UK", "লন্ডন, যুক্তরাজ্য", 51.5072, -0.1276, 0.0)
    )

    fun cityById(id: String): CityLocation =
        supportedCities.firstOrNull { it.id == id } ?: supportedCities.first()

    fun calculateToday(city: CityLocation, calendar: Calendar = Calendar.getInstance()): PrayerTimesSummary {
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)

        val jd = julianDate(year, month, day) - city.longitude / (15.0 * 24.0)
        val d = jd - 2451545.0

        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinDeg(g) + 0.020 * sinDeg(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = radToDeg(atan2(cosDeg(e) * sinDeg(l), cosDeg(l))) / 15.0
        val eqt = q / 15.0 - fixHour(ra)
        val decl = radToDeg(asin(sinDeg(e) * sinDeg(l)))

        val dhuhr = fixHour(12.0 + city.timezoneOffsetHours - city.longitude / 15.0 - eqt)
        val sunrise = dhuhr - sunAngleTime(0.833, city.latitude, decl)
        val sunset = dhuhr + sunAngleTime(0.833, city.latitude, decl)
        // Standard 18 deg Fajr / 18 deg Isha (Karachi/Makkah friendly baseline)
        val fajr = dhuhr - sunAngleTime(18.0, city.latitude, decl)
        val isha = dhuhr + sunAngleTime(18.0, city.latitude, decl)
        val asr = dhuhr + asrTime(1.0, city.latitude, decl)
        val maghrib = sunset

        val nowHours = calendar.get(Calendar.HOUR_OF_DAY) + calendar.get(Calendar.MINUTE) / 60.0
        val schedule = listOf(
            Triple("ফজর", "Fajr", fajr),
            Triple("যোহর", "Dhuhr", dhuhr),
            Triple("আসর", "Asr", asr),
            Triple("মাগরিব", "Maghrib", maghrib),
            Triple("এশা", "Isha", isha)
        )
        val next = schedule.firstOrNull { it.third > nowHours } ?: schedule.first()
        val dateStr = SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()).format(calendar.time)

        return PrayerTimesSummary(
            city = city,
            dateLabel = dateStr,
            fajr = formatHours(fajr),
            sunrise = formatHours(sunrise),
            dhuhr = formatHours(dhuhr),
            asr = formatHours(asr),
            maghrib = formatHours(maghrib),
            isha = formatHours(isha),
            nextPrayerNameBn = next.first,
            nextPrayerNameEn = next.second,
            nextPrayerTime = formatHours(next.third)
        )
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sunAngleTime(angle: Double, lat: Double, decl: Double): Double {
        val num = -sinDeg(angle) - sinDeg(lat) * sinDeg(decl)
        val den = cosDeg(lat) * cosDeg(decl)
        val ratio = (num / den).coerceIn(-1.0, 1.0)
        return radToDeg(acos(ratio)) / 15.0
    }

    private fun asrTime(factor: Double, lat: Double, decl: Double): Double {
        val angle = -radToDeg(atan(1.0 / (factor + tan(degToRad(kotlin.math.abs(lat - decl))))))
        val num = sinDeg(angle) - sinDeg(lat) * sinDeg(decl)
        val den = cosDeg(lat) * cosDeg(decl)
        val ratio = (num / den).coerceIn(-1.0, 1.0)
        return radToDeg(acos(ratio)) / 15.0
    }

    private fun formatHours(hours: Double): String {
        val h = fixHour(hours + 0.5 / 60.0)
        val hr24 = floor(h).toInt()
        val min = floor((h - hr24) * 60.0).toInt()
        val suffix = if (hr24 >= 12) "PM" else "AM"
        val hr12 = when {
            hr24 == 0 -> 12
            hr24 > 12 -> hr24 - 12
            else -> hr24
        }
        return String.format(Locale.US, "%d:%02d %s", hr12, min, suffix)
    }

    private fun degToRad(d: Double) = d * PI / 180.0
    private fun radToDeg(r: Double) = r * 180.0 / PI
    private fun sinDeg(d: Double) = sin(degToRad(d))
    private fun cosDeg(d: Double) = cos(degToRad(d))
    private fun fixAngle(a: Double): Double {
        val res = a - 360.0 * floor(a / 360.0)
        return if (res < 0) res + 360.0 else res
    }
    private fun fixHour(a: Double): Double {
        val res = a - 24.0 * floor(a / 24.0)
        return if (res < 0) res + 24.0 else res
    }
}
