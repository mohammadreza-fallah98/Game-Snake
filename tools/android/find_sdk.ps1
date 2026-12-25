# Prints the Android SDK folder (the first candidate that has adb), or nothing.
# Run from the project root.
$candidates = @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT)
if (Test-Path local.properties) {
    $line = Select-String -Path local.properties -Pattern '^sdk\.dir=(.+)$' | Select-Object -First 1
    if ($line) { $candidates += ($line.Matches[0].Groups[1].Value -replace '\\(.)', '$1') }
}
$config = Join-Path $env:USERPROFILE '.claude\fallah.config.json'
if (Test-Path $config) { $candidates += (Get-Content $config -Raw | ConvertFrom-Json).androidSdk }
$candidates += Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$candidates | Where-Object { $_ -and (Test-Path (Join-Path $_ 'platform-tools\adb.exe')) } | Select-Object -First 1
