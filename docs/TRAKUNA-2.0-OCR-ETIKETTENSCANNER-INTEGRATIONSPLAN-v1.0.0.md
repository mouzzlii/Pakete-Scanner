# TRAKUNA 2.0 – OCR-/Etikettenscanner Integrationsplan v1.0.0

- Stand: 2026-12-06
- Zielbranch: `trakuna-2.0-unified-2026-12-02`
- Ausgangspunkt: PR #36 Head `dc9ad6b9ed6537e7f8f7ca77f492d1bdd9303586`
- Vergleichsstand: PR #24 Head `5b1ff6b0feb9c4abeee2202a03fdd845ad425196`
- Status: Analyse abgeschlossen; Integration NICHT implementiert.

## Entscheidung

PR #24 nicht direkt mergen und seine Scanner-Activity nicht unverändert kopieren. Die beiden PR-Zweige sind stark auseinanderentwickelt (GitHub-Compare meldet divergent, 326 Commits ahead / 147 behind). Die Scanner-Activity aus PR #24 ist ein nützlicher technischer Prototyp, aber kein drop-in Ersatz für den Scanner in TRAKUNA 2.0.

Die aktuelle Google Play Services Code Scanner-Implementierung in PR #36 bleibt bis zu einer separat getesteten Integration unverändert.

## Verifizierte Unterschiede und Integrationsrisiken

1. **Kameraberechtigung und Architektur**
   - PR #36 verwendet `play-services-code-scanner:16.1.0` und entfernt die CAMERA-Berechtigung ausdrücklich aus dem Manifest.
   - PR #24 ersetzt das durch CameraX und ML Kit, fordert CAMERA-Laufzeitberechtigung an und fügt eine eigene Activity hinzu.
   - Ein Wechsel ist daher eine bewusste Architekturänderung und keine reine UI-Änderung.

2. **Abweichende Symbologie-Whitelist**
   - PR #24 fordert ITF, EAN-13, EAN-8, UPC-A und UPC-E zusätzlich an.
   - Seine Activity mappt diese Formate auf Kandidaten, obwohl die aktuelle TRAKUNA-Regelbasis Retail-/Warenbarcodes und ITF bewusst ausschließt.
   - Die Activity ignoriert zugleich DataMatrix, PDF417 und Aztec, obwohl PR #36 diese Formate für strukturierte Paketlabel-Payloads benötigt.
   - Die PR-24-Whitelist darf daher nicht unverändert übernommen werden.

3. **OCR ist im aktuellen Regelwerk noch kein unterstützter Quelltyp**
   - PR #24 ruft `CarrierCodeMatcher.resolvePayload(raw, "OCR-Text")` auf.
   - PR #36 akzeptiert in `CarrierAssignmentRules` nur die expliziten Barcode-/2D-Quellen; `OCR-Text` würde derzeit als ungültige Quelle abgewiesen.
   - OCR darf nicht einfach als weiterer Barcode-Typ freigeschaltet werden: Text enthält häufig Referenz-, Bestell-, Empfänger- und Produktnummern.

4. **Etikett-Gruppierung fehlt**
   - PR #24 sortiert Kandidaten anhand ihrer Bildposition und fasst identische Carrier-/Tracking-ID-Paare zusammen.
   - Die Aktivität verlangt weiterhin genau eine Auswahl; sie gruppiert Barcode, QR und OCR nicht räumlich zu einer Sendung.
   - Mehrere gleichzeitig sichtbare Etiketten werden noch nicht in voneinander getrennte Sendungsdatensätze gruppiert.

5. **Datenschutz und Ressourcen**
   - Kamera-Frames müssen bis zum Abschluss beider ML-Kit-Aufgaben offen bleiben und danach in jedem Erfolgs-/Fehlerpfad geschlossen werden.
   - OCR-Text und vollständige 2D-Payloads dürfen nicht in Diagnosemeldungen oder Logs gelangen.
   - Die 1920×1080-Analyseauflösung ist auf leistungsschwächeren Geräten zu messen; ein Fallback und Frame-Backpressure sind Pflicht.

## Verbindlicher Integrationsweg

### Stufe A – Scanner-Adapter, ohne automatische Etikett-Gruppierung
- Eigenständige Feature-Branch auf Basis des aktuellen PR-#36-Heads erstellen.
- CameraX-/ML-Kit-Abhängigkeiten und Activity getrennt ergänzen; bestehende GMS-Scanner-Variante als Rückfallmöglichkeit erhalten.
- Scanner-Whitelist exakt an die TRAKUNA-Regeln angleichen: Code 128, Code 39, QR, DataMatrix, PDF417 und Aztec; keine Retail-EAN/UPC- oder ITF-Kandidaten.
- Alle erkannten Barcodes weiterhin ausschließlich durch `CarrierAssignmentRules` führen.
- OCR zunächst nur als unverbindliche Texterkennung mit Feldkontext behandeln; keine OCR-Zeile darf direkt eine Sendung anlegen.
- Kamera-Berechtigung nur zur Laufzeit und nur beim Öffnen des alternativen Scanners anfordern.

### Stufe B – OCR-Feldbezug und räumliche Zuordnung
- OCR-Blöcke/Zeilen mit Bounding-Boxes erfassen.
- Feldbezeichnungen wie `Tracking ID`, `Parcel Number`, `Sendungsnummer`, `Reference` und `Order` getrennt klassifizieren.
- Nur Werte in räumlicher Nähe zu einem expliziten Tracking-Feld als Kandidaten zulassen; Referenz-/Bestellfelder explizit ausschließen.
- Codes desselben Etiketts über überlappende Bounding-Boxes/Labelregionen gruppieren.
- Zwei benachbarte Etiketten müssen zwei getrennte Datensätze bleiben.
- Wenn Gruppierung oder Feldbezug mehrdeutig ist: genau eine manuelle Auswahl verlangen; nie mehrere Kandidaten automatisch übernehmen.

### Stufe C – Abnahme
- Unit-Tests für Symbologie-Whitelist, Feldlabels, OCR-Verwechslungen (O/0, I/1), Referenznummern, doppelte Barcode-/OCR-Treffer, zwei Etiketten im selben Frame und leere/fehlerhafte Frames.
- Regressionstests für GLS Primary2D, GLS 1D-Kandidaten, den ausgeschlossenen Fehlwert `8721335813708`, DPD, Hermes und Österreichische Post.
- CI: Unit-Tests, Android Lint, APK-/Manifest-/Berechtigungsprüfung und Signaturprüfung.
- Danach physische Tests auf Android mit echten, aber datenschutzgerecht behandelten Testetiketten.
- Testmodus bleibt aktiv: keine Portalöffnung, Buchung, Zwischenablage-Übergabe oder echten Druckaufträge.

## Akzeptanzkriterien

- Ein Etikett mit mehreren Barcodes erzeugt höchstens einen Sendungsdatensatz.
- Zwei Etiketten im selben Kamerabild erzeugen getrennte, korrekt zuordenbare Kandidatengruppen.
- Ein Referenz-/Warenbarcode kann nicht allein durch OCR oder manuelle Partnerauswahl zum Paket werden.
- Ein Barcode-Treffer hat Vorrang vor OCR für dieselbe Sendungskennung; die Priorität gilt nur innerhalb derselben Etikettgruppe.
- Bei unklarer Zuordnung wird nichts automatisch gespeichert.
- Bestehende GLS-/DPD-/Hermes-/Post-Regeln und die aktuelle Testmodus-Sicherheitsgrenze bleiben erhalten.

## Aktueller Status

- CI #800 für App-Code-Head `e12ce0189014400447b6bb632da0833f588ba22a`: erfolgreich.
- CI #803 für Dokumentations-Head `dc9ad6b9ed6537e7f8f7ca77f492d1bdd9303586`: erfolgreich.
- PR #36 bleibt Draft und ungemergt.
- `main` wurde nicht verändert.
- Keine physische Geräteabnahme und keine OCR-Integration behauptet.
