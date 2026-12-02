# TRAKUNA 2.0 – Historische Matching-Notiz

<aside>
**Nicht mehr normativ.** Diese Datei enthält frühere, teilweise überholte Erkennungsregeln und darf nicht als aktuelle Implementierungsvorgabe verwendet werden.
</aside>

Die ursprüngliche Fassung wurde unverändert archiviert unter:
`docs/archive/TRAKUNA-2.0-CODE-MATCHING-LEGACY-2026-12-02.md`

Die aktuelle und allein maßgebliche Anbietermatrix ist:
[`docs/TRAKUNA-2.0-ANBIETERMATRIX-v1.1.0.md`](docs/TRAKUNA-2.0-ANBIETERMATRIX-v1.1.0.md)

Insbesondere sind folgende frühere Annahmen ausdrücklich zurückgezogen:
- 7-stellige GLS-Nummern mit bestimmtem Präfix sind keine allgemeine bestätigte GLS-Regel.
- 8 rein numerische Zeichen werden nicht als GLS-TrackID behandelt.
- Eine beliebige 14-stellige Nummer wird nicht als Hermes zugeordnet.
- Die beobachtete 22-stellige Hermes-Nummer erhält keinen Vorrang vor der österreichischen Post-Prüfzifferprüfung.
- Unbekannte 2D-Codes werden nicht nach Nummern-Teilstrings durchsucht.
- Formatkandidaten ersetzen keine bestätigte Anbieterzuordnung.

Jede zukünftige fachliche Änderung muss eine neue nummerierte Matrixdatei erzeugen; bestehende Matrixstände bleiben unverändert.
