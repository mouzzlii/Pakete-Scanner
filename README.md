# TRAKUNA 2.0

TRAKUNA ist ein schlanker Paketscanner mit lokaler Sammelliste und Übergabe an Geschäftskundenportale.

## Kernablauf
1. Paketbarcodes nacheinander scannen oder Sendungsnummern manuell ergänzen.
2. Sendungen lokal und dauerhaft im privaten App-Speicher sammeln.
3. Paketdienst anhand eindeutiger Barcode- und Nummernregeln vorschlagen; mehrdeutige Nummern bleiben offen.
4. Sammelliste prüfen und ausdrücklich bestätigen.
5. Sendungen je Paketdienst gruppieren, Nummern in die Zwischenablage kopieren und das zugehörige Geschäftskundenportal öffnen. Automatisches Ausfüllen fremder Webseiten ist nicht implementiert.

Die App bietet derzeit **keine Sendungsverfolgung** und **keinen Lagerbereich**.

## Sendungsliste
- Suche nach Sendungsnummern, auch mit abweichenden Leerzeichen oder Bindestrichen.
- Suche nach Paketdienstnamen.
- Ungültige oder überlange Suchanfragen werden verworfen.

## Geschäftskundenportale

| Partner | Portal |
|---|---|
| Österreichische Post | https://plc.post.at/ |
| Hermes | https://www.myhermes.at/geschaeftskunden/uebersicht/ |
| DPD | https://business.dpd.at/ |
| GLS | https://gls-group.eu/authenticate?allowed_locales=en-AT%2Cde-AT&locale=de-AT |
| UPS | https://www.ups.com/at/de/business-solutions/business-shipping-tools/ups-campusship |
| DHL | https://www.dhl.com/at-de/home/anmelden.html |
| FedEx | https://www.fedex.com/de-at/shipping-tools/online-shipping.html |

Eindeutige unterstützte Formate können automatisch vorgeschlagen werden. Überlappende numerische Formate bleiben bewusst unzugeordnet und benötigen eine manuelle Auswahl. Widerspricht eine manuelle Auswahl einem eindeutigen Scanner-Treffer, wird die Zuordnung nicht gespeichert.

Der Scanner ist nicht auf Code 128/39 beschränkt: Google ML Kit kann auch Code 93, Codabar, ITF, QR, Data Matrix, PDF417 und Aztec erkennen. Weitere Barcodes auf demselben Etikett werden bei Bedarf einzeln gescannt. Bei Data Matrix muss der Code den Bildmittelpunkt schneiden; der gewünschte GLS-Primär-2D-Code muss deshalb gezielt mittig gehalten werden. Die öffentliche GLS-API nennt Primary2D/Secondary2D, beschreibt aber nicht eine einzige Symbologie für alle Länder und Services.

## Etikettendruck
Partnerprogramme können PDF-/Bildetiketten über Android Teilen (ACTION_SEND) an TRAKUNA übergeben. TRAKUNA reicht die Datei über Android Print Framework an einen installierten Druckdienst weiter. WLAN/Bluetooth-Unterstützung hängt vom Android-Druckdienst und Druckermodell ab. Eine universelle Druckerkompatibilität oder eine dedizierte Ein-Drucker-Steuerung ist nicht implementiert.

## Testbuild
- Paket-ID: `at.trakuna.app.test`
- Versionsname: `2.0-test`
- versionCode: `6`
- Google Code Scanner über Google Play-Dienste; die App fordert keine CAMERA-Berechtigung an.
- Scanner-Konfiguration: alle von Google ML Kit unterstützten Standardformate.
- GLS: offizielle ShipIT-Primary2D-Strukturen aus deutschen und österreichischen Beispielen; numerische ParcelNumbers und isolierte achtstellige Codes bleiben bei Mehrdeutigkeit manuell.
- DPD: Code 128 und strukturierter Aztec-/ISO-15434-Payload.
- Optionale GLS-Code-39-/EAN-128-Referenzcodes werden nicht automatisch als TrackID behandelt.
- Retail-EAN/UPC-Codes werden nicht als Paketnummern übernommen.
- TEST ONLY; keine Produktionsfreigabe.

## Barcode-Regelwerk

Die verifizierten offiziellen Carrier-Regeln, unterstützten Payloads und Grenzen sind im [TRAKUNA Carrier Barcode Specs v1.0.1](docs/TRAKUNA-CARRIER-BARCODE-SPECS-v1.0.1.md) dokumentiert.

## Datenschutz und Grenzen
- Die Paketliste bleibt lokal im privaten App-Speicher; TRAKUNA synchronisiert sie nicht mit einem Server.
- Vor der Partnerübergabe muss die Sammelliste ausdrücklich bestätigt werden.
- Die Portalübergabe erfolgt über den normalen Portalzugriff; automatisches Formular-Ausfüllen ist nicht implementiert.
- Die aktuelle Scanneränderung muss noch durch den neuen CI-Lauf für v6 bestätigt werden.
- CI-Erfolg belegt keine reale Geräte-, Portal- oder Drucker-Ende-zu-Ende-Abnahme.

## Technischer Aufbau
Der Android-Quellcode liegt unter `app/` und wird mit Gradle gebaut. GitHub Actions führt Unit-Tests, Android Lint, APK-Build und APK-Integritätsprüfung aus.

## Aktueller Prüfstatus
- Der frühere v5-Build [Run #46953728577](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/46953728577) ist erfolgreich; er enthält die neuen Scannerregeln noch nicht.
- Der v6-Build prüft die neuen GLS-/DPD-Parser, All-Formats-Konfiguration, AIM-Normalisierung und Regressionstests.
- Reale Scanner-, Portal- und physische Drucktests: noch offen.
- `main` unverändert; PR #36 bleibt Draft.
