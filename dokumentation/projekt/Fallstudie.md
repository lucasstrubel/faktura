---
title: "Fallstudie"
subtitle: "Faktura — vom Hochschulprojekt zur auslieferbaren Fakturierungsanwendung"
author: "Lucas Strubel"
date: "25.12.2026"
version: "1.7"
lang: de-DE
numbersections: true
---

# Dokumentenhistorie

| Version | Datum      | Grund der Änderung  |
|----|------|------------------------------|
| 1.0     | 29.07.2026 | Erstfassung: Fallstudie zur Weiterentwicklung vom Hochschulprojekt zum Produkt |
| 1.1     | 24.09.2026 | Abschluss der Version 3.0: Steuer je Steuersatz, Stornorechnung, Zahlungseingang, Aussteller-Snapshot; deutsche Fassung ist die einzige Fassung |
| 1.2 | 10.10.2026 | Review-Remediation 3.1.0-rc.1; historische Nachweise und offene Freigabeschranken getrennt |
| 1.3 | 18.10.2026 | Ausblick: Skizze der Version 4.0 mit Desktop- und Web-Variante |
| 1.4 | 18.10.2026 | Freigabe 3.1.0: Stand aktualisiert |
| 1.5 | 12.12.2026 | Projektabschluss mit 3.2.0 (Java 25); Ausblick durch Grenzen des Projekts ersetzt, Skizze 4.0 entfernt |
| 1.6 | 22.12.2026 | Vorgehen um 3.1 und 3.2 ergänzt; Testzahlen präzisiert; überholte Freigabeformulierungen entfernt; Rolle der KI ab Version 1.0 dargestellt; Mengen und E-Mail-Anhang als Grenzen |
| 1.7 | 25.12.2026 | Version 3.3.0 (in Arbeit): Vorgehen, Abdeckungsschwelle und Grenzen angepasst |

# Überblick

| | |
|--|--------|
| **Gegenstand** | Faktura — lokal betriebene Fakturierungsanwendung für Freiberufler und Kleinstunternehmen |
| **Ursprung** | Gestartet im Rahmen des Moduls *Software Engineering 1* an der TH Mannheim (Sommersemester 2026): 12 Studierende in vier Gruppen à drei, je Gruppe eine Komponente (A–D) |
| **Rolle** | Version 1.0: Verwaltung des Repositorys und Verfassen der Projektdokumente (Lastenheft, Pflichtenheft, Modultestplan und -bericht), mit KI als Partner. Ab Version 2.0: Neubau und Weiterentwicklung als Einzelentwickler |
| **Umfang** | Java-Domänenmodell und Services, JavaFX/FXML-Oberfläche, acht Flyway-Migrationen, automatisierte Regressionen und deutschsprachige Spezifikation |
| **Technik** | Java 25 · Spring Boot · JavaFX · SQLite + Flyway · PDFBox · Mustang (EN 16931) · Maven · JUnit 5 |
| **Stand** | Veröffentlicht: Version 3.2.0 (Java 25; Startzeit Q-04 eingehalten, lokale Datenhaltung Q-06 nachgewiesen, Installer-Upgrade geprüft); 3.3.0 in Arbeit; Nachweise im Modultestbericht |

# Das Problem

Das Projekt enthält zwei Probleme, die aufeinander liegen. Das zweite ist das
interessantere.

## Fakturierung ist ein Compliance-Problem im CRUD-Gewand

Rechnungssoftware muss Beträge, Nummern und historische Angaben nachvollziehbar
halten. Faktura setzt dafür transaktionale Nummernvergabe, Änderungssperren und
gespeicherte Kunden-, Aussteller-, Einheiten- und Betragssnapshots ein.
Die lückenlose Nummernfolge ist eine bewusst streng gewählte Projektinvariante.
Diese Kontrollen ersetzen weder eine rechtliche Prüfung noch organisatorische
Aufbewahrungs- und Verfahrensregeln. Aus dem Speichermedium oder Betriebsmodell
allein folgt keine Rechtssicherheit.

Faktura ergänzt die PDF-Ausgabe um strukturiertes EN-16931-CII-XML. Der Export
muss dieselben Beträge und Einheiten wie der gespeicherte Beleg wiedergeben. Die Prüfung
ist eine technische Validierung dieses Formats und keine rechtliche Gesamtbewertung.

Das macht die Fachlichkeit trügerisch schwer. Die Masken sehen aus wie gewöhnliches CRUD,
darunter liegen jedoch Regeln, die **immer** gelten müssen, nicht meistens:

| Regel | Was sie tatsächlich verlangt |
|---|------|
| Projektinvariante GR-01 | Eine fehlgeschlagene Speicherung verbraucht keine Nummer |
| Änderungssperre GR-02 | Eine versendete Rechnung wird durch eine Stornorechnung ausgeglichen |
| § 14 UStG | Jede Rechnung trägt einen festen Satz Pflichtangaben — darunter Steuernummer oder USt-IdNr. und die Steuer je Steuersatz |
| EN 16931 | Strukturiertes XML zusätzlich zur menschenlesbaren PDF-Fassung — mit denselben Beträgen |
| Lokale Datenhaltung | Kundendaten bleiben auf dem Rechner; dies allein belegt keine vollständige DSGVO-Konformität |

## Ein abgenommenes Projekt ist noch kein Produkt

Version 1.0 leistete, was ein Lehrprojekt leisten soll. Sie durchlief den vollständigen
V-Modell-Prozess — Lastenheft, Pflichtenheft, Entwurf, Modultestplan, Abnahme — und
bestand ihn: alle Muss-Anforderungen umgesetzt, 71 von 71 Modultestfällen grün.

Auslieferbar war sie damit nicht:

- Die Daten lagen in **JSON-Dateien**, die bei jeder Änderung vollständig neu geschrieben
  wurden.
- Der Rechnungszähler war eine **Zahl im Speicher** und wurde *vor* dem Speichern erhöht.
  Schlug das Speichern fehl, war die Nummer verbraucht — ein stiller Verstoß gegen genau
  die Regel, auf die es fachlich am meisten ankommt.
- Die Verdrahtung war **manuelle Dependency Injection** in `Main.java`.
- Die Oberfläche war **Swing**, und jede länger laufende Aktion — PDF-Export, CSV, Druck —
  lief im Ereignis-Thread; das Fenster fror ein.
- „Installation“ hieß: JDK vorhanden, JAR starten.
- Die E-Rechnung, also das gesetzlich Geforderte, war ausdrückliches Nichtziel.

Das eigentliche Projekt war das zweite: eine Codebasis, die *funktioniert*, so umzubauen,
dass sie *trägt* — ohne die Teile wegzuwerfen, die ihren Platz verdient haben.

# Die Lösung

Faktura bildet den vollständigen kaufmännischen Dokumentenzyklus ab — Angebot →
Auftragsbestätigung → Lieferschein → Rechnung —, jeder Beleg aus seinem Vorgänger
ableitbar, mit PDF- und EN-16931-Ausgabe, Zahlungseingang, Stornorechnung, Kunden- und
Produktverwaltung sowie einem Firmenprofil, das den Briefkopf speist.

Die Architektur behält die Vier-Komponenten-Teilung der ursprünglichen Spezifikation bei —
sie entspricht den vier Gruppen des Studierendenteams, und die Anforderungs-IDs der
Spezifikationen sind darauf abgebildet. Diese Nachvollziehbarkeit ist erhaltenswert:

| Paket | Komponente | Verantwortung |
|--|--|--------|
| `dokumente` | A | Dokumentenzyklus, Belegnummern, Zahlungseingang, Stornorechnung, PDF-Export, E-Rechnung EN 16931 |
| `produkte` | B | Produktverwaltung (CRUD, Nummernvergabe, Löschsperre) |
| `kunden` | C | Kundenverwaltung (CRUD, Nummernvergabe, Löschsperre) |
| `gui` | D | JavaFX-Oberfläche (FXML-Ansichten, Spring-injizierte Controller, Rechnungswizard) |
| `gemeinsam` | — | Ereignisbus, Validierung, CSV, Datensicherung, Nummernkreise, Ausnahmen |
| `firma` | — | Firmenprofil (Briefkopf, Steuerkennung, Bankverbindung) |

Fünf Entscheidungen tragen die regulatorischen Regeln. Bei jeder ist die naheliegende
Umsetzung die falsche.

## Lückenlosigkeit ist eine Eigenschaft der *Vergabe*, nicht der sichtbaren Nummern

Der Zähler aus Version 1.0 lieferte lückenlose Nummern — bis etwas fehlschlug. Die Lösung
bestand darin, die Nummernvergabe nicht länger als Buchführung der Anwendung zu behandeln,
sondern als Datenbank-Invariante: eine Tabelle `nummernkreis` (Flyway-Migration V3),
gelesen und erhöht über `JdbcNummernkreis`, ausgeführt **innerhalb derselben Transaktion**
wie das Einfügen des Belegs. Ein fehlgeschlagenes Speichern rollt die Vergabe mit zurück.

Den Nachweis führt ein Test, der den Fehler erzwingt: `NummernkreisIntegritaetTest` schiebt
ein `@Primary`-Repository davor, das auf Kommando eine Ausnahme wirft, und prüft
anschließend, dass die nächste erfolgreiche Rechnung die laufende Nummer 2 trägt und nicht
3 — und dass der gescheiterte Beleg nirgends persistiert wurde. Ein weiterer Testfall
prüft, dass der Zähler einen Neustart übersteht; „lückenlos“ überdauert den Prozess.

Zusätzlich lehnt die Fachlogik ab, eine bereits vergebene Nummer ein zweites Mal zu
verwenden: Liefert der Nummernkreis — etwa nach einer beschädigten Übernahme — eine
Nummer, die schon existiert, wird abgebrochen, statt eine versendete Rechnung
stillschweigend zu überschreiben.

## Versendete Belege sind unveränderlich, korrigiert wird durch neue Belege

`Dokument.pruefeAenderbar()` weist jede inhaltliche Änderung ab, sobald ein Beleg den
Status `VERSENDET` oder `STORNIERT` erreicht hat. An die Stelle des Löschens tritt die
Stornierung. Eine noch nicht versendete Rechnung wird nur gekennzeichnet; eine versendete
liegt beim Kunden und wird durch eine **Stornorechnung** ausgeglichen — eine neue Rechnung
mit negativen Mengen, eigener Nummer aus dem lückenlosen Rechnungskreis und Verweis auf das
Original, als E-Rechnung ausgegeben mit der Dokumentart 384 (korrigierte Rechnung).

Der Zahlungseingang ist dagegen *keine* inhaltliche Änderung: Er wird als eigenes Datum
erfasst und ist auch nach dem Versand zulässig. Ihn als fünften Status zu modellieren, hätte
die Statusfolge und die Datenbankprüfung aufgebrochen, ohne fachlich etwas zu gewinnen.

Eine Feinheit zeigt sich erst in der Praxis: Beim Laden eines versendeten Belegs aus der
Datenbank muss der Status **zuletzt** gesetzt werden, sonst weist die Prüfung genau die
Daten ab, die sie schützen soll. Und seine Summen werden *gelesen*, nicht neu berechnet —
sonst verschöbe jede spätere Korrektur der Rechenregel bereits ausgestellte Beträge.

## Belege speichern Kunde, Aussteller und Preise als Snapshot

Ein Beleg hält Name und Anschrift des Kunden sowie die Preise der Positionen so fest, wie
sie *zum Erstellzeitpunkt* galten. Wird die Anschrift eines Kunden im nächsten Jahr
geändert, darf das die Rechnungen des Vorjahres nicht stillschweigend umschreiben. Diese
Regel stand bereits in der ursprünglichen Spezifikation (`C-F-06`) und ist einer der Teile
der Version 1.0, die jeden Umbau unverändert überstanden haben.

Für die eigene Firma fehlte dieselbe Regel lange: Jeder PDF-Export las das *aktuelle*
Firmenprofil. Nach einem Umzug oder Bankwechsel hätte der erneute Export einer längst
versendeten Rechnung plötzlich andere Absenderdaten getragen. Seit Version 3.0 speichert
jeder Beleg auch den Aussteller als Snapshot (Flyway-Migration V4).

## PDF und E-Rechnung müssen auf den Cent übereinstimmen

Version 1.0 rundete die Umsatzsteuer je Position und addierte die Ergebnisse. Das klingt
harmlos und ist in fast jedem Test unauffällig — bis zehn Positionen zu je 1,10 € im Spiel
sind: je Position gerundet ergibt das 2,10 € Steuer, je Steuersatz gerundet 2,09 €. Die
Norm EN 16931 (Regel BR-CO-17) und die Bibliothek Mustang rechnen je Steuersatz; das
PDF rechnete je Position. Dieselbe Rechnung hätte als PDF und als XML zwei verschiedene
Endbeträge ausgewiesen.

Faktura rechnet deshalb je Steuersatz, weist Entgelt und Steuer je Satz im PDF aus
(§ 14 Abs. 4 Nr. 7/8 UStG) und belegt die Übereinstimmung mit einem Test, der genau diesen
Fall durch beide Ausgabewege schickt.

## Die Oberfläche erfährt nur von Daten, die den Commit überlebt haben

Services veröffentlichen nach jeder schreibenden Operation ein `DatenGeaendertEreignis`,
die Ansichten aktualisieren sich selbst. Sobald es echte Transaktionen gab, wurde der
naive Zuhörer zum Fehler: Nach einem Rollback hätte die Oberfläche einen Datensatz
angezeigt, den es nicht gibt. Die Brücke im `EreignisBus` lautet deshalb
`@TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true)` — der
Rückfallpfad hält Ereignisse aus Aufrufen ohne laufende Transaktion am Leben.

Darüber hinaus: Alles, was dauern kann (PDF, E-Rechnung, CSV, Datensicherung, Druck,
Mailversand), läuft über einen Hintergrund-Executor. Zwischen-PDFs liegen in einem
Sitzungsverzeichnis, das beim Beenden gelöscht wird. Und die Datensicherung zieht ihren
Abzug über `VACUUM INTO`, statt eine Datei zu kopieren, an der offene Verbindungen und eine
WAL-Seitendatei hängen.

# Vorgehen

Zwölf Phasen bis Version 3.0, danach Versionen zur Absicherung und Ergänzung; die CI
prüft mit demselben Befehl wie lokal:

| Release | Phasen | Inhalt |
|--|--|----------|
| **2.0** | 1–7 | Qualitäts-Baseline (Validierung, Logging, CI, JaCoCo, SpotBugs) · Spring-IoC · SQLite + Flyway hinter den bestehenden Repository-Schnittstellen · vollständiger JavaFX-Neubau · Firmenprofil · E-Rechnung EN 16931 · MSI-Installer (jpackage) mit Tag-gesteuertem Release-Workflow |
| **3.0** | 8–11 | Transaktionale Nummernvergabe · Hintergrundausführung und sitzungsgebundene Zwischendateien · Datensicherung über `VACUUM INTO` · Belegausgabe als eigene Komponente · neue Oberfläche (Seitennavigation, Übersicht, Master-Detail, Statusabzeichen, Dunkelmodus) · Abdeckungsschwelle als Abbruchkriterium |
| **3.0** | 12 | Abschluss: systematische Fehlersuche über alle Komponenten, Steuer je Steuersatz, Steuernummer und Pflichtprofil, Aussteller-Snapshot, Zahlungseingang, Stornorechnung, eingebettete PDF-Schrift, plattformübergreifendes JAR, Oberflächendurchlauf mit Demodaten, Dokumentation auf Stand 3.0 |
| **3.1** | — | Korrekturen aus einem Review: Betrags- und Einheitensnapshots, Schema- und Schematron-Prüfung der E-Rechnung, atomare Sicherung mit Upgradeprobe, Startzeit unter 5 Sekunden, Installer-Upgrade mit Daten im Release |
| **3.2** | — | Abschluss: Java 25, Sicherheitsaktualisierung von sqlite-jdbc, Netzwerk-Monitoring für die lokale Datenhaltung |
| **3.3** | — | In Arbeit: Lücken aus einem Review von 3.2.0 — Entwürfe bearbeiten und stornieren, Schutz vor doppelten Rechnungen, Storno zugestellter offener Rechnungen, Zahlung zurücknehmen, Kunden im Ausland, Grund für 0 % Umsatzsteuer |

Die Reihenfolge war bewusst gewählt: Die Qualitäts-Baseline kam *zuerst*, damit jeder
folgende strukturelle Eingriff — Austausch der Persistenzschicht, Ersetzen des gesamten
UI-Toolkits — eine Testsuite und eine statische Analyse *unter* sich hatte und nicht
daneben.

# Technologiewahl und Begründung

| Ebene | Wahl | Begründung |
|--|---|--------|
| Sprache | **Java 25** | LTS-Version (bis 3.1.0: Java 21); Records für die Wertetypen (`Summen`, `Kennzahlen`, `Steuerzeile`, …), Textblöcke für lesbares SQL |
| Verdrahtung | **Spring Boot** | Nicht wegen des Webservers, sondern wegen IoC-Container, deklarativem `@Transactional` und Ereignissystem. Transaktionsgebundene Ereignisse sind genau das, was die Nummernvergabe brauchte |
| Oberfläche | **JavaFX + AtlantaFX + Ikonli** | Lokaler Betrieb ist das Produktversprechen, also Desktop-Toolkit statt Browser. AtlantaFX liefert Theme-*Variablen*, dadurch trägt der Dunkelmodus ohne zweites Stylesheet |
| Datenhaltung | **SQLite + Spring JDBC + Flyway** | Ein Benutzer, keine Installation, eine Datei zum Sichern. PostgreSQL brächte einen zu betreibenden Dienst ohne Gegenwert. Flyway macht Schemaänderungen prüfbar; JDBC statt JPA, weil das Schema klein und explizites SQL leichter nachvollziehbar ist |
| PDF | **Apache PDFBox** | Volle Kontrolle über ein festes kaufmännisches Layout; eingebettete Schrift (Liberation Sans), damit auch „Łukasz“ oder „Şahin“ korrekt erscheinen |
| E-Rechnung | **Mustang** | EN 16931 ist ein großer, validierter Standard — ZUGFeRD-CII-XML von Hand wäre ein eigenes Projekt |
| Austauschformat | **Jackson (JSON)** | Erhalten für die einmalige Übernahme und für Sicherungen; polymorphe Belegtypen über `@JsonTypeInfo` |
| Build und Qualität | **Maven · JUnit 5 · JaCoCo · SpotBugs · GitHub Actions** | `verify` führt Tests, Abdeckungsschwelle und statische Analyse aus; die CI ruft denselben Befehl auf |
| Auslieferung | **jpackage** | MSI je Benutzer, dadurch weder Administratorrechte noch vorinstalliertes JDK nötig; daneben ein JAR mit den nativen JavaFX-Bibliotheken für Windows, Linux und macOS |

Neue Produktpreise werden verlustfrei auf zwei Nachkommastellen normalisiert. Neue
Belegsteuern werden je Satz mit `HALF_UP` gerundet; historische Beträge bleiben unverändert. Bezeichner,
Kommentare, Spezifikationen und die gesamte Projektdokumentation sind deutsch — die
Sprache der Fachlichkeit und ihrer Regularien.

# Ergebnisse

- **278 automatisierte Testausführungen** im Stand 3.3.0, kein Fehlschlag (fünf davon,
  Oberfläche und Produktionsleistung, laufen nur auf Schalter und im Release); mit 3.2.0 waren es 232, mit
  Version 3.0 waren es 201, zur Abnahme der Version 1.0 waren es 71.
- **Abdeckungsschwelle im Build**: `verify` bricht unterhalb von 87 % Anweisungs- und 74 %
  Zweigabdeckung im nicht-grafischen Code ab. FXML-gebundene Ansichtsklassen sind
  ausgenommen, da ihre Dialogführung in eigenen GUI-freien Controller-Klassen liegt, die
  mitgezählt werden.
- **SpotBugs: keine Befunde**, und zwar erzwungen statt berichtet und ignoriert.
- **Performance wird am Produktionspfad geprüft.** SQLite-Suche, Belegliste, Dashboard,
  50-Positionen-PDF und vollständiger ZIP-Export wurden lokal gemessen. Die gepackten
  Starts überschritten zunächst die Fünf-Sekunden-Grenze; nach gezielten Maßnahmen startet
  das Windows-Paket mit dem Referenzbestand in rund 3 Sekunden (Modultestbericht, Kapitel 9
  und 10). Die früheren JSON-Tests belegen diese Startzeit nicht.
- **Vollständige Nachvollziehbarkeit**: `Anforderungsabgleich.md` bildet jede Anforderung
  auf den umsetzenden Code und die Nachweise ab. Die lokale Datenhaltung (Q-06) ist durch
  Netzwerk-Monitoring belegt. Usability hätte echte Testpersonen gebraucht; diese Studie
  wurde nicht durchgeführt, die Kriterien bleiben unbewiesen.
- **Veröffentlichung mit Freigabeschranken**: Ein Tag `v*` veröffentlicht erst nach
  erfolgreichen Qualitäts-, Sicherheits-, Performance-, Plattform- und Installerprüfungen,
  einschließlich eines Upgrades der Vorversion mit Daten.

# Was ich gelernt habe

**Ein Zähler im Speicher ist keine Geschäftsregel.** „Lückenlos“ ist eine Eigenschaft der
*Vergabe*, nicht der Nummern, die man zufällig in der Liste sieht. Die Umsetzung aus
Version 1.0 wirkte in jedem Test korrekt, der nicht fehlschlug — genau das machte sie
gefährlich. Die Lehre: Bei einer Invariante, die auch im Fehlerfall halten muss, *ist* der
Test, der den Fehler erzwingt, die Anforderung. Alles andere ist Zierrat.

**Ein Test, der den Fehler erzwingt, zahlt sich später noch einmal aus.** Beim Abschluss
bekam die Rechnungserstellung eine zweite Signatur mit Leistungsdatum; die alte wurde zur
Default-Methode der Schnittstelle. Alles kompilierte, alle fachlichen Tests blieben grün —
nur `NummernkreisIntegritaetTest` schlug an: Ein Aufruf über die Default-Methode läuft am
Transaktions-Proxy von Spring vorbei, die Nummernvergabe landete in einer eigenen
Transaktion, und ein gescheitertes Speichern hätte wieder eine Lücke hinterlassen. Ohne
diesen einen Test wäre der Rückfall in genau den Fehler, den die Version 3.0 behoben hatte,
unbemerkt ausgeliefert worden.

**Autokonfiguration ist keine Zusicherung.** Flyway lief unter Spring Boot 4 nicht allein
dadurch, dass `flyway-core` im Klassenpfad lag; die Migration musste programmatisch im
`dataSource`-Bean angestoßen werden. Heute prüfe ich, dass die Magie stattgefunden hat,
bevor ich darauf aufbaue.

**Rundung ist Fachlichkeit.** Ob die Steuer je Position oder je Satz gerundet wird, sieht
nach einem Implementierungsdetail aus und entscheidet doch, ob zwei gesetzlich geforderte
Darstellungen derselben Rechnung übereinstimmen. Solche Stellen findet man nicht durch
Lesen, sondern indem man beide Ausgabewege mit einem ungünstigen Beispiel vergleicht.

**Schnittstellen machen einen Umbau überlebbar.** Die Repository-Schnittstellen entstanden
in Version 1.0 für JSON-Dateien. Der Wechsel auf SQLite verlangte neue Implementierungen
und änderte darüber *nichts*. Dasselbe galt für die Oberfläche: Weil die Dialogführung in
GUI-freien Controller-Klassen lag, ließ das vollständige Ersetzen von Swing durch JavaFX
diese Klassen unberührt. Beide Gewinne waren nicht sichtbar, als die Grenzen gezogen
wurden — das ist der Sinn des Ziehens.

**Kompilieren und grüne Tests heißen nicht „funktioniert“.** Reale Fehler — eine
Kennzahlenkachel aus dem Fenster geschoben, abgeschnittene Tabellenspalten, Tastenkürzel,
die nach dem Ansichtswechsel weiter den falschen Dialog öffneten, ein Detailbereich, der
über seine Grenzen hinaus wuchs — waren für den Build unsichtbar und binnen Sekunden nach
dem Start der Anwendung offensichtlich. Bei allem mit Oberfläche gehört das Hinsehen zur
Definition von „fertig“ und nicht zur Nacharbeit.

**Eine Abdeckungsschwelle soll nachziehen, nicht anstreben.** Die Schwelle liegt knapp
unter dem, was die Suite tatsächlich erreicht. Ihre Aufgabe ist, Rückschritte zu
verhindern, nicht ein Ziel zu verkünden, nach dem niemand handelt; wer die Abdeckung hebt,
zieht die Schwelle hinter sich nach.

**Dokumentation verfällt schneller als Code — und leiser.** Wenn ein Dokument veraltet,
schlägt nichts fehl. Die Abschlusspräsentation beschreibt weiterhin Swing, manuelle DI und
die E-Rechnung als Nichtziel — alle drei Aussagen stimmten in der Woche, in der die Folien
entstanden. Spezifikationen brauchen dieselbe Prüfung auf Aktualität wie Code — und wo ein
Dokument ein historischer Beleg ist, sollte es das offen ausweisen, statt stillschweigend
als aktueller Stand gelesen zu werden.

## KI als Partner

KI war in diesem Projekt durchgehend ein Partner. Es erscheint sinnvoller, das genau zu
beschreiben, als es implizit zu lassen.

**Im Hochschulprojekt (Version 1.0):** KI lieferte Entwürfe für Lastenheft, Pflichtenheft,
Modultestplan und Traceability-Matrix, dazu Gerüste der Repository- und Service-Schicht,
JSON-Persistenz, CSV-Export, Testgerüste und PlantUML-Quellen. Die Abschlusspräsentation weist
das auf einer eigenen Folie aus. Die Lehre von damals: KI-Ergebnisse gezielter prüfen statt
übernehmen, vor allem bei der Fachlogik.

**Ab Version 2.0** war das Werkzeug **Claude Code**, für das Review zu 3.1.0 zusätzlich Codex
(siehe unten).

**Was das Werkzeug gut konnte:** mechanische Arbeit in einem Umfang, den ich von Hand nicht
geleistet hätte — ein Paket über fast hundert Dateien hinweg umbenennen, Repository- und
Service-Gerüste erzeugen, Spezifikationen und Testgerüste entwerfen, PlantUML-Quellen und
Maven-Konfiguration schreiben, die Codebasis systematisch nach Fehlern durchsuchen. Es ist
schnell darin, konsistente Struktur zu erzeugen, sobald die Struktur entschieden ist.

**Was bei mir blieb:** jede Entscheidung des Kapitels „Die Lösung“. Welche Regeln
Invarianten sind, ob die Nummernvergabe in eine Transaktion gehört, was aus Version 1.0
bleibt und was verschwindet, welche fachlichen Lücken vor der Veröffentlichung geschlossen
werden, und ob eine Änderung tatsächlich fertig war. Das Werkzeug schlug plausiblen Code
vor; dass die Lückenlosigkeit die Anforderung ist, um die sich der gesamte Entwurf biegen
muss, wusste es nicht — das steht im Lastenheft, nicht im Code.

**Wo Korrektur nötig war:** Ohne ausdrückliche Vorgabe fällt der Vorschlag generisch aus —
der plausibel aussehende Zähler statt des transaktionalen. Fachliche Regeln müssen
ausdrücklich benannt und im Ergebnis nachgeprüft werden, besonders in der Geschäftslogik.

**Was das Vorgehen tragfähig machte:** Änderungen im Zuschnitt einer Phase; CI, SpotBugs
und Abdeckungsschwelle als ständige Leitplanke statt als Nacharbeit; und bei allem
Sichtbaren: die Anwendung starten und hinsehen. Leitplanken wiegen schwerer, wenn Arbeit
schnell entsteht — ein schneller Beitragender ohne Testsuite ist nur ein schneller Weg,
Dinge zu zerbrechen.

# Grenzen des Projekts

Folgendes gehört bewusst nicht dazu (Stand 3.3.0):

- **Usability-Tests mit fünf Personen** — nicht durchgeführt; Q-05/Q-09 bleiben ohne
  empirischen Nachweis. Diese Grenze wird in der Vorführung benannt.
- **Steuerfreie Auslandsumsätze** — innergemeinschaftliche Lieferungen, Reverse Charge und
  Ausfuhren fehlen; auch Kunden im Ausland wird deutsche Umsatzsteuer berechnet.
- **Kleinunternehmerregelung als Firmeneinstellung** — der Pflichthinweis nach § 19 UStG steht
  seit 3.3 auf dem Beleg, der Grund wird aber je Produkt gewählt.
- **Mahnwesen** — in Version 1.0 als Nichtziel geführt und nicht umgesetzt, obwohl
  Zahlungsziele und Zahlungseingänge inzwischen existieren.
- **Mengen mit Nachkommastellen** — Positionen nehmen nur ganze Zahlen an; 1,5 Stunden
  lassen sich nicht als solche abrechnen.
- **Automatischer PDF-Anhang beim E-Mail-Versand** — das Mailprogramm öffnet sich mit Betreff
  und Dateipfad, `mailto:` kennt keine Anhänge (IF-03).
- **Installationspakete für Linux und macOS** — das JAR läuft unter Windows, Linux und
  macOS (Apple Silicon); Intel-Macs bauen aus den Quellen. Nur der Installer ist
  Windows-spezifisch.
- **Mehrbenutzer- oder Webbetrieb** — Faktura bleibt eine Einzelplatzanwendung mit
  lokaler Datenhaltung.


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


## Ergänzende Review- und Portfolio-Arbeit mit Codex

Die Review-Remediation 3.1.0-rc.1 wurde zusätzlich mit OpenAI Codex erarbeitet:
Code- und Dokumentationsprüfung, Umsetzung der vereinbarten Korrekturen, Regressionen,
Messungen und Aufbereitung der Ergebnisse. Dies ist KI-unterstützte Entwicklungsarbeit;
der heutige Code geht also auf mehrere Werkzeuge zurück. Als Eigenleistung gelten die tatsächlich getroffenen
Entscheidungen und die selbst nachvollzogenen Beispiele. Seit dem 12.12.2026 ist Codex
nicht mehr beteiligt; der Abschluss mit Version 3.2.0 entstand nur mit Claude Code.

Der Portfolio-Schwerpunkt liegt auf Datenintegrität, nachvollziehbaren Fehlerfällen und
einer reproduzierbaren Vorführung. Demo-Drehbuch und Grenzen stehen im
[Portfolio-Abschluss](Portfolio-Abschluss.md).
