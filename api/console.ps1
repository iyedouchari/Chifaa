param([switch]$StopOnly)
# Restart only the local background server launched for this workspace.
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
if(Test-Path -LiteralPath 'local-server.log'){
    $processId=[int](Get-Content -LiteralPath 'local-server.log' -First 1)
    $listener=Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue
    if($listener -and $listener.OwningProcess -eq $processId){
        $server=Get-CimInstance Win32_Process -Filter "ProcessId=$processId"
        if($server.Name -ne 'node.exe' -or $server.CommandLine.Trim() -notmatch 'src/server\.js$' -or $server.ExecutablePath -ne (Get-Command node.exe).Source){throw 'Autre serveur actif.'}
        $serverProcess=Get-Process -Id $processId -ErrorAction Stop
        Stop-Process -InputObject $serverProcess -ErrorAction Stop
        if(-not $serverProcess.WaitForExit(10000)){throw 'Le serveur precedent ne repond pas.'}
    }
    elseif ($StopOnly) { throw 'Le processus enregistre ne correspond pas au serveur sur le port 8080.' }
    Remove-Item -LiteralPath 'local-server.log'
}
if ($StopOnly) { return }
node src/server.js
