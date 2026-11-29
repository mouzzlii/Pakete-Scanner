undefined

## TRAKUNA 3.1.2 – nachgewiesene App-Übergabe

- Für DPD ist die offizielle Partner-App Doorman mit dem Android-Paketnamen `at.itpro.doorman` in der offiziellen Google-Play-Auflistung identifiziert.
- TRAKUNA 3.1.2 versucht bei DPD zuerst, genau diese installierte Partner-App zu öffnen. Die Sendungsnummern werden lediglich in die Zwischenablage kopiert; eine automatische Übergabe an Doorman ist nicht dokumentiert und wird nicht behauptet.
- Ist Doorman nicht installiert oder nicht startbar, fällt TRAKUNA auf das offizielle DPD-Geschäftskundenportal zurück und zeigt diesen Fallback ausdrücklich an.
- Für die Android-Paketsichtbarkeit ist ausschließlich das konkrete DPD-Paket im Manifest deklariert.
- GLS-PaketShop-App ist laut Implementiererreferenz eine interne Android-Anwendung und nicht öffentlich im Play Store verfügbar. Ihr Paketname ist nicht öffentlich verifiziert; TRAKUNA erfindet daher keinen.
- Hermes- und Postpartner-App-Paketnamen sind ebenfalls nicht verifiziert. Die Verbraucher-Apps werden nicht als Partnerprogramme gestartet.
- Unit-Test ergänzt: DPD-Paketname wird exakt geprüft; GLS, Hermes und Post haben bewusst keinen unbestätigten App-Launch-Target.
- Versionsstand: `3.1.2`, `versionCode 33`. Diese Änderung ist auf dem Branch `integration/trakuna-3.1.2`; kein Merge in `main` oder bestehende PRs.
