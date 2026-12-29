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

function Stop-ChifaaDatabase {
    & $ctl -D $data -m fast -w stop
    if ($LASTEXITCODE -ne 0) { throw "Echec de l'arret PostgreSQL. Consultez $PSScriptRoot\postgresql.log." }
    Write-Host '[OK] CHIFAA et PostgreSQL arretes.'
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
    $line = $config | Where-Object { $_ -like '# pg_ctl*' } | Select-Object -First 1
    if ($line -notmatch '-D "([^"]+)"') { throw 'Chemin PostgreSQL absent de api/.env.' }
    $data = $Matches[1]
    $ctl = Join-Path $env:ProgramFiles 'PostgreSQL\17\bin\pg_ctl.exe'
    if (-not (Test-Path -LiteralPath (Join-Path $data 'PG_VERSION'))) {
        throw 'Donnees PostgreSQL introuvables. Aucune base ne sera recreee.'
    }
    if (-not (Test-ChifaaPort 55438)) {
        if ($Verification) { throw 'PostgreSQL est arrete.' }
        $log = Join-Path $PSScriptRoot 'postgresql.log'
        & $ctl -D $data status | Out-Null
        $status = $LASTEXITCODE
        $pidFile = Join-Path $data 'postmaster.pid'
        $running = $false
        if (Test-Path -LiteralPath $pidFile) {
            $postgresId = Get-Content -LiteralPath $pidFile -First 1 -ErrorAction SilentlyContinue
            if ($postgresId -match '^[1-9][0-9]*$') {
                $running = (Get-Process -Id $postgresId -ErrorAction SilentlyContinue).ProcessName -eq 'postgres'
            }
        }
        if ($running -or (Test-ChifaaPort 55438)) {
            Write-Host 'PostgreSQL est en cours de demarrage...'
        } elseif ($status -in @(0,3)) {
            # PostgreSQL checks any leftover PID file itself after an interruption.
            Write-Host 'Demarrage de PostgreSQL...'
            # Keep the server's output out of a PowerShell capture pipe.
            & $ctl -D $data -l $log -o '-p 55438 -h 127.0.0.1' -s -W start
            if ($LASTEXITCODE -ne 0 -and -not (Test-ChifaaPort 55438)) {
                throw "Echec PostgreSQL. Consultez $log."
            }
        } else {
            throw "Impossible de verifier PostgreSQL dans $data."
        }
        $deadline = [DateTime]::UtcNow.AddSeconds(90)
        while (-not (Test-ChifaaPort 55438)) {
            if ([DateTime]::UtcNow -ge $deadline) { throw "PostgreSQL indisponible. Consultez $log." }
            Start-Sleep -Milliseconds 500
        }
    }
    if (Test-ChifaaPort 8080) {
        if (-not (Test-ChifaaApi)) { throw 'Le port 8080 est occupe, mais CHIFAA ne repond pas correctement.' }
        Show-ChifaaReady
        if ($Verification) { exit 0 }
        Write-Host 'Serveur deja actif. Les OTP apparaissent dans sa console.'
        if (-not (Test-Path -LiteralPath 'local-server.log')) {
            throw 'Impossible de verifier le processus CHIFAA. Utilisez sa console pour l''arreter.'
        }
        do {
            $choice = ([string](Read-Host 'Q pour arreter le backend et PostgreSQL, 0 ou O pour relancer le backend ici et afficher les OTP (interrompt les sessions equipe), Entree seule pour fermer la fenetre')).Trim()
        } until ($choice -in @('0','O','Q',''))
        if (-not $choice) { exit 0 }
        & "$PSScriptRoot\console.ps1" -StopOnly
        if ($choice -eq 'Q') {
            Stop-ChifaaDatabase
            exit 0
        }
    } elseif ($Verification) {
        throw 'API arretee.'
    }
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
    Set-Content -LiteralPath 'local-server.log' -Value $server.Id -Encoding Ascii
    Write-Host 'Gardez cette fenetre ouverte pour le serveur et les codes OTP.'
    do {
        $choice = ([string](Read-Host 'Tapez Q puis Entree pour arreter le backend et PostgreSQL')).Trim()
    } until ($choice -eq 'Q' -or $server.HasExited)
    if (-not $server.HasExited) {
        $server.Kill()
        if (-not $server.WaitForExit(10000)) { throw 'Le backend ne repond pas.' }
    }
    if ((Get-Content -LiteralPath 'local-server.log' -First 1 -ErrorAction SilentlyContinue) -eq $server.Id) {
        Remove-Item -LiteralPath 'local-server.log'
    }
    if (-not (Test-ChifaaPort 8080)) { Stop-ChifaaDatabase }
} catch {
    Write-Host ("Erreur : " + $_.Exception.Message) -ForegroundColor Red
    exit 1
}
