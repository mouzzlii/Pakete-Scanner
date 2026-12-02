# TRAKUNA 2.0 – Dateiversionsregister v1.0.10

- Datum: 2026-12-02
- Arbeitszweig: trakuna-2.0-unified-2026-12-02
- Vorgänger: v1.0.9 (unverändert)
- GLS-Regelwerk: docs/TRAKUNA-GLS-REGELWERK-v1.0.6.md
- Scanner-/Carrier-Regelwerk: docs/TRAKUNA-CARRIER-BARCODE-SPECS-v1.0.6.md
- Android-Testpaket: at.trakuna.app.test / 2.0-test
- versionCode: 10
- CI-Artefakt: TRAKUNA-2.0-TEST-v10-Android

## Änderungen seit v1.0.9

| Datei | Änderung |
|---|---|
| app/src/main/java/at/trakuna/app/CarrierCodeMatcher.kt | Gescannte Code-128-Kandidaten auf belegte Formate begrenzt; generische 9-/10-/14-stellige Nummern werden nicht als UPS/DHL/FedEx/DPD/Hermes vorgeschlagen. GS1-128-AIM-Payloads werden nur dann als GLS-Kandidat behandelt, wenn der normalisierte Inhalt exakt zu einer bekannten GLS-Form passt. |
| app/src/test/java/at/trakuna/app/CarrierCodeMatcherTest.kt | Tests für GLS-Kandidaten, false numeric matches, GS1-128-Referenzen und die optionale EAN-128-TrackID. |
| app/src/test/java/at/trakuna/app/CarrierAssignmentRulesTest.kt | Tests für Bestätigung der beobachteten GLS-Werte Z4EIOR5P und 31220879741; 8721335813708 und generische 9-/10-/14-stellige Codes werden abgewiesen; GLS-EAN-128-TrackID ist manuell bestätigbar. |
| docs/TRAKUNA-CARRIER-BARCODE-SPECS-v1.0.6.md | GS1/EAN-128 differenziert: GLS-Optionalbarcode kann TrackID oder ShipmentReference enthalten; nur exakte bekannte GLS-Kandidatenformen sind zulässig. |
| README.md | Neue Barcode-Regelwerkversion und GS1-/GLS-Kandidatenverhalten dokumentiert. |
| app/build.gradle.kts / .github/workflows/trakuna-2.0.yml | Testbuild versionCode 10; CI prüft die Scanner-Whitelist, APK-Version und v10-Artefakt. |

## GLS-Partnererkennung

- Strukturierter Primary2D-TrackID-Datensatz aus den belegten DE-/AT-/CH-/NL-Layouts wird automatisch als GLS erkannt.
- Der beobachtete gemischte 8-Zeichen-Wert Z4EIOR5P wird als GLS-TrackID-Kandidat angezeigt und kann nach ausdrücklicher Auswahl von GLS gespeichert werden.
- Der beobachtete numerische 11-Zeichen-Wert 31220879741 wird als möglicher GLS-Primary1D-Kandidat angezeigt und kann nach ausdrücklicher Auswahl von GLS gespeichert werden.
- Eine optionale GLS-EAN-128-TrackID kann ebenfalls als GLS-Kandidat erscheinen, wenn der normalisierte Inhalt exakt einer bekannten GLS-Form entspricht. Generische GS1-Referenzen bleiben ausgeschlossen.
- Numerische Werte mit bloß passender Länge für andere Carrier werden nicht mehr als Partnerkandidaten ausgegeben.
- Falsche Partnerauswahl und nicht unterstützte Scanner-Symbologien werden abgewiesen.

## Prüfstatus

- Quellcode, Regressionstests, Doku und Build-Konfiguration committed.
- CI für den aktuellen versionCode-10-Head muss noch erfolgreich durchlaufen.
- Echte GLS-Etiketten am Android-Gerät nicht praktisch abgenommen; ein Benutzer-Scan bleibt erforderlich.
- main unverändert; PR #36 bleibt Draft.
