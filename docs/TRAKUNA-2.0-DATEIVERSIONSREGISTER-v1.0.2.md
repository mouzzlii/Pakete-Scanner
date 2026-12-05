# TRAKUNA 2.0 – Dateiversionsregister v1.0.2

- **App-Linie:** 2.0 TEST
- **Debug-Paket:** `at.trakuna.app.test`
- **Android versionName:** `2.0-test`
- **Android versionCode:** 5
- **Arbeitszweig:** `trakuna-2.0-unified-2026-12-02`
- **Vorgänger:** v1.0.1 (unverändert)
- **Datum:** 2026-12-02

## Änderungen seit v1.0.1

| Datei | Änderung |
|---|---|
| `ParcelStoreFile.kt` | Verschiebt die Paketliste von `cacheDir` nach `filesDir`; Legacy-Cache-Datei wird beim Start übernommen und als Rückfallkopie nicht gelöscht. Bei fehlgeschlagener Migration bleibt der alte Speicherpfad verwendbar. |
| `MainActivity.kt` | Verwendet den migrationsfähigen, dauerhaften Speicherort für `AtomicFile`. |
| `ParcelStoreFileTest.kt` | Tests für Migration, Vorrang der persistenten Datei und neue Installationen. |
| `app/build.gradle.kts` / CI | versionCode 5; APK-Prüfung und Artefaktname v5. |
| `README.md` | Beschreibt die lokale, dauerhafte Speicherung statt eines flüchtigen Caches. |

## Prüfstatus

- Quelländerungen implementiert.
- Vollständige GitHub-Actions-Abnahme des aktuellen Heads ausstehend.
- Ältere Cache-Dateien werden nicht gelöscht; eine Migration kann daher ohne Datenverlust rückgängig nachvollzogen werden.
- `main` unverändert; Testbuild, keine Produktionsfreigabe.
