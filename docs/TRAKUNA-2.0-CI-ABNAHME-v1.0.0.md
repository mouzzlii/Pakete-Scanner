# TRAKUNA 2.0 – CI-Abnahme v1.0.0

- **Zielstand:** App 2.0.3, Android versionCode 5, Anbietermatrix 1.2.0
- **Branch:** `trakuna-2.0-carrier-detection`
- **Auslöser:** Push auf den Feature-Branch, damit der vorhandene Workflow `.github/workflows/trakuna-2.0.yml` den Android-Build ausführt.
- **Unverändert:** Anwendungscode und `main`; dieser Commit ergänzt ausschließlich die Abnahmedokumentation.

## Verbindliche CI-Prüfungen

1. `testDebugUnitTest`
2. `lintDebug`
3. `assembleDebug`
4. APK-Paketkennung `at.trakuna.app`
5. APK-Version `2.0.3`, versionCode `5`
6. APK-Signaturprüfung mit `apksigner`
7. APK-Artefakt `TRAKUNA-2.0.3-MATRIX-1.2.0-Android` hochladen

## Freigaberegel

Ein erfolgreicher CI-Lauf bestätigt nur den automatisierten Build und die oben genannten Prüfungen. Er ersetzt weder den physischen Kameratest am Pixel noch die Paketshop-Abnahme mit echten, anonymisierten Etiketten. Keine Produktionsfreigabe und kein Merge in `main` ohne diese Abnahmen.