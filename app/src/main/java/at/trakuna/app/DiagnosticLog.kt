package at.trakuna.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class DiagnosticEntry(
    val timestamp: Long,
    val severity: String,
    val category: String,
    val message: String
)

internal object DiagnosticLog {
    private const val PREFS = "trakuna_diagnostics"
    private const val KEY = "events"
    private const val MAX_ENTRIES = 150

    @Synchronized
    fun record(context: Context, severity: String, category: String, message: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = readJson(prefs.getString(KEY, null))
        val entry = JSONObject().apply {
            put("timestamp", System.currentTimeMillis())
            put("severity", severity.take(12))
            put("category", category.take(32))
            put("message", redact(message).take(220))
        }
        current.put(entry)
        while (current.length() > MAX_ENTRIES) current.remove(0)
        prefs.edit().putString(KEY, current.toString()).apply()
    }

    @Synchronized
    fun entries(context: Context): List<DiagnosticEntry> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val array = readJson(prefs.getString(KEY, null))
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            DiagnosticEntry(
                timestamp = item.optLong("timestamp"),
                severity = item.optString("severity", "INFO"),
                category = item.optString("category", "App"),
                message = item.optString("message")
            )
        }.reversed()
    }

    fun clear(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY).apply()
    }

    fun exportText(context: Context): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.GERMANY)
        return buildString {
            appendLine("TRAKUNA – lokales Fehlerprotokoll")
            appendLine("Export: ${formatter.format(Date())}")
            appendLine("Es werden keine Paketcodes, IP-Adressen oder Bluetooth-Adressen protokolliert.")
            appendLine()
            entries(context).asReversed().forEach { event ->
                appendLine("${formatter.format(Date(event.timestamp))} [${event.severity}] [${event.category}] ${event.message}")
            }
        }
    }

    private fun readJson(raw: String?): JSONArray = try {
        if (raw.isNullOrBlank()) JSONArray() else JSONArray(raw)
    } catch (_: Exception) {
        JSONArray()
    }

    internal fun redact(value: String): String {
        return value
            .replace(Regex("""(?i)\b(?:\d{1,3}\.){3}\d{1,3}\b"""), "[IP]")
            .replace(Regex("""(?i)\b[0-9a-f]{2}(?::[0-9a-f]{2}){5}\b"""), "[BT-ADRESSE]")
            .replace(Regex("""\b\d{8,}\b"""), "[ZAHLENCODE]")
    }
}
