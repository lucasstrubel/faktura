# Änderungsprotokoll

Alle nennenswerten Änderungen an Faktura. Das Format folgt
[Keep a Changelog](https://keepachangelog.com/de/1.1.0/), die Versionierung
[Semantic Versioning](https://semver.org/lang/de/).

## [3.3.0] — unveröffentlicht

Schließt sieben Lücken aus einem Review von 3.2.0. Beim ersten Start hebt Faktura das Schema
von V6 auf V8 und sichert den Bestand vorher.

**Nach dem Upgrade prüfen:**

- Produkte mit 0 % brauchen einen Grund, bevor neue Belege mit ihnen entstehen (B-F-16).
- Kunden mit ausländischer USt-IdNr. erhalten deren Land; alle übrigen gelten als deutsch (C-F-21).

### Neu

- **Entwürfe bearbeiten:** Angebote, Auftragsbestätigungen und Lieferscheine lassen sich im
  Entwurf ändern; vereinbarte Preise bleiben erhalten (A-F-35, D-F-29).
- **Vorstufen stornieren:** Angebote, Auftragsbestätigungen und Lieferscheine lassen sich
  stornieren, solange kein gültiger Folgebeleg besteht (A-F-36, D-F-30).
- **Zahlung zurücknehmen:** Ein irrtümlich erfasster Zahlungseingang lässt sich zurücknehmen
  (A-F-28, D-F-28).
- **Kunden im Ausland:** Kunden haben ein Land. PDF und E-Rechnung nennen es und die USt-IdNr.
  des Kunden; die PLZ folgt nur im Inland dem deutschen Format (C-F-16, C-F-21, A-F-38). Berechnet
  wird weiterhin deutsche Umsatzsteuer.
- **Grund für 0 % Umsatzsteuer:** Kleinunternehmer (§ 19 UStG), steuerfreie Leistung oder
  Nullsteuersatz für Photovoltaik. Der Hinweis steht auf dem Beleg und in der E-Rechnung (B-F-16,
  A-F-37).

### Behoben

- **E-Rechnung ohne USt-IdNr.:** Der Export scheiterte, wenn der Aussteller nur eine
  Steuernummer hat (BR-CO-26, A-F-30).
- **Doppelte Rechnung:** Aus einem Lieferschein ließen sich ohne Hinweis mehrere Rechnungen
  erzeugen. Ein weiterer Folgebeleg braucht jetzt eine Bestätigung (A-F-34, D-F-26).
- **Storno offener Rechnungen:** Hat der Kunde die Rechnung schon, etwa als PDF, entsteht
  jetzt auch hier eine Stornorechnung (A-F-29, D-F-27).
- Ein Zahlungsdatum in der Zukunft wird abgelehnt (A-F-28).
- E-Rechnungen an Kunden im Ausland nannten Deutschland als Land des Käufers (A-F-38).
- Befreite Umsätze standen in der E-Rechnung als Nullsteuersatz statt als Befreiung (A-F-37).
- **Zahlenformat im Windows-Paket:** Der Installer von 3.2.0 enthält keine deutschen
  Sprachdaten, weil jpackage ab Java 25 Dienstmodule wie `jdk.localedata` nicht mehr einbindet.
  Beträge erscheinen dort als `1,234.56` statt `1.234,56`. Das Paket enthält sie jetzt wieder, und
  `tools/msi-pruefen.ps1` prüft es. Das JAR war nicht betroffen.

### Geändert

- Belegansicht: *Neue Rechnung* und *Neuer Beleg* stehen in der Kopfzeile, damit die Aktionen
  zum gewählten Beleg bei Standardbreite nicht abgeschnitten werden.
- CSV-Export: neue Spalten am Zeilenende für Land, Empfänger und Steuergrund; die
  bisherigen Spalten bleiben unverändert.
- Abdeckungsschwelle auf 87 % Anweisungen und 74 % Zweige angehoben.
- Der Abhängigkeitsscan läuft nicht mehr wöchentlich, sondern vor jedem Release und von Hand.

## Dokumentation nach 3.2.0 — 2026-12-22

Nur Dokumentation und Kommentare; die Anwendung und das Release 3.2.0 sind unverändert.

- Anforderungsabgleich auf den Abschlussstand gebracht (Q-01 bis Q-05, Q-08, Q-09), fehlende
  Einträge für A-F-33, D-F-19, D-F-21, D-F-23, IF-02, IF-03 und RC-01 bis RC-08 ergänzt.
- Pflichtenheft an das Verhalten der Anwendung angeglichen: A-F-33 (Einheiten) spezifiziert,
  Belegstatus, RC-05, RC-08, IF-03 und Reihenfolge der Löschbestätigung richtiggestellt.
- Modultestplan: Testumfang der Version 3.2.0 (195 Testmethoden, 232 Ausführungen).
- KI als Partner einheitlich dargestellt, auch für das Hochschulprojekt.
- Ablauf der Abnahme klargestellt: Unterlagen eingereicht und angenommen, danach die
  Abschlusspräsentation; die Usability-Kriterien wurden nicht geprüft.
- Grenzen ergänzt: nur ganzzahlige Mengen, kein automatischer E-Mail-Anhang.
- Bildschirmfotos neu aus 3.2.0 aufgenommen, Demodaten ausschließlich über die Anwendung erzeugt.
- Direktes Installer-Upgrade 3.0.0 → 3.2.0 mit Daten geprüft und bestanden (MSI-UPG-01).
- Lizenzhinweis: Zustimmung des Projektteams zur Veröffentlichung vermerkt.

## [3.2.0] — 2026-12-12

Abschlussversion: Mit 3.2.0 ist das Projekt abgeschlossen.

- **Java 25 (LTS) statt Java 21:** Kompilierziel, CI und die im Windows-Installer gebündelte
  Laufzeit stehen auf Java 25, JavaFX auf der LTS-Linie 25. Für Installer-Nutzer ändert sich
  nichts; **wer das plattformübergreifende JAR direkt startet, braucht ab 3.2.0 Java 25.**
- JavaFX und sqlite-jdbc laden native Bibliotheken; JAR-Manifest, Installer und Testlauf
  geben den Zugriff ausdrücklich frei, damit Java 25 beim Start nicht warnt (JEP 472).
- Build: Maven-Wrapper auf Maven 3.9.16 (Maven 3.9.9 warnte selbst unter Java 25),
  maven-surefire-plugin 3.6.1, maven-jar-plugin 3.5.1 ausdrücklich festgelegt.
- **Sicherheit:** sqlite-jdbc 3.55.0.0 (SQLite 3.55.0) behebt die SQLite-Schwachstellen vor
  3.54.0, vier davon mit CVSS 7,8, die der OWASP-Scan gemeldet hatte.
- **Netzwerk-Monitoring (Q-06):** neues Prüfskript `tools/netzwerk-pruefen.ps1` (Testfall
  NET-01). Es zeichnet einen Nutzungslauf und einen Start der Oberfläche mit JFR-Socket-Ereignissen
  und Verbindungsabfragen des Betriebssystems auf. Beide Läufe zeigten keine Netzwerkaktivität,
  die Gegenprobe schlug an.
- Dokumentation abgeschlossen: Die Skizze für Version 4.0 ist entfernt, und Zukunftsformulierungen
  sind durch die endgültigen Grenzen des Projekts ersetzt. `Betrieb-3.1.md` heißt jetzt
  `Betrieb.md` (Stand 3.2.0). Betrieb und Portfolio-Abschluss liegen zusätzlich als PDF vor.

## [3.1.0] — 2026-10-18

Endgültige Fassung der Version 3.1; enthält alle Änderungen aus 3.1.0-rc.1 (unten).

**Hinweis für Nutzer der Vorabversion:** Windows lehnt die Installation von 3.1.0 über
3.1.0-rc.1 ab, weil beide Installer die Version 3.1.0 tragen. Die Vorabversion vorher unter
„Einstellungen › Apps“ deinstallieren; die Daten im Benutzerordner (`Faktura/daten`) bleiben
dabei erhalten und werden von 3.1.0 unverändert übernommen. Von 3.0.0 aus aktualisiert der
Installer direkt.

- **Startzeit Q-04 eingehalten:** Mit dem Referenzbestand (5.000 Kunden, 5.000 Produkte,
  1.000 Belege) startet das Windows-Paket mit gebündelter Java-21-Laufzeit in 3,5–3,7 s
  statt 4,5–5,8 s (Modultestbericht Kapitel 9).
  - Der Installer enthält das geprüfte JAR im entpackten Spring-Boot-Layout statt des
    Fat-JARs; das Paket baut `tools/windows-paket-bauen.ps1` für Release und Prüfläufe.
  - Steht der Bestand auf der ausgelieferten Schemaversion, startet die Anwendung ohne
    Flyway; ausstehende, fehlgeschlagene oder neuere Migrationen laufen wie bisher über
    Flyway samt Upgradeprobe.
  - Die Übersicht wertet den Belegbestand im Hintergrund aus und zeigt bis dahin
    Platzhalterkarten.
- Jeder Start protokolliert seine Phasen (`FAKTURA_STARTPHASEN`); `tools/paket-pruefen.ps1`
  misst wahlweise das Windows-Paket (`-Starter`) und meldet den Exitcode bei Fehlern.
- **Installer-Upgrade geprüft:** Jedes Release installiert auf einem Windows-Runner die
  neueste endgültige Vorversion, legt Daten an und installiert das neue MSI darüber
  (`tools/msi-upgrade-pruefen.ps1`, MSI-UPG-01). Für 3.0.0 → 3.1.0 bestanden: eine
  Installation, Schema V4 → V6 mit Sicherung vor dem Upgrade, Daten erhalten.
- GitHub Actions auf aktuelle Hauptversionen (Node.js 24) angehoben; Dependabot hält sie
  künftig wöchentlich aktuell.

## [3.1.0-rc.1] — 2026-10-11 (Vorabversion)

- Preise mit eindeutigem deutschem Editorformat; strenge Kalenderprüfung.
- Persistente Betragssnapshots und historische Steuerrekonstruktion ohne Änderung alter Summen.
- Einheiten-Snapshots mit Presets (neu: Monat/MON, Pauschale/LS) und freien PDF-Einheiten; Produkte ohne
  Einheit ergeben Positionen mit Stück/C62 wie bisher; unbekannte historische Einheiten sperren XML.
- EN-16931-CII-Prüfung mit Mustang 2.24.0, Betragsabgleich und atomarer Veröffentlichung.
- Gemessene PDF-Spalten mit gestapeltem Ausweichlayout und getrennten Summenspalten.
- Erweiterte CSV-Ausgabe und versionierter Gesamtexport aus einer Lesetransaktion.
- Typisierte Tabellensortierung, Schutz ungespeicherter Einstellungen beim Beenden.
- Atomare geprüfte ZIP-Sicherung; Upgradeprüfung auf wiederhergestellter Sicherung.
- Gebündelte Belegabfragen, gezielte Referenzabfragen, SQLite-Leistungsmessungen.
- Prüfsummen im Maven-Bootstrap, engere SpotBugs-Ausnahmen und zusätzliche Release-Prüfungen.
- Dokumentation benennt Kontrollen und offene Nachweise; XRechnung gehört nicht zum Umfang.
- Das Fat-JAR wird durch den Mustang-Validator (Schema, Schematron, Saxon) deutlich größer.
- Sicherheitsupdates nach dem ersten vollständigen Abhängigkeitsscan: Spring Boot 4.1.1
  (Spring Framework 7.0.9, Jackson 2.21.5, Log4j 2.25.5), PDFBox 3.0.8 für alle PDFBox-Module und
  Rhino 1.7.15.1 (über den Mustang-Validator).
- Maven-Wrapper (Windows) prüft die Prüfsumme ohne `Get-FileHash`, damit der erste Download auch
  aus PowerShell 7 heraus gelingt.
- Review-Korrekturen: Rückfrage beim Beenden auch außerhalb der Einstellungen, erneut gedruckte
  Alt-PDFs ohne Hinweistext, Positionen nicht über Seitenwechsel getrennt, Aufräumfehler blockieren
  den Start nicht mehr, V6-Migration ohne Fachklassen eingefroren und im Paket geprüft,
  Exportversion aus dem Build.

**Bekannte Lücke:** Q-04 (Start in höchstens 5 Sekunden mit 5.000 Kunden/Produkten) wird
nicht zuverlässig eingehalten; gemessen 4,5–5,3 s auf dem Entwicklungsrechner und bis 6,6 s
auf langsameren CI-Runnern. Der Release-Workflow prüft die Startzeit deshalb nur noch als
Regressionswächter (8 s). Diese Version erscheint als Vorabversion; 3.1.0 bleibt gesperrt,
bis die Startzeit eingehalten wird. *In 3.1.0 behoben.*

### Portfolio-Aufbereitung (Teil von 3.1.0-rc.1)

- Usability ausdrücklich zurückgestellt; spätere Produktfunktionen vom Portfolio-Abschluss getrennt.
- Dokumentationswidersprüche zu Download, Stornierung und Nachweisen korrigiert; KI-Unterstützung ergänzt.
- Isolierte Demodaten, Drei-Minuten-Drehbuch und Prüfung eines portablen Windows-Pakets ergänzt.
- Separater manueller Windows-/MSI-Workflow ohne Veröffentlichung vorbereitet.

## [3.0.0] — 2026-09-24

Erste öffentliche Veröffentlichung mit Installer. Enthält die Überarbeitung vom Juli 2026
und den Abschluss vom September 2026.

### Hinzugefügt

- Zahlungseingang erfassen; bezahlte Rechnungen zählen nicht mehr als offen oder überfällig
- Stornorechnung für versendete Rechnungen (negative Mengen, eigene Rechnungsnummer,
  E-Rechnung als korrigierte Rechnung, Dokumentart 384)
- Steuernummer im Firmenprofil; Rechnungen verlangen Steuernummer oder USt-IdNr.
- Aussteller-Snapshot je Beleg: spätere Änderungen des Firmenprofils verändern bestehende
  Belege nicht mehr
- Umsatzsteuer je Steuersatz im PDF (§ 14 Abs. 4 Nr. 7/8 UStG)
- Leistungsdatum im Rechnungsassistenten; Rechnungen aus Lieferscheinen übernehmen das
  Lieferdatum
- Übersicht mit Kennzahlen, Seitennavigation, Master-Detail-Ansicht der Belege,
  Dunkelmodus, Tastenkürzel, nicht blockierende Erfolgsmeldungen
- Plattformübergreifendes JAR (Windows, Linux, macOS mit Apple Silicon)

### Geändert

- Rechnungsnummern werden in derselben Transaktion vergeben, in der der Beleg gespeichert
  wird — ein fehlgeschlagener Speichervorgang verbraucht keine Nummer mehr
- Umsatzsteuer wird je Steuersatz statt je Position gerundet; PDF und E-Rechnung weisen
  dieselben Beträge aus
- PDF mit eingebetteter Schrift (Liberation Sans) und Zeilenumbruch nach Breite
- Datenverzeichnis standardmäßig `<Benutzerverzeichnis>/Faktura/daten` statt relativ zum
  Startverzeichnis
- Längere Vorgänge (PDF, E-Rechnung, CSV, Datensicherung, Druck, Mail) laufen im Hintergrund
- Datensicherung über `VACUUM INTO` statt Dateikopie
- Prüfung von USt-IdNr. aller EU-Staaten, IBAN-Prüfsumme, BIC und Steuernummer;
  gespeicherte Werte in einheitlicher Schreibweise
- CSV-Export mit UTF-8-BOM (Excel) und Schutz vor Formel-Injektion
- Abdeckungsschwelle im Build auf 85 % Anweisungen / 70 % Zweige angehoben
- Dokumentation vollständig auf Deutsch und zusätzlich als PDF

### Behoben

- PDF-Export brach bei Namen wie „Łukasz“ oder „Kovács Ödön“ ab
- Enter im Suchfeld öffnete den Dialog „Neu …“; Tastenkürzel wirkten nach dem
  Ansichtswechsel in der falschen Ansicht weiter
- „1.500“ wurde als 1,50 € statt 1.500 € gespeichert; getippte Daten wie „1.11.26“ wurden
  stillschweigend verworfen
- „Alle Belege als CSV“ war ohne ausgewählten Beleg gesperrt; das Kontextmenü ignorierte
  den Belegstatus
- Eine fehlerhafte JSON-Übernahme hinterließ einen halb übernommenen Bestand
- Anschriften mit Komma in der Straße verschoben die PLZ in der E-Rechnung
- Überlappende Hintergrundvorgänge meldeten „Bereit“, obwohl noch einer lief

## 2.0.0 — 2026-07-19

Weiterentwicklung als Einzelprojekt.

### Hinzugefügt

- Spring Boot als IoC-Container, SQLite mit Flyway-Migrationen, einmalige Übernahme des
  JSON-Bestands
- Vollständig neue JavaFX-Oberfläche (FXML, AtlantaFX) mit Live-Validierung
- Firmenprofil, E-Rechnung nach EN 16931, Datensicherung als ZIP
- Windows-Installer (jpackage) und Release-Workflow
- Continuous Integration mit JaCoCo und SpotBugs, strengere Eingabevalidierung, Logging

## 1.0.0 — 2026-06-24

Stand der eingereichten und angenommenen Unterlagen im Modul Software Engineering 1
(TH Mannheim); die Abschlusspräsentation folgte im Juli 2026. Kunden- und
Produktverwaltung, Dokumentenzyklus mit PDF-Export, geführte Rechnungserstellung,
Swing-Oberfläche, JSON-Ablage; 71 von 71 Modultestfällen bestanden.

[3.2.0]: https://github.com/lucasstrubel/faktura/releases/tag/v3.2.0
[3.1.0]: https://github.com/lucasstrubel/faktura/releases/tag/v3.1.0
[3.1.0-rc.1]: https://github.com/lucasstrubel/faktura/releases/tag/v3.1.0-rc.1
[3.0.0]: https://github.com/lucasstrubel/faktura/releases/tag/v3.0.0
