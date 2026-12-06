# TRAKUNA 3.0 – Wiederverwendungsentscheidungen

Stand: 06.12.2026

## Grundsatz

TRAKUNA 3.0 ist eine neue Android-Codebasis ab `main` dieses Repositories. Es wurden keine App-Quellcodedateien aus den früheren Paketprojekten kopiert, gecherry-picked oder zusammengeführt. Frühere Repositories und Branches bleiben erhalten. Sie dienen nur als überprüfbare Referenz für Anforderungen und bewährte Erkenntnisse.

## Ergebnis des Projektvergleichs

| Quelle | Verifizierter Stand / Erkenntnis | Entscheidung für TRAKUNA 3.0 |
|---|---|---|
| `mouzzlii/Pakete` | Früher Compose-Prototyp mit manueller Tracking-Eingabe und externer Trackingseite. Nummernlängen-Heuristik ist ausdrücklich unzuverlässig; kein Paketshop-Workflow und kein integrierter Scanner belegt. | Manuelle Eingabe bleibt als gleichwertiger Fallback. Längenheuristik und Prototyp-Code werden verworfen. |
| `mouzzlii/Pakete-neu` | Aktueller README-Stand enthält keine belegten App-Funktionen. | Keine Funktion oder Quelldatei übernommen. |
| `mouzzlii/Paketescanner` | Aktueller README-Stand enthält keine belegten App-Funktionen. | Keine Funktion oder Quelldatei übernommen. |
| `mouzzlii/ShopScannerNeu` | Aktueller Hauptstand enthält nur Repository-/Rechtehinweise, keinen belegten App-Kern. | Keine Funktion oder Quelldatei übernommen. |
| `mouzzlii/multi-carrier-gateway-neu` | Frühere Android-/Web-Prototypablage, nicht die aktuelle Quelle der Integrationsverträge. | Keine App-Codeübernahme. Nur der Bedarf an einer erweiterbaren, einheitlichen Carrier-Oberfläche bleibt. |
| `mouzzlii/Fuck` – TRAKUNA V1 | Reale lokale Android-Funktionen; besonders wertvoll: AES-GCM mit Android Keystore, Fehler-geschlossenes Verhalten, validierte Backups, Ereignishistorie, getrennte Abhol-/Zustellerübergabe-Ereignisse, Archivpflicht und Instrumentierungstests. | Diese Sicherheits- und Datenintegritätsprinzipien werden neu implementiert. V1-Quellcode wird nicht übernommen. |
| `mouzzlii/multi-carrier-gateway` | Architekturentwürfe trennen lokale Shopvorgänge von externen Carrier-Aktionen, definieren Capability-Verträge und beschreiben sichere HTTPS-Ereignissynchronisierung sowie eine gemeinsame Smartphone-/Drucker-Zielarchitektur. | Nur die Verträge und Grenzen werden als neue Spezifikation übernommen. Es wird kein nicht vorhandener Gateway-Dienst behauptet. |
| `mouzzlii/Kreislauf` | Eigenständiges regionales Tauschsystem, fachlich nicht Teil eines Paketshop-Scanners. | Vollständig außerhalb des TRAKUNA-Umfangs. Keine gemeinsame App und keine Codeübernahme. |

## Bewusst beibehaltene Funktionen

1. Smartphone-Kamera-Scan und manuelle Eingabe als gleichwertige Wege.
2. Paketshop-Aufgaben in einer App statt separater Apps pro Paketdienst.
3. Aufgaben für Annahme, Retouren, Abholung, Kundencode, neuen Versand und Zustellerübergabe.
4. Lokale, verschlüsselte Speicherung mit Android Keystore.
5. Ereignishistorie und Archivpflicht; endgültiges Löschen erst nach Archivierung eines abgeschlossenen Vorgangs.
6. Geprüfte JSON-Sicherung und explizit bestätigte Wiederherstellung.
7. Konservative Carrier-Hinweise mit manueller Bestätigung.
8. Fest verriegelter Testmodus ohne externe Buchung, Portalautomation oder echten Druck.
9. Ein-Drucker-Ziel und sichere Mehrgeräte-Synchronisierung als spätere, separat zu prüfende Architektur.

## Bewusst verworfene Ansätze

- Carrier-Zuordnung nur aufgrund von Ziffernanzahl, Präfix oder einer unbestätigten Regex.
- Automatische Buchung, Portal-Scraping, Login-Automation oder Auslesen fremder Sitzungscookies.
- Gleichsetzung einer lokalen Speicherung mit einer Carrier-Bestätigung.
- Unsicherer Peer-to-Peer-/Klartext-HTTP-Server zwischen Paketshop-Geräten.
- Ungeprüfte DataWedge-/Zebra-Abhängigkeit, weil die neue Zielbedienung auf Smartphone-Scans ausgerichtet ist.
- Ungesicherte Druck- oder Labeltransporte ohne bestätigtes Druckermodell und echte Hardwaretests.
- Direkte Übernahme alter Build-Skripte oder veralteter Android-Abhängigkeiten.

## Status und Grenzen

Diese Dokumentation hält die Entscheidungen fest. Sie ersetzt keinen Ende-zu-Ende-Test. Der aktuelle Stand ist ein Entwicklungs-/Test-MVP; produktive Carrier-APIs, Anmeldung, Mehrgeräte-Synchronisierung und reale Druckerkommunikation sind noch nicht aktiviert.
