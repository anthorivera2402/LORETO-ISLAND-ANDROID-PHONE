<#
.SYNOPSIS
Genera una llave de firma Android (release.jks) consistente para compilar local y en GitHub Actions.
#>
param(
    [string]$Alias = "loreto-island-release",
    [string]$DName = "CN=Anthony, OU=LoretoIsland, O=Wholefit, L=Caracas, ST=DC, C=VE"
)

$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $PSScriptRoot
$keystorePath = Join-Path $projectRoot "release.jks"
$propsPath = Join-Path $projectRoot "keystore.properties"
$keytool = "C:\Users\Antho\.gemini\antigravity\scratch\jdk17\jdk-17.0.21.1+2\bin\keytool.exe"

if (-not (Test-Path $keytool)) {
    throw "No se encontró keytool en $keytool"
}

if (Test-Path $keystorePath) {
    Write-Warning "Ya existe release.jks en $keystorePath. Si lo sobrescribes, perderás compatibilidad con instalaciones previas."
    $confirm = Read-Host "Escribe 'SI' para continuar o presiona Enter para cancelar"
    if ($confirm -ne "SI") { exit 0 }
    Remove-Item $keystorePath -Force
}

$securePass = Read-Host "Crea una contraseña fuerte para tu Keystore (mín. 8 caracteres)" -AsSecureString
$bstr = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePass)
$plainPass = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr)

if ($plainPass.Length -lt 8) {
    throw "La contraseña debe tener al menos 8 caracteres."
}

& $keytool -genkeypair `
    -v `
    -keystore $keystorePath `
    -keyalg RSA `
    -keysize 4096 `
    -validity 10000 `
    -alias $Alias `
    -storepass $plainPass `
    -keypass $plainPass `
    -dname $DName

@"
storeFile=release.jks
storePassword=$plainPass
keyAlias=$Alias
keyPassword=$plainPass
"@ | Set-Content -Path $propsPath -Encoding UTF8

$base64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes($keystorePath))
$base64 | Set-Clipboard

Write-Host ""
Write-Host "=== KEYSTORE GENERADO CORRECTAMENTE ===" -ForegroundColor Green
Write-Host "1. Archivo local: $keystorePath (ignorado por Git)"
Write-Host "2. Config local:  $propsPath (ignorado por Git)"
Write-Host "3. KEYSTORE_BASE64 fue COPIADO A TU PORTAPAPELES." -ForegroundColor Cyan
Write-Host ""
Write-Host "Configura estos 4 Secrets en tu repo de GitHub (Settings -> Secrets and variables -> Actions):" -ForegroundColor Yellow
Write-Host "  - KEYSTORE_BASE64   : (pega desde tu portapapeles)"
Write-Host "  - KEYSTORE_PASSWORD : (la contraseña que acabas de crear)"
Write-Host "  - KEY_ALIAS         : $Alias"
Write-Host "  - KEY_PASSWORD      : (la misma contraseña)"
Write-Host ""
Write-Host "IMPORTANTE: Guarda una copia de respaldo de release.jks y su contraseña en un lugar seguro." -ForegroundColor Magenta
