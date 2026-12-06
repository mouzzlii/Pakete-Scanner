package at.trakuna.app.data

import android.content.Context
import at.trakuna.app.domain.Carrier
import at.trakuna.app.domain.OperatorRole
import at.trakuna.app.domain.ParcelRecord
import at.trakuna.app.domain.ParcelStatus
import at.trakuna.app.domain.PrinterMode
import at.trakuna.app.domain.ShopSettings
import at.trakuna.app.domain.WorkType
import org.json.JSONArray
import org.json.JSONObject

/**
 * Device-local persistence. Raw QR payloads and customer personal data are never stored.
 */
class ParcelStore(context: Context) {
    private val preferences = context.getSharedPreferences("trakuna-local-v1", Context.MODE_PRIVATE)

    fun loadParcels(): List<ParcelRecord> {
        val raw = preferences.getString(KEY_PARCELS, "[]") ?: "[]"
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val parcel = runCatching {
                    ParcelRecord(
                        id = item.getString("id"),
                        trackingNumber = item.getString("trackingNumber"),
                        carrier = Carrier.valueOf(item.getString("carrier")),
                        workType = WorkType.valueOf(item.getString("workType")),
                        status = ParcelStatus.valueOf(item.getString("status")),
                        createdAt = item.getLong("createdAt")
                    )
                }.getOrNull()
                if (parcel != null) add(parcel)
            }
        }.sortedByDescending { it.createdAt }
    }

    fun upsertParcel(parcel: ParcelRecord) {
        val updated = loadParcels().filterNot { it.id == parcel.id } + parcel
        val array = JSONArray()
        updated.forEach { item ->
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("trackingNumber", item.trackingNumber)
                    .put("carrier", item.carrier.name)
                    .put("workType", item.workType.name)
                    .put("status", item.status.name)
                    .put("createdAt", item.createdAt)
            )
        }
        preferences.edit().putString(KEY_PARCELS, array.toString()).apply()
    }

    fun loadSettings(): ShopSettings = ShopSettings(
        shopName = preferences.getString(KEY_SHOP_NAME, "Mein Paketshop") ?: "Mein Paketshop",
        operatorRole = enumValue(preferences.getString(KEY_ROLE, null), OperatorRole.EMPLOYEE),
        deviceName = preferences.getString(KEY_DEVICE, "Shop-Gerät") ?: "Shop-Gerät",
        defaultCarrier = enumValue(preferences.getString(KEY_CARRIER, null), Carrier.UNKNOWN),
        printerMode = enumValue(preferences.getString(KEY_PRINTER_MODE, null), PrinterMode.NONE),
        printerName = preferences.getString(KEY_PRINTER_NAME, "") ?: "",
        testMode = true
    )

    fun saveSettings(settings: ShopSettings) {
        preferences.edit()
            .putString(KEY_SHOP_NAME, settings.shopName.trim().ifBlank { "Mein Paketshop" })
            .putString(KEY_ROLE, settings.operatorRole.name)
            .putString(KEY_DEVICE, settings.deviceName.trim().ifBlank { "Shop-Gerät" })
            .putString(KEY_CARRIER, settings.defaultCarrier.name)
            .putString(KEY_PRINTER_MODE, settings.printerMode.name)
            .putString(KEY_PRINTER_NAME, settings.printerName.trim())
            .apply()
    }

    private inline fun <reified T : Enum<T>> enumValue(value: String?, fallback: T): T =
        runCatching { value?.let { enumValueOf<T>(it) } ?: fallback }.getOrDefault(fallback)

    private companion object {
        const val KEY_PARCELS = "parcels"
        const val KEY_SHOP_NAME = "shop_name"
        const val KEY_ROLE = "operator_role"
        const val KEY_DEVICE = "device_name"
        const val KEY_CARRIER = "default_carrier"
        const val KEY_PRINTER_MODE = "printer_mode"
        const val KEY_PRINTER_NAME = "printer_name"
    }
}
