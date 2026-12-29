param([ValidateSet('Run','Setup','Start','Test','DeviceTest','Logs','Build')]$Action='Run')
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
if (!$env:ANDROID_HOME) { $env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk" }
if (!$env:GRADLE_USER_HOME -and (Test-Path "$HOME/.gradle-chifaa")) { $env:GRADLE_USER_HOME="$HOME/.gradle-chifaa" }
$sdk=$env:ANDROID_HOME
$bin="$sdk\cmdline-tools\19.0\bin"
$adb="$sdk\platform-tools\adb.exe"
$emu="$sdk\emulator\emulator.exe"
$name='CHIFAA_API_35'
$image='system-images;android-35;google_apis;x86_64'
function Assert-Success { if ($LASTEXITCODE) { throw "Command failed ($LASTEXITCODE)" } }
if ($Action -eq 'Test') { .\gradlew.bat testDebugUnitTest; exit $LASTEXITCODE }
if ($Action -eq 'Build') { .\gradlew.bat assembleDebug; exit $LASTEXITCODE }
$availableDevices = @(& $emu -list-avds)
Assert-Success
if ($name -notin $availableDevices -and 'CHIFAA' -in $availableDevices) {
    $name = 'CHIFAA'
}
if ($name -notin $availableDevices) {
    & "$bin\sdkmanager.bat" $image
    Assert-Success
    'no' | & "$bin\avdmanager.bat" create avd -n $name -k $image -d pixel_6
    Assert-Success
}
if ($Action -eq 'Setup') { return }
function Find-ChifaaDevice {
    foreach ($line in (& $adb devices)) {
        if ($line -match '^(emulator-\d+)\s+device$') {
            $id=$Matches[1]
            if ($name -in @(& $adb -s $id emu avd name)) { return $id }
        }
    }
}
$serial=Find-ChifaaDevice
if (!$serial) {
    Start-Process -FilePath $emu -ArgumentList '-avd',$name
    Write-Host 'Waiting for Android to boot...'
}
$deadline=(Get-Date).AddMinutes(5)
do {
    if ((Get-Date) -gt $deadline) { throw 'Emulator boot timed out. Check the emulator window.' }
    if (!$serial) { Start-Sleep 3; $serial=Find-ChifaaDevice }
    if ($serial -and ((& $adb -s $serial shell getprop sys.boot_completed) -eq '1')) { break }
    Start-Sleep 2
} while ($true)
$env:ANDROID_SERIAL=$serial
switch ($Action) {
    'Logs' { & $adb -s $serial logcat }
    'DeviceTest' { .\gradlew.bat connectedDebugAndroidTest }
    'Run' {
        .\gradlew.bat assembleDebug
        Assert-Success
        & $adb -s $serial install -r app\build\outputs\apk\debug\app-debug.apk
        Assert-Success
        & $adb -s $serial shell am start -W -n com.example.chifaa/.MainActivity
    }
    'Start' { return }
}
Assert-Success

