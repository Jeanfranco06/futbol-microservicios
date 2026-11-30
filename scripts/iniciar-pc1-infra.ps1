param(
    [string]$IpLocal = '', [string]$DbHost = 'localhost', [string]$DbPort = '3306',
    [string]$DbUser = 'root', [string]$DbPass = ''
)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/servicios-common.ps1"
$IpLocal = Get-ServiceIp $IpLocal
Assert-FreePorts @(8888,8761,8082,8080)
$common = New-ServiceEnvironment $IpLocal $IpLocal $DbHost $DbPort $DbUser $DbPass
Start-ServiceJar 'config-server' 8888 @{ CONFIG_REPO_URI = (Get-ConfigRepoUri) }
Wait-ServiceHealth $IpLocal 8888
Start-ServiceJar 'eureka-server' 8761 $common
Wait-ServiceHealth $IpLocal 8761
Start-RegisteredService 'equipo-service' 8082 $common $IpLocal
Start-RegisteredService 'api-gateway' 8080 $common $IpLocal
Write-Host "PC 1 lista: $IpLocal. Inicia PC 2 y PC 3 y ejecuta probar-balanceo.ps1." -ForegroundColor Green
