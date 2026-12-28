param([ValidateSet('equipe.admin','equipe.data','equipe.clinique','equipe.securite','equipe.contenu')][string]$Login)
$ErrorActionPreference = 'Stop'
$location = Get-Location
Set-Location -LiteralPath $PSScriptRoot
$file = Join-Path $PSScriptRoot '.env.demo.xml'
if (!(Test-Path -LiteralPath $file)) {
    if ($Login) { throw 'Initialisez la demonstration sur ce poste' }
    $protected = @{}
    foreach ($login in 'equipe.admin','equipe.data','equipe.clinique','equipe.securite','equipe.contenu') {
        $value = node -p "require('node:crypto').randomBytes(18).toString('base64url')"
        if ($LASTEXITCODE) { throw 'Generation impossible' }
        $protected[$login] = ConvertTo-SecureString $value -AsPlainText -Force
    }
    $protected | Export-Clixml -LiteralPath $file -NoClobber
}
$credentials = Import-Clixml -LiteralPath $file
if (!$credentials.ContainsKey('equipe.admin')) {
    $generated = node -p "require('node:crypto').randomBytes(18).toString('base64url')"
    if ($LASTEXITCODE) { throw 'Generation impossible' }
    $credentials['equipe.admin'] = ConvertTo-SecureString $generated -AsPlainText -Force
    $credentials | Export-Clixml -LiteralPath $file
}
if ($Login) {
    Set-Location $location
    return [PSCredential]::new($Login,$credentials[$Login]).GetNetworkCredential().Password
}
$plain = @{}
foreach ($login in $credentials.Keys) {
    $plain[$login] = [PSCredential]::new($login,$credentials[$login]).GetNetworkCredential().Password
}
$plain | ConvertTo-Json -Compress | node demo-local.js
$status = $LASTEXITCODE
Set-Location $location
exit $status
