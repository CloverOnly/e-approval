# Run on the Windows development PC, not inside the SSH session.
# The password is retrieved over SSH without displaying it.
[CmdletBinding()]
param(
    [int]$LocalPort = 11522
)
$ErrorActionPreference = 'Stop'
$hostAddress = 'yj@192.168.0.27'
$key = Join-Path $env:USERPROFILE '.ssh\moa_deploy'
$root = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $root '.env'

if (-not (Test-Path -LiteralPath $key -PathType Leaf)) {
    throw 'SSH key not found.'
}
if (-not (Test-Path -LiteralPath $envFile -PathType Leaf)) {
    throw 'Existing project .env not found. Prepare initial admin settings first.'
}
if (Get-NetTCPConnection -LocalPort $LocalPort -State Listen -ErrorAction SilentlyContinue) {
    throw "Local port $LocalPort is already in use. Close the previous tunnel or choose another port."
}
$sshOptions = @('-i', $key, '-o', 'BatchMode=yes', '-o', 'StrictHostKeyChecking=yes', '-o', 'ConnectTimeout=10')
$secret = @(& ssh @sshOptions $hostAddress 'cat "$HOME/.config/paperico-oracle/app.env"')
if ($LASTEXITCODE -ne 0 -or $secret.Count -ne 1 -or $secret[0] -notmatch '^ERP_ORACLE_PASSWORD=[A-Za-z0-9!]{8,64}$') {
    throw 'Unable to safely read the PAPERICO_APP credential from the server.'
}
$lines = @(Get-Content -LiteralPath $envFile | Where-Object {
    $_ -notmatch '^\s*(ERP_ORACLE_HOST|ERP_ORACLE_PORT|ERP_ORACLE_SERVICE|ERP_ORACLE_PASSWORD)\s*='
})
$lines += @('ERP_ORACLE_HOST=127.0.0.1', "ERP_ORACLE_PORT=$LocalPort", 'ERP_ORACLE_SERVICE=FREEPDB1', $secret[0])
[System.IO.File]::WriteAllLines($envFile, [string[]]$lines, [System.Text.UTF8Encoding]::new($false))
Remove-Variable secret, lines
Write-Host "Paperico Oracle .env configured. Keep this window open: 127.0.0.1:$LocalPort -> server 127.0.0.1:1522."
& ssh @sshOptions -N -o ExitOnForwardFailure=yes -o ServerAliveInterval=30 -L "127.0.0.1:${LocalPort}:127.0.0.1:1522" $hostAddress
if ($LASTEXITCODE -ne 0) { throw "SSH tunnel exited with code $LASTEXITCODE." }
