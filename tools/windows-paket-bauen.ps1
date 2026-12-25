<# Baut aus dem geprüften Fat-JAR ein Windows-Paket mit gebündelter Laufzeit (MSI oder portables app-image).

   Startzeit (Q-04): Das Paket enthält das JAR im entpackten Spring-Boot-Layout
   (Anwendungs-JAR + lib/) statt der verschachtelten Fat-JAR-Struktur; Klassen
   laden dann direkt aus gewöhnlichen JARs. Gemessen auf dem Referenzrechner
   spart das gegenüber 3.1.0-rc.1 rund 0,9 Sekunden je Start. CDS-Archive
   brachten mit Java 21 hier nichts Verwertbares: Ein Anwendungsarchiv bindet sich
   an den absoluten Installationspfad, das Archiv der JDK-Klassen spart nicht
   messbar (Modultestbericht 9.4); der AOT-Cache aus Java 25 spart
   rund 1,2 s und übersteht das Verschieben, wurde aber nur untersucht und nicht übernommen
   (Modultestbericht 10.4).

   Native-Zugriff: JavaFX und sqlite-jdbc laden native Bibliotheken; ohne
   --enable-native-access warnt die Laufzeit ab Java 24 bei jedem Start (JEP 472). #>
param(
    [Parameter(Mandatory=$true)][string]$Jar,
    [Parameter(Mandatory=$true)][ValidateSet('msi', 'app-image')][string]$Typ,
    [Parameter(Mandatory=$true)][string]$Ziel
)
$ErrorActionPreference = 'Stop'
if (!(Get-Command jpackage -ErrorAction SilentlyContinue)) { throw 'JDK 25 mit jpackage im PATH erforderlich; eine reine Java-Laufzeit reicht nicht' }
$jarPfad = (Resolve-Path -LiteralPath $Jar).Path
$eingabe = Join-Path ([IO.Path]::GetTempPath()) ('faktura-paketeingabe-' + [guid]::NewGuid())
try {
    & java -Djarmode=tools -jar $jarPfad extract --destination $eingabe
    if ($LASTEXITCODE -ne 0) { throw 'Fat-JAR konnte nicht entpackt werden' }
    $hauptJar = [IO.Path]::GetFileName($jarPfad)
    if (!(Test-Path -LiteralPath (Join-Path $eingabe $hauptJar)) -or !(Test-Path -LiteralPath (Join-Path $eingabe 'lib'))) {
        throw 'Entpacktes Layout unvollständig (Anwendungs-JAR oder lib/ fehlt)'
    }

    # Module der gebündelten Laufzeit. jpackage 25 bindet Dienstmodule nicht mehr von selbst ein; ohne
    # jdk.localedata fehlt das deutsche Zahlenformat, Beträge erschienen als 1,234.56 statt 1.234,56.
    # Sobald --add-modules gesetzt ist, entfällt die Voreinstellung von jpackage, auch mit ALL-DEFAULT.
    # Deshalb steht sie hier ausgeschrieben. --bind-services scheidet aus: Es zieht jdk.jlink mit, und
    # das kann ein JDK ohne jmods (JEP 493, z. B. Temurin 25) nicht in eine Laufzeit übernehmen.
    $module = @(
        'java.se', 'java.smartcardio', 'jdk.accessibility', 'jdk.dynalink', 'jdk.httpserver',
        'jdk.incubator.vector', 'jdk.jartool', 'jdk.javadoc', 'jdk.jconsole', 'jdk.jshell', 'jdk.jsobject',
        'jdk.management.jfr', 'jdk.net', 'jdk.nio.mapmode', 'jdk.sctp', 'jdk.security.auth',
        'jdk.security.jgss', 'jdk.unsupported', 'jdk.unsupported.desktop', 'jdk.xml.dom',
        'jdk.localedata'
    )

    # jpackage verlangt eine rein numerische Version; ein RC (3.1.0-rc.1) wird zu "3.1.0"
    $version = ([xml](Get-Content pom.xml)).project.version -replace '-.*$', ''
    $argumente = @(
        '--type', $Typ, '--name', 'Faktura', '--app-version', $version,
        '--vendor', 'Lucas Strubel',
        '--description', 'Faktura - Desktop-Fakturierungsanwendung',
        '--input', $eingabe, '--main-jar', $hauptJar,
        '--java-options', '--enable-native-access=ALL-UNNAMED',
        '--add-modules', ($module -join ','),
        '--icon', 'installer/faktura.ico',
        '--dest', $Ziel
    )
    if ($Typ -eq 'msi') {
        $argumente += @('--win-menu', '--win-shortcut', '--win-per-user-install',
            '--win-upgrade-uuid', '6ff17f18-0f83-4f66-9b3b-2f5c1a4de0aa')
    }
    & jpackage @argumente
    if ($LASTEXITCODE -ne 0) { throw "jpackage ($Typ) fehlgeschlagen" }
} finally {
    if (Test-Path -LiteralPath $eingabe) { Remove-Item -LiteralPath $eingabe -Recurse -Force }
}
