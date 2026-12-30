package app.forecast.weather.data

import org.json.JSONObject

/**
 * The text under [key], or null when it's missing, empty or JSON null. Use this instead of
 * optString for anything a service can send as null: on Android, optString turns a JSON null into
 * the word "null", which would then be shown on screen.
 */
fun JSONObject.text(key: String): String? = if (isNull(key)) null else optString(key).ifEmpty { null }
