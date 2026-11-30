param(
    [string]$DbHost = 'localhost', [string]$DbPort = '3306',
    [string]$DbUser = 'root', [string]$DbPass = '',
    [ValidateRange(1,65535)][int]$EncuentroPort = 8081
)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/servicios-common.ps1"
if ($EncuentroPort -in @(8080,8082,8083,8182,8761,8888)) { throw 'EncuentroPort coincide con otro servicio.' }
Assert-FreePorts @(8888,8761,8082,8182,$EncuentroPort,8083,8080)
$common = New-ServiceEnvironment '127.0.0.1' '127.0.0.1' $DbHost $DbPort $DbUser $DbPass
Start-ServiceJar 'config-server' 8888 @{ CONFIG_REPO_URI = (Get-ConfigRepoUri) }
Wait-ServiceHealth '127.0.0.1' 8888
Start-ServiceJar 'eureka-server' 8761 $common
Wait-ServiceHealth '127.0.0.1' 8761
Start-RegisteredService 'equipo-service' 8082 $common '127.0.0.1'
# Ambas instancias usan exactamente la misma conexion a MySQL.
Start-RegisteredService 'equipo-service' 8182 $common '127.0.0.1'
Start-RegisteredService 'encuentro-service' $EncuentroPort $common '127.0.0.1'
Start-RegisteredService 'estadistica-service' 8083 $common '127.0.0.1'
Start-RegisteredService 'api-gateway' 8080 $common '127.0.0.1'
Write-Host 'Listo: Gateway http://localhost:8080 | Eureka http://localhost:8761 | equipos 8082 y 8182.' -ForegroundColor Green
