package at.trakuna.app.domain

enum class Carrier(val label: String) {
    DPD("DPD"),
    GLS("GLS"),
    HERMES("Hermes"),
    UPS("UPS"),
    UNKNOWN("Unbekannt")
}

enum class BarcodeKind {
    CODE_128,
    CODE_39,
    QR,
    DATA_MATRIX,
    PDF_417,
    AZTEC,
    OTHER
}

enum class WorkType(val label: String, val description: String) {
    CUSTOMER_ACCEPTANCE("Kundenpaket annehmen", "Ein bereits frankiertes Paket im Shop annehmen"),
    CUSTOMER_RETURN("Kundenretoure", "Eine vorbereitete Retoure entgegennehmen"),
    CUSTOMER_PICKUP("Kundenabholung", "Ein vorhandenes Paket an den Kunden ausgeben"),
    CUSTOMER_QR("Kunden-QR scannen", "Eine Kundenkennung lokal auslesen und prüfen"),
    NEW_SHIPMENT("Neuer Versand", "Eine neue Sendung am Schalter erfassen"),
    COURIER_ACCEPTANCE("Zustellerannahme", "Pakete vom Zusteller entgegennehmen"),
    COURIER_HANDOVER("Zustellerübergabe", "Pakete für den Zusteller bereitstellen")
}

enum class ParcelStatus(val label: String) {
    OPEN("Offen"),
    COMPLETED("Erledigt"),
    CANCELLED("Abgebrochen")
}

enum class ParcelEventType {
    CREATED,
    STATUS_CHANGED,
    CUSTOMER_PICKUP_CONFIRMED,
    COURIER_HANDOVER_CONFIRMED,
    ARCHIVED,
    RESTORED
}

data class ParcelEvent(
    val at: Long,
    val type: ParcelEventType,
    val fromStatus: ParcelStatus? = null,
    val toStatus: ParcelStatus? = null
)

enum class OperatorRole(val label: String) {
    ADMIN("Administrator"),
    EMPLOYEE("Mitarbeiter")
}

enum class PrinterMode(val label: String) {
    NONE("Noch nicht eingerichtet"),
    WIFI("WLAN"),
    BLUETOOTH("Bluetooth")
}

data class ParcelRecord(
    val id: String,
    val trackingNumber: String,
    val carrier: Carrier,
    val workType: WorkType,
    val status: ParcelStatus = ParcelStatus.OPEN,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt,
    val history: List<ParcelEvent> = listOf(ParcelEvent(createdAt, ParcelEventType.CREATED, toStatus = status)),
    val archivedAt: Long? = null
)

data class ScanAssessment(
    val trackingNumber: String?,
    val suggestedCarrier: Carrier?,
    val requiresConfirmation: Boolean,
    val message: String
)

data class ShopSettings(
    val shopName: String = "Mein Paketshop",
    val operatorRole: OperatorRole = OperatorRole.EMPLOYEE,
    val deviceName: String = "Shop-Gerät",
    val defaultCarrier: Carrier = Carrier.UNKNOWN,
    val printerMode: PrinterMode = PrinterMode.NONE,
    val printerName: String = "",
    val testMode: Boolean = true
)

sealed class BackupValidation {
    data class Valid(val recordCount: Int) : BackupValidation()
    data class Invalid(val reason: String) : BackupValidation()
}
