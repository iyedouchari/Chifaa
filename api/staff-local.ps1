param(
 [switch]$Initialize,
 [ValidateSet('donnees','clinique','securite','contenu')][string]$Login
)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$file=Join-Path $PSScriptRoot '.env.staff.xml'
if($Initialize){
    if(Test-Path -LiteralPath $file){throw 'Les comptes locaux sont deja configures.'}
    $plain=@{}
    $protected=@{}
    foreach($name in 'donnees','clinique','securite','contenu'){
        $value=node -p "require('crypto').randomBytes(24).toString('base64url')"
        if($LASTEXITCODE){throw 'Generation impossible'}
        $plain[$name]=$value
        $protected[$name]=ConvertTo-SecureString -String $value -AsPlainText -Force
    }
    $protected | Export-Clixml -LiteralPath $file -NoClobber
    $plain | ConvertTo-Json -Compress | node admin.js init-staff
    if($LASTEXITCODE){
        Remove-Item -LiteralPath $file
        throw 'Creation des comptes impossible. Aucun compte existant remplace.'
    }
    Write-Output 'Comptes locaux crees. Les acces sont proteges par le compte Windows.'
}elseif($Login){
    $saved=Import-Clixml -LiteralPath $file
    $credential=[PSCredential]::new($Login,$saved[$Login])
    Write-Output $credential.GetNetworkCredential().Password
}else{
    Write-Output 'Utilisation : .\staff-local.ps1 -Login contenu'
}