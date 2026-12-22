---
title: "Portfolio-Abschluss und Vorführung"
subtitle: "Faktura — Desktop-Fakturierungsanwendung"
author: "Lucas Strubel"
date: "22.12.2026"
version: "3.2.0"
lang: de-DE
---

# Portfolio-Abschluss und Vorführung

Stand: 22.12.2026. Ziel ist ein nachvollziehbares studentisches Softwareprojekt mit
reproduzierbarer Windows-Demo. Grundlage ist die Version 3.2.0, mit der das Projekt
abgeschlossen ist. Bestehende Anforderungen und historische Ergebnisse werden nicht
nachträglich als bestanden umgedeutet.

## Umfang, Nachweise und Grenzen

| Punkt | Entscheidung für das Portfolio | Nachweis / Grenze |
|---|---|---|
| Preise, Daten, Betrags-/Einheitensnapshots, Exporte, Sicherung | Bestandteil | Regressionen im Modultestbericht, Kapitel 8 |
| Windows-Demo mit fiktiven Daten | Bestandteil | `tools/portfolio-demo.ps1`, PORT-01 |
| Portables Windows-Paket mit Laufzeit | Bestanden | `tools/windows-paket-pruefen.ps1`, PORT-02; Testbericht 8.5 |
| Abhängigkeitsscan | Bestanden | Mit NVD-Schlüssel, Abbruch ab CVSS 7; für 3.2.0 nach Aktualisierung auf sqlite-jdbc 3.55.0.0 (Testbericht 11.1 und 11.3) |
| MSI-Installation / Deinstallation | Bestanden | Release-Workflow: MSI gebaut, auf disponiblem Windows-Runner installiert, gestartet (Readiness-Marker) und deinstalliert (Testbericht 11.3) |
| Startzeit höchstens 5 Sekunden | Bestanden | Windows-Paket mit gebündelter Laufzeit und Referenzbestand: 3.1.0 mit Java 21 im Median 3.052 ms, 3.2.0 mit Java 25 im Median 2.794 ms (Testbericht 9.5 und 10.3); CI weiterhin Regressionswächter (8 s) |
| Installer-Upgrade mit Daten | Bestanden | 3.0.0 → 3.1.0, 3.1.0 → 3.2.0 und 3.0.0 → 3.2.0 direkt; MSI-UPG-01 im Release-Workflow (Testbericht 9.8 und 11.3) |
| Linux-/macOS-JAR | Bestanden | Dasselbe JAR startet in CI unter Windows, Ubuntu und macOS (arm64) und besteht dort die XML- und Migrationsprüfung (Testbericht 11.3) |
| Lokale Datenhaltung (Q-06) | Bestanden | Netzwerk-Monitoring NET-01: keine Socket-Übertragung und keine Verbindung im Nutzungslauf (Testbericht 11.2) |
| Usability mit mindestens fünf Personen | Nicht durchgeführt | Q-05/Q-09 bleiben ohne empirischen Nachweis; keine erfundenen Ergebnisse |
| Steuerbefreiungen/Kleinunternehmer, Mahnwesen, Mengen mit Nachkommastellen, automatischer E-Mail-Anhang, native Linux-/macOS-Pakete | Nicht umgesetzt | Nicht Teil des abgeschlossenen Projekts |
| Rechtliche Gesamtbewertung | Außerhalb des Projekts | Keine pauschale Compliance- oder Produktivfreigabe |

Die vorgesehenen Sicherheits-, Windows-Installations-, Upgrade-, Plattform- und
Startzeitprüfungen sind für 3.2.0 bestanden. Grenzen sind die Usability-Studie und die
nicht umgesetzten Funktionen aus der Tabelle.

## Reproduzierbare Vorbereitung

Voraussetzungen: Windows x64, JDK 25 mit `java` und `jpackage` im PATH, Maven-Wrapper.
Im Projektverzeichnis:

```powershell
./mvnw.cmd verify '-Dfaktura.gui.tests=true'
powershell -NoProfile -ExecutionPolicy Bypass -File tools/portfolio-demo.ps1 -Starten
```

Der zweite Befehl kompiliert die Demoklasse und startet das zuvor gebaute JAR. Nach
Änderungen am Anwendungscode zuerst erneut `verify` ausführen. Die Java-Klasse unter
`src/test` gehört nicht zur ausgelieferten Anwendung. Sie verwendet die produktiven
Spring-Dienste, SQLite-Migrationen und Exporte.

Jeder Aufruf erstellt ein neues Verzeichnis `target/portfolio-demo-<UUID>`; vorhandene
Ziele werden abgelehnt. Es gibt keine automatische Löschung. Der letzte Pfad steht in
`target/portfolio-demo-pfad.txt`. Ohne `-Starten` wird nur vorbereitet. Ausschließlich
erfundene Firmendaten verwenden, keine Belege versenden und keine Zahlungen auslösen.

Enthalten: eine Firma, ein Kunde, zwei Produkte, Angebot, Auftragsbestätigung,
Lieferschein und versendete Rechnung sowie eine weitere bezahlte Rechnung.
Daneben liegen Beispiel-PDF/XML, Gesamt-CSV-ZIP, SQLite-Sicherung und `DEMOSTAND.txt`.
PORT-01 prüft beim Aufbau die unveränderte Rechnung nach einer Produktpreisänderung.

## Ablauf für eine Vorführung von etwa drei Minuten

| Zeit | Handlung | Aussage / erwartetes Ergebnis |
|---|---|---|
| 0:00–0:25 | Übersicht und Belegkette öffnen | Lokal gespeicherter Dokumentenzyklus; offene und bezahlte Rechnung |
| 0:25–1:15 | Neue Rechnung: Beispielstudio, 2 Stunden Beratung + 1 Stück Dokumentation | 185,00 EUR netto, 35,15 EUR Steuer, 220,15 EUR brutto; Daten prüfen und speichern |
| 1:15–1:45 | PDF exportieren und öffnen | Preis, Einheit, Steuersatz und Summen vollständig lesbar |
| 1:45–2:20 | Produkt Beratung von 80,00 auf 95,00 EUR ändern; bestehende Rechnung erneut öffnen | Bestehender Beleg bleibt bei 220,15 EUR; neue Berechnung wäre 255,85 EUR brutto |
| 2:20–2:45 | XML-Ausgabe und vorbereiteten Gesamtexport zeigen | Schema-/Schematron-Prüfung; dokumentierte CSV-Daten; historische Einschränkungen nennen |
| 2:45–3:00 | Grenzen nennen | Usability nicht empirisch geprüft; Mahnwesen und Steuerbefreiungen nicht umgesetzt; lokale Datenhaltung per Netzwerk-Monitoring belegt |

Die Tabelle ist ein Drehbuch, keine Behauptung über eine bereits aufgezeichnete
Video-Demo oder eine durchgeführte Usability-Studie. Für einen neuen Versuch das Skript
erneut starten; so bleiben Produktpreise und Ausgangsbelege reproduzierbar.

## Technische Prüfungen ohne Veröffentlichung

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File tools/windows-paket-pruefen.ps1 -Jar target/faktura-3.2.0.jar
powershell -NoProfile -ExecutionPolicy Bypass -File tools/netzwerk-pruefen.ps1
```

Das erste Skript baut mit `jpackage` ein portables App-Verzeichnis und startet dessen EXE
mit gebündelter Laufzeit, ohne `JAVA_HOME` und mit isoliertem Datenpfad. Es installiert
nichts. Die 30-Sekunden-Frist ist ein Smoke-Test, kein Ersatz für Q-04 (5 Sekunden).
Der Bericht enthält den SHA-256 des tatsächlich geprüften JARs. Das zweite Skript ist das
Netzwerk-Monitoring NET-01; es öffnet kurz ein Fenster der Anwendung.

Nach erfolgreicher Vorbereitung lässt sich derselbe Demobestand auch mit der gebündelten
Laufzeit öffnen (kein systemweit installiertes Java für diesen Start erforderlich):

```powershell
$demopfad = Get-Content target/portfolio-demo-pfad.txt
$paketpfad = Get-Content target/windows-paket-pfad.txt
& "$paketpfad/Faktura/Faktura.exe" "--faktura.daten-verzeichnis=$demopfad/daten"
```

`.github/workflows/portfolio.yml` führt Windows-Build, Demo, portablen Start und einen
echten MSI-Test aus; der vollständige Sicherheitsscan läuft unabhängig daneben.
Der Workflow veröffentlicht nichts und lockert keine Release-Gates; er ist manuell auf
`main` startbar. Das `NVD_API_KEY`-Secret ist hinterlegt. Release-Prüfungen, MSI-Test und
Upgrade-Prüfung laufen zusätzlich im Release-Workflow, zuletzt für 3.2.0.

## Eigenleistung und KI-Unterstützung

KI war durchgehend ein Partner: im Teamprojekt bei Entwürfen der Dokumente und bei
Code-Gerüsten, in der eigenen Weiterentwicklung mit Claude Code und (von Oktober bis
Dezember 2026) Codex.
Als eigene Leistung gelten nur persönlich getroffene oder nachvollzogene Entscheidungen.
Anhand konkreten Codes lässt sich erläutern:

- Warum Nummernvergabe und Belegspeicherung dieselbe Transaktion brauchen.
- Warum historische Beträge beim Laden nicht neu berechnet werden dürfen.
- Warum fehlende Daten von bekannten Nullwerten unterschieden werden.
- Wie PDF und validiertes XML auf denselben Snapshot zurückgeführt werden.
- Wie ein fehlgeschlagener Export oder ein Upgrade bestehende Daten schützt.

Die Fallstudie und die Präsentation dienen als Einstieg; die umfangreichen Spezifikationen
bleiben vertiefende Belege.
