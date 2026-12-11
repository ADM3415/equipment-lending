[CmdletBinding()]
param(
    [ValidateSet('AppImage','Installer')][string]$Stage = 'AppImage',
    [string]$Version = '0.4.0',
    [string]$IconPath = ''
)
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $ProjectRoot
if ($env:OS -ne 'Windows_NT') { throw 'Run this script on Windows.' }
if (!(Test-Path -LiteralPath 'pom.xml')) { throw 'Place this script in your Maven project root, next to pom.xml.' }
if ($Version -notmatch '^\d+\.\d+\.\d+$') { throw 'Use a numeric version such as 0.3.0.' }
$name = 'EquipmentLending'
if (!$IconPath) { $IconPath = Join-Path $ProjectRoot 'packaging\EquipmentLending.ico' }
if (!(Test-Path -LiteralPath $IconPath)) { throw 'Application icon is missing.' }
$mainClass = 'org.example.equipmentlending.ui.StaffDashboard'
$root = Join-Path $ProjectRoot 'dist\windows-package'
$inputDir = Join-Path $root 'input'
$imageDir = Join-Path $root 'image'
$appImage = Join-Path $imageDir $name
$installerDir = Join-Path $root 'installer'
$upgradeId = '2499327a-4eaf-4e44-b342-9df99cd6a865'
function Invoke-Checked([string]$Exe, [string[]]$Arguments) {
    & $Exe @Arguments
    if ($LASTEXITCODE -ne 0) { throw "Command failed: $Exe (exit $LASTEXITCODE)" }
}
if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\jpackage.exe'))) {
    $jpackage = Join-Path $env:JAVA_HOME 'bin\jpackage.exe'
} else {
    $jpackage = (Get-Command jpackage.exe -ErrorAction Stop).Source
}
$jversion = (& $jpackage --version | Out-String).Trim()
if ($LASTEXITCODE -ne 0 -or $jversion -notmatch '^(\d+)') { throw 'Cannot determine JDK version.' }
if ([int]$Matches[1] -lt 25) { throw "JDK 25 or newer is needed. Found $jversion." }
if ($Stage -eq 'AppImage') {
    if (Test-Path -LiteralPath $appImage) { Remove-Item -LiteralPath $appImage -Recurse -Force }
    if (Test-Path -LiteralPath $inputDir) { Remove-Item -LiteralPath $inputDir -Recurse -Force }
    $schemaResource = Join-Path $ProjectRoot 'src\main\resources\setup'
    New-Item -ItemType Directory -Path $schemaResource -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $ProjectRoot 'database\schema.sql') -Destination (Join-Path $schemaResource 'schema.sql') -Force
    $maven = 'C:\tools\apache-maven-3.9.16\bin\mvn.cmd'
    if (!(Test-Path -LiteralPath $maven)) { $maven = (Get-Command mvn.cmd -ErrorAction Stop).Source }
    # Use the same JDK for Maven and packaging.
    $env:JAVA_HOME = Split-Path -Parent (Split-Path -Parent $jpackage)
    $env:Path = (Join-Path $env:JAVA_HOME 'bin') + ';' + $env:Path
    Invoke-Checked $maven @('clean','package','-Dmaven.test.skip=true')
    New-Item -ItemType Directory -Path $inputDir,$imageDir -Force | Out-Null
    Invoke-Checked $maven @('org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy-dependencies','-DincludeScope=runtime',"-DoutputDirectory=$inputDir")
    $jars = @(Get-ChildItem -LiteralPath (Join-Path $ProjectRoot 'target') -File -Filter 'equipment-lending-*.jar' | Where-Object { $_.Name -notmatch '-(sources|javadoc|tests)\.jar$' })
    if ($jars.Count -ne 1) { throw 'Expected exactly one equipment-lending application JAR under target.' }
    Copy-Item -LiteralPath $jars[0].FullName -Destination $inputDir
    $jarTool = Join-Path $env:JAVA_HOME 'bin\jar.exe'
    $entries = & $jarTool tf $jars[0].FullName
    if ($LASTEXITCODE -ne 0 -or $entries -notcontains 'org/example/equipmentlending/ui/StaffDashboard.class') { throw 'The application JAR does not contain StaffDashboard.' }
    foreach ($entry in @('scanner/scanner-companion.apk','scanner/version.properties','setup/schema.sql')) {
        if ($entries -notcontains $entry) { throw "Missing bundled resource: $entry" }
    }
    if (!(Test-Path -LiteralPath (Join-Path $inputDir 'jSerialComm-2.11.4.jar'))) { throw 'Bluetooth dependency missing.' }
    $jpArgs = @('--type','app-image','--name',$name,'--app-version',$Version,'--input',$inputDir,'--dest',$imageDir,'--main-jar',$jars[0].Name,'--main-class',$mainClass,'--java-options','-Dcom.mysql.cj.disableAbandonedConnectionCleanup=true','--java-options','--enable-native-access=ALL-UNNAMED','--add-modules','java.desktop,java.sql,java.naming,java.management,java.logging,java.security.jgss,java.security.sasl,java.xml,java.net.http,java.prefs,jdk.crypto.ec,jdk.unsupported,jdk.charsets,jdk.localedata')
    if ($IconPath) { $jpArgs += @('--icon',(Resolve-Path -LiteralPath $IconPath).Path) }
    Invoke-Checked $jpackage $jpArgs
    Set-Content -LiteralPath (Join-Path $root 'version.txt') -Value $Version -Encoding ASCII
    Write-Host "Portable application created: $appImage\$name.exe"
    Write-Host 'Test this launcher before creating the installer. The entire application image folder is required.'
} else {
    if (!(Test-Path -LiteralPath (Join-Path $appImage "$name.exe"))) { throw 'Build and test the AppImage stage first.' }
    $builtVersion = (Get-Content -LiteralPath (Join-Path $root 'version.txt') -Raw).Trim()
    if ($Version -ne $builtVersion) { throw "Version mismatch. Rebuild AppImage or use -Version $builtVersion." }
    $dotnetTools = Join-Path $env:USERPROFILE '.dotnet\tools'
    if (Test-Path -LiteralPath $dotnetTools) { $env:Path += ";$dotnetTools" }
    if (!(Get-Command wix.exe -ErrorAction SilentlyContinue) -and (!(Get-Command candle.exe -ErrorAction SilentlyContinue) -or !(Get-Command light.exe -ErrorAction SilentlyContinue))) { throw 'WiX is required. Install WiX and ensure wix.exe (or candle.exe and light.exe) is on PATH.' }
    New-Item -ItemType Directory -Path $installerDir -Force | Out-Null
    $jpArgs = @('--type','exe','--name',$name,'--app-version',$Version,'--app-image',$appImage,'--dest',$installerDir,'--description','Equipment Lending Staff Management System','--win-per-user-install','--win-dir-chooser','--win-shortcut','--win-shortcut-prompt','--win-menu','--win-menu-group','Equipment Lending','--win-upgrade-uuid',$upgradeId)
    # The installer uses the icon embedded in the branded application image.
    $jpArgs += @('--verbose')
    Invoke-Checked $jpackage $jpArgs
    Get-ChildItem -LiteralPath $installerDir -Filter '*.exe' | Select-Object FullName,Length
}

