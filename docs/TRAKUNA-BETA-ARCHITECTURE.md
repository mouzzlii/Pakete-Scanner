# TRAKUNA Beta – getrennte App und Herstelleretiketten

Stand: 30.11.2026

## Getrennte Installationen

- Alpha bleibt unter der bisherigen Application-ID `at.trakuna.app`.
- Beta erhält `at.trakuna.beta`, den Anzeigenamen **TRAKUNA Beta** und eine eigene Android-App-Datenablage.
- Beta verwendet ein eigenes Blitzblau-W-Icon.
- Beta wird als eigener Build erzeugt; sie ersetzt und migriert keine Alpha-Daten.
- Die Beta-Version `3.3.0-beta.2` verwendet VersionCode 40. Sie enthält einen eigenen Menüpunkt `Mehr → Partnerportale` für den direkten manuellen Aufruf der unterstützten Geschäftskunden-Webseiten.

## Partnerzugänge

- Unterstützt werden Hermes, DPD, GLS, UPS, DHL und FedEx.
- Österreichische Post ist gemäß Produktvorgabe ausgeschlossen.
- Die Portale öffnen sich direkt im externen Browser. Anmeldung und Sitzung bleiben beim jeweiligen Anbieter.
- TRAKUNA speichert keine Partnerpasswörter und simuliert keine gemeinsame Anmeldung. SSO ist nur mit offizieller Anbieterfreigabe zulässig.

## Herstellerseitig erzeugte Druckaufträge

Der Versandauftrag und das Etikett werden weiterhin im offiziellen Geschäftskundenportal des jeweiligen Herstellers erstellt. Die Beta übernimmt das vom Portal heruntergeladene PDF über Android Teilen/Öffnen und übergibt das Original-PDF an Android Print Framework.

Die App erstellt keine eigene Versandbuchung und erfindet keine Etiketten. Portalzugang, Freigaben und Versanddaten bleiben beim jeweiligen Herstellerportal.

## Etikettenformate

- Hermes-Etiketten können kleiner sein als DPD-/GLS-Etiketten.
- Die Beta verändert deshalb weder die Seitengröße noch das Seitenverhältnis des Hersteller-PDFs.
- Keine automatische Vergrößerung, kein Zuschneiden und keine erzwungene gemeinsame 4×6-Zoll-Seitengröße.
- Der Android-Druckdialog bzw. Druckertreiber übernimmt die Auswahl des verfügbaren Mediums. Vor dem realen Druck ist die Vorschau zu kontrollieren.
- Eine exakte Hermes-mm-Größe wird nicht fest codiert, solange kein offizielles Hermes-AT-Formatblatt bzw. repräsentatives Original-PDF vorliegt.

## Grenzen / Prüfung

Der Druckdialog wird durch die Beta gestartet; ob der Druckdienst tatsächlich druckt, hängt vom ausgewählten Android-Druckdienst, Drucker, Medium und dessen Treiber ab. Ein erfolgreicher App-Build ist kein Nachweis eines physischen Ausdrucks. Reale Hermes-, DPD- und GLS-Originaletiketten müssen auf dem Zielgerät und Drucker getestet werden.
