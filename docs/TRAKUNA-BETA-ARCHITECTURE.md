# TRAKUNA Beta – getrennte App und Herstelleretiketten

Stand: 10.12.2026

## Getrennte Installationen

- Alpha bleibt unter der bisherigen Application-ID `at.trakuna.app`.
- Beta erhält `at.trakuna.beta`, den Anzeigenamen **TRAKUNA Beta** und eine eigene Android-App-Datenablage.
- Beta verwendet ein eigenes Blitzblau-W-Icon.
- Beta wird als eigener Build erzeugt; sie ersetzt und migriert keine Alpha-Daten.
- Die Beta-Version `3.3.0-beta.7` verwendet VersionCode 45. Sie enthält einen eigenen Menüpunkt `Mehr → Partnerportale` für den direkten manuellen Aufruf der unterstützten Geschäftskunden-Webseiten.

## Partnerzugänge

- Unterstützt werden Hermes, DPD, GLS, UPS, DHL und FedEx.
- Österreichische Post ist gemäß Produktvorgabe ausgeschlossen.
- Die Portale öffnen sich direkt im externen Browser. Anmeldung und Sitzung bleiben beim jeweiligen Anbieter.
- Auf der Portal-Übergabeseite öffnet TRAKUNA das Portal beim ersten Übergabeschritt pro Anbieter und App-Sitzung. Jeder Kopiervorgang erfordert einen ausdrücklichen Tastendruck; weitere Nummern werden nur kopiert, ohne das Portal erneut zu öffnen. Ein erneutes Öffnen ist ausdrücklich möglich.
- Die Kopierfolge ist eine lokale Bedienhilfe und keine Bestätigung, dass der Anbieter eine Sendung angenommen oder gebucht hat. Es gibt keine automatische Formularbefüllung, Buchung oder Hintergrundübermittlung.

## Persistente Partner-Warteschlange (Beta 3.3.0-beta.6)

- Ausgewählte Sendungen werden im verschlüsselten lokalen Vault gespeichert und nach Paketdienst gruppiert.
- Der erste Kopiervorgang öffnet das offizielle Portal; danach kopiert der Mitarbeiter jeweils genau eine nächste Sendungsnummer nach ausdrücklichem Tastendruck und kehrt in dieselbe Portalsitzung zurück. TRAKUNA schreibt nicht unbeaufsichtigt in die Zwischenablage und fügt nichts automatisch in fremde Apps ein.
- Nach dem Kopieren bleibt der Eintrag als `WAITING_FOR_PARTNER_CONFIRMATION` offen. Kopieren, Portalöffnung, Einfügen, Absenden oder Drucken sind keine Bestätigung.
- Wartende Sendungen sind gegen Bearbeiten und Entfernen gesperrt. Wiederholungskopie ist möglich; die Audit-Historie speichert keine Sendungsnummer.
- Die Beta besitzt noch keinen verifizierten Bestätigungsadapter für Hermes, DPD, GLS, UPS, DHL oder FedEx. Ohne offiziellen, nachweisbaren Rückkanal wird kein Vorgang abgeschlossen.
- CI-Lauf #48477185410 hat zehn Android-Instrumentierungstests, Unit-Tests, Android-Lint, Beta-APK-Build, Vault-Konfiguration und APK-Identität erfolgreich bestätigt. Ein Emulator ersetzt keinen Pixel-/Partnerportal-/Druckertest.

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

## Lokaler verschlüsselter Bestand (Beta 3.3.0-beta.6)

- Paketliste, Paketlager und Audit-Verlauf werden in einer gemeinsamen Datei (trakuna-beta-vault-v1.enc) gespeichert.
- Verschlüsselung: AES-256-GCM mit frischer, zufälliger 96-Bit-Nonce pro Schreibvorgang und versioniertem AAD.
- Der Schlüssel wird ausschließlich im Android Keystore unter dem Beta-eigenen Alias gehalten. Ein fehlender oder ungültiger Schlüssel führt zu einem gesperrten Bestand; es wird kein Ersatzschlüssel erzeugt.
- Schreibvorgänge verwenden AtomicFile, fsync und eine anschließende Entschlüsselungs-/Validierungsprüfung.
- Die Migration liest trakuna-parcels-v2.txt (Datei- und Cache-Verzeichnis), trakuna-warehouse-v1.tsv, trakuna-history-v1.log und die bisherige Lager-Aktivierung. Quelldateien werden erst nach erfolgreichem Vault-Read-back und gesetztem Migrationsmarker entfernt.
- Ein Migrationsmarker verhindert, dass nach späterem Verlust des Vaults veraltete Klartextdateien als aktueller Bestand zurückgespielt werden.
- Beschädigte/ungültige Quelldaten, ein beschädigter Vault oder ein fehlender Schlüssel sperren den Bestand. Die App zeigt den Bestand ausdrücklich nicht als leer an.
- Nach erfolgreicher Migration darf nicht auf Beta 3.3.0-beta.2 oder älter zurückgestuft werden; diese Versionen kennen das Vault-Format nicht. Die Daten bleiben im Vault erhalten, sind in alten Builds aber nicht lesbar.
- Audit-Verlauf speichert keine Sendungsnummern; ältere Audit-Zeilen werden vor der Migration bereinigt.
- Der Vault-Schlüssel ist gerätegebunden; es gibt noch keinen verschlüsselten Export/Restore und kein Cloud-Backup. Bei Deinstallation oder Gerätewechsel ist der Bestand nicht automatisch übertragbar.
- Hersteller-PDFs bleiben separat im privaten App-Speicher und werden nicht in den Vault oder eine Cloud synchronisiert.

**Validierungsstatus:** Die Android-Instrumentierungstests für Migration, Keystore, beschädigte Daten, Wiederherstellung, Nonce-Rotation und Cache-Altdateien sind ergänzt. Sie wurden noch nicht auf Emulator oder Gerät ausgeführt. Beta 3.3.0-beta.6 ist daher weiterhin ein Testkandidat; bis zum erfolgreichen Build und Test nur synthetische Daten verwenden.

## Backend-Grundlage (10.12.2026)

- Eigenes Supabase-Projekt `TRAKUNA` in der EU-Region Frankfurt; Free-Organisation, Kostenvorschau 0 € monatlich.
- Migration `supabase/migrations/20261210000100_trakuna_shop_backend.sql` definiert Shops, Administrator-/Mitarbeiter-Mitgliedschaften, Geräte, Pakete, Lager, Metadaten-Audit und Einladungen.
- Alle öffentlichen Tabellen haben Row Level Security. Rollen stammen ausschließlich aus der Membership-Tabelle; Einladungen sind an eine verifizierte E-Mail gebunden und speichern nur den SHA-256-Hash des zufälligen Einmal-Tokens.
- Österreichische Post ist im Datenmodell nicht als neuer Carrier zugelassen.
- **Noch nicht umgesetzt:** Android-Supabase-Client, Anmeldeoberfläche, E-Mail-Deep-Link/Bestätigung, erste Shop-Einrichtung und Live-Synchronisierung. Die bisherige Beta bleibt bis dahin lokal.
- Keine Service-Role-/Secret-Keys in der Android-App. Die Integration darf nur den Publishable Key mit angemeldeten Benutzersitzungen und RLS verwenden.


## Zeitsparender Scanablauf (Beta 3.3.0-beta.6)

- Fortlaufender Scan ist optional und standardmäßig deaktiviert. Nach erfolgreicher lokaler Speicherung startet die Google-Code-Scanner-Oberfläche erneut; ein Mitarbeiter muss nicht jedes Mal zur Kamera-Schaltfläche zurücknavigieren.
- Auto-Add ist aktuell auf vollständig geprüfte Parserpfade begrenzt: DPD Code 128 (28-/27-stellige Struktur), GLS Code 128 (11/12-stellige ParcelNumber), GLS Austrian Primary2D (sieben Felder) und Hermes-QR mit explizitem Hermes-/Shop2Shop-Kontext ohne widersprüchlichen Carrier-Token. Generische `suggest()`-Treffer für UPS, DHL und FedEx, alleinstehende Hermes-22-stellige Labels, mehrdeutige Nummern und nicht unterstützte Symbologien bleiben im Prüfdialog.
- Mehrdeutige Nummern, manuelle Eingaben und ausdrücklich vorgewählte Partner bleiben im Prüfdialog. Duplikate, nicht auflösbare 2D-Payloads, Scan-Abbruch, Scannerfehler und Speicherfehler pausieren die Folge.
- Der Modus kann jederzeit ausgeschaltet werden; bei einem offenen Prüfdialog steht eine eigene Stoppaktion zur Verfügung.
- Der Google Code Scanner liefert weiterhin einen Code je Aufruf. Der automatische Neustart spart Bedienhandlungen, ist aber keine dauerhafte Live-Mehrfachkamera. Es werden keine neue Kamera-Berechtigung, Hintergrund-Scans oder automatischen Zwischenablageaktionen eingeführt.
- Der automatische Speicherschritt wird durch Unit-Tests der Entscheidungsregeln abgesichert. Emulator-/CI-Ergebnisse und der reale Pixel-10-Pro-Test sind getrennte Abnahmen.


## Partner-Warteschlange – monotone Zustandsübergänge (Beta 3.3.0-beta.6)

- Der verschlüsselte Vault erzwingt append-only Updates und erhält die Reihenfolge bestehender Übergaben.
- Neue Einträge beginnen ausschließlich in `READY_TO_COPY` mit Zeitstempel 0.
- Ein bestehender Eintrag darf lokal einmalig von `READY_TO_COPY` nach `WAITING_FOR_PARTNER_CONFIRMATION` wechseln. Ein wartender Eintrag darf weder entfernt, umsortiert, zurückgesetzt noch lokal umdatiert werden.
- Der Vault verweigert das Löschen oder Zurücksetzen der Warteschlange auch nach einem App-Neustart. Die Sendung bleibt zusätzlich gegen Bearbeiten und Entfernen gesperrt.
- Ein späterer Abschluss benötigt einen verifizierten Partner-Rückkanal und eine eigene, geprüfte Zustands-/Archivierungsregel; ein lokaler Klick kann die Sperre nicht aufheben.
- Unit- und Android-Instrumentierungstests prüfen Append-only, Reihenfolge, erlaubten Übergang, Neustartpersistenz sowie verweigerte Entfernung und Rücksetzung.


## Schnellarbeitsplatz und reduzierte Handgriffe (Beta 3.3.0-beta.6)

- Die Sammelliste wählt bei aktivem Filter nur sichtbare, noch nicht übergebene Sendungen aus.
- Eine Ein-Klick-Auswahl pro Paketdienst ergänzt die Auswahl, ohne andere Gruppen zu verwerfen.
- Wartende Partnerübergaben sind nicht erneut auswählbar; nach dem Einreihen wird die Auswahl geleert.
- Das Partnerportal wird beim ersten Übergabeschritt pro Anbieter und App-Sitzung geöffnet. Die nächsten Nummern werden nur kopiert. Ein manuelles erneutes Öffnen bleibt möglich.


## Original-Etikettenarchiv und Seitenzuordnung (Beta 3.3.0-beta.7)

- Jedes importierte Hersteller-Original-PDF wird separat im privaten App-Speicher gespeichert. Ein späterer Import löscht oder überschreibt keine vorherige Datei.
- Der verschlüsselte Vault speichert die Metadaten und die manuelle Seiten-zu-Sendung-Zuordnung mit SHA-256-Originalfingerabdruck und geprüfter Sendungsidentität je Seite (Schema 4). Schema 1–3 bleiben lesbar; bisherige ungeprüfte Zuordnungen erfordern einen ausdrücklichen erneuten Abgleich vor dem Druck.
- Grenzen: 20 MB je PDF, 100 Seiten je Dokument, 250 MB Archivgesamtgröße. Bei Erreichen des Limits werden neue Importe abgewiesen; es gibt keine automatische Bereinigung.
- Jede PDF-Seite muss einzeln einer Sendung zugeordnet werden. TRAKUNA leitet keine Zuordnung aus einer passenden Seiten-/Paketanzahl oder aus der Listenreihenfolge ab. Alle Sendungen einer PDF müssen demselben Paketdienst angehören.
- Zuordnungen können ausdrücklich korrigiert werden; Originaldatei und Importmetadaten bleiben unverändert. Eine Sendung darf nicht mehreren Etikettenseiten zugeordnet sein.
- Vor dem Druck prüft die App Dateiexistenz, PDF-Signatur, Lesbarkeit, archivierte Seitenzahl und vollständige Zuordnung. Das Original-PDF wird unverändert an Android Print Framework übergeben.
- Die manuelle Zuordnung ist kein Nachweis für tatsächlichen Druck, Versandbuchung oder Partnerannahme. Physischer Druckertest bleibt erforderlich.
