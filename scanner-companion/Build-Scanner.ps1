$ErrorActionPreference = "Stop"

$jdk = Get-ChildItem -Path @(
    "$env:LOCALAPPDATA\Programs\Eclipse Adoptium",
    "C:\Program Files\Eclipse Adoptium"
) -Directory -Filter "jdk-17*" -ErrorAction SilentlyContinue |
    Select-Object -First 1

if (-not $jdk) {
    throw "JDK 17 not found."
}

$env:JAVA_HOME = $jdk.FullName
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:Path"

Set-Location $PSScriptRoot

Write-Host "Android build environment:" -ForegroundColor Cyan

java -version

& .\gradlew.bat "-Dorg.gradle.java.home=$($jdk.FullName)" assembleDebug

if ($LASTEXITCODE -ne 0) {
    throw "Android build failed."
}

Write-Host "APK successfully built." -ForegroundColor Green