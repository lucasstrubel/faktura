---
title: "Betrieb und Upgrade"
subtitle: "Faktura — Desktop-Fakturierungsanwendung"
author: "Lucas Strubel"
date: "25.12.2026"
version: "3.3.0"
lang: de-DE
---

# Betrieb und Upgrade

Gilt für die Version 3.3.0 (noch nicht veröffentlicht). Gegenüber 3.2.0 ändern sich das
Schema (V6 → V8), mehrere Belegregeln und die Spalten des Exports; Sicherung und
Wiederherstellung sind unverändert. 3.2.0 unterscheidet sich von 3.1.0 nur in Laufzeit und
Abhängigkeiten (Java 25, JavaFX 25, sqlite-jdbc 3.55.0.0). Die Abschnitte zu Belegen, Einheiten, Export und Sicherung
entstanden mit 3.1.0-rc.1.

## Installation und Upgrade

- **Von 3.2.0 und älter:** Den Installer einfach ausführen; er ersetzt die alte Installation
  und bringt die Java-25-Laufzeit mit. Beim ersten Start sichert Faktura den Bestand
  (`daten/sicherungen/vor-upgrade-<UUID>.zip`), prüft die Migration an einer Kopie und hebt
  das Schema dann auf V8 (siehe unten). Für 3.2.0 wurde das Upgrade von 3.1.0 und 3.0.0 mit
  Daten geprüft (Modultestbericht 11.3); das Upgrade von 3.2.0 auf 3.3.0 ebenfalls (12.4).
- **Nach dem Upgrade auf 3.3.0** zwei Angaben durchsehen: das Land der Kunden im Ausland und
  den Grund bei Produkten mit 0 % (siehe „Kunden im Ausland“ und „0 % Umsatzsteuer“).
- **Von 3.1.0-rc.1:** Diese Vorabversion trägt im Installer die Version 3.1.0. Wer sie noch
  installiert hat, deinstalliert sie zuerst unter „Einstellungen › Apps“; die Daten liegen im
  Benutzerordner (`Faktura/daten`) und bleiben dabei erhalten.
- Der Release-Workflow prüft das Upgrade von der jeweils neuesten endgültigen Vorversion auf
  einem Windows-Runner mit angelegten Daten (MSI-UPG-01, Modultestbericht 9.8 und 11).
- Wer das plattformübergreifende JAR direkt startet, braucht ab 3.2.0 Java 25.

## Historische Belege

V1 bis V4 der Flyway-Migrationen bleiben unverändert. V5 ergänzt Berechnungsherkunft,
Steuerzeilen und Positionseinheiten; V6 rekonstruiert nachweisbare Steuerzeilen.
Gespeicherte Nettosumme, Steuer und Bruttosumme sowie Nummernkreise werden nicht geändert.
Ein leerer Geldwert aus älteren JSON-Dateien bleibt unbekannt (in den historischen
NOT-NULL-TEXT-Spalten als leerer Text abgelegt); er wird nicht als bekannte Null behandelt.
Alte Produktpreise werden nicht automatisch berichtigt. Hohe Preise können legitim sein.

Die Herkunft lautet `JE_STEUERSATZ`, `ALTE_POSITIONSRUNDUNG` oder `UNGEKLAERT`.
PDF zeigt gespeicherte Summen und belegbare Steuerzeilen. Bei ungeklärter Aufteilung
erscheinen die gespeicherte Gesamtsteuer und ein Hinweis; es wird keine Verteilung erfunden.
Statuswechsel, Zahlungseingänge und Exporte berechnen gespeicherte Summen nicht neu.
Stornorechnungen negieren den ursprünglichen Betragsstand und bleiben auch im Status
OFFEN unverändert. Unvollständige historische Summen müssen vor einer Stornierung
anhand der Originalunterlagen geklärt werden; das Programm erfindet keine Beträge.

## Kunden im Ausland

V7 ergänzt das Land am Kunden. Kunden mit ausländischer USt-IdNr. erhalten deren Land; das ist
eine Herleitung, die man prüfen sollte. Alle übrigen gelten als deutsch, auch ausländische
Kunden ohne USt-IdNr.; ihr Land von Hand nachtragen. Neue Belege speichern Straße, PLZ, Ort,
Land und USt-IdNr. einzeln. Ältere Belege bleiben unverändert und übernehmen das Land in PDF und
E-Rechnung nur, solange die Anschrift des Kunden noch dieselbe ist. Die USt-IdNr. des Kunden
kommt nur mit, wenn auch der Name gleich geblieben ist.

Faktura berechnet auch diesen Kunden deutsche Umsatzsteuer. Innergemeinschaftliche Lieferungen,
Reverse Charge und Ausfuhren unterstützt es nicht.

## 0 % Umsatzsteuer

V8 ergänzt den Grund für 0 % an Produkt und Position. Er lässt sich aus dem Bestand nicht
herleiten: Produkte mit 0 % haben nach dem Upgrade keinen, und neue Belege mit ihnen werden
abgelehnt, bis der Grund am Produkt steht. Zur Wahl stehen Kleinunternehmer (§ 19 UStG),
steuerfreie Leistung mit eigenem Hinweistext und der Nullsteuersatz für Photovoltaik.
Kleinunternehmer wählen den Grund je Produkt; eine Firmeneinstellung gibt es nicht.

Bestehende Belege ändern sich nicht. Ihr PDF bleibt verfügbar; eine E-Rechnung zu einer
Rechnung mit 0 % ohne gespeicherten Grund entsteht nicht mehr, weil die richtige
Steuerkategorie unbekannt ist. Folgebelege und Stornorechnungen übernehmen den Grund vom
Produkt. Trägt das Produkt inzwischen 19 % oder 7 %, lehnt Faktura den Folgebeleg eines solchen
Altbelegs ab: Produkt vorübergehend auf 0 % mit Grund stellen, Folgebeleg erzeugen, Steuersatz
zurückstellen. Preis und Steuersatz des Belegs bleiben dabei unverändert.

## Einheiten und XML

Neue Produkte zeigen Stück ausdrücklich als Vorgabe. Presets: Stück/C62, Stunde/HUR,
Tag/DAY, Monat/MON, Pauschale/LS, Kilogramm/KGM, Gramm/GRM, Meter/MTR und Liter/LTR.
Aliase werden normalisiert. Produkte ohne Einheit erzeugen Positionen mit Stück/C62 — wie
vor 3.1, als jede Position als C62 exportiert wurde. Freie Einheiten ohne Code sind im PDF
nutzbar; beim Speichern des Produkts wird die XML-Einschränkung bestätigt. Positionen
speichern Label und Code unabhängig vom aktuellen Produkt. Alte Positionen erhalten keine
nachträglich abgeleitete Einheit; ihr PDF zeigt dann keine Einheit, ihre XML-Ausgabe bleibt
gesperrt. Folgebelege und Stornos übernehmen den Snapshot.

Implementiert ist EN 16931 CII XML, kein XRechnung-Profil. Mustang-Library und Validator
sind auf 2.24.0 abgestimmt; die Schema- und Schematron-Artefakte liegen im Paket.
Validierung erfolgt beim Export im Hintergrund. Externe XML-Entitäten werden abgelehnt.
Unbekannte Einheiten, historische Positionsrundung, ungeklärte Beträge, Normfehler oder
Abweichungen von Summen, Steuerzeilen, Mengen und Einheiten verhindern XML-Ausgabe.
PDF bleibt verfügbar. Ein vorhandenes XML-Ziel bleibt bei Fehlern bestehen.

## Datenexport

Die ersten 26 Dokument-CSV-Spalten bleiben in derselben Reihenfolge. Angehängt werden
elf Ausstellerfelder, Einheit, Einheitencode und Berechnungsart, ab 3.3 dahinter fünf
Empfängerfelder, Steuergrund und Steuerhinweis. Kunden erhalten die Spalte Land, Produkte
Steuergrund und Steuerhinweis, ebenfalls am Zeilenende. `steuern.csv` enthält
die Aufschlüsselung je Beleg und Steuersatz; `firmenprofil.csv` das aktuelle Firmenprofil.
Beide Dateien lassen sich in den Einstellungen auch separat exportieren. Dabei zählt
das zuletzt gespeicherte Firmenprofil; ungespeicherte Formularänderungen bleiben unberücksichtigt.
„Alle Daten exportieren“ erzeugt Formatversion 1 als ZIP mit Kunden, Produkten,
Dokumenten, Steuern, Firmenprofil, Nummernkreisen und `FORMAT.txt` aus einer konsistenten
Lesetransaktion. UTF-8-BOM, Semikolon und Formelschutz bleiben erhalten.
Leere Werte sind unbekannt oder nicht gesetzt. Der CSV-Export ist keine Rücksicherung.

## Sicherung, Wiederherstellung und Rollback

Sicherungen verwenden `VACUUM INTO`. Das temporäre ZIP wird geschlossen, vollständig
gelesen und auf CRC/Größe geprüft. Erst danach ersetzt ein atomarer Dateitausch das Ziel.
Unterstützt das Dateisystem diesen Austausch nicht, bricht der Vorgang ab und erhält das
vorhandene Ziel. Datenbank, Sidecars und JSON-Quelldateien sind als Ziel unzulässig.

Vor einem ausstehenden Schema-Upgrade eines bestehenden Bestands schreibt die Anwendung
eine Sicherung unter `daten/sicherungen/vor-upgrade-<UUID>.zip`. Sie stellt diese in einem
temporären Verzeichnis wieder her, prüft SQLite-Integrität und führt die Migration dort
probeweise aus. Fehler stoppen den Start vor der eigentlichen Migration. Diese Sicherung
zusätzlich auf einen getrennten Datenträger kopieren und bis zur endgültigen Abnahme behalten.

Wiederherstellung:

1. Faktura vollständig beenden; keine zweite Instanz darf auf denselben Bestand zugreifen.
2. Den bisherigen Datenordner als Ganzes aufbewahren. Ein neues, leeres Zielverzeichnis anlegen.
3. `faktura.db` und gegebenenfalls JSON-Bestände aus der geprüften Sicherung dorthin entpacken.
   Keine alten `-wal`, `-shm` oder `-journal`-Dateien mit der restaurierten Datenbank mischen.
4. Mit `--faktura.daten-verzeichnis=<Ziel>` starten und Belege, Summen und Nummern prüfen.

Rollback: Die **vor dem Upgrade erstellte** Sicherung in einen leeren Ordner restaurieren
und mit der vorherigen Anwendungsversion öffnen. Eine migrierte Datenbank wird nicht
rückwärts migriert. Ein interaktiver Wiederherstellungsdialog gehört nicht zum Funktionsumfang.

## Freigabeprüfungen

`mvnw verify` erzwingt Regressionen, 87 % Anweisungs-/74 % Zweigabdeckung und SpotBugs.
GUI-Regressionen: `mvnw verify -Dtest=GuiRegressionTest -Dfaktura.gui.tests=true
-Djacoco.skip=true`. Leistungsnachweis: `ProduktionsPerformanceTest` mit
`-Dfaktura.performance=true -Djacoco.skip=true`; anschließend `tools/paket-pruefen.ps1`
dreimal auf dem gebauten JAR und dem erzeugten SQLite-Referenzbestand.
Die bisherigen JSON-Messungen gelten nur als JSON-Kompatibilitätsmessungen.
Lokale Datenhaltung (Q-06): `tools/netzwerk-pruefen.ps1` überwacht einen Nutzungslauf und
den Start der Oberfläche auf Netzwerkzugriffe (NET-01, Modultestbericht 11).

Der Release-Workflow verlangt das gleiche JAR auf Windows x64, Linux x64 und macOS arm64
mit JDK 25, installierten MSI-Start mit gebündelter Laufzeit und anschließender Deinstallation,
Leistungsgrenzen und vollständigen Dependency-Check. High/Critical blockieren (CVSS ≥ 7).
Es bestehen keine Sicherheitsausnahmen. Jede Ausnahme bräuchte dokumentierte Begründung,
Verantwortlichen, Ablaufdatum und eine entsprechend begrenzte Scannerregel.
Pull Requests erhalten zusätzlich Dependency Review. Der NVD-API-Schlüssel ist ein CI-Secret;
fehlgeschlagene oder unvollständige Scans zählen nicht als bestanden.

Usability-Studien mit fünf Personen und eine rechtliche Gesamtbewertung wurden nicht
durchgeführt; sie gehören nicht zum Projektumfang.
