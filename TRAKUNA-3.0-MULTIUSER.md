# TRAKUNA 3.0 – Mehrbenutzer-Paketshop

## Verbindliches Betriebsmodell

- Jedes Teammitglied installiert TRAKUNA auf dem eigenen Android-Smartphone.
- Das Smartphone ist zugleich der Kamera-/QR-/Barcode-Scanner. Es gibt keinen zusätzlichen Handscanner als Voraussetzung.
- Alle angemeldeten Teammitglieder arbeiten im selben Paketshop-Arbeitsbereich und sehen denselben synchronisierten Paketbestand.
- Es gibt genau zwei Rollen: Administrator und Mitarbeiter.
- Mitarbeiter dürfen ausschließlich Paketabläufe bearbeiten und die gemeinsame Druckwarteschlange verwenden.
- Administratoren dürfen zusätzlich Shop-Einstellungen, Mitglieder, Partnerverbindungen und Druckerkonfiguration verwalten.
- Alle Geräte senden Etiketten an genau einen gemeinsamen Etikettendrucker.

## Technische Umsetzung und Sicherheitsgrenzen

### Anmeldung und Rollen
Die TRAKUNA-Anmeldung authentifiziert den Mitarbeiter. Die Rolle wird serverseitig dem Benutzer und Paketshop zugeordnet. Ein Client darf sich nicht selbst zum Administrator hochstufen. Berechtigungen müssen sowohl in der Benutzeroberfläche als auch serverseitig geprüft werden. Deaktivierte Konten erhalten keine Berechtigungen.

ShopAccess.kt enthält die plattformunabhängige Berechtigungsmatrix. Sie ist eine Domain-Regel, noch kein vollständiges Authentifizierungs- oder Backend-System.

### Gemeinsamer Paketbestand
Mehrere Telefone benötigen eine zentrale Synchronisationsstelle. Lokale Dateien oder Android SharedPreferences reichen dafür nicht aus. Paketänderungen müssen dem Paketshop zugeordnet, nachvollziehbar und konfliktarm synchronisiert werden. Offline erfasste Vorgänge bleiben zunächst lokal wartend und werden erst nach erfolgreicher Synchronisierung als gemeinsam verfügbar markiert.

### Ein gemeinsamer Drucker
Die Druckwarteschlange ist paketshopweit. Druckaufträge benötigen eine eindeutige Idempotenzkennung, damit Wiederholungen und Netzwerk-Retries keine doppelten Etiketten auslösen. Ein Auftrag wird einem Gerät zur Verarbeitung zugewiesen. Der Status SUBMITTED_TO_ANDROID_PRINT bedeutet nur, dass Android den Auftrag angenommen hat – nicht, dass das Etikett physisch korrekt gedruckt wurde.

Für mehrere Smartphones ist ein netzwerkfähiger WLAN-/LAN-Drucker die bevorzugte Zielkonfiguration. Ein ausschließlich per Bluetooth gekoppelter Drucker ist als gemeinsamer Mehrgeräte-Drucker problematisch, weil die gleichzeitige Verbindung und Warteschlange geräteabhängig ist.

### Partnerverbindungen
Ein Mitarbeiter meldet sich einmal bei TRAKUNA an. Partnerverbindungen werden zentral für den Paketshop verwaltet, soweit der jeweilige Paketdienst eine autorisierte gemeinsame Geschäftskundenintegration ermöglicht. Zugangsdaten und Refresh-Tokens gehören in einen abgesicherten Server-Speicher, niemals in App-Quellcode oder Mitarbeitergeräte. OAuth/SSO/API-Verbindungen werden nur bei dokumentierter Unterstützung und bestätigter Freischaltung aktiviert. Wo das nicht möglich ist, muss der Partnerprozess ausdrücklich als manuell/extern gekennzeichnet bleiben.

Jede Partnerfunktion wird pro Paketdienst separat als nicht eingerichtet, Freigabe ausständig, Zugang erforderlich, Test verbunden, produktiv verbunden oder vorübergehend nicht verfügbar geführt. Ein allgemeines „alle Partner eingeloggt“ darf erst angezeigt werden, wenn jede Verbindung tatsächlich geprüft wurde.

## Paketdienst-Abdeckung
Zieladapter: Österreichische Post, DPD, GLS, Hermes, UPS, DHL, FedEx sowie ein generischer Adapter für weitere in Österreich aktive Dienste. Das Vorhandensein einer Provider-ID bedeutet keine vorhandene API-Freigabe. Hermes bleibt für den österreichischen Pilotshop eine hohe Priorität.

## Implementierungsstand dieser Ausbaustufe
- Domain-Rollen und Berechtigungsregeln ergänzt.
- Shop-/Partnerverbindungsmodelle ergänzt.
- Gemeinsames Druckauftragsmodell mit Idempotenzkennung und Gerätezuweisung ergänzt.
- Unit-Tests für diese Domain-Regeln ergänzt.
- Noch nicht implementiert: echte TRAKUNA-Konten, sichere Anmeldung, serverseitige Autorisierung, geräteübergreifende Synchronisierung, gemeinsames Backend, zentrale Druckwarteschlange als laufender Dienst und produktive Partner-SSO/API-Anbindungen.
- Keine Änderung an main; diese Arbeit bleibt auf einem separaten Entwicklungszweig.
