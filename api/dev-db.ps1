# Isolated local application cluster. Never targets the system service.
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$env:Path="C:\Program Files\PostgreSQL\17\bin;$env:Path"
function Invoke-CheckedTool { & $args[0] @($args[1..($args.Count-1)]); if ($LASTEXITCODE) { throw "Failed: $($args[0])" } }
if (Test-Path .env) { throw "Existing .env preserved" }
function New-DemoKey { node -p "require('crypto').randomBytes(32).toString('hex')" }
$password=New-DemoKey
$dir="$env:LOCALAPPDATA\chifaa-local-$(New-DemoKey)"
$password | Set-Content -Encoding ascii demo.pw
try { Invoke-CheckedTool initdb -D $dir -U chifaa -A scram-sha-256 --pwfile=demo.pw -E UTF8 --locale=C } finally { Remove-Item -LiteralPath demo.pw }
Invoke-CheckedTool pg_ctl -D $dir -l "$dir\server.log" -o "-p 55438 -h 127.0.0.1" start
@"
# pg_ctl -D "$dir" -l "$dir\server.log" -o "-p 55438 -h 127.0.0.1" start
DATABASE_URL=postgres://chifaa:$password@127.0.0.1:55438/postgres
DEMO_OTP=true
JWT_SECRET=$(New-DemoKey)
ENCRYPTION_KEY=$(New-DemoKey)
PHONE_HASH_KEY=$(New-DemoKey)
"@ | Set-Content -Encoding ascii .env
