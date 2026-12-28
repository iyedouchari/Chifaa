param([switch]$Verification)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

function Test-ChifaaPort([int]$Port) {
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $task = $client.ConnectAsync('127.0.0.1', $Port)
        return ($task.Wait(750) -and $client.Connected)
    } catch { return $false } finally { $client.Dispose() }
}

function Test-ChifaaApi {
    try {
        $api = Invoke-RestMethod 'http://127.0.0.1:8080/health' -TimeoutSec 3
        $db = Invoke-RestMethod 'http://127.0.0.1:8080/health/db' -TimeoutSec 5
        $texts = Invoke-RestMethod 'http://127.0.0.1:8080/api/v1/consents/texts' -TimeoutSec 3
        return ($api.status -eq 'ok' -and $db.status -eq 'ok' -and $db.tables -eq 23 -and $texts.version)
    } catch { return $false }
}

function Show-ChifaaReady {
    Write-Host '[OK] PostgreSQL chifaa - 23 tables' -ForegroundColor Green
    Write-Host '[OK] Backend Node.js et API - port 8080' -ForegroundColor Green
    Write-Host 'CHIFAA est pret. Dans Android Studio, lancez app sur CHIFAA_API_35.' -ForegroundColor Cyan
}

try {
    Write-Host 'CHIFAA - Verification du serveur local...'
    $node = (Get-Command node.exe -ErrorAction Stop).Source
    $config = Get-Content -LiteralPath '.env'
    if (-not ($config -match '^DATABASE_URL=.*@127\.0\.0\.1:55438/chifaa(?:\?|$)')) {
        throw 'Configuration locale de la base chifaa introuvable dans api/.env.'
    }
    if (-not (Test-ChifaaPort 55438)) {
        if ($Verification) { throw 'PostgreSQL est arrete.' }
        $line = $config | Where-Object { $_ -like '# pg_ctl*' } | Select-Object -First 1
        if ($line -notmatch '-D "([^"]+)"') { throw 'Chemin PostgreSQL absent de api/.env.' }
        $data = $Matches[1]
        $ctl = Join-Path $env:ProgramFiles 'PostgreSQL\17\bin\pg_ctl.exe'
        if (-not (Test-Path -LiteralPath (Join-Path $data 'PG_VERSION'))) {
            throw 'Donnees PostgreSQL introuvables. Aucune base ne sera recreee.'
        }
        Write-Host 'Demarrage de PostgreSQL...'
        & $ctl -D $data -l (Join-Path $data 'server.log') -o '-p 55438 -h 127.0.0.1' -w -t 60 start
        if ($LASTEXITCODE -ne 0 -and -not (Test-ChifaaPort 55438)) {
            throw 'Echec PostgreSQL. Consultez server.log dans le dossier des donnees.'
        }
    }
    if (Test-ChifaaPort 8080) {
        if (-not (Test-ChifaaApi)) { throw 'Le port 8080 est occupe, mais CHIFAA ne repond pas correctement.' }
        Show-ChifaaReady
        if ($Verification) { exit 0 }
        Write-Host 'Serveur deja actif. Les OTP apparaissent dans sa console.'
        if (Test-Path -LiteralPath 'local-server.log') {
            do {
                $choice = ([string](Read-Host 'Tapez 0 (zero) ou O puis Entree pour afficher les OTP ici (redemarre le serveur et interrompt les sessions equipe). Entree seule pour fermer')).Trim()
            } until ($choice -in @('0','O',''))
            if ($choice) {
                Write-Host 'Gardez cette fenetre ouverte pour recevoir les OTP.'
                & "$PSScriptRoot\console.ps1"
                throw 'Le serveur s''est arrete. Consultez les messages ci-dessus.'
            }
        } else { Read-Host 'Entree pour fermer cette fenetre' | Out-Null }
        exit 0
    }
    if ($Verification) { throw 'API arretee.' }
    Write-Host 'Demarrage du backend et de son API...'
    $server = Start-Process -FilePath $node -ArgumentList 'src/server.js' -WorkingDirectory $PSScriptRoot -NoNewWindow -PassThru
    $ready = $false
    for ($i=0; $i -lt 30; $i++) {
        Start-Sleep -Milliseconds 500
        if ($server.HasExited) { throw 'Le serveur a quitte. Consultez les messages ci-dessus.' }
        if ((Test-ChifaaPort 8080) -and (Test-ChifaaApi)) { $ready = $true; break }
    }
    if (-not $ready) {
        if (-not $server.HasExited) { $server.Kill() }
        throw 'Le serveur ne peut pas valider la connexion aux 23 tables.'
    }
    Show-ChifaaReady
    Write-Host 'Gardez cette fenetre ouverte pour le serveur et les codes OTP.'
    $server.WaitForExit()
    if ($server.ExitCode -ne 0) { throw 'Le serveur CHIFAA a ete interrompu.' }
} catch {
    Write-Host ("Erreur : " + $_.Exception.Message) -ForegroundColor Red
    exit 1
}
