# TRAKUNA 3.0 – Architektur und verbindlicher Funktionsumfang

**Status:** Architekturgrundlage – noch keine produktive Shop-Automatisierung  
**Arbeitszweig:** `trakuna-3.0-rebuild`  
**Ausgangsbasis:** letzter TRAKUNA-2.0-Stand; 2.0 bleibt separat erhalten.

## 1. Ziel

TRAKUNA 3.0 wird eine Android-App für den täglichen Betrieb eines Paketshops. Sie führt Kundenaufträge, Paketannahme, Abholung sowie Zusteller-Lieferung und -Abholung in einer gemeinsamen, nachvollziehbaren Oberfläche zusammen.

Die App wird nicht als Sammlung unabhängiger Menüs gebaut. Ein gemeinsamer Paketbestand, Scanner, Suchfunktion, Anbieter-Adapter, Etikettenverwaltung, Druckschnittstelle und Ereignisverlauf versorgen alle Arbeitsabläufe.

## 2. Die sechs Arbeitsabläufe

| Kennung | Ablauf | Ergebnis |
|---|---|---|
| `SHIPMENT_CREATE_FROM_QR` | Kunde zeigt QR-Code zur Versandfreigabe | Versanddaten werden – sofern der Anbieterzugang dies unterstützt – abgerufen, Versandauftrag erstellt, Etikett empfangen und gedruckt; Paket wird angenommen |
| `SHIPMENT_ACCEPT` | Kunde bringt ein bereits etikettiertes Paket | Code wird erfasst, Nummer/Anbieter geprüft und Paket als angenommen registriert |
| `SHIPMENT_CREATE_AT_COUNTER` | Versand wird direkt im Shop angelegt | Absender, Empfänger, Paketdaten und Versandprodukt werden erfasst; Auftrag wird erstellt, Etikett empfangen/gedruckt und Paket angenommen |
| `PARCEL_PICKUP` | Kunde holt ein Paket ab | Abholcode oder Suche, erforderliche Berechtigungsprüfung, dokumentierte Übergabe |
| `CARRIER_DELIVERY` | Zusteller liefert Pakete an den Shop | Pakete werden gescannt, gezählt und als im Shop eingegangen registriert; Abweichungen werden erfasst |
| `CARRIER_COLLECTION` | Zusteller holt Pakete beim Shop ab | Auswahl/Scan, Übergabeliste und dokumentierte Übergabe – soweit der Anbieterprozess dies unterstützt |

Ein QR-Code ist nicht automatisch eine vollständige Versandbuchung. Er kann lediglich eine Referenz oder Berechtigung enthalten. Die App muss den Inhalt klassifizieren und die nötigen Versanddaten über einen autorisierten Anbieterprozess abrufen; fehlende Daten werden gezielt abgefragt.

## 3. Bedienkonzept

Startseite mit zwei klaren Arbeitsbereichen:
- **Kunden:** Versand, Annahme, Abholung
- **Zusteller:** Lieferung an den Shop, Abholung vom Shop

Ein universeller Scanner ist aus den passenden Abläufen direkt erreichbar. Suche und manuelle Eingabe bleiben immer verfügbar. Nach Scan oder manueller Eingabe erscheint eine kompakte Prüfung mit **Bestätigen · Bearbeiten · Abbrechen**. Bei mehreren Paketen kann gesammelt ausgewählt werden. Vor irreversiblen Aktionen – insbesondere Buchung, Übergabe und Druck – erfolgt eine klare Bestätigung mit Anzahl und Zusammenfassung.

Kontextabhängige Schritte statt dauerhafter Menüleisten: Etikettendruck erscheint erst, wenn ein Etikett vorhanden ist; Zusteller-Übergabe erst, wenn eine entsprechende Liste bereitsteht. Die Oberfläche soll Zeit sparen und darf keine doppelte Dateneingabe erzeugen.

## 4. Architekturprinzip

### Gemeinsamer Kern
- `Parcel`: interne Paket-ID, Anbieter, Sendungsnummer, QR-/Referenzdaten, Status, Zeitstempel
- `Workflow`: Typ, Status, Paketbezug, Eingaben, Ergebnis und Fehler
- `ScanResult`: Rohinhalt, erkannte Symbologie, extrahierte Kandidaten, Konfidenz/Mehrdeutigkeit
- `CarrierAdapter`: Fähigkeiten und Operationen eines Anbieters
- `LabelDocument`: Quelle, Format, zugehöriger Auftrag/Paketbezug und Druckstatus
- `AuditEvent`: minimale, lokale Dokumentation relevanter Zustandsänderungen

### Schichten
1. **UI:** wenige rollen-/aufgabenorientierte Ansichten; keine Geschäftslogik in UI-Komponenten.
2. **Domain:** Paket-, Workflow- und Statusmodelle sowie Validierungsregeln, unabhängig von Android.
3. **Application:** Anwendungsfälle wie Auftrag anlegen, Paket annehmen, Abholung autorisieren und Zustellerübergabe abschließen.
4. **Data:** lokale Datenbank/Repository, sichere Einstellungen, Ereignisprotokoll und Dokumentablage.
5. **Integrations:** Scanner, Android-Druckframework und einzelne Anbieter-Adapter.

Die derzeitige monolithische `MainActivity` wird schrittweise durch diese Trennung ersetzt. Bestehende Scanner- und Erkennungslogik wird als isolierte Komponente übernommen und gegen reale Beispiele getestet, nicht ungeprüft kopiert.

## 5. Anbieter-Adapter und echte Automatisierung

Jeder Anbieter-Adapter deklariert explizit unterstützte Funktionen, z. B.:
- QR-/Autorisierungsdaten auflösen
- Versandauftrag erstellen
- Etikett abrufen
- Tracking-/Statusabfrage
- Paketannahme/Shop-Eingang melden
- Abholung autorisieren/bestätigen
- Zusteller-Lieferung bzw. -Abholung und Manifest

Jede Funktion erhält einen der Zustände **nicht verfügbar**, **Zugang ungeprüft**, **Testzugang**, **produktiv freigeschaltet**. Nicht dokumentierte oder nicht freigeschaltete Funktionen bleiben deaktiviert. Kein Anbieter wird als vollautomatisch dargestellt, solange Vertrag, Zugang, API-Berechtigung, Testumgebung und Antwortverhalten nicht praktisch verifiziert sind.

Die vorhandenen 2.0-Portalseiten und Code-Erkennungsregeln sind Fallback-/Hilfsfunktionen, keine API-Integration. Zugangsdaten gehören niemals in Quellcode, Logs oder unverschlüsselte Exportdateien.

## 6. Statusmodell und Schutz vor Doppelaktionen

Jeder Vorgang folgt einer expliziten Zustandsmaschine. Typische Schritte:
- Erfassung: `SCANNED` → `NEEDS_REVIEW` → `READY`
- Neue Sendung: `DATA_REQUIRED` → `SUBMITTED` → `LABEL_RECEIVED` → `PRINT_SUBMITTED` → `ACCEPTED`
- Vorhandenes Etikett: `READY` → `ACCEPTED` → `AWAITING_CARRIER`
- Abholung: `PICKUP_PENDING` → `AUTHORIZED` → `HANDED_TO_CUSTOMER`
- Zusteller: `EXPECTED`/`SCANNED` → `RECEIVED` oder `HANDED_TO_CARRIER`

Wiederholte Scans, Doppeltippen, Netzwerk-Retries und erneutes Öffnen dürfen keine zweite Buchung oder Übergabe auslösen. Schreibende API-Aufrufe benötigen – soweit vom Anbieter unterstützt – Idempotenzschlüssel oder eine vorherige Statusprüfung. Fehler und unklare Antworten führen in einen sichtbaren Prüfstatus, niemals zu einer erfundenen Erfolgsmeldung.

## 7. Datenschutz und Sicherheit

- Standardmäßig lokale Verarbeitung und Speicherung; externe Übertragung nur für den jeweils erforderlichen Anbieterauftrag.
- Keine Speicherung von Ausweisbildern. Bei Abholung nur den erforderlichen Prüfstatus und minimale gesetzlich/vertraglich notwendige Angaben dokumentieren.
- Keine echten Sendungsnummern, Kundendaten oder Zugangsdaten in Tests, Screenshots oder Debug-Logs.
- Logs standardmäßig datensparsam; technische Fehler dürfen keine vollständigen QR-Payloads oder personenbezogenen Daten enthalten.
- Berechtigungen, Aufbewahrung und Löschung werden vor produktiver Shop-Nutzung festgelegt.
- Offline-Fähigkeit für lokale Erfassung und Warteschlange; keine Behauptung einer erfolgreichen Buchung ohne bestätigte Anbieterantwort.

## 8. Druck

Eine zentrale Druckschnittstelle verwaltet Etiketten und Druckaufträge. WLAN/Bluetooth-Verbindungen laufen über unterstützte Android-Druckdienste bzw. passende Treiber. Ein Druckauftrag wird vor Übergabe bestätigt. Druckstatus (angefordert/übergeben/fehlgeschlagen) wird getrennt vom Versandstatus geführt; „an Druckdienst übergeben“ bedeutet nicht automatisch „physisch korrekt gedruckt“.

## 9. Designkodex

- Waldgrün `#0B3D24` und Gold `#D6A53A` als tragende Flächen/Aktionen.
- Elektrisches Blau `#397EAE` und Kupfer `#AD704B` nur gezielt und einzeln für passende Akzente.
- Stahlgrau als neutrale Funktionsfarbe.
- Keine gleichzeitige Vollflächen-Darstellung aller Akzentfarben, keine überladenen Startseiten.
- Bestehende W-Signatur und ihr Originalasset unverändert bewahren.

## 10. Umsetzungsreihenfolge

1. **Grundgerüst:** Domainmodelle, Statusmaschinen, lokales Repository, Audit-Grundlage und Tests.
2. **Shop-Einstieg:** Startseite und die drei Kundenabläufe mit manuellem/Fallback-Anbieterprozess.
3. **Zusteller:** Wareneingang und Abholung mit Sammellisten und Abweichungsbehandlung.
4. **Etikett/Druck:** einheitlicher Dokument- und Druckmanager mit eindeutiger Paketzuordnung.
5. **Anbieter-APIs:** Anbieter einzeln nach verifiziertem Vertrag/Zugang/Testsystem integrieren.
6. **Härtung:** Offline-/Retry-/Doppelaktions-Tests, Datenschutzprüfung, Pixel-Kameratests und reale Druckertests.

Jede Stufe muss eigenständig baubar und testbar bleiben. Keine Migration oder Löschung von TRAKUNA-2.0-Daten ohne gesonderten, geprüften Migrationsplan.

## 11. Abgrenzung des aktuellen Status

Dieses Dokument definiert das Ziel und die Architektur. Es bedeutet noch nicht, dass die sechs Abläufe, Anbieter-APIs, Drucker oder Shop-Übergaben implementiert oder getestet sind. Der bestehende 2.0-Code ist die Referenz für wiederverwendbare Funktionen; die eigentliche 3.0-Implementierung folgt in getrennten, testbaren Schritten.
