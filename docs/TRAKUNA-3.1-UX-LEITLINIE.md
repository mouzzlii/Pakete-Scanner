# TRAKUNA 3.1 – UX-Leitlinie

## Produktziel
Eine moderne, einfache und schnelle Paketshop-App. Die Oberfläche unterstützt den Arbeitsablauf, nicht die Technik dahinter. Jede Ansicht hat eine klare Hauptaufgabe.

## Primärer Ablauf
1. **Scannen** – Google ML Kit Barcode Scanner; manuelle Eingabe bleibt als Alternative sichtbar.
2. **Prüfen** – Sendungsnummer und vorgeschlagener Anbieter gemeinsam prüfen. Unklare Erkennung verlangt eine bewusste Auswahl.
3. **Sammeln** – kompakte Liste mit Nummer, Anbieter und eindeutiger Bearbeiten-Aktion; Duplikate verhindern.
4. **Übergeben** – ausgewählte Sendungen nach Anbieter gruppieren; vor externer Übergabe eine klare Zusammenfassung anzeigen.
5. **Etikett** – zurückgegebenes PDF/Bild anzeigen, Vorschau und Druckdialog öffnen.

## Informationsarchitektur
- **Start:** Scannen als primäre Aktion, manuelle Eingabe als sekundäre Aktion, kurze Statusmeldung.
- **Sendungen:** durchsuchbare Sammelliste, Auswahl und Bearbeitung.
- **Übergabe:** nur nach Bestätigung; pro Anbieter Business-Portal und kopierte Nummern.
- **Etikett:** Importstatus, Vorschau und Drucken.
- **Einstellungen:** Drucker, Verbindung, Diagnose und lokale Daten. Technische Diagnose ist standardmäßig eingeklappt.

## Gestaltungsregeln
- Eine primäre Aktion pro Ansicht.
- Keine dauerhaften Navigationsleisten mit mehr als fünf gleichrangigen Zielen.
- Keine technischen Protokollnamen im normalen Arbeitsablauf.
- Kurze Beschriftungen, gut lesbare Sendungsnummern, ausreichende Touch-Ziele.
- Status direkt bei der betroffenen Aktion; keine unnötigen Dialoge.
- Grün/Waldgrün als Grundton, Gold als gezielter Akzent; bestehendes W-Signatur-Branding und Logo nicht verändern.
- Barrierearme Kontraste und dynamische Schriftgrößen berücksichtigen.

## Sicherheits- und Funktionsgrenzen
- Keine automatische Versandbuchung und keine Behauptung einer API-Übergabe ohne echte Anbieterintegration.
- Nummern dürfen nur dann automatisch einem Anbieter zugeordnet werden, wenn das Format eindeutig ist; sonst manuelle Bestätigung.
- Drucker-Erkennung und IPP-Probe sind keine Garantie für Druckfähigkeit. PDF-Druck läuft über den Android-Druckdialog, solange kein kompatibler direkter Druckpfad implementiert und getestet wurde.
- Genau ein aktiver Drucker zur Zeit; Verbindungsart und Fähigkeiten müssen vor einem echten Druckauftrag sichtbar sein.
- Lokale Diagnosedaten minimieren und sensible Inhalte maskieren.

## Abnahmekriterien
- Ein neuer Mitarbeiter versteht den Scan- und Sammelablauf ohne Anleitung.
- Der normale Paketablauf benötigt keine Navigation durch Druckerdiagnose oder technische Einstellungen.
- Falsche oder mehrdeutige Anbieterzuordnung kann nicht unbemerkt übergeben werden.
- Jede Änderung wird auf dem Integrationszweig gebaut und getestet; reale Geräte-, Portal- und Druckertests werden separat ausgewiesen.
