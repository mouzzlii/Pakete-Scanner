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

Eindeutige unterstützte Formate können automatisch vorgeschlagen werden. Überlappende numerische Formate bleiben bewusst unzugeordnet und benötigen eine manuelle Auswahl. Widerspricht eine manuelle Auswahl einem eindeutigen Scanner-Treffer, wird die Zuordnung nicht gespeichert. Bei einer Mehrdeutigkeit zeigt TRAKUNA die erkannten möglichen Paketdienste an, statt die Sendung falsch einzuordnen.

Der Scanner ist auf Code 128, Code 39, QR, Data Matrix, PDF417 und Aztec begrenzt. EAN-/UPC-Warenbarcodes, Code 93, Codabar und ITF werden bereits von der Kamera nicht angefordert und zusätzlich in der Zuordnungslogik abgewiesen. Code 39 wird nie automatisch zugeordnet; ein passender GLS-Kandidat muss manuell bestätigt werden. Bei mehrdeutigen GLS-Code-128-Nummern zeigt TRAKUNA GLS als möglichen Partner; unsichere UPS-/DHL-/FedEx-/DPD-/Hermes-Treffer allein aufgrund einer Ziffernlänge werden nicht angeboten. Ein optionaler GLS-EAN-128-Code kann als GLS-Kandidat erscheinen, wenn sein Inhalt exakt zur gemischten 8-Zeichen-TrackID oder zur 11-/12-stelligen Primary1D-Form passt; beliebige GS1-Referenzen werden abgewiesen. Die beim Scan erkannte Symbologie bleibt bis zur Bestätigung erhalten, damit eine Referenznummer nicht durch bloße Partnerauswahl zum Paketcode wird. Der Google Code Scanner liefert einen Code pro Scan; weitere Codes auf demselben Etikett werden einzeln gescannt. Bei Data Matrix muss der Code den Bildmittelpunkt schneiden. Den gewünschten GLS-Primär-2D-Code deshalb gezielt mittig in den Scanbereich halten.

### GLS – Regelwerk v1.0.6 maßgeblich
Das aktuelle, GLS-spezifische Regelwerk [TRAKUNA-GLS-REGELWERK-v1.0.6](docs/TRAKUNA-GLS-REGELWERK-v1.0.6.md) ersetzt für GLS alle älteren Projektregeln und Beispiele. Die Regeln unterscheiden TrackID, ParcelNumber, Primary1D/2D, Secondary2D und optionale Zusatzbarcodes; Alt-Heuristiken wie Z-Präfix-Erkennung sind entfernt. GLS ShipIT unterscheidet `TrackID`, `ParcelNumber`, `Primary2D`, `Primary1D` und `Secondary2D`. TRAKUNA extrahiert die achtstellige alphanumerische TrackID automatisch nur aus den unterstützten GLS-Primary2D-Strukturen (DE/AT/CH/NL; Marker AA/CC, dokumentierte AA-Suffixvarianten). Isolierte 8-Zeichen-Codes – auch mit Z-Präfix – werden nicht automatisch zugewiesen. Eine gemischte 8-Zeichen-Kennung aus Buchstaben und Ziffern kann als GLS-Kandidat erscheinen; ohne Primary2D-Kontext muss sie manuell bestätigt werden. Empfänger-/Adressdaten im Secondary2D sind keine Sendungsnummer. Numerische 11-/12-stellige Primary1D-Kandidaten benötigen wegen Überschneidungen eine manuelle Bestätigung. Optionale Code-39-/EAN-128-Zusatzcodes können laut API TrackID oder Sendungsreferenz enthalten und werden ohne unabhängigen GLS-Kontext nicht automatisch interpretiert. Nicht belegte internationale Speziallayouts bleiben offen.

### DPD
Code 128: vollständige 28-Zeichen-Struktur mit 14-stelliger ParcelNumber extrahieren. Die BarcodeID am Anfang stammt aus der DPD-Routingdatenbank; unbekannte Kennungen werden nicht automatisch zugewiesen. Aztec: ISO-15434-Payload mit korrektem `[)>`-Nachrichtenkopf, RS/GS-Feldtrennern und SCAC `GEOP` auswerten. Bei bestätigter manueller DPD-Auswahl wird aus einer strukturell gültigen 28-Zeichenkennung ebenfalls nur die 14-stellige Nummer übernommen.

### Weitere Paketdienste
Hermes unterstützt die offiziellen Nummernformen 14 Ziffern und `H` + 19 Ziffern; 97er-Ersatzbarcodes bleiben mit der ursprünglichen Sendung verknüpft und müssen nicht als neues Paket gezählt werden. Die Österreichische Post wird anhand des 22-stelligen IdentCode nach Manual v6.3 inklusive PPC und Prüfziffer erkannt. UPS 1Z ist eindeutig; numerische Formate bleiben bei Überschneidungen manuell. FedEx PDF417/FDX1D und DHL Freight License-Plate-/Routingcodes werden nicht ohne vollständige Feldzuordnung als Trackingnummern geraten.

## Etikettendruck
Partnerprogramme können PDF-/Bildetiketten über Android Teilen (ACTION_SEND) an TRAKUNA übergeben. TRAKUNA reicht die Datei über Android Print Framework an einen installierten Druckdienst weiter. WLAN/Bluetooth-Unterstützung hängt vom Android-Druckdienst und Druckermodell ab. Eine universelle Druckerkompatibilität oder eine dedizierte Ein-Drucker-Steuerung ist nicht implementiert.

## Testbuild
- Paket-ID: `at.trakuna.app.test`
- Versionsname: `2.0-test`
- versionCode: `11`
- Google Code Scanner über Google Play-Dienste; die App fordert keine CAMERA-Berechtigung an.
- Scanner-Konfiguration: Code 128, Code 39, QR, Data Matrix, PDF417, Aztec; EAN/UPC, ITF, Codabar, Code 93 und GS1-128-Referenzen werden ausgeschlossen.
- GLS: offizielle ShipIT-Primary2D-Strukturen aus deutschen, österreichischen, schweizerischen und niederländischen Beispielen; numerische ParcelNumbers und isolierte achtstellige Codes bleiben bei Mehrdeutigkeit manuell.
- DPD: Code 128 und strukturierter Aztec-/ISO-15434-Payload.
- Optionale GLS-Code-39-/EAN-128-Referenzcodes werden nicht automatisch als TrackID behandelt.
- Retail-EAN/UPC-Codes werden nicht als Paketnummern übernommen.
- TEST ONLY; keine Produktionsfreigabe.

## Barcode-Regelwerk

Die bisherigen paketdienstübergreifenden Regeln stehen im [TRAKUNA Carrier Barcode Specs v1.0.6](docs/TRAKUNA-CARRIER-BARCODE-SPECS-v1.0.6.md). Für GLS ist ausschließlich das neuere [GLS-Regelwerk v1.0.6](docs/TRAKUNA-GLS-REGELWERK-v1.0.6.md) maßgeblich; es überschreibt widersprechende GLS-Aussagen in älteren Dokumenten. Der aktuelle Änderungsstand und Prüfstatus sind im [Dateiversionsregister v1.0.10](docs/TRAKUNA-2.0-DATEIVERSIONSREGISTER-v1.0.10.md) festgehalten.

## Datenschutz und Grenzen
- Die Paketliste bleibt lokal im privaten App-Speicher; TRAKUNA synchronisiert sie nicht mit einem Server.
- Vor der Partnerübergabe muss die Sammelliste ausdrücklich bestätigt werden.
- Die Portalübergabe erfolgt über den normalen Portalzugriff; automatisches Formular-Ausfüllen ist nicht implementiert.
- Scanner-Teststand v11: Paketlabel-Whitelist, Ablehnung nicht unterstützter Symbologien, GLS-Kandidatenhinweis und Erhalt der Scanner-Symbologie bei manueller Bestätigung werden durch Unit-Tests und CI geprüft.
- CI-Erfolg belegt keine reale Geräte-, Portal- oder Drucker-Ende-zu-Ende-Abnahme.

## Technischer Aufbau
Der Android-Quellcode liegt unter `app/` und wird mit Gradle gebaut. GitHub Actions führt Unit-Tests, Android Lint, APK-Build und APK-Integritätsprüfung aus.

## Aktueller Prüfstatus
- Der frühere v5-Build [Run #46953728577](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/46953728577) ist erfolgreich; er enthält die neuen Scannerregeln noch nicht.
- Der v11-Code enthält GLS-Primary2D-Varianten, Kandidatenanzeige für GLS-1D, Ablehnung nicht unterstützter Symbologien, falsche manuelle Partnerauswahl, Secondary2D-Abweisung, DPD Code128/Aztec, AIM-Normalisierung und Regressionstests.
- Reale Scanner-, Portal- und physische Drucktests: noch offen.
- `main` unverändert; PR #36 bleibt Draft.
