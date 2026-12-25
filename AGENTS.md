# AGENTS.md

Arbeitsregeln für alle, die in diesem Repository arbeiten — Menschen und Coding-Agenten.
Claude Code liest sie über `CLAUDE.md`, das diese Datei einbindet. Änderungen an den Regeln
gehören hierher, nicht in `CLAUDE.md`.

## Projekt

**Faktura** — Desktop-Fakturierungsanwendung (Einzelplatz) von Lucas Strubel; gestartet im Modul Software Engineering 1 an der TH Mannheim (12 Studierende, vier Gruppen à drei, je eine Komponente A–D), danach als Einzelprojekt zu Produktqualität weiterentwickelt; veröffentlicht ist 3.3.0 (Projektverlauf: `dokumentation/projekt/Projektuebersicht.md`). Öffentlich auf GitHub (`lucasstrubel/faktura`). Java 25 (LTS), JavaFX-GUI (FXML + AtlantaFX), Spring Boot, SQLite, Maven-Build. Alle Bezeichner, Kommentare und Spezifikationen sind auf **Deutsch** — neue Klassen, Methoden und Texte ebenfalls auf Deutsch benennen. Auch README, CHANGELOG und die gesamte Dokumentation sind deutsch. Javadoc-Kommentare referenzieren Anforderungs-IDs aus dem Pflichtenheft (z. B. `F-12`, `GR-02`, `C-F-06`); dieses Muster beibehalten. IDs gelten je Komponente A–D; komponentenübergreifende Verweise tragen den Präfix (`A-F-12`, `C-F-06`).

## Build & Run

```bash
./mvnw compile                                        # Kompilieren
./mvnw test                                           # Alle Tests (JUnit 5)
./mvnw test -Dtest=KundenVerwaltungTest               # Einzelne Testklasse
./mvnw test -Dtest=KundenVerwaltungTest#testMethode   # Einzelne Testmethode
./mvnw verify                                         # Tests + JaCoCo + SpotBugs (wie CI)
./mvnw package                                        # Fat-JAR (spring-boot-maven-plugin repackage)
java -jar target/faktura-3.3.0.jar                    # Anwendung starten
```

Unter Windows ohne Git Bash `mvnw.cmd` statt `./mvnw` (in PowerShell `.\mvnw.cmd`, Systemeigenschaften in Anführungszeichen: `"-Dtest=KundenVerwaltungTest"`). `verify` ist das CI-Gate und bricht ab bei SpotBugs-Befunden (Ausnahmen in `spotbugs-exclude.xml`) oder unterschrittener JaCoCo-Schwelle (Bundle: 87 % Instruktionen, 74 % Zweige). Die Schwelle liegt bewusst knapp unter dem Ist-Stand — wer die Abdeckung hebt, zieht sie im `pom.xml` nach. FX-gebundene Klassen (`gui/*Ansicht*`, `*Dialog*`, `Bausteine`, `FxMeldung`, `HintergrundAufgaben`, `Tastenkuerzel`, `FxAnwendung` …) sind ausgenommen; Dialogführung und Logik gehören deshalb in GUI-freie `*Controller`-Klassen, die ohne JavaFX-Laufzeit testbar sind und mitgezählt werden.

Release: Ein Tag `v*` löst `.github/workflows/release.yml` aus. Vorher laufen `pruefungen.yml` (`verify`, JAR-Smoke-Test auf Windows/Linux/macOS inkl. XML-Prüfung im gepackten JAR, Leistungsmessung, GUI-Regressionen) und `sicherheit.yml` (OWASP Dependency-Check, bricht ab CVSS 7; braucht das Repository-Secret `NVD_API_KEY`; ohne Zeitplan, läuft also nur vor Releases und von Hand). Danach Windows-Runner, Abgleich Tag ↔ pom-Version, `tools/windows-paket-bauen.ps1` (jpackage; das Fat-JAR wird für den Start ins Spring-Boot-Layout entpackt, Q-04) → MSI mit `installer/faktura.ico` (RC-Versionen ohne Suffix), Installationsprobe über `tools/msi-pruefen.ps1`, GitHub-Release mit MSI + geprüftem Fat-JAR (`-rc.`-Tags als Vorabversion). `portfolio.yml` ist ein manueller Windows-Prüflauf ohne Veröffentlichung. Das Fat-JAR enthält die JavaFX-Natives für win, linux und mac-aarch64 (ausdrückliche Klassifikatoren im `pom.xml`). Die Version im `pom.xml`, im `java -jar`-Pfad oben, im README und im CHANGELOG mitziehen.

### Tests

Modultests instanziieren die Services direkt mit `Json*Repository` bzw. `Einfacher*NummernGenerator` in einem `@TempDir` — ohne Spring-Kontext (Firmenprofil über einen `FirmenprofilService`-Stub, Testdaten in `TestBelege`, inkl. `TestBelege.FIRMA`). Kontexttests (`FakturaApplicationTest`, `NummernkreisIntegritaetTest`, `FirmenprofilServiceTest`, `DatensicherungTest`) übergeben das Datenverzeichnis als Startargument `--faktura.daten-verzeichnis=…` und müssen vor Belegen ein Firmenprofil speichern. Testfälle tragen eine ID im `@DisplayName` (z. B. `"DZ-03: … (A-F-28)"`); neue Tests folgen diesem Muster und werden im Modultestplan (Kapitel 3) nachgetragen. Default-Methoden an Service-Schnittstellen laufen am Transaktions-Proxy vorbei — transaktionale Überladungen in der Implementierung überschreiben (siehe `StandardDokumentService.erstelleRechnung`). Schemaänderungen nur als neue Flyway-Migration `V<n>__beschreibung.sql`, nie bestehende Migrationen ändern; dabei `Schemastand.AUSGELIEFERTE_VERSION` erhöhen (bei aktuellem Schema startet die Anwendung ohne Flyway, SST-01 prüft den Gleichstand). Datenmigrationen, die Rechenlogik brauchen, dürfen Java-Migrationen unter `src/main/java/db/migration/` sein (z. B. `V6__historische_betragsstaende`) — dann ohne Importe aus den Fachpaketen, damit spätere Codeänderungen eine bereits ausgelieferte Migration nicht verändern. GUI-Regressionen (`-Dfaktura.gui.tests=true`) und Produktions-Leistungstests (`-Dfaktura.performance=true`) laufen nur auf ausdrücklichen Schalter.

## Architektur

Vier fachliche Komponenten unter `src/main/java/de/lucasstrubel/faktura/`, plus ein Querschnittspaket:

| Paket | Komponente | Verantwortung |
|-------|------------|---------------|
| `dokumente` | A | Dokumentenzyklus Angebot → Auftragsbestätigung → Lieferschein → Rechnung, Belegnummern, PDF-Export (PDFBox), E-Rechnung EN 16931 (`ERechnungExport`, Mustang) |
| `produkte` | B | Produktverwaltung (CRUD, Nummernvergabe, Löschsperre) |
| `kunden` | C | Kundenverwaltung (CRUD, Nummernvergabe, Löschsperre) |
| `gui` | D | JavaFX-Oberfläche (FXML-Ansichten unter `src/main/resources/fxml/`, Ansicht-Controller, modale Dialoge, RechnungsWizard, Seitennavigation, Übersicht) |
| `gemeinsam` | — | Querschnitt: EreignisBus, JdbcNummernkreis, JsonPersistenz, Csv, Validierung, Datensicherung, Exceptions |
| `firma` | — | Firmenprofil des Ausstellers (Einstellungen-Tab; Briefkopf, Zahlungshinweis, E-Rechnung) |

Das Wiring erfolgt über den Spring-IoC-Container: `FakturaApplication` (@SpringBootApplication) startet die JavaFX-Laufzeit `FxAnwendung` (Application; `init()` fährt den Container hoch, `start()` lädt die Oberfläche). FXML-Ansichten lädt der `FxmlLader` mit Spring-Controller-Factory (`createBean` — Ansicht-Controller sind KEINE registrierten Beans, bekommen aber Konstruktor-Injektion). `PersistenzKonfiguration` definiert Repositories/Generatoren als Beans, `FakturaEigenschaften` (@ConfigurationProperties `faktura`) das Datenverzeichnis. Services tragen `@Service` (bei mehreren Konstruktoren: `@Autowired` am vollständigen), Querschnittsklassen `@Component`.

### Wichtige Muster

- **Ereignisse** (Observer, synchron, FX-Thread): Services publizieren nach jeder schreibenden Operation `DatenGeaendertEreignis(DatenBereich.…)` über den `ApplicationEventPublisher`; der `EreignisBus` benachrichtigt die abonnierten Ansichten. Die Brücke ist `@TransactionalEventListener(AFTER_COMMIT, fallbackExecution = true)` — nach einem Rollback darf die Oberfläche keinen Datensatz zeigen, den es nicht gibt. Kein manueller Refresh zwischen Modulen.
- **Repository-Interfaces** (`KundenRepository`, `ProduktRepository`, `DokumentRepository`) mit `Jdbc*Repository`-Implementierungen (SQLite, primär) und `Json*Repository` (Import/Backup; schreibt atomar über `JsonPersistenz.schreibeAtomar()`).
- **NummernGeneratoren**: Im Datenbankbetrieb `Jdbc*NummernGenerator` über `JdbcNummernkreis` (Tabelle `nummernkreis`, Flyway V3) — die Vergabe läuft in **derselben Transaktion** wie das Speichern (`@Transactional` auf den Service-Methoden), damit ein Fehlschlag keine Nummer verbraucht (GR-01). Der Startwert wird beim ersten Zugriff träge aus dem Bestand abgeleitet. Die `Einfacher*NummernGenerator` (Speicherzähler) bleiben für Modultests und den JSON-Betrieb. Belegnummern haben das Format `<PRÄFIX>-<JAHR>-NNNNNN` (AN/AB/LS/R), je Typ und Jahr fortlaufend; das Format liegt allein in `Belegnummernformat`.
- **E-Rechnung-Prüfung**: `ERechnungsPruefung` validiert jedes XML vor dem (atomaren) Schreiben offline mit dem Mustang-Validator und gleicht Beträge mit dem Beleg ab. Ihr statischer Initialisierer setzt **JVM-weit** `javax.xml.accessExternal*` auf leer und registriert `KlassenpfadSchemaFactory` als XSD-`SchemaFactory`, die nur Mustangs gebündelte Schemas lädt — wer weitere XSD-Validierung einbaut, muss das berücksichtigen.
- **Hintergrundausführung**: Alles, was dauern kann (PDF, E-Rechnung, CSV, Datensicherung, Druck, Mail), läuft über `HintergrundAufgaben.starte(...)` — nie direkt im FX-Ereignis-Handler. Fehler laufen über `FxMeldung.zuMeldung(...)`, die einzige Stelle mit der Ausnahme-Zuordnung.
- **Oberflächen-Bausteine**: Statusabzeichen, Leerzustände und Spaltenformate kommen aus `Bausteine`; Erfolgsmeldungen über `Benachrichtigung` (nicht blockierend), Fehler und Rückfragen bleiben modale Dialoge. Farben ausschließlich über AtlantaFX-Variablen (`-color-…`), damit heller und dunkler Modus ohne Zusatzregeln tragen.
- **ReferenzPrüfung** (Löschsperre GR-04): `DokumentReferenzPruefung` (Komponente A) implementiert `KundenReferenzPruefung` und `ProduktReferenzPruefung`; Kunden/Produkte, die in Belegen referenziert sind, dürfen nicht gelöscht werden (`LoeschAbgelehntException`).

### Fachliche Invarianten

- Belege werden **nie gelöscht**, nur storniert — Rechnungsnummern müssen lückenlos bleiben (GR-01, F-12). Eine vergebene Nummer wird nie überschrieben (Prüfung in den Services).
- Rechnungen, die der Kunde hat, werden über eine **Stornorechnung** ausgeglichen (neue Rechnung mit negierten Mengen, `stornoZu`, A-F-29): versendete immer, offene nach Rückfrage (`storniere(nr, beimKunden)`). Der **Zahlungseingang** ist ein Datum (`bezahltAm`), kein Status, und lässt sich zurücknehmen (A-F-28).
- Aus einem Beleg entsteht nur **ein gültiger Folgebeleg**; ein weiterer braucht eine Bestätigung (A-F-34). Angebote, Auftragsbestätigungen und Lieferscheine sind im Entwurf änderbar (`DokumentService.aendere`, A-F-35) und bis zur Stornierung stornierbar (`zieheZurueck`, A-F-36), beides nur ohne gültigen Folgebeleg. Rechnungen werden nie geändert.
- 0 % Umsatzsteuer braucht einen **`Nullsteuergrund`** am Produkt (B-F-16); Grund und Hinweis liegen als Snapshot an der Position (A-F-37). Positionen vor 3.3 haben keinen (`null` heißt unbekannt).
- Umsatzsteuer wird **je Steuersatz** einmal gerundet (`Dokument.steueraufschluesselung`, A-F-25) — PDF und E-Rechnung müssen dieselben Beträge zeigen. Summen und Steueraufschlüsselung liegen als **`Betragssnapshot`** am Beleg (Tabelle `dokumentsteuer`, Spalte `berechnungsart`) und werden beim Laden übernommen, nie neu berechnet. `Berechnungsart`: `JE_STEUERSATZ` (aktuelle Regel), `ALTE_POSITIONSRUNDUNG` (nachweisbar alte Regel) oder `UNGEKLAERT` (Summen fehlen oder passen zu keiner Regel; `null` heißt unbekannt, nicht 0). E-Rechnungen entstehen nur für `JE_STEUERSATZ` und Positionen mit Einheitencode; der PDF-Export bleibt immer möglich.
- Positionen speichern die Einheit samt UN/ECE-Code als Snapshot (`Einheiten`, A-F-33); Produkte ohne Einheit werden als „Stück“/`C62` übernommen, freie Einheiten ohne Code taugen nur fürs PDF.
- Ohne gespeichertes Firmenprofil entstehen keine Belege; Rechnungen brauchen Steuernummer oder USt-IdNr. (`FirmenprofilService.fuerBeleg`, A-F-26). Belege speichern den Aussteller als Snapshot (A-F-27).
- Belege im Status `VERSENDET` oder `STORNIERT` sind unveränderlich; `Dokument.pruefeAenderbar()` wirft sonst `IllegalStateException` (GR-02, F-24). Statusfolge: `ENTWURF → OFFEN → VERSENDET / STORNIERT`; `OFFEN` tragen nur Rechnungen, die übrigen Belege wechseln beim Versand direkt von `ENTWURF` zu `VERSENDET` und beim Storno auch von `ENTWURF` zu `STORNIERT`.
- Belege speichern Kundenname/-anschrift und Positionspreise als **Snapshot** zum Erstellzeitpunkt; spätere Stammdatenänderungen dürfen bestehende Belege nicht verändern (C-F-06). Straße, PLZ, Ort, Land und USt-IdNr. stehen zusätzlich einzeln im `Empfaenger` (A-F-38); vor 3.3 ist er `null`. Die Steuer rechnet immer mit deutschen Sätzen, auch für Kunden im Ausland.
- Geldbeträge sind `BigDecimal` mit Scale 2, Rundung `HALF_UP`.
- Fachliche Validierungsfehler werfen `ValidierungsException` (Feldname + Meldung mit Anforderungs-ID).

### Persistenz

SQLite-Datenbank `faktura.db` im Datenverzeichnis (Standard `<user.home>/Faktura/daten`; `FakturaApplication.main` setzt es vor dem ersten Logger als System-Property, damit auch die Logdatei folgt) über Spring JDBC (`Jdbc*Repository`); das Schema verwaltet Flyway (`src/main/resources/db/migration`, Migration läuft programmatisch im `dataSource`-Bean — Boot-4-Auto-Config greift hier nicht). Die Verbindung läuft mit WAL-Journalmodus, `busy_timeout` und aktiver Fremdschlüsselprüfung; die Datensicherung zieht den Abzug über `VACUUM INTO` (eine Dateikopie wäre bei offenen Verbindungen inkonsistent). Belege liegen als Single-Table-Vererbung mit Diskriminatorspalte `typ`; Beträge als TEXT (BigDecimal-verlustfrei). Beim Laden versendeter/stornierter Belege wird der Status **zuletzt** gesetzt (GR-02-Prüfung). Die `Json*Repository`-Klassen bleiben für die einmalige Übernahme (`JsonDatenUebernahme`: nur bei leerer DB, alles oder nichts in einer Transaktion, danach Umbenennung in `*.uebernommen`) und als Backup-Format erhalten; `Dokument` nutzt dafür Jackson-Polymorphie (`@JsonTypeInfo` mit Property `typ`). Die Nummernkreise leiten ihren Startwert erst beim ersten Zugriff aus dem Bestand ab, also nach der Übernahme.

## Dokumentation

Unter `dokumentation/`: `anforderungen/` (Lastenheft, konsolidiertes Pflichtenheft mit Teilen A–D, Anforderungsabgleich), `tests/` (Modultestplan, -bericht), `projekt/` (Projektübersicht mit Projektverlauf, Fallstudie, Betrieb und Upgrade, Portfolio-Abschluss, Marp-Präsentation), `diagramme/` (PlantUML-Quellen, gerendert via `java -jar tools/plantuml.jar -Playout=smetana -charset UTF-8`, kein Graphviz nötig; das Jar ist nicht versioniert), `bilder/` (Screenshots aus fiktiven Demodaten), `pdf/` (versionierte PDF-Fassungen).

Die PDFs baut `tools/dokumentation-bauen.ps1` (pandoc + MiKTeX-XeLaTeX, Präsentation über `npx @marp-team/marp-cli`). Seitenlayout, Kopf-/Fußzeile und Schriften liegen zentral in `tools/pandoc/` (`standard.yaml`, `kopf.tex`, `kopfzeile.lua`); die Markdown-Dateien tragen im Front Matter nur Titel, Untertitel, Autor, Datum, Version und `lang` — kein LaTeX und kein `\newpage`, damit GitHub sie sauber darstellt. Neue Seiten beginnen automatisch vor jeder Überschrift der Ebene 1. Nach Doku-Änderungen PDFs neu bauen und mit einchecken.

## Codestil

Vier Leerzeichen einrücken; öffnende Java-Klammern stehen auf derselben Zeile. Klassen
`PascalCase`, Methoden und Felder `camelCase`, Konstanten `UPPER_SNAKE_CASE`. Importe statt
voll qualifizierter Klassennamen im Code; eine Anweisung je Zeile. Dateien als UTF-8 mit den
Zeilenenden aus `.gitattributes` (LF, Windows-Skripte CRLF). Kein automatischer Formatter —
bestehenden Stil übernehmen. Neue SpotBugs-Befunde beheben statt ausschließen; Ausnahmen in
`spotbugs-exclude.xml` bleiben eng (Klasse, Methode, ein Muster) und begründet.

## Commits und Pull Requests

Commit-Nachrichten kurz und deutsch, bei Bedarf mit Präfix (`Build:`, `Oberflaeche:`,
`Dokumentation:`); Änderungen thematisch bündeln. Jede Änderung läuft über einen Zweig und
einen Pull Request auf GitHub; gemergt wird erst bei grüner CI (`build`, `dependency-review`).
Pull Requests beschreiben Verhaltensänderungen, Anforderungs-IDs und Prüfergebnisse; bei
Oberflächenänderungen Screenshots aus Demodaten. Vor dem Pull Request `verify` ausführen.
Geänderte Dokumentationsquellen: zugehörige PDFs mit `tools/dokumentation-bauen.ps1` neu bauen
und nur die tatsächlich geänderten PDFs einchecken. Datenbanken, Logs und echte Kundendaten
nie einchecken; Entwicklungsdaten über `--faktura.daten-verzeichnis=<pfad>` isolieren.

## Arbeit mit Claude Code

Claude Code arbeitet im Auftrag von Lucas Strubel im Haupt-Checkout an diesem Repository und
hält sich an dieses Dokument. Von Oktober bis Dezember 2026 war Codex (OpenAI) als zweiter
Agent beteiligt; seit dem 12.12.2026 arbeitet Claude Code wieder allein.

- **Nie direkt auf `main`.** Jede Änderung: Zweig → Pull Request → grüne CI → Merge.
  Pushes, Merges, Tags und Releases, Secrets und Repository-Einstellungen nur mit
  ausdrücklicher Freigabe von Lucas. Gepusht wird ausschließlich zu dem Remote,
  dessen URL auf `github.com/lucasstrubel/faktura` zeigt; der Name (`origin` oder `github`)
  hängt vom Klon ab und wird vorher mit `git remote -v` geprüft. Weitere lokale Remote-Regeln
  stehen in nicht versionierten Dateien und gelten genauso.
- **Review vor dem Pull Request.** Jede Änderung wird vor dem Pull Request als Ganzes gegen
  `main` geprüft (in Claude Code mit `/code-review`), nicht nur Datei für Datei beim
  Schreiben. Befunde werden vor dem Umsetzen am Code nachgeprüft; verworfene Befunde stehen
  mit Begründung im Pull Request. Gemergt wird erst nach Durchsicht durch Lucas.
- **Ergebnisbericht.** Der Bericht an Lucas nennt geänderte Dateien, das Ergebnis von
  `verify` und offene Punkte. Was nicht ausgeführt werden konnte (z. B. GUI-Tests ohne
  Bildschirm, MSI-Prüfungen, die nur auf einem CI-Runner laufen), wird als offen gemeldet,
  nie als bestanden.
- **Qualitätsgrenze.** `verify` grün vor dem Pull Request, neue Tests mit ID im
  `@DisplayName` und im Modultestplan, Doku und PDFs nachgezogen.
- **Unklare Aufträge** nicht mit Annahmen füllen: offene Fragen im Ergebnisbericht stellen
  statt sie stillschweigend zu entscheiden.
