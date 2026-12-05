# Update only the SQL dump used for new installations; never execute it on a database.
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$ErrorActionPreference = 'Stop'
$schema = Join-Path $ProjectRoot 'database\schema.sql'
if (!(Test-Path -LiteralPath $schema -PathType Leaf)) { throw 'database/schema.sql is missing.' }
$text = [IO.File]::ReadAllText($schema)
$pattern = '(?ms)^CREATE TABLE `loans` \(\r?\n(?<body>.*?)^\) ENGINE=InnoDB[^;]*;'
$matches = [regex]::Matches($text, $pattern)
if ($matches.Count -ne 1) { throw 'Expected exactly one loans table definition. No SQL files were changed.' }
$m = $matches[0]
$body = $m.Groups['body'].Value
$idNew = '(?im)^[ \t]*`id`[ \t]+int[ \t]+NOT NULL[ \t]+AUTO_INCREMENT[ \t]*,[ \t]*\r?$'
# Permit either CRLF or LF without consuming the newline.
$idOld = '(?im)^([ \t]*`id`[ \t]+int[ \t]+NOT NULL)([ \t]*,)[ \t]*(?=\r?$)'
$check = '(?im)^[ \t]*CONSTRAINT `loans_chk_1` CHECK \(\(`id` > 0\)\),[ \t]*\r?\n'
if ([regex]::IsMatch($body, $idNew) -and $body -notmatch '`loans_chk_1`') {
    Write-Host 'Loan schema already updated.'
} else {
    if ([regex]::Matches($body,$idOld).Count -ne 1 -or [regex]::Matches($body,$check).Count -ne 1) {
        throw 'Unexpected loans definition or check constraint. No SQL files were changed.'
    }
    $updated = [regex]::Replace($body,$idOld,'$1 AUTO_INCREMENT$2')
    $updated = [regex]::Replace($updated,$check,'')
    if (![regex]::IsMatch($updated,$idNew) -or $updated -match '`loans_chk_1`') { throw 'Schema validation failed.' }
    $g = $m.Groups['body']
    $text = $text.Substring(0,$g.Index) + $updated + $text.Substring($g.Index+$g.Length)
    [IO.File]::WriteAllText($schema,$text,(New-Object System.Text.UTF8Encoding($false)))
    Write-Host 'Updated loan ID definition for new databases.'
}
$resource = Join-Path $ProjectRoot 'src\main\resources\setup'
New-Item -ItemType Directory -Path $resource -Force | Out-Null
Copy-Item -LiteralPath $schema -Destination (Join-Path $resource 'schema.sql') -Force
Write-Host 'Bundled setup schema synchronized. Existing databases were NOT modified.'

