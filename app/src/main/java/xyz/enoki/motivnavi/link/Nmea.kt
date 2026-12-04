package xyz.enoki.motivnavi.link

import android.location.Location
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/** Location → NMEA 0183（$GPRMC と $GPGGA） */
object Nmea {
    private const val KNOTS_PER_MPS = 1.9438445

    fun sentences(loc: Location): String = rmc(loc) + gga(loc)

    fun rmc(loc: Location): String {
        val c = utc(loc.time)
        val speed = if (loc.hasSpeed()) fmt("%.2f", loc.speed * KNOTS_PER_MPS) else ""
        val course = if (loc.hasBearing() && loc.hasSpeed() && loc.speed > 0.5f) fmt("%.1f", loc.bearing) else ""
        val date = fmt("%02d%02d%02d", c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR) % 100)
        return wrap("GPRMC,${time(c)},A,${lat(loc.latitude)},${lon(loc.longitude)},$speed,$course,$date,,,A")
    }

    fun gga(loc: Location): String {
        val c = utc(loc.time)
        val sats = loc.extras?.getInt("satellites", 0)?.takeIf { it > 0 } ?: 8
        val hdop = if (loc.hasAccuracy()) fmt("%.1f", (loc.accuracy / 5f).coerceIn(0.5f, 50f)) else "1.0"
        val alt = if (loc.hasAltitude()) fmt("%.1f", loc.altitude) else "0.0"
        return wrap("GPGGA,${time(c)},${lat(loc.latitude)},${lon(loc.longitude)},1,$sats,$hdop,$alt,M,0.0,M,,")
    }

    private fun utc(t: Long) = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = t }

    private fun time(c: Calendar) = fmt(
        "%02d%02d%02d.%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE),
        c.get(Calendar.SECOND), c.get(Calendar.MILLISECOND) / 10
    )

    private fun lat(v: Double): String {
        val a = abs(v)
        val d = a.toInt()
        return fmt("%02d%07.4f", d, (a - d) * 60) + if (v >= 0) ",N" else ",S"
    }

    private fun lon(v: Double): String {
        val a = abs(v)
        val d = a.toInt()
        return fmt("%03d%07.4f", d, (a - d) * 60) + if (v >= 0) ",E" else ",W"
    }

    private fun wrap(body: String): String {
        var cs = 0
        for (ch in body) cs = cs xor ch.code
        return "$" + body + "*" + fmt("%02X", cs) + "\r\n"
    }

    private fun fmt(f: String, vararg a: Any) = String.format(Locale.US, f, *a)
}
