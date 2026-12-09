# TRAKUNA – Paketshop-Arbeitsplatz

TRAKUNA 3.0.1 ist eine Android-App für die Paketannahme und Paketbearbeitung im Shop. Die Neuentwicklung auf dem Branch [feat/trakuna-clean-app-2026-12-06](https://github.com/mouzzlii/Pakete-Scanner/tree/feat/trakuna-clean-app-2026-12-06) startet mit einer eigenständigen Codebasis.

## Aktueller Neuentwicklungsstand

- Klare Arbeitsbereiche für Aufgaben, Erfassung, durchsuchbare Paketliste/Archiv und Shop-Einstellungen.
- Annahme, Retouren, neuer Versand und Zustellerannahme legen Vorgänge an; Kundenabholung und Zustellerübergabe suchen bestehende offene Vorgänge; Kunden-QR prüft nur lokal, ohne einen neuen Vorgang anzulegen.
- DPD, GLS, Hermes und UPS; Österreichische Post ist ausgeschlossen.
- Google Code Scanner mit eingeschränkten Barcodeformaten; unbekannte Codes bleiben ungeordnet.
- Manuelle Browser-Links zu den offiziellen DPD-Business-, GLS-YourGLS-, Hermes-Geschäftskunden- und UPS-My-Choice-Business-Seiten. Keine automatische Anmeldung, Datenübertragung oder Portalaktion.
- AES-GCM-verschlüsselte lokale Speicherung mit Android Keystore, Ereignishistorie und Archivpflicht vor endgültigem Löschen.
- Testmodus ist fest aktiv. Es gibt keine echten Buchungen, Partneraktionen oder Druckaufträge.
- Passwortgeschützte AES-GCM-Sicherungen können exportiert und nach Passphrase-Prüfung sowie ausdrücklicher Bestätigung wiederhergestellt werden. Ohne die eigene Passphrase ist kein Wiederherstellen möglich.
- Ein Druckerprofil kann vorbereitet werden; eine Geräteverbindung oder ein echter Ausdruck ist noch nicht implementiert.
- Die Mitarbeiteransicht zeigt Aufgaben, Erfassen und Pakete; die Administratoransicht zeigt zusätzlich Shop- und Druckereinstellungen. Die Rollenwahl ist nur ein lokaler Testansichtswechsel und keine Authentifizierung oder Zugriffssicherung.

## Entwicklung

Das Projekt verwendet Kotlin, Jetpack Compose, Android SDK 36 und Java 17. Die fachliche Kernlogik liegt im Domain-Paket; die ersten Regressionstests liegen im Android-Testverzeichnis.

Die CI-Prüfung von Build 3.0.0 war vollständig erfolgreich: Domain-/Backup-Unit-Tests, Android-Lint, Debug-APK-Build, Paket-/Signatur-/Berechtigungsprüfung sowie Android-Keystore-Instrumentierung auf API 35. Build 3.0.1 ergänzt getrennte Mitarbeiter-/Administrator-Testansichten und eine endgültige Löschbestätigung; dieser neue Build wird erneut vollständig geprüft. Ein Test auf einem echten Shopgerät, mit Carrier-Originaletiketten oder mit dem konkreten Drucker steht noch aus. Bitte die App daher als Entwicklungs-/Teststand behandeln, nicht als produktionsfertig.

## Produkt- und Geschäftsmodell

TRAKUNA folgt einem Free-first-Modell: Die lokale Grundfunktion bleibt dauerhaft kostenlos und werbefrei. Optionale Betreiber- und Business-Leistungen werden erst nach Implementierung, Sicherheitsprüfung und Pilotvalidierung angeboten. Details: [Produkt- und Geschäftsmodell v1.0](docs/TRAKUNA-FREE-FIRST-PRODUCT-AND-BUSINESS-MODEL-v1.md). Für den ersten Shop-Test siehe [kostenloses Pilotangebot und Testleitfaden](docs/TRAKUNA-PAKETSHOP-PILOT-OFFER-v0.1.md).

## Projektentscheidungen

Siehe [Clean-Start-Spezifikation](docs/TRAKUNA-CLEAN-START.md).

---

## Rights and confidentiality

See [PROPRIETARY-NOTICE.md](PROPRIETARY-NOTICE.md) for the bilingual rights notice, third-party materials disclaimer, and rules for confidential information. Do not place unpublished invention details, customer data, passwords, API keys, or private signing keys in this repository.
