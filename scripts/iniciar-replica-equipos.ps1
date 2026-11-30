# Reinicia solo la replica despues de probar su caida.
param(
    [string]$IpPc1 = '127.0.0.1', [string]$IpLocal = '127.0.0.1',
    [ValidateRange(1,65535)][int]$Port = 8182,
    [string]$DbPort = '3306', [string]$DbUser = 'root', [string]$DbPass = ''
)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/servicios-common.ps1"
$common = New-ServiceEnvironment $IpLocal $IpPc1 $IpPc1 $DbPort $DbUser $DbPass
Start-RegisteredService 'equipo-service' $Port $common $IpPc1
