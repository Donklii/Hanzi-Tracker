# Gera o pacote AAR do núcleo Go compartilhado (`nucleo/ponteandroid`) para o app Android.
$ErrorActionPreference = 'Stop'

$raiz = Split-Path -Parent $PSScriptRoot
$pastaNucleo = Join-Path $raiz 'nucleo'
$pastaLibs = Join-Path $raiz 'app_android\app\libs'
$caminhoSaida = Join-Path $pastaLibs 'nucleo.aar'

function Resolver-Ndk {
    if ($env:ANDROID_NDK_HOME -and (Test-Path $env:ANDROID_NDK_HOME)) {
        return $env:ANDROID_NDK_HOME
    }

    $sdk = $env:ANDROID_HOME
    if (-not $sdk -and $env:LOCALAPPDATA) {
        $padrao = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
        if (Test-Path $padrao) { $sdk = $padrao }
    }

    if ($sdk) {
        $pastaNdk = Join-Path $sdk 'ndk'
        if (Test-Path $pastaNdk) {
            $maisRecente = Get-ChildItem -Path $pastaNdk -Directory | Sort-Object Name -Descending | Select-Object -First 1
            if ($maisRecente) {
                return $maisRecente.FullName
            }
        }
    }
    return $null
}

$gomobile = Get-Command gomobile -ErrorAction SilentlyContinue
if (-not $gomobile) {
    Write-Error "gomobile não encontrado no PATH. Instale com: go install golang.org/x/mobile/cmd/gomobile@latest && gomobile init"
    exit 1
}

$ndk = Resolver-Ndk
if (-not $ndk) {
    Write-Error "Android NDK não encontrado. Instale o NDK pelo Android Studio (SDK Manager -> SDK Tools -> NDK) ou defina ANDROID_NDK_HOME."
    exit 1
}

$env:ANDROID_NDK_HOME = $ndk
New-Item -ItemType Directory -Force -Path $pastaLibs | Out-Null

Write-Host "Compilando nucleo.aar (arm64, amd64) usando NDK: $ndk"
Push-Location $pastaNucleo
try {
    & $gomobile.Source bind -target=android/arm64,android/amd64 -androidapi 24 -o $caminhoSaida ./ponteandroid
    if ($LASTEXITCODE -ne 0) {
        exit $LASTEXITCODE
    }
} finally {
    Pop-Location
}

Write-Host "AAR gerado com sucesso em: $caminhoSaida"
