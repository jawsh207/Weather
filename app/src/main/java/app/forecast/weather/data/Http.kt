package app.forecast.weather.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Plain HTTPS GET for the weather services. Every request carries this app's User-Agent: the
 * National Weather Service asks apps to name themselves and give a contact. A rate limit (429
 * or 503) is retried once after the Retry-After delay, then reported as an error rather than
 * retried again. Errors name the service's host but never the request's full address, so an
 * API key in a query string can't end up in a message.
 */
object Http {
    /** The User-Agent sent with every request; it names the app and where to find it. */
    const val USER_AGENT = "(Weather for Android, github.com/jawsh207/Weather)"

    /**
     * Fetches [url] and returns the body as text. Throws [IOException] for any other failure.
     * Blocking: call it from a background dispatcher only.
     */
    fun get(url: String, accept: String = "application/json"): String {
        repeat(2) { attempt ->
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.setRequestProperty("User-Agent", USER_AGENT)
                conn.setRequestProperty("Accept", accept)
                conn.connectTimeout = 10_000
                conn.readTimeout = 15_000
                val code = conn.responseCode
                if (code == 429 || code == 503) {
                    if (attempt == 0) {
                        val waitSeconds = conn.getHeaderField("Retry-After")?.toLongOrNull() ?: 5L
                        Thread.sleep(minOf(waitSeconds, 30L) * 1000)
                        return@repeat
                    }
                    throw IOException("${URL(url).host} is rate limiting requests (HTTP $code)")
                }
                if (code !in 200..299) throw IOException("HTTP $code from ${URL(url).host}")
                return conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
        }
        throw IOException("No response from ${URL(url).host}")
    }
}
