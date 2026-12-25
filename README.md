# Faktura

[![CI](https://github.com/lucasstrubel/faktura/actions/workflows/ci.yml/badge.svg)](https://github.com/lucasstrubel/faktura/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/lucasstrubel/faktura?label=Release)](https://github.com/lucasstrubel/faktura/releases/latest)
[![Java 25](https://img.shields.io/badge/Java-25-007396?logo=openjdk&logoColor=white)](https://adoptium.net/temurin/releases/?version=25)
[![Lizenz: MIT](https://img.shields.io/badge/Lizenz-MIT-green.svg)](LICENSE)
[![KI als Partner](https://img.shields.io/badge/KI--Partner-Claude%20%2B%20Codex-D97757)](dokumentation/projekt/Fallstudie.md)

**Schlanke Desktop-Fakturierung für Freiberufler und Kleinstunternehmen — vollständig lokal,
ohne Cloud, ohne Abo.**

Faktura verwaltet Kunden und Produkte und bildet den vollständigen kaufmännischen
Dokumentenzyklus ab — Angebot → Auftragsbestätigung → Lieferschein → Rechnung —
einschließlich PDF-Ausgabe, E-Rechnung nach EN 16931, lückenloser Rechnungsnummern und
unveränderlicher versendeter Belege. Diese technischen Kontrollen sind keine pauschale
Bestätigung rechtlicher Compliance.

> **Herkunft:** Faktura ist im Rahmen des Moduls **Software Engineering 1** an der
> **TH Mannheim** gestartet (Sommersemester 2026). 12 Studierende in vier Gruppen zu je
> drei Personen haben den vollständigen V-Modell-Prozess durchlaufen — Lastenheft,
> Pflichtenheft, Entwurf, Modultest, Abnahme und Abschlusspräsentation —, jede Gruppe mit
> einer der vier Komponenten. Ich habe dabei das Repository verwaltet und die
> Projektdokumente verfasst, mit KI als Partner. Nach dem Modul habe ich Faktura allein zu
> einer auslieferbaren Anwendung weiterentwickelt; veröffentlicht ist Version 3.2.0.

📄 **[Fallstudie lesen](dokumentation/projekt/Fallstudie.md)** ([PDF](dokumentation/pdf/Fallstudie.pdf))
— das Compliance-Problem hinter der Fachlichkeit, die fünf Entscheidungen, die es tragen,
warum jeder Umbauschritt nötig war und was ich unterwegs gelernt habe.

## Funktionen

- **Kunden- und Produktverwaltung** — Anlegen, Ändern, Suchen, Löschen mit vergebenen
  Nummern (`K-000017`, `P-000042`) und Löschsperre: Stammdaten, die in Belegen verwendet
  werden, lassen sich nicht löschen
- **Dokumentenzyklus** — jeder Beleg lässt sich aus seinem Vorgänger ableiten; Preise,
  Kunde und Aussteller werden als unveränderlicher Snapshot gespeichert, spätere
  Stammdatenänderungen verändern keine bestehenden Belege. Ab 3.3.0 sind Angebote,
  Auftragsbestätigungen und Lieferscheine im Entwurf änderbar und lassen sich stornieren; ein
  zweiter Folgebeleg braucht eine Bestätigung
- **Geführte Rechnungserstellung** — Assistent in fünf Schritten (Kunde → Positionen →
  Daten → Prüfen → Speichern)
- **Nachvollziehbare Belege** — lückenlose Rechnungsnummern als Projektinvariante je Jahr (`R-2026-000124`),
  transaktional abgesichert; Belege werden nie gelöscht; Rechnungen, die der Kunde hat, werden
  über eine **Stornorechnung** korrigiert; Pflichtangaben nach § 14 UStG einschließlich
  Steuernummer und **Umsatzsteuer je Steuersatz**; Geldbeträge durchgängig `BigDecimal`
- **0 % Umsatzsteuer mit Grund (ab 3.3.0)** — Kleinunternehmerregelung (§ 19 UStG), steuerfreie
  Leistung oder Nullsteuersatz für Photovoltaik; der Hinweis steht auf Beleg und E-Rechnung
- **Zahlungseingang** — bezahlte Rechnungen verschwinden aus offenem Betrag und
  Überfälligkeit; die Übersicht zeigt Offenes, Überfälliges und den Jahresumsatz. Ein
  irrtümlich erfasster Eingang lässt sich ab 3.3.0 zurücknehmen
- **Ausgabe** — PDF (Apache PDFBox, eingebettete Schrift), **E-Rechnung nach EN 16931**
  (CII-XML über Mustang mit Schema- und Schematron-Prüfung; keine XRechnung),
  CSV-Export (UTF-8, Excel-tauglich), Druck und E-Mail über das Betriebssystem
- **Nur lokal** — SQLite-Datenbank im Benutzerverzeichnis, Schema über Flyway, Sicherung
  per Knopfdruck als ZIP; XML-Prüfung mit eingebetteten Prüfartefakten ohne Netzabruf

## Bildschirmfotos

Die Übersicht beantwortet die drei Fragen, für die man die Anwendung öffnet: Was ist offen,
was ist überfällig, was wurde in diesem Jahr berechnet?

![Übersicht](dokumentation/bilder/uebersicht-hell.png)

Belege als Master-Detail, dunkles Erscheinungsbild. Die Aktionen richten sich nach dem
Status: Dieses Angebot ist ein Entwurf und lässt sich bearbeiten, weiterführen, versenden oder
stornieren; nur *Bezahlt* bleibt Rechnungen vorbehalten:

![Belege, dunkles Erscheinungsbild](dokumentation/bilder/belege-dunkel.png)

Rechnung als PDF, mit Steuernummer im Briefkopf und Umsatzsteuer je Steuersatz:

![Rechnung als PDF](dokumentation/bilder/rechnung-pdf.png)

*Alle gezeigten Daten sind erfundene Demodaten.*

## Stand: 3.2.0 veröffentlicht, 3.3.0 in Arbeit

**[3.2.0](https://github.com/lucasstrubel/faktura/releases/tag/v3.2.0) ist die aktuelle
Veröffentlichung.** Der Quellcode steht auf 3.3.0 und schließt fachliche Lücken aus einem
Review, etwa das Bearbeiten von Entwürfen, Kunden im Ausland und den Grund für 0 %
Umsatzsteuer ([Änderungsprotokoll](CHANGELOG.md)). Die folgenden Nachweise gelten für 3.2.0.
Auch mit großem Datenbestand (5.000 Kunden, 5.000 Produkte, 1.000 Belege) startet das
Windows-Paket in rund 3 Sekunden und hält damit die Vorgabe von 5 Sekunden ein (Q-04). Ein
Netzwerk-Monitoring zeigte in einem vollständigen Nutzungslauf keine Netzwerkaktivität
(Q-06). Nachweise stehen im [Testbericht](dokumentation/tests/Modultestbericht.md), Kapitel
9 bis 11; die Windows-Demo und ihre Vorbereitung im
[Portfolio-Abschluss](dokumentation/projekt/Portfolio-Abschluss.md). Eine Usability-Studie
mit Testpersonen wurde nicht durchgeführt.

## Download und Start

**Download:** unter [Releases](https://github.com/lucasstrubel/faktura/releases).
[3.2.0](https://github.com/lucasstrubel/faktura/releases/tag/v3.2.0) enthält einen
Windows-Installer (MSI mit gebündelter Java-Laufzeit) und ein plattformübergreifendes JAR,
das Java 25 voraussetzt. Dasselbe JAR wurde in CI unter Windows, Linux x64 (Ubuntu) und
macOS arm64 gestartet und geprüft; die Portfolio-Demo ist auf Windows ausgerichtet. Der
Installer aktualisiert 3.1.0 und 3.0.0 direkt (siehe [Betrieb und Upgrade](dokumentation/projekt/Betrieb.md)).

**Selbst bauen mit JDK 25:** `./mvnw.cmd verify` unter Windows ausführen. Das gebaute JAR
starten:

```bash
java -jar target/faktura-3.3.0.jar
```

Die Daten liegen unter `<Benutzerverzeichnis>/Faktura/daten`. Ein anderes Verzeichnis
lässt sich beim Start angeben:

```bash
java -jar faktura-3.2.0.jar --faktura.daten-verzeichnis=/pfad/zu/daten
```

Vor der ersten Rechnung unter **Einstellungen** das Firmenprofil hinterlegen — Name,
Anschrift und Steuernummer oder USt-IdNr. stehen auf jedem Beleg.

## Aus dem Quellcode bauen

Voraussetzung ist nur ein **JDK 25 oder neuer** (etwa
[Temurin 25](https://adoptium.net/temurin/releases/?version=25)). Maven lädt der
enthaltene Maven-Wrapper selbst, JavaFX kommt als gewöhnliche Maven-Abhängigkeit.

```bash
git clone https://github.com/lucasstrubel/faktura.git
cd faktura

./mvnw test        # alle Tests (JUnit 5)
./mvnw verify      # Tests + Abdeckungsschwelle + SpotBugs (wie die CI)
./mvnw package     # ausführbares JAR unter target/

java -jar target/faktura-3.3.0.jar
```

Unter Windows ohne Git Bash `mvnw.cmd` statt `./mvnw` verwenden. Der Release-Workflow
verlangt erfolgreiche Plattform-, MSI-, Leistungs- und Sicherheitsprüfungen; veröffentlicht
wird erst durch einen Versions-Tag.

[Upgrade, historische XML-Einschränkungen, CSV-Format und Wiederherstellung](dokumentation/projekt/Betrieb.md).

## Technik

Java 25 · Spring Boot · JavaFX + AtlantaFX + Ikonli · SQLite + Spring JDBC + Flyway ·
Apache PDFBox · Mustang (EN 16931) · Jackson · SLF4J/Logback · Maven · JUnit 5 ·
JaCoCo (Build bricht unter der Abdeckungsschwelle ab) · SpotBugs · GitHub Actions ·
jpackage

## Architektur

Vier fachliche Komponenten — entsprechend den vier Gruppen des ursprünglichen
Projektteams — und zwei Querschnittspakete, verdrahtet über den Spring-IoC-Container:

| Paket | Komponente | Verantwortung |
|-------|------------|---------------|
| `dokumente` | A | Dokumentenzyklus, Belegnummern, Zahlungseingang, Stornorechnung, PDF, E-Rechnung |
| `produkte`  | B | Produktverwaltung (CRUD, Nummernvergabe, Löschsperre) |
| `kunden`    | C | Kundenverwaltung (CRUD, Nummernvergabe, Löschsperre) |
| `gui`       | D | JavaFX-Oberfläche (FXML-Ansichten, Spring-injizierte Controller, Rechnungsassistent) |
| `gemeinsam` | — | Ereignisbus, Validierung, Nummernkreis, CSV, Datensicherung, Ausnahmen |
| `firma`     | — | Firmenprofil des Ausstellers (Briefkopf, Steuerkennung, Bankverbindung) |

Tragende Muster: Repository-Schnittstellen mit SQLite-Implementierung (JSON bleibt für die
einmalige Übernahme und als Sicherungsformat); Nummernvergabe in derselben Transaktion wie
das Speichern; Ereignisse an die Oberfläche erst nach dem Commit; Löschsperre über
Referenzprüfungs-Schnittstellen zwischen den Komponenten; Dialogführung in GUI-freien,
testbaren Controller-Klassen.

Quellcode: [`src/main/java/de/lucasstrubel/faktura/`](src/main/java/de/lucasstrubel/faktura/) ·
Tests: [`src/test/java/de/lucasstrubel/faktura/`](src/test/java/de/lucasstrubel/faktura/)

## Qualität

- **Versionen 3.1.0 und 3.2.0:** Regressionen für historische Beträge, Einheiten, Preise,
  Daten, XML, CSV und Sicherungen; Startzeit-, Installer-Upgrade- und Netzwerk-Nachweise.
  Ergebnisse im [Testbericht](dokumentation/tests/Modultestbericht.md); v1.0 bleibt
  historisch dokumentiert.
- **Abdeckungsschwelle im Build:** 87 % Anweisungen, 74 % Zweige im nicht-grafischen Code
- **SpotBugs:** Build-Schranke mit begründeten, klassen-/methodenspezifischen Ausnahmen
- **Performance:** separater SQLite-Messlauf mit 5.000 Kunden, 5.000 Produkten und
  1.000 Belegen; drei frische Starts des Windows-Pakets mit gebündelter Laufzeit (≤ 5 s),
  Suche/Listen (≤ 1 s), 50-Positionen-PDF (≤ 2 s), Gesamt-ZIP (≤ 30 s).
- **Installer:** jedes Release installiert, startet und entfernt das MSI auf einem
  Windows-Runner und prüft das Upgrade von der letzten endgültigen Version mit Daten.
- **Nachvollziehbarkeit:** der
  [Anforderungsabgleich](dokumentation/anforderungen/Anforderungsabgleich.md) bildet die
  Anforderungen auf Code und Nachweis ab und benennt, wo ein Nachweis fehlt

## Dokumentation

Die vollständige Software-Engineering-Dokumentation liegt unter
[`dokumentation/`](dokumentation/) — als Markdown und als PDF:

| Dokument | Inhalt | PDF |
|----------|--------|-----|
| [Lastenheft](dokumentation/anforderungen/Lastenheft.md) | Anforderungen aus Sicht des Auftraggebers (Version 1.0) | [PDF](dokumentation/pdf/Lastenheft.pdf) |
| [Pflichtenheft](dokumentation/anforderungen/Pflichtenheft.md) | Systemanforderungen, Teile A–D, mit Ergänzungen bis 3.3.0 | [PDF](dokumentation/pdf/Pflichtenheft.pdf) |
| [Anforderungsabgleich](dokumentation/anforderungen/Anforderungsabgleich.md) | Traceability-Matrix Anforderung ↔ Code ↔ Test | [PDF](dokumentation/pdf/Anforderungsabgleich.pdf) |
| [Modultestplan](dokumentation/tests/Modultestplan.md) | Testfälle der Version 1.0 und aller Ergänzungen | [PDF](dokumentation/pdf/Modultestplan.pdf) |
| [Modultestbericht](dokumentation/tests/Modultestbericht.md) | Tests und Nachweise von der Abnahme 1.0 bis zum Stand 3.3.0 | [PDF](dokumentation/pdf/Modultestbericht.pdf) |
| [Projektübersicht](dokumentation/projekt/Projektuebersicht.md) | Ziele, Projektverlauf, Abschluss und Grenzen | [PDF](dokumentation/pdf/Projektuebersicht.pdf) |
| [Fallstudie](dokumentation/projekt/Fallstudie.md) | Entscheidungen und Erkenntnisse der Weiterentwicklung | [PDF](dokumentation/pdf/Fallstudie.pdf) |
| [Betrieb und Upgrade](dokumentation/projekt/Betrieb.md) | Installation, Upgrade, historische Belege, Export, Sicherung und Wiederherstellung | [PDF](dokumentation/pdf/Betrieb.pdf) |
| [Portfolio-Abschluss](dokumentation/projekt/Portfolio-Abschluss.md) | Nachweise und Grenzen, reproduzierbare Windows-Demo, Drehbuch | [PDF](dokumentation/pdf/Portfolio-Abschluss.pdf) |
| [Abschlusspräsentation](dokumentation/projekt/Praesentation.md) | Foliensatz vom Abschluss des Moduls SE1 (Stand 1.0) mit Folien zu 3.1.0 und 3.2.0 | [PDF](dokumentation/pdf/Praesentation.pdf) |

Die UML-Diagramme (PlantUML-Quellen und PNG) liegen unter
[`dokumentation/diagramme/`](dokumentation/diagramme/). Die PDFs erzeugt
`tools/dokumentation-bauen.ps1` mit pandoc und XeLaTeX (Präsentation mit Marp).

## Projektverlauf

Umgesetzt nach der Abnahme der Version 1.0:

- **Qualitäts-Baseline** — Validierung, Logging, CI mit Abdeckung und statischer Analyse
- **Spring Boot** — IoC-Container statt manueller Verdrahtung, Ereignisse für die Oberfläche
- **SQLite** — Spring JDBC und Flyway hinter den bestehenden Repository-Schnittstellen
- **JavaFX** — vollständiger Neubau der Oberfläche mit Seitennavigation, Übersicht, Dunkelmodus
- **E-Rechnung** — EN 16931 (ZUGFeRD-CII), Firmenprofil, Datensicherung
- **Fachliche Schutzregeln** — transaktionale Nummernvergabe, Stornorechnung, Zahlungseingang,
  Steuer je Steuersatz, Aussteller-Snapshot
- **Auslieferung** — Windows-Installer und plattformübergreifendes JAR; jedes Release prüft
  Plattformen, Installer, Upgrade mit Daten, Leistung und Sicherheit
- **3.2.0** — Java 25, Netzwerk-Monitoring für die lokale Datenhaltung
- **3.3.0 (in Arbeit)** — Entwürfe bearbeiten und stornieren, Zahlung zurücknehmen, Kunden im
  Ausland, Grund für 0 % Umsatzsteuer, Schutz vor doppelten Rechnungen

Grenzen (nicht umgesetzt):

- Usability-Test mit fünf Personen (Q-05/Q-09 nicht empirisch nachgewiesen)
- Steuerfreie Auslandsumsätze: Innergemeinschaftliche Lieferungen, Reverse Charge und
  Ausfuhren fehlen; auch Kunden im Ausland wird deutsche Umsatzsteuer berechnet
- Kleinunternehmerregelung als Firmeneinstellung: Der Grund für 0 % wird je Produkt gewählt
- Mahnwesen
- Mengen mit Nachkommastellen: Positionen nehmen nur ganze Zahlen an, 1,5 Stunden lassen sich
  nicht als solche abrechnen
- Automatischer PDF-Anhang beim E-Mail-Versand (IF-03): Das Mailprogramm öffnet sich mit
  Betreff und Dateipfad, das PDF hängt man selbst an
- Installationspakete für Linux und macOS (dort läuft das plattformübergreifende JAR)

## KI als Partner

KI war bei Faktura von Anfang an ein Partner, auch schon im Hochschulprojekt. Für Version 1.0
lieferte sie Entwürfe für Lastenheft, Pflichtenheft, Modultestplan und Traceability-Matrix
sowie Code-Gerüste, CSV-Export, Testgerüste und PlantUML-Quellen; die
[Abschlusspräsentation](dokumentation/projekt/Praesentation.md) hat dafür eine eigene Folie.

Ab Version 2.0 habe ich mit [Claude Code](https://claude.com/claude-code) gearbeitet, für das
Review zu 3.1.0 zusätzlich mit **OpenAI Codex**. Beide haben die mechanische Masse übernommen:
paketweite Umbauten, Repository- und Service-Gerüste, Tests, die systematische Fehlersuche.
Die Entscheidungen lagen bei mir: welche Regeln Invarianten sind, dass die Nummernvergabe in
die Transaktion gehört, was aus Version 1.0 bleibt und was verschwindet, und ob eine Änderung
wirklich fertig war. Jede Änderung musste dieselben Hürden nehmen — Tests,
Abdeckungsschwelle, SpotBugs —, und alles Sichtbare wurde durch Starten und Hinsehen geprüft.

Wo das gut funktioniert hat und wo nachgebessert werden musste, beschreibt die
[Fallstudie](dokumentation/projekt/Fallstudie.md#ki-als-partner).

## Lizenz

Weiterentwickelt und veröffentlicht von **Lucas Strubel** unter der [MIT-Lizenz](LICENSE).
Version 1.0 entstand im Team; das Projektteam hat der Veröffentlichung unter dieser Lizenz
zugestimmt. Die Namen der übrigen Beteiligten sind bewusst nirgends genannt.

Die eingebettete Schrift Liberation Sans steht unter der SIL Open Font License
([Lizenztext](src/main/resources/schrift/LICENSE-LiberationSans.txt)).
