# TRAKUNA – Android-Entwicklung und Repository-Übersicht

**Dieses Repository ist der aktive Android-Arbeitsbereich für TRAKUNA 2.0.** Der aktuelle V2-Anwendungsquellcode liegt derzeit in überprüfbaren Feature-Branches und Draft-Pull-Requests, nicht im Default-Branch `main`.

## Aktuelle V2-Entwicklung

| Bereich | Aktiver Stand | Status |
|---|---|---|
| Konsolidierte Android-App | [PR #36](https://github.com/mouzzlii/Pakete-Scanner/pull/36) | Draft / TEST ONLY |
| Shop-Einstellungen und Kundenaufgaben | [PR #38](https://github.com/mouzzlii/Pakete-Scanner/pull/38), baut auf PR #36 auf | Draft / TEST ONLY |
| GLS-ShipIT-/DPD-Matrix | [PR #18](https://github.com/mouzzlii/Pakete-Scanner/pull/18) | Draft |
| Alpha: GLS-CODE_128-13-stellig | [PR #20](https://github.com/mouzzlii/Pakete-Scanner/pull/20) | Draft |
| Beta: Originaletiketten und separates Testpaket | [PR #19](https://github.com/mouzzlii/Pakete-Scanner/pull/19) | Draft |
| Ein-Drucker-/IPP-Entwicklung | [PR #29](https://github.com/mouzzlii/Pakete-Scanner/pull/29) und zugehörige Druckerzweige | Draft / abhängig |

### Aktueller V2-Teststand

- Aktueller V2-Head auf PR #38: `4fa1ac1f35cfa5fe3312e20388f049573c286e08` (App-Code-Stand).
- Shop-Einstellungen, Kundenaufgaben, Kunden-QR-Ablauf, lokale Workflow-State-Machine sowie Rollen-/Berechtigungsmodelle sind in diesem Draft enthalten.
- GitHub Actions [Run #47598372531](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/47598372531) ist für genau diesen App-Code-Commit erfolgreich abgeschlossen.
- Der PR-#38-Branch enthält inzwischen zusätzlich eine reine Dokumentationsaktualisierung (`2258991f3a6b6e9ecef2cbcca46ef77f62c8ef36`); der zugehörige CI-Lauf [#47598719380](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/47598719380) läuft noch. Der oben genannte App-Code-Stand `4fa1ac1` wurde separat erfolgreich geprüft.
- PR #18 (GLS-Matrix), PR #20 (Alpha) und PR #29 (IPP-Druck) basieren auf älteren Integrationszweigen. Sie sind Review-/Portierungsquellen, aber nicht Teil der aktuellen V2-Kette und noch nicht integriert.
- Der Lauf ist ein CI-/APK-Prüfnachweis. Er ersetzt keine reale Kamera-/Paketetikettenprüfung, keine Shop-Abnahme, keine Carrier-Freigabe und keinen physischen Druckertest.
- PR #36 und PR #38 sind Drafts, ungemergt und TEST ONLY. Es gibt daraus kein freigegebenes Produktionsrelease.

## Verbindliche Produktgrenzen

- Eine gemeinsame TRAKUNA-App für die vereinbarten Paketdienste; keine parallele App je Scanner-/Carrier-Variante.
- Paketdienstzuordnung nur anhand belegter Regeln; unklare oder überlappende Codes erfordern manuelle Bestätigung.
- Keine geratenen Zuordnungen anhand bloßer Nummernlänge.
- Testmodus bleibt aktiv; keine echten Carrier-Buchungen, Portaltransaktionen oder Druckaufträge als erfolgreich ausgeben.
- Geschäftskundenportale nur über dokumentierte Wege; keine Portal-Automation, kein Scraping und keine vorgetäuschte API-Anbindung.
- Ein gemeinsamer Etikettendrucker ist das Ziel. Ein gespeicherter Druckername ist noch keine Verbindung; IPP-/IPPS-Erkennung, Bluetooth-Protokollkompatibilität und physische Druckabnahme sind offen. Originaletiketten dürfen nicht pauschal auf ein einheitliches Papierformat normalisiert werden.
- Änderungen an Datenformaten müssen Backup-/Restore-Kompatibilität, Datenaufbewahrung und Migration berücksichtigen.

## Repository-Verantwortlichkeiten

- **Aktiver Android-V2-Arbeitsbereich:** dieses Repository `mouzzlii/Pakete-Scanner`.
- **Kanonische Architektur, Carrier-Registry und Adapterverträge:** privates [mouzzlii/multi-carrier-gateway](https://github.com/mouzzlii/multi-carrier-gateway).
- **Historische V1.x-App-Referenz:** [mouzzlii/Fuck](https://github.com/mouzzlii/Fuck). Nicht als parallele V2-Quelle verwenden.
- **Legacy-/Vergleichsrepositorien:** [Pakete](https://github.com/mouzzlii/Pakete), [Pakete-neu](https://github.com/mouzzlii/Pakete-neu), [multi-carrier-gateway-neu](https://github.com/mouzzlii/multi-carrier-gateway-neu), [Paketescanner](https://github.com/mouzzlii/Paketescanner) und [ShopScannerNeu](https://github.com/mouzzlii/ShopScannerNeu). Keine neue Produktentwicklung dort; historische Branches bleiben erhalten.

## Entwicklungsregeln

- V2-Android-Funktionen ausschließlich in diesem Repository weiterentwickeln.
- Carrier-Registry und Integrationsverträge ausschließlich im privaten Gateway pflegen.
- Keine unkontrollierten Änderungen an `main`, keine Force-Pushes und keine Löschung historischer Branches.
- Draft-PRs müssen auf dem exakten Head gebaut und geprüft werden; CI-Erfolg ist nicht gleich reale Geräte- oder Produktionsfreigabe.
- Echte Carrier-Aktionen, Produktivsignierung und Releases bleiben bis zu den erforderlichen Betreiber- und Carrier-Freigaben gesperrt.

## Rights and confidentiality

See [PROPRIETARY-NOTICE.md](PROPRIETARY-NOTICE.md) for the bilingual rights notice, third-party materials disclaimer, and rules for confidential information. Never commit customer data, passwords, API keys, private signing keys, or unreleased confidential partner material.
