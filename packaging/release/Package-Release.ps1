[CmdletBinding()]
param([string]$ProjectRoot)
if (-not $ProjectRoot) {
    $ProjectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
}
$ErrorActionPreference = 'Stop'
$version = '0.4.0'
$root = (Resolve-Path -LiteralPath $ProjectRoot).Path
$assets = Join-Path $PSScriptRoot 'release-assets'
$installerName = "EquipmentLending-$version.exe"
$installer = Join-Path $root "dist\windows-package\installer\$installerName"
if (!(Test-Path -LiteralPath $installer -PathType Leaf)) { throw "Installer missing: $installer" }
if ((Get-Item -LiteralPath $installer).Length -lt 1MB) { throw 'Installer is unexpectedly small.' }
$required = @('START-HERE.txt','UPGRADE-DATABASE.txt','RELEASE-NOTES.txt','003_auto_loan_ids.sql','004_auto_invoice_ids.sql','Equipment_Lending_User_Manual.pdf','Equipment_Lending_Demo_CSV.zip')
 $migrations = @('005_equipment_qr_tokens.sql','006_immutable_qr_tokens.sql','007_qr_identity_registry.sql')
foreach ($name in $migrations) { if (!(Test-Path -LiteralPath (Join-Path $root "database\migrations\$name") -PathType Leaf)) { throw "Missing migration: $name" } }
foreach ($name in $required) { if (!(Test-Path -LiteralPath (Join-Path $assets $name) -PathType Leaf)) { throw "Missing release asset: $name" } }
$out = Join-Path $root 'dist\release'
$folder = Join-Path $out "EquipmentLending-$version"
$zip = "$folder.zip"
if ((Test-Path -LiteralPath $folder) -or (Test-Path -LiteralPath $zip)) { throw "Release already exists. Move the previous folder and ZIP aside before rerunning: $folder" }
New-Item -ItemType Directory -Path $folder -Force | Out-Null
Copy-Item -LiteralPath $installer -Destination $folder
foreach ($name in $required) { Copy-Item -LiteralPath (Join-Path $assets $name) -Destination $folder }
foreach ($name in $migrations) { Copy-Item -LiteralPath (Join-Path $root "database\migrations\$name") -Destination $folder }
Get-ChildItem -LiteralPath $folder -File | Sort-Object Name | ForEach-Object { '{0}  {1}' -f (Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash.ToLowerInvariant(), $_.Name } | Set-Content -LiteralPath (Join-Path $folder 'SHA256SUMS.txt') -Encoding ASCII
Compress-Archive -LiteralPath $folder -DestinationPath $zip -CompressionLevel Optimal
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive = [System.IO.Compression.ZipFile]::OpenRead($zip)
try {
  $actual = @($archive.Entries | Where-Object { $_.Name } | ForEach-Object { $_.Name } | Sort-Object)
  $expected = @($required + $migrations + $installerName + 'SHA256SUMS.txt' | Sort-Object)
  if (Compare-Object $expected $actual) { throw 'ZIP contents differ from expected release files.' }
} finally { $archive.Dispose() }
$hash = (Get-FileHash -LiteralPath $zip -Algorithm SHA256).Hash.ToLowerInvariant()
"$hash  $(Split-Path -Leaf $zip)" | Set-Content -LiteralPath "$zip.sha256" -Encoding ASCII
Write-Host "Release archive: $zip"
Write-Host "SHA-256: $hash"
Get-ChildItem -LiteralPath $folder -File | Select-Object Name,Length


