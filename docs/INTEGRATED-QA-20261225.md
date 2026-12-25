# TRAKUNA – integrierter QA-Kandidat, 25.12.2026

## Herkunft
- PR #58 `83dbd2bb716f6be6e2b9d486c36aa0a1bb5c4b12`, mit korrigierter Hermes-Basis `e009708fba8c5ed09b80499f27522e63a1703c19`.
- Scanner-/Mehrcode-/Fortlauf-Fix `b4222f0ef2a95d3eb02335a44ba0db29ef73e5bb`, Druck-/Zuordnungs-/Archivintegrität `f1821f4da95e3108038c8740b8810419a1bd7646`. Beide sind direkte Nachfolger der gleichen Basis. Die MainActivity-Hunks wurden konfliktfrei lokal per Drei-Wege-Diff zusammengeführt; integrierter Git-Blob `447474d1891f3b16f8840b22e4d37c006433068b`.
- Label-Zuordnung ist ein eigener Auswahlmodus. Übergabewartende Sendungen sind dort auswählbar, bleiben jedoch für doppelte Portalübergaben gesperrt; Druck und Kopieren bedeuten keine echte Carrier-Bestätigung.
- Android-12+-Datenextraktionsregeln schließen alle neun privaten Datenbereiche getrennt für Cloud-Backup und Geräteübertragung aus. `allowBackup=false` und `fullBackupContent=false` bleiben gesetzt. Hersteller-/Gerätepraxistest weiterhin erforderlich.

## Tatsächliche lokale QA
- OpenJDK 21, verifizierter Gradle 8.9, Android SDK 35, Build Tools 34/35. 
- Exakt integrierte Produktionsquellen mit separat erzeugtem lokalen QA-Buildprofil: `testDebugUnitTest`, `lintDebug`, `assembleDebug` vollständig erfolgreich; der zweite Datenschutz-Schliff wurde mit `--offline` erneut vollständig geprüft (BUILD SUCCESSFUL in 1m16s). 127/127 Gradle-Unit-Tests, keine Fehler/Skips. Lint: 0 Fehler, 9 bestehende Warnungen (8 ungenutzte Ressourcen und targetSdk34). Das endgültige Produktionsziel-SDK und Play-Store-Abnahme sind getrennt zu planen.
- Unabhängiger JVM-Harness: 132/132 inkl. fünf zusätzlichen Regelkettenprüfungen vom Scan über Queue/Original-PDF/Seitenbindung/Wiederholungsdruck und der tatsächlich decodierten synthetischen Testkarte. 37 Kotlin-Dateien ohne syntaktischen PSI-Fehler. Die tatsächliche UI-Quellstrukturprüfung des vorher blockierten Wegs Portal → Original-PDF → wartendes Paket war vor der Korrektur fehlerhaft, nach Integration erfolgreich. Das ersetzt keine Compose-/Android-Geräteabnahme.
- Die acht PDF-Testseiten wurden aus vollständig synthetischen Codes erzeugt und mit ZXing unabhängig decodiert. Sie dürfen keinesfalls in echte Carrier-Portale eingegeben oder zum Versand verwendet werden.

## Separate lokale QA-APK (kein Release)
- Nur lokales Buildprofil: applicationIdSuffix `.qa`, Anzeigename `TRAKUNA QA Test`, VersionCode 46, VersionName `3.3.0-beta.7-qa.1`; Produktions-Beta-App-ID/Version auf diesem Branch bleiben unverändert.
- APK-Größe 33.593.976 Byte, SHA256 `7100816f9063789658b71b0ecf2347eeb1af9535842e17cbb3728a7063f07fc5`. APK v2-Signatur (lokaler Debug-Signer) und ZIP-Ausrichtung/CRC geprüft; erneut gespeicherte APK bytegleich.
- QA-Debugsignatur ist keine Produktionssignatur und kein Updatepfad zur bisherigen Beta; QA-Paket nur separat bzw. als Update einer vorherigen gleich signierten QA. Keine Deinstallation des früheren Paketbestands.
- Keine physische Pixel-/Kamera-/Drucker-/Carrier-Abnahme, kein Realversand, keine produktive Freigabe. Backup-/Restore und echter Carrier-Bestätigungsadapter bleiben offen. Reale Zeiteinsparung muss im kontrollierten Pilot tatsächlich gemessen werden.
- Keine Actions-Starts, PR-Merges, Releases oder Deployments. Die Test-APK/QA-Fixtures sind separate lokale QA-Artefakte, keine GitHub-Release-Assets.
