<# NET-01 (Q-06, NF-SEC-01): Netzwerk-Monitoring während eines repräsentativen Nutzungslaufs.

   Gemessen wird zweifach:
   - JDK Flight Recorder mit jdk.SocketRead und jdk.SocketWrite ohne Schwelle: erfasst jede
     TCP-Übertragung aus Java-Code (JDK 25 kennt kein eigenes Ereignis für den Verbindungsaufbau).
   - Betriebssystem: alle 100 ms die TCP-Verbindungen und UDP-Endpunkte des Prozesses.

   Läufe:
   0. Gegenprobe: ein Mini-Programm verbindet sich mit einem lokalen ServerSocket und schreibt;
      beide Messungen müssen anschlagen, sonst ist das Instrument nicht aussagekräftig.
   1. Nutzungslauf PortfolioDemodaten im echten Spring-Kontext: Kunden, Produkte, Rechnungen,
      Preisänderung, PDF, E-Rechnung (XML), Gesamtexport, Datensicherung.
   2. Start der Anwendung mit Oberfläche auf diesem Bestand (Smoke-Modus, Fenster erscheint kurz).

   Grenzen: Namensauflösung über den Windows-Dienst und der Mailversand über mailto: (lokales
   Mailprogramm außerhalb der Anwendung) liegen außerhalb des gemessenen Prozesses. JFR erfasst
   nur übertragene TCP-Daten; ein Verbindungsversuch ohne Nutzdaten oder ein einzelnes
   UDP-Paket fällt nur auf, wenn die Abfrage des Betriebssystems ihn zufällig trifft. #>
param([string]$Jar)
$ErrorActionPreference = 'Stop'
$wurzel = Split-Path -Parent $PSScriptRoot
Push-Location $wurzel
try {
    $javaBin = Split-Path -Parent (Get-Command java).Source
    $jfr = Join-Path $javaBin 'jfr.exe'
    if (!(Test-Path -LiteralPath $jfr)) { throw 'JDK 25 mit jfr im PATH erforderlich' }
    # Baut JAR und Testklassen aus dem aktuellen Stand, damit kein veralteter Build gemessen wird.
    & ./mvnw.cmd --batch-mode --no-transfer-progress package -DskipTests
    if ($LASTEXITCODE -ne 0) { throw 'Build fehlgeschlagen' }
    if (!$Jar) {
        $version = ([xml](Get-Content pom.xml)).project.version
        $Jar = "target/faktura-$version.jar"
    }
    $jarPfad = (Resolve-Path -LiteralPath $Jar).Path
    $basis = Join-Path $wurzel ('target/netzwerk-pruefung/' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
    New-Item -ItemType Directory -Force $basis | Out-Null

    function Messe-Lauf([string]$name, [string[]]$argumente) {
        $aufzeichnung = Join-Path $basis "$name.jfr"
        # Start-Process setzt die Argumente ungequotet zusammen: Pfade selbst in Anführungszeichen.
        $jfrOption = "`"-XX:StartFlightRecording=filename=$aufzeichnung,settings=none," +
            '+jdk.SocketRead#enabled=true,+jdk.SocketRead#threshold=0ms,' +
            '+jdk.SocketWrite#enabled=true,+jdk.SocketWrite#threshold=0ms"'
        $prozess = Start-Process java -ArgumentList (@($jfrOption) + $argumente) -PassThru -NoNewWindow `
            -RedirectStandardOutput (Join-Path $basis "$name.out.log") -RedirectStandardError (Join-Path $basis "$name.err.log")
        $null = $prozess.Handle   # Windows PowerShell 5.1 liefert sonst keinen ExitCode
        $verbindungen = [Collections.Generic.HashSet[string]]::new()
        $uhr = [Diagnostics.Stopwatch]::StartNew()
        while (!$prozess.HasExited) {
            foreach ($v in @(Get-NetTCPConnection -OwningProcess $prozess.Id -ErrorAction SilentlyContinue)) {
                [void]$verbindungen.Add("TCP $($v.LocalAddress):$($v.LocalPort) -> $($v.RemoteAddress):$($v.RemotePort) $($v.State)")
            }
            foreach ($v in @(Get-NetUDPEndpoint -OwningProcess $prozess.Id -ErrorAction SilentlyContinue)) {
                [void]$verbindungen.Add("UDP $($v.LocalAddress):$($v.LocalPort)")
            }
            if ($uhr.Elapsed.TotalSeconds -gt 300) { Stop-Process -Id $prozess.Id -Force; throw "$name endet nicht" }
            Start-Sleep -Milliseconds 100
        }
        $prozess.WaitForExit()
        if ($prozess.ExitCode -ne 0) { throw "$name fehlgeschlagen (Exitcode $($prozess.ExitCode))" }
        # Ohne lesbare Aufzeichnung wäre "0 Ereignisse" kein Befund, sondern eine fehlende Messung.
        if (!(Test-Path -LiteralPath $aufzeichnung)) { throw "$name hat keine JFR-Aufzeichnung geschrieben" }
        $ausgabe = @(& $jfr print --events 'jdk.SocketRead,jdk.SocketWrite' $aufzeichnung)
        if ($LASTEXITCODE -ne 0) { throw "JFR-Aufzeichnung von $name nicht lesbar" }
        $ereignisse = @($ausgabe | Select-String -Pattern '^jdk\.Socket(Read|Write)')
        [pscustomobject]@{
            Lauf = $name
            SocketEreignisse = $ereignisse.Count
            Verbindungen = $verbindungen.Count
            Details = (@($verbindungen) + @($ereignisse | ForEach-Object Line)) -join '; '
        }
    }

    $probe = Join-Path $basis 'Netzprobe.java'
    # Ohne BOM: Windows PowerShell 5.1 schriebe mit -Encoding utf8 eines, das javac ablehnt.
    $quelle = @'
import java.io.DataInputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

public class Netzprobe {
    public static void main(String[] argumente) throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
             Socket client = new Socket(InetAddress.getLoopbackAddress(), server.getLocalPort());
             Socket angenommen = server.accept()) {
            client.getOutputStream().write("probe".getBytes());
            client.getOutputStream().flush();
            new DataInputStream(angenommen.getInputStream()).readFully(new byte[5]);
            Thread.sleep(3000);
        }
    }
}
'@
    [IO.File]::WriteAllText($probe, $quelle, [Text.UTF8Encoding]::new($false))
    $ergebnisse = @()
    $ergebnisse += Messe-Lauf 'gegenprobe' @("`"$probe`"")
    if ($ergebnisse[0].SocketEreignisse -eq 0 -or $ergebnisse[0].Verbindungen -eq 0) {
        throw "Gegenprobe ohne Befund: Die Messung erkennt keine Übertragung ($($ergebnisse[0].SocketEreignisse) Ereignisse, $($ergebnisse[0].Verbindungen) Verbindungen)"
    }

    $demo = Join-Path $basis 'demo'
    $ergebnisse += Messe-Lauf 'nutzungslauf' @('--enable-native-access=ALL-UNNAMED',
        '-Dloader.main=de.lucasstrubel.faktura.PortfolioDemodaten', '-Dloader.path=target/test-classes',
        "`"-Dfaktura.daten-verzeichnis=$demo/daten`"", '-cp', "`"$jarPfad`"",
        'org.springframework.boot.loader.launch.PropertiesLauncher', "`"$demo`"")
    $ergebnisse += Messe-Lauf 'oberflaeche' @('-Dfaktura.smoke=true', '-jar', "`"$jarPfad`"",
        "`"--faktura.daten-verzeichnis=$demo/daten`"")

    $ergebnisse | Format-Table Lauf, SocketEreignisse, Verbindungen -AutoSize | Out-String | Write-Host
    $ergebnisse | Export-Csv (Join-Path $basis 'ergebnis.csv') -NoTypeInformation -Encoding utf8
    $befund = @($ergebnisse | Where-Object { $_.Lauf -ne 'gegenprobe' -and ($_.SocketEreignisse -gt 0 -or $_.Verbindungen -gt 0) })
    if ($befund.Count -gt 0) { throw "Netzwerkzugriff festgestellt: $($befund.Details -join ' | ')" }
    Write-Host "NET-01 bestanden; Protokolle: $basis"
} finally {
    Pop-Location
}
