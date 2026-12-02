# TRAKUNA 3.0 – V4 TEST ONLY

**Produktlinie:** TRAKUNA 3.0  
**Testbuild-Kennzeichnung:** V4 TEST ONLY  
**Android package (Debug-Testbuild):** `at.trakuna.app.test`  
**Produktiv-Package (Basis):** `at.trakuna.app`  
**Android versionName:** `3.0`  
**Android versionCode:** `41` (monotoner interner Update-Zähler; nicht die Produktversion)  
**Kanonisches Repository:** `mouzzlii/Pakete-Scanner`  
**Arbeits-PR:** [#30 – CameraX / ML Kit und sichere Paketdiensterkennung](https://github.com/mouzzlii/Pakete-Scanner/pull/30)  
**Stand:** 02.12.2026

## Zweck

Dieser Build dient dem kontrollierten Test durch Paketshop-Mitarbeiter. Er ist ausdrücklich keine produktive Versand-, Portal- oder Druckversion. Der Zusatz V4 TEST ONLY bezeichnet die Testgeneration; die Produktlinie ist TRAKUNA 3.0. Der Debug-Testbuild verwendet bewusst die Paketkennung `at.trakuna.app.test`, damit er neben einer bereits installierten Produkt-/Altversion bestehen kann und deren lokale Daten nicht überschreibt.

## Scan und Übernahme

- CameraX zeigt eine Live-Kameravorschau mit markierten Barcode-Positionen; die Erfassung läuft lokal in TRAKUNA.
- Gebündeltes ML Kit liest Code 128/39 sowie QR, DataMatrix, PDF417 und Aztec. Retail-EAN/UPC und andere allgemeine Produktcodes werden nicht in die Sendungsprüfung übernommen.
- Die lateinische ML-Kit-Texterkennung prüft Paketdienstmarker und Versandhinweise auf demselben Etikett. Eine Zuordnung aus OCR erfolgt nur bei räumlich zusammenpassendem Paketdienstmarker, Versandhinweis und Barcode.
- Bei widersprüchlichen Paketdienstmarkern, fehlenden Versandhinweisen oder zu großer räumlicher Entfernung bleibt der Anbieter offen. OCR ersetzt keine echte Etikettenprüfung.
- Ein erkannter Anbieterhinweis wird in der Einzelprüfung angezeigt. Jede Sendungsnummer und jeder Anbieter muss vor dem lokalen Speichern ausdrücklich bestätigt werden.
- Ein Live-Scan kann mehrere geeignete Codes erfassen; die Kandidaten werden nach Position sortiert und nacheinander einzeln geprüft.
- Foto-Mehrfachscan verwendet dieselbe Barcode- und OCR-Prüfung. Bei fehlender OCR bleibt nur eine deterministische, bereits bestätigte Sendungsformat-Zuordnung zulässig.
- Manuelle Eingabe bleibt als Fallback; Sendungsnummer und Paketpartner sind korrigierbar.
- Ein neuer Scan verwirft vorherige Prüfdaten, damit keine alte Sendung versehentlich bestätigt wird.

## Paketlabel-Filter und Paketdienst-Erkennung

- Live- und Foto-Scan akzeptieren Code 128/Code 39 sowie QR, DataMatrix, PDF417 und Aztec nur nach deterministischer Sendungsprüfung. Bei mehrdeutigen linearen Nummern darf OCR nur eine bereits erkannte Formatkandidatenmenge anhand räumlich benachbarter Etikettentexte auflösen.
- EAN-13/EAN-8, UPC, ITF, Codabar, Code 93 und unbekannte Formate werden nicht als Paket erkannt.
- Beliebige Kunden-, Bestell-, Retouren- und fremde QR-/2D-Inhalte werden verworfen, sofern kein paketdienstspezifischer Parser eine Sendungsnummer eindeutig extrahiert.
- GLS ShipIT TrackIDs: acht alphanumerische Zeichen; bei Code 128/Code 39 wird der GLS-Partner erkannt. Die Übernahme bleibt manuell bestätigungspflichtig. Eine strukturierte 2D-Payload wird weiterhin nur mit ausdrücklichem GLS-/ShipIT-Kontext ausgewertet.
- GLS-ParcelNumbers: 11-/12-stellige numerische Werte werden als mögliche GLS-Kandidaten berücksichtigt. Das aus dem echten Nutzeretikett bestätigte Beispiel `38217720195` wird nur bei `CODE_128` als exakter Einzelfall GLS zugeordnet; generische 11-stellige Werte bleiben wegen DHL-Überschneidung unzugeordnet. 12-stellige Werte bleiben mit UPS/FedEx mehrdeutig und werden niemals allein aufgrund ihrer Länge automatisch zugeordnet.
- Österreichische GLS-2D-Payloads werden nur über die bestätigte strukturierte österreichische Feldform ausgewertet.
- GLS-ParcelNumbers und TrackIDs bleiben getrennte Kennungen.
- Die bekannte Fehlzuordnung `8721335813708` bleibt ausgeschlossen.
- DPD wird nur aus der bestätigten vollständigen Code-128-Struktur extrahiert.
- Hermes-IDs benötigen Hermes-/Shop2Shop-Kontext; kollidierende oder gemischte Payloads bleiben ungeklärt.
- Die Zuordnung wird vor dem Speichern ausdrücklich bestätigt.

## Harte Testgrenzen

- Kein Geschäftskundenportal und keine Partner-App wird geöffnet.
- Keine Sendungsnummer wird in die Zwischenablage kopiert oder an einen Anbieter übermittelt.
- Keine API-Aufrufe, Versandbuchungen oder Label-Erstellungen.
- Etiketten können lokal über Android Teilen importiert und geprüft werden.
- Keine Druckersuche, keine IPP/IPPS-Abfrage, keine Bluetooth-Verbindung und kein echter Druckauftrag.
- Die Drucksimulation zeigt PASS, FAIL oder UNKNOWN. Fehlende Nachweise bleiben UNKNOWN; Erfolg eines physischen Ausdrucks wird nie behauptet.
- Die Kamera-Berechtigung wird nur für den integrierten CameraX-Livescanner angefordert. Kamera ist als nicht zwingendes Gerätefeature deklariert; ohne Kamera bleibt manuelle Eingabe verfügbar.
- Barcode- und lateinische Textmodelle werden als gebündelte ML-Kit-Modelle eingebunden. Der Scanner benötigt keine Google-Code-Scanner-Oberfläche und keinen externen Scan-Dienst.
- Das Quellmanifest deklariert keine Internet-, Netzwerkstatus-, WLAN- oder Bluetooth-Berechtigungen. Der CI-Build prüft zusätzlich die effektiven Berechtigungen der fertigen APK und verwirft unerwartete Netzwerk-/Bluetooth-Rechte.
- Es gibt weiterhin keine Aufrufe zu Paketdienst-Portalen/-APIs, IPP/IPPS, Bluetooth, Druckersuche oder echten Druckaufträgen.

## Drucker – spätere Produktivabnahme

Das Produktziel bleibt ein modellunabhängiger Druckweg über WLAN und Bluetooth mit einem ausgewählten Drucker. Die konkrete Druckarchitektur und Treiberkompatibilität sind noch nicht produktiv abgenommen. Der Testbuild nimmt keine Druckerverbindung vorweg und sendet keine Daten an Drucker. Die zugrunde liegende Draft-IPP-Integration begrenzt Druckerziele auf lokale/private Adressen und weist Loopback-Adressen (127.0.0.1/::1) ausdrücklich zurück; dies ist durch Unit-Tests abgesichert. Diese Schutzlogik ist in V4 nicht aktiv, da der Testbuild keinerlei Druckerverbindungen aufbaut.

## Optionale lokale Lagerfunktion

Das lokale Paketlager bleibt ein optionaler, separater Bereich für angenommene Sendungen. Es ist keine allgemeine Warenwirtschaft und kein Ersatz für ein eigenständiges Lagerprojekt. Es wird nicht automatisch bei jedem Scan aktiviert.

## Status und offene Abnahmen

- PR #30 ist Draft, offen und nicht gemergt; `main` bleibt unverändert.
- CI muss für den jeweils aktuellen PR-Head Unit-Tests, Android Lint, APK-Build und Artefakt-Upload bestehen.
- Reale GLS-, Hermes- und DPD-Etiketten müssen auf einem Android-Gerät getestet werden.
- Pixel-/Android-Bedienung, Scanner-Modulverfügbarkeit, Offlineverhalten und Barrierefreiheit sind separat zu prüfen.
- Live-Portalübergabe und reale WLAN-/Bluetooth-Druckfunktion gehören nicht zur V4-Testabnahme und benötigen einen getrennten, sicher freigegebenen Produktivpfad.

## Historische technische Basis

Die 3.2.1.x-Linie liefert bereits nutzbare Paketshop-Funktionen (Kundenannahme, Sendungsliste, Suche und optionales lokales Lager). Die 3.0-Domainarchitektur ergänzt die sechs Shop-Workflows, Rollen-/Berechtigungsregeln, Partnerfähigkeiten, datensparsames Audit und die gemeinsame Druckauftragsgrundlage. Beide Linien werden zusammengeführt; die vollständigen 3.0-Workflows, Backend-Anmeldung und Mehrgeräte-Synchronisierung sind noch nicht produktiv implementiert. Ihre historische Entwicklungsdokumentation bleibt unter [TRAKUNA-3.2.1-ENTWICKLUNGSSTAND.md](TRAKUNA-3.2.1-ENTWICKLUNGSSTAND.md) erhalten.
