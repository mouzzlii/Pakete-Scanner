# TRAKUNA 3 – Backend-Entscheidung (vorläufig)

## Warum noch kein Backend deployed ist

TRAKUNA braucht für den Paketshop einen echten gemeinsamen Server: Mitarbeiterkonten, serverseitig geschützte Rollen, synchronisierte Pakete, Partnerverbindungsstatus und eine gemeinsame Druckauftragsübersicht.

Die zwei aktiven Supabase-Free-Projekte im verbundenen Konto sind bereits für andere Projekte belegt. Sie werden nicht für TRAKUNA umgewidmet und nicht verändert.

Ein Cloudflare-D1-Prototyp wurde kurz angelegt und vor einer Bereitstellung wieder entfernt: Der kostenlose Workers-Tarif begrenzt die CPU-Zeit pro HTTP-Aufruf auf 10 ms. Eine selbst entwickelte Passwort-Hashing-Anmeldung wäre damit ohne Messung und zusätzliche Sicherheitsprüfung keine verantwortbare Grundlage. Außerdem muss die EU-Datenlokalisierung korrekt bei Datenbankerstellung und Request-Verarbeitung berücksichtigt werden.

## Bevorzugter Kandidat: Neon Free, Region Frankfurt

Nach aktueller offizieller Anbieter-Dokumentation bietet Neon:
- kostenloses Free-Kontingent mit 100 Projekten, 1 GB Datenbank je Projekt und 100 Compute-Stunden je Projekt/Monat;
- Managed Better Auth mit E-Mail/Passwort, OAuth, Magic Links und OTP;
- Neon Functions im selben Rechenzentrumsgebiet wie die Datenbank;
- Region AWS Europe Central 1 (Frankfurt, `eu-central-1`).

Offizielle Quellen:
- https://neon.com/blog/neon-free-plan-1-gb-per-project
- https://neon.com/blog/neon-backend-is-ga
- https://neon.com/blog/category/changelog

Das ist aktuell der passendste 0-€-Kandidat für eine eigenständige TRAKUNA-Instanz mit EU-Region und verwalteter Authentifizierung. Das Free-Kontingent ist kein Verfügbarkeits- oder Produktions-SLA; Nutzung, Pausierung, Backups, Limits und Auftragsverarbeitung müssen vor dem Pilotbetrieb geprüft werden.

## Geplante Neon-Struktur

- Managed Better Auth: einmalige Mitarbeiteranmeldung und persistente Sitzung.
- Eigene `shops`- und `shop_memberships`-Tabellen: ein Shop, zwei Rollen (Administrator/Mitarbeiter).
- Rollen werden serverseitig gespeichert und geprüft. Ein Client darf sich nicht selbst zum Administrator machen.
- RLS/Autorisierung trennt Paketdaten strikt nach Shop.
- Neon Functions/Data API für gemeinsame Paketdaten und Druckauftragsmetadaten.
- Realtime/kurzes Polling für mehrere Handys.
- Etikettendateien bleiben zunächst lokal auf dem Gerät, das sie heruntergeladen hat; die gemeinsame Druckwarteschlange speichert nur sichere Metadaten und den Ursprungsgerätebezug. Dadurch wird kein Etikett unkontrolliert zwischen Mitarbeitergeräten kopiert.
- Partnerzugänge und Tokens werden erst nach offizieller Freigabe und geeigneter sicherer Ablage angebunden.

## Bereitstellungsstatus

- [x] Bestehende Supabase-Projekte geprüft; keine Wiederverwendung oder Änderung.
- [x] Cloudflare D1 als EU-fähige Alternative geprüft.
- [x] Neon Free/Frankfurt/Managed Auth als bevorzugten Kandidaten identifiziert.
- [ ] Neon-Konto-Verbindung für direkte Projekt- und Funktionsverwaltung
- [ ] Eigenes TRAKUNA-Projekt in Frankfurt erstellen (nur Free, keine kostenpflichtigen Ressourcen)
- [ ] Auth, RLS und Datenmodell implementieren und testen
- [ ] Android-App an echte Backend-Sitzungen anbinden
- [ ] Mehrgeräte-Synchronisierung und Druckwarteschlange testen

**Wichtig:** Es wurde noch kein Neon-Projekt erstellt, keine Datenbank angelegt und kein Backend deployed. Die App darf deshalb noch keine gemeinsame Anmeldung oder geräteübergreifende Synchronisierung als fertig anzeigen.
