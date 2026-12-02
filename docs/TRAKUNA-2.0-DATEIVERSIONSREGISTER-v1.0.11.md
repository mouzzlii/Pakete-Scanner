# TRAKUNA 2.0 – Dateiversionsregister v1.0.11

- Stand: 2026-12-02
- Vorgänger: v1.0.10
- Branch: `trakuna-2.0-unified-2026-12-02`
- Testpaket: `at.trakuna.app.test`
- versionName: `2.0-test`
- versionCode: `11`
- Status: TEST ONLY; keine Produktionsfreigabe

## Änderung

- Bei abgewiesenen Scans wird ein kurzer, rein alphanumerischer Code (8–22 Zeichen) zur Diagnose im Eingabefeld behalten.
- Die erkannte Symbologie bleibt sichtbar; lange 2D-Payloads werden nicht angezeigt, weil sie Empfänger- und Adressdaten enthalten können.
- Die GLS-Regressionstests enthalten zusätzlich die bereits gemeldete TrackID `Z7M8FBSZ` für Code 128 und Code 39.
- Bestehende Regeln bleiben unverändert: GLS-1D-Kandidaten benötigen weiterhin manuelle Bestätigung; keine automatische Zuordnung allein anhand eines Z-Präfixes.

## Begründung

Der reale GLS-Scanfehler muss anhand der tatsächlich gelesenen Symbologie und Kennung eingegrenzt werden. Der vorherige Fehlerpfad löschte den Scanwert bei einer Ablehnung sofort, wodurch die Diagnose unnötig erschwert wurde. Die neue Anzeige bewahrt nur kurze alphanumerische Kennungen und die Barcode-Symbologie; lange strukturierte Payloads werden aus Datenschutzgründen nicht offengelegt.

## Prüfstatus

- Codeänderung: committed auf dem Arbeitszweig.
- Regressionstest für `Z7M8FBSZ`: hinzugefügt.
- GitHub Actions für versionCode 11: ausstehend.
- Physischer Android-Scan mit GLS-Etikett: weiterhin nicht nachgewiesen.
- `main`: unverändert; PR #36 bleibt Draft und ungemergt.
