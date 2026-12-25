---
title: "Anforderungsabgleich und Traceability-Matrix"
subtitle: "Faktura — Desktop-Fakturierungsanwendung"
author: "Lucas Strubel"
date: "25.12.2026"
version: "2.6"
lang: de-DE
---

# Dokumentenhistorie

| Version | Datum      | Grund der Änderung  |
|----|------|------------------------------|
| 1.0     | 06/2026    | Nachweis der Lastenheft-Anforderungen zur Abnahme der Version 1.0 |
| 2.0     | 24.09.2026 | Neuer Abgleich gegen den Stand 3.0: Codebelege auf SQLite-Persistenz, transaktionalen Nummernkreis und JavaFX-Oberfläche umgestellt; Kapitel 5 mit den Anforderungen der Weiterentwicklung (Pflichtenheft v2.1–v2.4) |
| 2.1 | 10.10.2026 | Review-Remediation 3.1.0-rc.1; historische Nachweise und offene Freigabeschranken getrennt |
| 2.2 | 18.10.2026 | Q-04 mit gebündelter Laufzeit nachgewiesen |
| 2.3 | 18.10.2026 | Installer-Upgrade mit Daten (MSI-UPG-01) |
| 2.4 | 12.12.2026 | Abschluss 3.2.0: Q-06 durch Netzwerk-Monitoring nachgewiesen (NET-01) |
| 2.5 | 22.12.2026 | Status auf den Abschlussstand 3.2.0 gebracht (Release-Lauf vom 12.12.2026); Einträge für A-F-33, D-F-19, D-F-21, D-F-23, IF-02, IF-03 und RC-01 bis RC-08 ergänzt; Ablauf der Abnahme klargestellt |
| 2.6 | 25.12.2026 | Version 3.3.0: Einträge für A-F-34 bis A-F-38, B-F-16, C-F-21 und D-F-26 bis D-F-30; A-F-28 bis A-F-30 und C-F-16 erweitert. Installer-Upgrade und Scan für 3.3.0 bestanden |

# Zweck

Dieses Dokument ordnet den Anforderungen des Lastenhefts und der Weiterentwicklung
die Implementierung und vorhandene Nachweise zu. Fehlende Nachweise sind ausdrücklich
gekennzeichnet; die Tabelle ist keine pauschale Produktfreigabe. Es dient als Traceability-Matrix *Anforderung ↔ Codebeleg ↔
Testfall* gemäß Abnahmebedingung Kap. 7.2 des Lastenhefts.

Testfälle werden als *Testklasse ID* angegeben; die IDs entsprechen dem `@DisplayName`
der Testmethode und sind im Modultestplan (Kapitel 2 für Version 1.0, Kapitel 3 für die
Ergänzungen) beschrieben. Status: **erfüllt** — durch Code und automatisierten Test
belegt; **bestanden** und **nachgewiesen** — durch Messung oder Prüflauf belegt (Modultestbericht);
**umgesetzt** — im Code vorhanden, aber ohne eigenen Testfall; **nicht durchgeführt** — der
geforderte Nachweis fehlt.

# Fachliche Anforderungen (BA)

| Anf. | Inhalt | Codebeleg | Testfall | Status |
|---|------|--------|---------|----|
| BA-01 | Kunde anlegen (Pflicht-/Optionalfelder, eindeutige Nr.) | `KundenVerwaltungsService.legeAn`, `JdbcKundennummernGenerator` | `KundenVerwaltungTest` TC-01, TC-18 | erfüllt |
| BA-02 | Kundendaten ändern | `KundenVerwaltungsService.aendere` | `KundenVerwaltungTest` TC-07, TC-19 | erfüllt |
| BA-03 | Kunden löschen (mit Löschsperre) | `KundenVerwaltungsService.loescheKunde` | `KundenVerwaltungTest` TC-09, TC-10 | erfüllt |
| BA-04 | Kunden suchen/auflisten (Name + Nr.) | `JdbcKundenRepository.suche`, `alleSortiertNachName` | `KundenVerwaltungTest` TC-12, TC-13 | erfüllt |
| BA-05 | Produkt anlegen (Preis, Steuersatz, eindeutige Nr.) | `ProduktVerwaltungsService.legeAn`, `JdbcProduktnummernGenerator` | `ProduktVerwaltungTest` TC-01, TC-15 | erfüllt |
| BA-06 | Produktdaten ändern (Snapshot in Belegen) | `ProduktVerwaltungsService.aendere` | `ProduktVerwaltungTest` TC-06, TC-16; `DokumentzyklusTest` TC-11 | erfüllt |
| BA-07 | Produkte löschen (mit Löschsperre) | `ProduktVerwaltungsService.loescheProdukt` | `ProduktVerwaltungTest` TC-08, TC-09 | erfüllt |
| BA-08 | Produkte suchen/auflisten (Bezeichnung + Nr.) | `JdbcProduktRepository.suche`, `alleSortiertNachBezeichnung` | `ProduktVerwaltungTest` TC-11, TC-12 | erfüllt |
| BA-09 | Angebot erstellen + PDF | `StandardDokumentService.erstelleAngebot`, `PdfBoxPdfExporter` | `DokumentzyklusTest` TC-10, DZ-06; `PdfBoxPdfExporterTest` TC-15 | erfüllt |
| BA-10 | Auftragsbestätigung erstellen + PDF | `StandardDokumentService.erzeugeFolgebeleg` | `DokumentzyklusTest` TC-10 | erfüllt |
| BA-11 | Lieferschein erstellen + PDF | `StandardDokumentService.erstelleLieferschein`, `erzeugeFolgebeleg` | `DokumentzyklusTest` DZ-05 | erfüllt |
| BA-12 | Rechnung erstellen (Nr., § 14 UStG, Summen, Ziel) | `StandardDokumentService.erstelleRechnung`, `PdfBoxPdfExporter` | `DokumentzyklusTest` TC-13; `PdfBoxPdfExporterTest` PDF-03 | erfüllt |
| BA-13 | Geführte Rechnungserstellung (Wizard) | `RechnungsWizardController`, `RechnungsWizardModel`, `RechnungsWizardDialog` | `OberflaechenControllerTest` TC-01 bis TC-09, ZE-02 | erfüllt |
| BA-14 | Rechnung stornieren (Datum und Benutzer) | `StandardDokumentService.storniere`, `Rechnung.storniere` | `DokumentzyklusTest` TC-09, DZ-01, DZ-02; `OberflaechenControllerTest` TC-10, TC-11 | erfüllt |

# Geschäftsregeln (GR)

| Anf. | Inhalt | Codebeleg | Testfall | Status |
|---|------|--------|---------|----|
| GR-01 | Lückenlose Rechnungsnummern | `JdbcNummernkreis` (Vergabe in derselben Transaktion wie das Speichern), `StandardDokumentService.vergebeNummer` | `NummernkreisIntegritaetTest` NK-01 bis NK-03; `DokumentzyklusTest` TC-04, TC-05, DZ-08, DZ-09 | erfüllt |
| GR-02 | Unveränderlichkeit versendeter Dokumente | `Dokument.pruefeAenderbar`, gespeicherte Summen beim Laden | `DokumentzyklusTest` TC-08, DZ-03; `JdbcDokumentRepositoryTest` JDB-02, JDB-07 | erfüllt |
| GR-03 | Steuerberechnung (Snapshot) | `Dokumentposition`, `Dokument.berechneSummen`, `Dokument.steueraufschluesselung` | `DokumentzyklusTest` TC-01 bis TC-03, TC-11, DZ-10 | erfüllt |
| GR-04 | Referenzielle Integrität Kunden | `KundenVerwaltungsService.loescheKunde`, `DokumentReferenzPruefung` | `KundenVerwaltungTest` TC-10 | erfüllt |
| GR-05 | Dokumentenzyklus-Konsistenz (Rückreferenz) | `StandardDokumentService.erzeugeFolgebeleg` | `DokumentzyklusTest` TC-10, DZ-05 | erfüllt |
| GR-06 | Standard-Zahlungsziel 14 Tage | `StandardDokumentService.STANDARD_ZAHLUNGSZIEL_TAGE` | `DokumentzyklusTest` TC-06, TC-07 | erfüllt |

# Qualitätsanforderungen (Q)

| Anf. | Inhalt | Codebeleg / Nachweis | Testfall | Status |
|---|------|--------|---------|----|
| Q-01 | 5.000 Kunden, 5.000 Produkte, 1.000 Belege mit je 5 Positionen | SQLite mit Spring-Services | `ProduktionsPerformanceTest` PERF-01 (lokal und im Release-Lauf 3.2.0) | bestanden |
| Q-02 | Suche/Auflistung ≤ 1 s | SQLite-Produktionspfad | `ProduktionsPerformanceTest` PERF-01 (lokal und im Release-Lauf 3.2.0) | bestanden |
| Q-03 | PDF ≤ 2 s, 50 Positionen | `PdfBoxPdfExporter` | `ProduktionsPerformanceTest` PERF-01 (lokal und im Release-Lauf 3.2.0) | bestanden |
| Q-04 | Gepackter Start ≤ 5 s | Fenster plus erster FX-Ereigniszyklus; Paket im entpackten Spring-Boot-Layout, Start ohne Flyway bei aktuellem Schema (`Schemastand`), Übersicht im Hintergrund | `tools/paket-pruefen.ps1 -Starter`, drei frische Starts mit gebündelter Laufzeit; `SchemastandTest` SST-01–05, `StartphasenTest` SP-01–02. Ergebnis 3.1.0: 3,7 / 3,7 / 3,5 s; 3.2.0: Median 2,8 s (Modultestbericht 9.5 und 10.3) | erfüllt |
| Q-05 | Ersterstellung Rechnung < 10 min (≥ 5 Personen) | Wizard `RechnungsWizardController` | Usability-Test | nicht durchgeführt |
| Q-06 | 100 % lokale Datenhaltung | SQLite-Datenbank im Benutzerverzeichnis; Mailversand nur über den lokalen Standard-Client (IF-03) | `FakturaApplicationTest` KTX-02, KTX-06; Code-Inspektion; Netzwerk-Monitoring NET-01 | nachgewiesen |
| Q-07 | Unveränderlichkeit versendeter Rechnungen | `Dokument.pruefeAenderbar`, Stornorechnung statt Änderung | `DokumentzyklusTest` TC-08, DZ-01 | erfüllt |
| Q-08 | Vollständiger ZIP-Export ≤ 30 s | `GesamtExport`, eine Lesetransaktion | `ProduktionsPerformanceTest` PERF-01 (lokal und im Release-Lauf 3.2.0); REM-06 | bestanden |
| Q-09 | Pflichtfeldhinweis (≥ 80 % Korrektur) | `ValidierungsException`, `FxMeldung`, Wizard-Validierung | `OberflaechenControllerTest` TC-03 bis TC-05; `ValidierungTest` VAL-01; Usability-Test | erfüllt (Code), nicht durchgeführt (Usability) |

# Akzeptanzkriterien (AC)

| Anf. | bezogen auf | Testfall | Status |
|---|----|------------|---|
| AC-01 | BA-01, BA-04 | `KundenVerwaltungTest` TC-01, TC-12 | erfüllt |
| AC-02 | BA-02, BA-03, GR-04 | `KundenVerwaltungTest` TC-07, TC-10 | erfüllt |
| AC-03 | BA-05, BA-06, GR-02 | `ProduktVerwaltungTest` TC-06; `DokumentzyklusTest` TC-11 | erfüllt |
| AC-04 | BA-07, BA-08 | `ProduktVerwaltungTest` TC-08, TC-09, TC-11, TC-12; `ProduktionsPerformanceTest` PERF-01 | erfüllt |
| AC-05 | BA-09, Q-03 | `DokumentzyklusTest` TC-10; `ProduktionsPerformanceTest` PERF-01 | erfüllt |
| AC-06 | BA-10 | `DokumentzyklusTest` TC-10 | erfüllt |
| AC-07 | BA-11 | `DokumentzyklusTest` DZ-05 | erfüllt |
| AC-08 | BA-12, GR-01, GR-06 | `DokumentzyklusTest` TC-04, TC-06, TC-13; `NummernkreisIntegritaetTest` NK-01 | erfüllt |
| AC-09 | BA-13 | `OberflaechenControllerTest` TC-02, TC-07, TC-08 | erfüllt |
| AC-10 | BA-14 | `DokumentzyklusTest` TC-09, DZ-01; `OberflaechenControllerTest` TC-10, TC-11 | erfüllt |
| AC-11 | Q-09 | `OberflaechenControllerTest` TC-03 bis TC-05; Usability-Test | erfüllt (Code), nicht durchgeführt (Usability) |

# Schnittstellen (IF)

| Anf. | Inhalt | Codebeleg | Testfall | Status |
|---|------|--------|---------|----|
| IF-01 | Lokales Dateisystem | `Jdbc*Repository`, `PdfBoxPdfExporter`, `ERechnungExport` | `FakturaApplicationTest` KTX-02; `PdfBoxPdfExporterTest` TC-15 | erfüllt |
| IF-02 | Druck (optional) | `BelegAusgabe.drucke` | — | umgesetzt |
| IF-03 | E-Mail-Client (optional) | `BelegAusgabe.sendePerMail`: öffnet das Mailprogramm mit Betreff und Dateipfad; `mailto:` erlaubt keinen automatischen Anhang | — | teilweise umgesetzt |
| IF-04 | Datenexport (CSV) | `KundenCsvExport`, `ProduktCsvExport`, `DokumentCsvExport`, `GesamtExport` | `DokumentCsvExportTest` TC-18; `KundenVerwaltungTest` TC-14; `ProduktVerwaltungTest` TC-14; `RemediationTest` REM-06 | erfüllt |

# Anforderungen der Weiterentwicklung (Pflichtenheft ab v2.1)

Diese Anforderungen gehen über das Lastenheft hinaus. Die Präfixe bezeichnen den Teil des
Pflichtenhefts (A–D).

| Anf. | Inhalt | Codebeleg | Testfall | Status |
|---|------|--------|---------|----|
| A-F-25 | Umsatzsteuer je Steuersatz; PDF und E-Rechnung identisch | `Dokument.steueraufschluesselung`, `Steuerzeile`, `PdfBoxPdfExporter` | `DokumentzyklusTest` DZ-10; `ERechnungExportTest` ERE-03; `PdfBoxPdfExporterTest` PDF-03 | erfüllt |
| A-F-26 | Pflichtprofil, Steuernummer oder USt-IdNr. für Rechnungen | `FirmenprofilService.fuerBeleg`, `Firmenprofil.hatSteuerkennung` | `FirmenprofilServiceTest` FP-01, FP-07; `DokumentzyklusTest` DZ-08; `ERechnungExportTest` ERE-08; `PdfBoxPdfExporterTest` PDF-05 | erfüllt |
| A-F-27 | Aussteller-Snapshot je Beleg | `Dokument.setzeAussteller`, `JdbcDokumentRepository` (Flyway V4) | `DokumentzyklusTest` DZ-07; `ERechnungExportTest` ERE-07; `JdbcDokumentRepositoryTest` JDB-06 | erfüllt |
| A-F-28 | Zahlungseingang erfassen und zurücknehmen | `Rechnung.markiereBezahlt`, `StandardDokumentService.markiereBezahlt`, `nimmZahlungZurueck`, `KennzahlenDienst` | `DokumentzyklusTest` DZ-03, DZ-04, DZ-14, DZ-15; `KennzahlenDienstTest` KZ-06; `OberflaechenControllerTest` ZE-01, ZE-03 | erfüllt |
| A-F-29 | Stornorechnung für Rechnungen, die der Kunde hat | `StandardDokumentService.storniere`, `Rechnung.getStornoZu` | `DokumentzyklusTest` DZ-01, DZ-02, DZ-13; `ERechnungExportTest` ERE-04; `PdfBoxPdfExporterTest` PDF-04 | erfüllt |
| A-F-30 | E-Rechnung nach EN 16931 | `ERechnungExport` (Mustang) | `ERechnungExportTest` ERE-01 bis ERE-08, ERE-12 | erfüllt |
| A-F-31 | Leistungsdatum, Übernahme aus dem Lieferschein | `StandardDokumentService.erstelleRechnung`, `erzeugeFolgebeleg` | `DokumentzyklusTest` DZ-05, DZ-06 | erfüllt |
| A-F-32 | Datumsplausibilität | `StandardDokumentService`, `RechnungsWizardController.pruefeDaten` | `DokumentzyklusTest` DZ-06; `OberflaechenControllerTest` ZE-02 | erfüllt |
| A-F-33 | Einheiten-Snapshot je Position | `Einheiten`, `StandardDokumentService.bauePositionen` | `RemediationTest` REM-05, REM-09, REM-10; `ERechnungExportTest` ERE-10 | erfüllt |
| A-F-34 | Weiterer Folgebeleg nur nach Bestätigung | `StandardDokumentService.erzeugeFolgebeleg`, `gueltigeFolgebelege` | `DokumentzyklusTest` DZ-11, DZ-12, DZ-23; `JdbcDokumentRepositoryTest` JDB-08 | erfüllt |
| A-F-35 | Entwürfe ändern | `StandardDokumentService.aendere`, `Dokumentposition.mitMenge` | `DokumentzyklusTest` DZ-18 bis DZ-21; `BelegErfassungTest` BE-02, BE-03 | erfüllt |
| A-F-36 | Vorstufen stornieren | `StandardDokumentService.zieheZurueck`, `Dokument.storniere` | `DokumentzyklusTest` DZ-22, DZ-23; `JdbcDokumentRepositoryTest` JDB-09; `PdfBoxPdfExporterTest` PDF-07 | erfüllt |
| A-F-37 | Grund für 0 % Umsatzsteuer auf Beleg und E-Rechnung | `StandardDokumentService.pruefeNullsteuergruende`, `PdfBoxPdfExporter`, `ERechnungExport` (Flyway V8) | `DokumentzyklusTest` DZ-24 bis DZ-28; `ERechnungExportTest` ERE-13, ERE-14; `PdfBoxPdfExporterTest` PDF-08; `JdbcDokumentRepositoryTest` JDB-10 | erfüllt |
| A-F-38 | Empfänger-Snapshot mit Land und USt-IdNr. | `Empfaenger`, `Dokument.setzeKunde`, `ERechnungExport`, `PdfBoxPdfExporter` (Flyway V7) | `EmpfaengerTest` EMP-01 bis EMP-04, EMP-07; `DokumentzyklusTest` DZ-16, DZ-17 | erfüllt |
| B-F-03 | Preis mit höchstens zwei Nachkommastellen (ab v2.4) | `ProduktVerwaltungsService.validiere`, `TabellenFormat.parseBetrag` | `ProduktVerwaltungTest` TC-15; `TabellenFormatTest` TF-01, TF-02 | erfüllt |
| B-F-16 | Grund für 0 % am Produkt | `Nullsteuergrund`, `ProduktVerwaltungsService.pruefeNullsteuergrund` | `ProduktVerwaltungTest` TC-17, TC-18 | erfüllt |
| C-F-16 bis C-F-18 | PLZ, USt-IdNr. (EU), Telefon | `Validierung` | `ValidierungTest` VAL-02 bis VAL-11, VAL-16; `KundenVerwaltungTest` TC-15 bis TC-17, TC-21; `EmpfaengerTest` EMP-06 | erfüllt |
| C-F-19 | Einheitliche Schreibweise gespeicherter Werte | `Validierung.bereinige`, `normalisiere…`, `Firmenprofil.bereinigt` | `ValidierungTest` VAL-15; `KundenVerwaltungTest` TC-18; `FirmenprofilServiceTest` FP-08 | erfüllt |
| C-F-20 | IBAN-Prüfsumme, BIC, Steuernummer | `Validierung.pruefeIban`, `pruefeBic`, `pruefeSteuernummer` | `ValidierungTest` VAL-12 bis VAL-14; `FirmenprofilServiceTest` FP-05 | erfüllt |
| C-F-21 | Land des Kunden | `Laender`, `Validierung.pruefeLand`, Flyway V7 | `ValidierungTest` VAL-17; `KundenVerwaltungTest` TC-21; `EmpfaengerTest` EMP-05; `OberflaechenControllerTest` TC-16 | erfüllt |
| D-F-06, D-F-14, D-F-24 | Anzeigestatus „Bezahlt“, Storno-/Zahlungsaktionen je Status | `DokumentListenController.aktionenFuer`, `Bausteine.anzeigestatus` | `OberflaechenControllerTest` TC-10, TC-12, ZE-01; `DokumentListenControllerTest` DL-01 bis DL-06 | erfüllt |
| D-F-18 | Übersicht mit Kennzahlen | `KennzahlenDienst` | `KennzahlenDienstTest` KZ-01 bis KZ-06 | erfüllt |
| D-F-19 | Einzelheiten des gewählten Belegs | `DokumentAnsichtController.zeigeEinzelheiten` | — | umgesetzt |
| D-F-20 | Hintergrundausführung | `HintergrundAufgaben` | Durchlauf der Oberfläche (Modultestbericht 5.4) | erfüllt |
| D-F-21 | Helles/dunkles Erscheinungsbild, Fensterzustand | `Erscheinungsbild` | — | umgesetzt |
| D-F-23 | Hinweis bei leerer Liste | `Bausteine.leerzustand` | — | umgesetzt |
| D-F-22, D-F-25 | Ansichtsbezogene Tastenkürzel, tolerante Datums- und Betragseingabe | `Tastenkuerzel`, `Dialoge.datum`, `TabellenFormat.parseBetrag` | `TabellenFormatTest` TF-01, TF-02; Durchlauf der Oberfläche | erfüllt |
| D-F-26, D-F-27 | Rückfragen vor weiterem Folgebeleg und Storno offener Rechnungen | `DokumentListenController`, `FxMeldung.frageAlternative` | `DokumentListenControllerTest` DL-07, DL-08; Durchlauf der Oberfläche | erfüllt |
| D-F-28 | Zahlung zurücknehmen | `DokumentListenController`, `BelegAktionen` | `DokumentListenControllerTest` DL-09; `OberflaechenControllerTest` ZE-03 | erfüllt |
| D-F-29, D-F-30 | Entwurf bearbeiten, Vorstufe stornieren | `BelegErfassung`, `BelegDialog`, `BelegAktionen` | `BelegErfassungTest` BE-01 bis BE-04; `DokumentListenControllerTest` DL-10 | erfüllt |

# Nicht erbrachte Nachweise

Folgende Punkte sind nicht durch Code oder automatisierte Tests abdeckbar und wurden nicht geprüft:

- **Q-05 / AC-11 – Usability-Tests** mit mindestens fünf Testpersonen
  (Ersterstellung einer Rechnung < 10 min; Pflichtfeldkorrektur ≥ 80 %).

Die Unterlagen der Version 1.0 wurden im Modul Software Engineering 1 eingereicht und
angenommen; die Abschlusspräsentation (M-07) folgte im Juli 2026 als letzter Teil des Projekts.
Die Usability-Kriterien waren dabei nicht geprüft (Lastenheft 7.2). Diese historische Abnahme ersetzt keine aktuellen
RC-Nachweise. Leistungs-, Plattform-, Installations- und Sicherheitsnachweise stehen im
Testbericht (Kapitel 8 bis 11). Q-06 ist durch das spezifizierte Netzwerk-Monitoring
nachgewiesen (NET-01, Testbericht Kapitel 11). Die Usability-Studie wurde nicht
durchgeführt; Q-05 und der empirische Anteil von Q-09 bleiben unbewiesen. Der
[Portfolio-Abschluss](../projekt/Portfolio-Abschluss.md) trennt Vorführung, Nachweise und
Grenzen des Projekts.


# Ergänzung 3.1.0-rc.1 (10.10.2026)

Maßgeblicher RC-Umfang: EN 16931 CII mit eingebetteter Schema-/Schematron-Prüfung;
XRechnung ist nicht implementiert. Lückenlose Nummernvergabe ist Projektinvariante GR-01,
keine pauschale Aussage über gesetzliche Anforderungen oder Compliance.
Historische Beträge und unbekannte Einheiten werden erhalten; nicht reproduzierbares XML
wird gesperrt. Details zu Snapshots, Migration, Einheiten, CSV und Rücksicherung stehen in
[Betrieb und Upgrade](../projekt/Betrieb.md). Die v1.0-Abnahme bleibt ein historischer Nachweis.
Ergebnisse, Plattformprüfungen und die nicht durchgeführte Usability-Studie sind im
[Modultestbericht](../tests/Modultestbericht.md) ausgewiesen. Frühere JSON-Zeitmessungen
belegen weder SQLite-Performance noch die Startzeit des gepackten Programms.

## Review-Nachverfolgung 3.1

| Befund (Anforderung) | Implementierung | Nachweis |
|---|---|---|
| Preis-/Datumsverlust (RC-01) | TabellenFormat, Datumseingabe | REM-01/02, GUI-REM-01 |
| Historische Beträge (RC-02) | Betragssnapshot, V5/V6, Repository | REM-03/04/07/08 |
| Einheiten (RC-03, A-F-33) | Einheiten, Dokumentposition, Produktformular | REM-05/09, ERE-10 |
| PDF-Breiten (RC-05) | Gemessene Spalten, Stapel-/Summenlayout | PDF-REM-01 und visuelle Prüfung |
| Normvalidierung (RC-04) | ERechnungsPruefung, Mustang 2.24.0 | ERE-01 bis ERE-14, ERE-PAKET-01 |
| CSV-Vollständigkeit (RC-06) | DokumentCsvExport, GesamtExport | REM-06 |
| Sortierung/Einstellungen (RC-07) | Bausteine, SchliessSchutz | GUI-REM-02/03 |
| Sicherung/Upgrade (RC-06) | AtomareDatei, Datensicherung, UpgradeSicherung; Installer-Upgrade im Release | REM-04/06/08, MSI-UPG-01 (3.0.0 → 3.1.0, 3.1.0 → 3.2.0, 3.0.0 → 3.2.0 und 3.2.0 → 3.3.0 mit Daten bestanden) |
| Datenzugriff/Leistung (RC-08) | Bulk-Abfragen, gezieltes COUNT/EXISTS | REM-05, PERF-01, Paketstart |
| Liefersicherheit (RC-08) | Wrapper-SHA512, Scans, Release-Abhängigkeiten | Release-Lauf 3.2.0 (Modultestbericht 11.3) und Testlauf 3.3.0 (12.4) bestanden |

Der aktuelle Testbericht ist maßgeblich für den Nachweisstatus. Ein implementierter
Prüfschritt gilt erst nach erfolgreicher Ausführung als bestanden. Die Plattform-, MSI- und
Sicherheitsprüfungen für 3.2.0 und 3.3.0 sind bestanden (Modultestbericht 11.3 und 12.4). Der
Start des installierten Pakets von 3.3.0 mit Referenzbestand (Q-04) ist noch zu messen.
