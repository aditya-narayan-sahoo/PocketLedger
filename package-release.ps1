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
    $unsigned = Get-ChildItem build\outputs\apk\release\*-unsigned.apk | Select-Object -First 1
    $signer = Join-Path $env:ANDROID_HOME 'build-tools\36.0.0\apksigner.bat'
    if (!$unsigned) { throw 'Missing unsigned release APK.' }
    $null = New-Item -ItemType Directory -Force -Path dist
    & $signer sign --ks $keyFile --ks-pass env:POCKET_LEDGER_SIGN_PASS --v4-signing-enabled false --out dist\PocketLedger.apk $unsigned.FullName
    if ($LASTEXITCODE) { throw 'APK signing failed.' }
    & $signer verify --verbose dist\PocketLedger.apk
    if ($LASTEXITCODE) { throw 'APK signature verification failed.' }
} finally {
    Remove-Item Env:POCKET_LEDGER_SIGN_PASS -ErrorAction SilentlyContinue
    Pop-Location
}
