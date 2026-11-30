package at.trakuna.app

object CarrierLabelFormatRules {
    fun handoffNote(carrier: String): String = when (carrier.trim().uppercase()) {
        "HERMES" -> "Hermes: kleineres Originaletikett beibehalten; nicht auf DPD/GLS vergrößern."
        "DPD", "GLS" -> "$carrier: Originalformat des Hersteller-PDFs beibehalten; nicht zuschneiden."
        else -> "Herstelleretikett: Originalformat und Seitenverhältnis beibehalten."
    }
}
