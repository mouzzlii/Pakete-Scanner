# TRAKUNA – Android-Entwicklung und Repository-Übersicht

**Dieses Repository ist der aktive Android-Arbeitsbereich für TRAKUNA 2.0.** Der aktuelle V2-Anwendungsquellcode liegt derzeit in überprüfbaren Feature-Branches und Draft-Pull-Requests, nicht im Default-Branch `main`.

## Aktuelle V2-Entwicklung

| Bereich | Aktiver Stand | Status |
|---|---|---|
| Konsolidierte Android-App | [PR #36](https://github.com/mouzzlii/Pakete-Scanner/pull/36) | Draft / TEST ONLY |
| Shop-Einstellungen und Kundenaufgaben | [PR #38](https://github.com/mouzzlii/Pakete-Scanner/pull/38), baut auf PR #36 auf | Draft / TEST ONLY |
| GLS-ShipIT-/DPD-Matrix | [PR #18](https://github.com/mouzzlii/Pakete-Scanner/pull/18) | Älterer Draft / Review-Quelle |
| Bestätigter GLS-Code-128-Scanwert | [PR #43](https://github.com/mouzzlii/Pakete-Scanner/pull/43) | Draft / CI erfolgreich |
| Druckerkonfiguration und IPP/IPPS-Fähigkeitsprüfung | [PR #42](https://github.com/mouzzlii/Pakete-Scanner/pull/42) | Draft / CI erfolgreich / kein Druckauftrag |
| Beta: Originaletiketten und separates Testpaket | [PR #19](https://github.com/mouzzlii/Pakete-Scanner/pull/19) | Draft / blockiert bis Original-PDF unverändert bleibt |
| Ältere direkte IPP-Druckstrecke | [PR #29](https://github.com/mouzzlii/Pakete-Scanner/pull/29) | Draft / keine pauschale Übernahme |
| Alpha: GLS-CODE_128-13-stellig | [PR #20](https://github.com/mouzzlii/Pakete-Scanner/pull/20) | Geschlossen / durch PR #43 ersetzt |

### Aktueller V2-Teststand

- Aktueller V2-Head auf PR #38: `7f137cbe6876f51bec92d14abc0d106b41bc1e8c`.
- Shop-Einstellungen, Kundenaufgaben, Kunden-QR-Ablauf, lokale Workflow-State-Machine sowie Rollen-/Berechtigungsmodelle sind in diesem Draft enthalten.
- GitHub Actions [Run #47599090046](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/47599090046) ist für genau diesen aktuellen PR-#38-Head erfolgreich abgeschlossen.
- Der sichere Drucker-Konfigurationsport [PR #42](https://github.com/mouzzlii/Pakete-Scanner/pull/42) hat mit [Run #843](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/47603510808) Unit-Tests, Android Lint, Debug-APK-Build und APK-Prüfung bestanden. **Achtung:** Run #843 prüfte Commit `31deb316`, während der aktuelle PR-Head `9a741b7` ist. Der aktuelle Head ist damit noch nicht durch diesen Lauf belegt. Es wird nur IPP/IPPS abgefragt; kein Druckauftrag.
- Der GLS-Code-128-Port [PR #43](https://github.com/mouzzlii/Pakete-Scanner/pull/43) hat mit [Run #844](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/47603439062) Unit-Tests, Android Lint, Debug-APK-Build und APK-Prüfung bestanden. **Achtung:** Run #844 prüfte Commit `07d2659`, während der aktuelle PR-Head `a56d6a2` ist. Der aktuelle Head ist damit noch nicht durch diesen Lauf belegt. Die Erkennung gilt nur für den verifizierten österreichischen Scanwert `8721335813708` mit `Barcode:CODE_128`.
- PR #18 und PR #29 bleiben ältere Review-/Portierungsquellen. PR #19 bleibt wegen automatischer PDF-Umformatierung blockiert. PR #20 wurde als durch PR #43 ersetzt geschlossen; alle historischen Branches bleiben erhalten.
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
