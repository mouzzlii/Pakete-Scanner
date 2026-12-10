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

## Backend-Grundlage (10.12.2026)

- Eigenes Supabase-Projekt `TRAKUNA` in der EU-Region Frankfurt; Free-Organisation, Kostenvorschau 0 € monatlich.
- Migration `supabase/migrations/20261210000100_trakuna_shop_backend.sql` definiert Shops, Administrator-/Mitarbeiter-Mitgliedschaften, Geräte, Pakete, Lager, Metadaten-Audit und Einladungen.
- Alle öffentlichen Tabellen haben Row Level Security. Rollen stammen ausschließlich aus der Membership-Tabelle; Einladungen sind an eine verifizierte E-Mail gebunden und speichern nur den SHA-256-Hash des zufälligen Einmal-Tokens.
- Österreichische Post ist im Datenmodell nicht als neuer Carrier zugelassen.
- **Noch nicht umgesetzt:** Android-Supabase-Client, Anmeldeoberfläche, E-Mail-Deep-Link/Bestätigung, erste Shop-Einrichtung und Live-Synchronisierung. Die bisherige Beta bleibt bis dahin lokal.
- Keine Service-Role-/Secret-Keys in der Android-App. Die Integration darf nur den Publishable Key mit angemeldeten Benutzersitzungen und RLS verwenden.
