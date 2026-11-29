# TRAKUNA 3.2.1 – Entwicklungsstand

## Versionsfolge
Diese Version folgt verbindlich auf 3.1.3. Android versionCode: 35.

## Änderung in 3.2.1
- GLS TrackID mit acht Zeichen wird nur dann automatisch als GLS erkannt, wenn mindestens ein Buchstabe und mindestens eine Ziffer vorkommen.
- Reine achtstellige Zahlenfolgen und reine Buchstabenfolgen werden nicht mehr als GLS TrackID fehlklassifiziert.
- Die GLS-QR-Extraktion verwendet dieselbe strenge Regel wie die direkte Codeerkennung.
- Bestehende GLS-Sendungsnummern mit elf Ziffern bleiben als separates Format erhalten.
- Regressionstests decken gemischte TrackIDs, reine Zahlen-/Buchstabenfolgen, QR-Payloads und den bekannten Testcode Z4EIOR5P ab.

## Unverändert und weiterhin verbindlich
- Mehrdeutige Sendungsnummern werden nicht automatisch einem Anbieter zugeordnet.
- Hermes Shop2Shop-Berechtigungs-/Abgabe-QRs dürfen nicht als Sendungsnummern behandelt werden, solange keine gültige Sendungsnummer eindeutig extrahiert wurde.
- Offizielle Partner-Apps und Geschäftskundenprozesse bleiben maßgeblich. Ein App-Start oder Kopieren in die Zwischenablage ist keine bestätigte Datenübergabe.
- Paketshop-Übergabe, Fahrerabholung und echte Zustelltour bleiben getrennte Prozesse.
- Keine Versandbuchung, Etikettenerstellung oder Zustellbestätigung vortäuschen, solange keine freigegebene Schnittstelle und echte Antwort vorliegt.
- Lokale Paketdaten und bestehende Schutzregeln bleiben erhalten.

## Noch offen
1. Hermes: echten Berechtigungs-QR vom Sendungsnummern-QR anhand autorisierter Testdaten und Partnerbestätigung unterscheiden.
2. DPD/GLS: erlaubte Datenübergabe an offizielle Partnerprogramme mit dem Pilotshop/Anbieter verifizieren.
3. Paketannahme und Paketmarkenerstellung: nur über freigegebene Anbieter-API/Partner-Software aktivieren.
4. Gemeinsamer Drucker: Kompatibilität der offiziellen Partnerprogramme, Druckertreiber und Geräte praktisch testen.
5. Fahrerbetrieb: eigene Fahrerrolle und autorisierte Touren-/Zustellsoftware getrennt vom Paketshopbetrieb behandeln.

## Abnahme 3.2.1
- Unit-Tests, Android Lint, APK-Build und APK-Signaturprüfung müssen im CI erfolgreich sein.
- APK muss versionName 3.2.1 und versionCode 35 ausweisen.
- Pixel-Installation, reale GLS-/Hermes-Testcodes, Partnerportal und Drucker sind separate Praxistests und dürfen nicht aus einem CI-Build abgeleitet werden.
