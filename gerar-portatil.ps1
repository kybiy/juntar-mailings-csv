# Gera a versao portatil em dist\ (pasta e ZIP). O Java vai junto.
# Uso: powershell -ExecutionPolicy Bypass -File gerar-portatil.ps1 [-SemCompilar]
param([switch]$SemCompilar)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$nome = 'JuntarMailings'
$jar = 'mailing-merger-1.0.0.jar'

$javac = Get-Command javac -ErrorAction SilentlyContinue
if ($javac) { $env:JAVA_HOME = Split-Path (Split-Path $javac.Source) }
if (-not $env:JAVA_HOME) { throw 'JDK 17 ou mais recente nao encontrado.' }

if (-not $SemCompilar) {
    $mvn = (Get-Command mvn -ErrorAction SilentlyContinue).Source
    if (-not $mvn) { $mvn = "$env:ProgramFiles\Apache NetBeans\java\maven\bin\mvn.cmd" }
    & $mvn -q package
    if ($LASTEXITCODE -ne 0) { throw 'Falha ao compilar.' }
}

$entrada = 'target\portatil'
if (Test-Path $entrada) { Remove-Item $entrada -Recurse -Force }
New-Item -ItemType Directory $entrada | Out-Null
Copy-Item "target\$jar" $entrada
if (Test-Path "dist\$nome") { Remove-Item "dist\$nome" -Recurse -Force }

& "$env:JAVA_HOME\bin\jpackage.exe" --type app-image --name $nome --dest dist `
    --input $entrada --main-jar $jar --main-class br.com.mailingmerger.MailingMergerApp `
    --icon empacotamento\icone.ico --app-version 1.0.0 `
    --add-modules java.base,java.desktop,java.sql `
    --jlink-options '--strip-debug --no-header-files --no-man-pages' `
    --java-options '--enable-native-access=ALL-UNNAMED'
if ($LASTEXITCODE -ne 0) { throw 'Falha ao gerar o executavel.' }

Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = Join-Path $PSScriptRoot "dist\$nome-portatil.zip"
if (Test-Path $zip) { Remove-Item $zip -Force }
[IO.Compression.ZipFile]::CreateFromDirectory("$PSScriptRoot\dist\$nome", $zip, 'Optimal', $true)
Write-Host "Pronto: $zip"
