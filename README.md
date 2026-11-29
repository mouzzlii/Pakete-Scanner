# TRAKUNA 2.0

TRAKUNA bleibt bewusst schlank und hat genau zwei Aufgaben:

1. **Pakete suchen und weiterleiten** – Barcode oder Nummer erfassen, Suchziel wählen (**Sendungsverfolgung** oder **Im Lager**), Paketdienst auswählen und dessen Portal öffnen.
2. **Partneretiketten drucken** – einen vom Partnerprogramm an TRAKUNA übergebenen PDF-/Bild-Druckauftrag übernehmen und über den Android-Druckdialog an den ausgewählten Druckdienst/Drucker senden.

TRAKUNA verwaltet keine Sendungen, Lagerbestände, Annahmen, Abholungen, Retouren oder Versandaufträge. Diese Prozesse bleiben beim Partnerprogramm. Der Druckauftrag und die Druckerweiterleitung laufen ausdrücklich über TRAKUNA.

## Druckweg

- Partnerprogramm übergibt das Etikett über die Android-Teilen-/Öffnen-Funktion als PDF oder Bild an TRAKUNA.
- TRAKUNA übernimmt die Datei und öffnet über **Drucker auswählen & drucken** den Android-Druckdialog.
- Drucker können über WLAN oder Bluetooth genutzt werden, sofern ein passender Android-Druckdienst/Treiber für das konkrete Modell installiert ist.
- Android-Druckdienste (z. B. Mopria oder Herstellerservice) übernehmen Gerätesuche, Verbindung und Druckprotokoll. TRAKUNA verspricht daher keine universelle Treiberkompatibilität mit jedem jemals gebauten Drucker.
- Direkte automatische Rückgabe aus einem Partnerportal funktioniert nur, wenn dieses Portal/Partnerprogramm eine Teilen-/Öffnen-Übergabe bereitstellt. Andernfalls muss der Nutzer den Etiketten-PDF-Download im Teilen-Menü an TRAKUNA übergeben.

## Sicherheitsregeln

- Paketdienst-Muster sind unverbindliche Hinweise, keine sichere Identität.
- 22-stellige Nummern werden nicht automatisch Post oder Hermes zugeordnet.
- Der Paketdienst muss vor dem Weiterleiten ausdrücklich ausgewählt werden.
- Es gibt keine automatische Buchung, Statusänderung oder Carrier-API-Übertragung.
- Echte Sendungsnummern gehören nicht in Quellcode, Tests oder öffentliche Logs.

## Testgrenzen

CI-Tests und APK-Build belegen nicht, dass die App auf einem realen Telefon installiert wird, jedes Partnerportal Dateien an TRAKUNA zurückgeben kann oder ein konkreter WLAN-/Bluetooth-Drucker korrekt druckt. Diese Ende-zu-Ende-Tests benötigen reale Partnerübergaben und Druckermodelle.
