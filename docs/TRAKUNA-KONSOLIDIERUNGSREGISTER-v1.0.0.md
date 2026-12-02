# TRAKUNA – zentrales Konsolidierungsregister v1.0.0

- **Gültig ab:** 2026-12-02
- **Maßgebliche Produktlinie:** TRAKUNA 2.0
- **Konsolidierter App-Stand:** 2.0.4
- **Android versionCode:** 6
- **Anbietermatrix:** 1.2.0
- **Aktiver Entwicklungszweig:** `trakuna-2.0-carrier-detection`
- **Aktive Arbeits-PR:** #11 (Draft, nicht gemergt)
- **main:** unverändert; keine Produktionsfreigabe erteilt.

## Verbindliche Zielsetzung

TRAKUNA wird als **eine einzige, schlanke Paketshop-App** weiterentwickelt. Ältere Versionszweige sind keine parallelen Produktlinien mehr. Sie dienen nur als historische Quellen, aus denen belegte und getestete Verbesserungen gezielt übernommen werden.

Qualitätsreihenfolge:
1. Richtige Sendungsnummer und richtige Paketdienst-Zuordnung.
2. Einfacher, kurzer und verständlicher Paketshop-Ablauf.
3. Verlässliche Portal- und Etikettenübergabe.
4. Eine nachvollziehbare Drucker-Einrichtung und reproduzierbare Ausgabe.
5. Erweiterungen erst, wenn sie den Alltag nachweislich verbessern.

## Funktionsentscheidungen aus den älteren Entwicklungsständen

| Historische Quelle | Ergebnis der Prüfung | Entscheidung für die einheitliche App |
|---|---|---|
| TRAKUNA 2.0 | Lokaler Scan, manuelle Prüfung, Sammelliste, Business-Portale, Etikettenimport und Android Print Framework bilden den kleinsten zusammenhängenden und nutzbaren Ablauf. | **Beibehalten als Basis.** |
| TRAKUNA 3.0 | Rollen-, Shop-, Workflow- und Druckauftragsmodelle sind überwiegend Domain-Grundlagen. Anmeldung, Backend, zentrale Synchronisierung und gemeinsame Druckwarteschlange sind nicht produktiv implementiert. | Gute Architekturideen dokumentiert behalten; keine vorgetäuschte Mehrbenutzerfunktion in die App aufnehmen. |
| TRAKUNA 3.1 / 3.1.2 / 3.1.3 | Druckererkennung, IPP-/IPPS-Probe, Netzwerk- und Bluetooth-Komponenten liegen teilweise als getrennte Dateien vor. Die Integration in einen vollständig getesteten App-Ablauf ist nicht nachgewiesen. | Nicht blind aktivieren. Vor Übernahme Netzwerk-/Bluetooth-Rechte, TLS, lokale Zielbeschränkung, Gerätemodell und echten Ausdruck testen. |
| TRAKUNA 3.2.1 | Bietet Verbesserungen für Listen-/Suchregeln und ein optionales lokales Lager. | Die normalisierte Suche wird übernommen. Das lokale Lager bleibt außerhalb des Kernumfangs, bis es als eigener Bedarf bestätigt wird. |
| Google-Code-Scanner-Experimente | Die Google Play-Dienste Scanneroberfläche ist bereits in der 2.0-Basis vorhanden. Mehrfachscan, CameraX-OCR und zusätzliche Overlay-Logik erhöhen Komplexität und wurden nicht als notwendige Standardbedienung bestätigt. | Eine Scanneroberfläche und ein Code pro Prüfung. OCR-/Mehrfachscan nur bei nachgewiesenem Nutzen erneut bewerten. |
| TRAKUNA Beta | Separates App-Paket und eigene Produktkennung würden eine zweite App-Linie erzeugen. Das Beta-CI-Ergebnis belegt keinen physischen Etikettendruck. | Keine zweite TRAKUNA-App. Provider-PDFs möglichst unverändert übernehmen; Druckqualität auf dem Zielgerät prüfen. |
| V4 / TEST ONLY | Portal- und Druckaktionen waren absichtlich deaktiviert und durch Simulation ersetzt. | Testschutz und PASS/FAIL/UNKNOWN-Prinzip als Qualitätssicherung behalten; Simulation nie als produktive Funktion ausgeben. |

## Im aktuellen Stand konsolidiert

- Google Code Scanner bleibt der einheitliche Scan-Einstieg.
- GLS-Z-TrackID wird nur bei passender linearer Scanner-Symbologie als Vorschlag vorausgewählt; der Mitarbeiter bestätigt weiterhin.
- Ein Widerspruch zwischen erkennbarer Scanner-Zuordnung und manueller Paketdienstauswahl blockiert das Speichern.
- Mehrdeutige Nummern bleiben manuell zuzuordnen; die bekannte 13-stellige Fehlzuordnung wird nicht pauschal GLS zugewiesen.
- Sendungssuche ignoriert Formatunterschiede durch Leerzeichen und Bindestriche; Paketdienstnamen sind durchsuchbar.
- Business-Portale bleiben länderspezifische Geschäftskunden-Ziele. Keine automatische Buchung wird behauptet.
- Etiketten werden über Android Print Framework übergeben. Das ist noch kein Nachweis für genau einen fest zugeordneten TRAKUNA-Drucker oder universelle WLAN-/Bluetooth-Kompatibilität.

## Noch nicht als fertig freigegeben

| Bereich | Status | Nächster Nachweis |
|---|---|---|
| Android-Build / Unit-Tests / Lint | Nach dem aktuellen Commit ausstehend | GitHub Actions für exakt diesen Commit erfolgreich |
| Google-Scanner auf echtem Android | Nicht auf Nutzergerät abgenommen | Scan realer GLS-, Hermes-, DPD- und Post-Etiketten |
| Anbieterzuordnung | Strukturregeln und Regressionstests; reale Etikettenvarianten unvollständig | Reale Testetiketten je Anbieter, insbesondere mehrdeutige Formate |
| Business-Portale | Business-URLs vorhanden; Login und Formularübergabe bleiben extern | Jeder Partnerprozess einzeln im autorisierten Shopkonto testen |
| Ein-Drucker-Konzept | Android Print Framework funktioniert als Übergabeschnittstelle; Gerätebindung nicht nachgewiesen | Einen WLAN-/Bluetooth-Drucker auswählen und vollständige Drucktests durchführen |
| Mehrbenutzer | Noch kein produktives Backend | Erst nach echtem Synchronisations- und Rechtekonzept |
| Produktionsfreigabe | Nicht erteilt | CI, Gerätetest, Portaltest und Druckabnahme |

## Branch- und Änderungsregel

- Neue TRAKUNA-Funktionen gehen ausschließlich in den aktiven 2.0-Entwicklungszweig.
- Die alten 3.x-, Beta-, Kamera-, Drucker- und TEST-ONLY-Zweige werden als historische Rückfallebenen erhalten, nicht gelöscht.
- Keine parallele Produktversion wird aus einem alten Branch heraus gestartet.
- `main` wird erst nach abgeschlossener Abnahme und ausdrücklicher Freigabe aktualisiert.
- Jede spätere Änderung erhält ein neues, unveränderliches Dateiversionsregister.
- Geplant, implementiert und tatsächlich getestet werden in allen Statusmeldungen getrennt geführt.
