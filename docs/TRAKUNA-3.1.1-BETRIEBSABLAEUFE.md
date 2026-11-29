undefined

## TRAKUNA 3.1.2 – nachgewiesene App-Übergabe

- Für DPD ist die offizielle Partner-App Doorman mit dem Android-Paketnamen `at.itpro.doorman` in der offiziellen Google-Play-Auflistung identifiziert.
- TRAKUNA 3.1.2 versucht bei DPD zuerst, genau diese installierte Partner-App zu öffnen. Die Sendungsnummern werden lediglich in die Zwischenablage kopiert; eine automatische Übergabe an Doorman ist nicht dokumentiert und wird nicht behauptet.
- Ist Doorman nicht installiert oder nicht startbar, fällt TRAKUNA auf das offizielle DPD-Geschäftskundenportal zurück und zeigt diesen Fallback ausdrücklich an.
- Für die Android-Paketsichtbarkeit ist ausschließlich das konkrete DPD-Paket im Manifest deklariert.
- GLS-PaketShop-App ist laut Implementiererreferenz eine interne Android-Anwendung und nicht öffentlich im Play Store verfügbar. Ihr Paketname ist nicht öffentlich verifiziert; TRAKUNA erfindet daher keinen.
- Hermes- und Postpartner-App-Paketnamen sind ebenfalls nicht verifiziert. Die Verbraucher-Apps werden nicht als Partnerprogramme gestartet.
- Unit-Test ergänzt: DPD-Paketname wird exakt geprüft; GLS, Hermes und Post haben bewusst keinen unbestätigten App-Launch-Target.
- Versionsstand: `3.1.2`, `versionCode 33`. Diese Änderung ist auf dem Branch `integration/trakuna-3.1.2`; kein Merge in `main` oder bestehende PRs.


## Abgrenzung: Paketshop-Partnerbetrieb vs. echte Zustelltour (29.11.2026)

Die Abholung durch einen Lieferanten am Paketshop ist nicht dasselbe wie eine eigene Zustelltour eines Fahrers. TRAKUNA muss diese Rollen getrennt halten:

- **DPD Pickup-Shop:** Doorman unterstützt die Abholung der Shop-Sendungen durch DPD-Fahrer inklusive Scan und digitaler Gegenzeichnung. DPD selbst beschäftigt laut offizieller Zustellpartnerseite keine Fahrer; Abholung und Zustellung erfolgen durch beauftragte selbstständige Transportunternehmen.
- **GLS PaketShop:** Die Partner-App dokumentiert „VOM FAHRER“ und „ZUM FAHRER“ für Shop-Übernahmen und -Übergaben. Das ist keine vollständige Fahrer-Touren-App.
- **Hermes:** Die österreichische Partnerseite beschreibt Shopannahme, Retouren und Empfängerausgabe. Hermes-Datenschutzhinweise beschreiben mobile Datenerfassungsgeräte der Zusteller; ein öffentliches Fahrer-App-Paket oder eine externe Schnittstelle ist damit nicht belegt.
- **Österreichische Post:** Die Postpartner-EDV deckt den Filialbetrieb ab. Eine öffentlich dokumentierte Zusteller-App oder eine freigegebene externe Schnittstelle für eigenständige Zustelltouren wurde nicht identifiziert.

**Konsequenz:** Für echte Abhol- und Zustelltouren muss der Nutzer als Fahrer/Transportpartner beim jeweiligen Lieferanten oder dessen beauftragtem Unternehmen autorisiert sein und dessen bereitgestellte Fahrer-App bzw. Handheld-Gerät verwenden. TRAKUNA darf keine Zustellnachweise, Unterschriften, Tourenstatus oder Fahrer-Scans selbst erzeugen oder als erledigt markieren.

Offizielle Referenzen:
- DPD Zustellpartner: https://www.dpd.com/at/de/zustellpartner/zustellfahrer-werden/
- DPD Pickup Partner-App: https://play.google.com/store/apps/details?id=at.itpro.doorman
- GLS PaketShop-Schulungsmappe: https://gls-group.com/AT/media/downloads/2025_1/GLS-Schulungsmappe-Normal-A5_AT_07-2025.pdf
- Hermes Datenschutz / mobile Datenerfassungsgeräte: https://www.myhermes.at/metanavigation/datenschutz/

### Noch offene technische Freigaben

1. DPD: bestätigen, ob Doorman über einen freigegebenen App-Link oder nur als eigenständige App gestartet werden darf; aktuell wird nur die App gestartet und der Code in die Zwischenablage kopiert.
2. GLS: internen PaketShop-App-Installationsweg und offizielle Start-/Übergabeschnittstelle mit GLS verifizieren.
3. Hermes: österreichische Partner-App, Shop2Shop-QR-Einlösung und Druckweg vom Partnerkontakt bestätigen lassen.
4. Post: konkrete Postpartner-EDV und mögliche freigegebene Übergabe-/Druckschnittstellen bestätigen lassen.
5. Fahrerrollen: je Transportpartner und Land die autorisierte Fahrer-App sowie offizielle Scan-/Touren-/Zustellprozesse separat verifizieren.
