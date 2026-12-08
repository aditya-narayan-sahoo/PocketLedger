$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    if (!$env:ANDROID_HOME -or !$env:JAVA_HOME) { throw 'Set ANDROID_HOME and JAVA_HOME before building.' }
    & .\gradlew.bat assembleRelease
    if ($LASTEXITCODE) { throw 'Android release build failed.' }

    $signingDir = Join-Path $env:LOCALAPPDATA 'PocketLedgerSigning'
    $null = New-Item -ItemType Directory -Force -Path $signingDir
    $secretFile = Join-Path $signingDir 'password.dpapi'
    $keyFile = Join-Path $signingDir 'release.p12'
    if (!(Test-Path $secretFile)) {
        if (Test-Path $keyFile) { throw 'Restore the signing password for the existing key.' }
        $bytes = New-Object byte[] 32
        $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
        try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
        ConvertTo-SecureString ([Convert]::ToBase64String($bytes)) -AsPlainText -Force | ConvertFrom-SecureString | Set-Content $secretFile
    }
    $secure = Get-Content $secretFile | ConvertTo-SecureString
    $env:POCKET_LEDGER_SIGN_PASS = ([System.Net.NetworkCredential]::new('', $secure)).Password
    if (!(Test-Path $keyFile)) {
        & "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -keystore $keyFile -storetype PKCS12 -storepass:env POCKET_LEDGER_SIGN_PASS -keypass:env POCKET_LEDGER_SIGN_PASS -alias ledger -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Pocket Ledger Personal'
        if ($LASTEXITCODE) { throw 'Signing key generation failed.' }
    }
    $outputDir = 'build\outputs\apk\release'
    $metadata = Get-Content (Join-Path $outputDir 'output-metadata.json') -Raw | ConvertFrom-Json
    $signer = Join-Path $env:ANDROID_HOME 'build-tools\36.0.0\apksigner.bat'
    $null = New-Item -ItemType Directory -Force -Path dist
    foreach ($abi in @('universal','arm64-v8a')) {
        $output = @($metadata.elements | Where-Object {
            if ($abi -eq 'universal') { $_.filters.Count -eq 0 }
            else { $_.filters.value -contains $abi }
        })
        if ($output.Count -ne 1) { throw "Missing or ambiguous release output for $abi." }
        $dest = if ($abi -eq 'universal') { 'dist\PocketLedger.apk' } else { 'dist\PocketLedger-arm64.apk' }
        & $signer sign --ks $keyFile --ks-pass env:POCKET_LEDGER_SIGN_PASS --v4-signing-enabled false --out $dest (Join-Path $outputDir $output[0].outputFile)
        if ($LASTEXITCODE) { throw "APK signing failed for $abi." }
        & $signer verify --verbose $dest
        if ($LASTEXITCODE) { throw "APK verification failed for $abi." }
    }
} finally {
    Remove-Item Env:POCKET_LEDGER_SIGN_PASS -ErrorAction SilentlyContinue
    Pop-Location
}
