param(
    [Parameter(Mandatory = $true)][string]$IpPc1,
    [string]$IpLocal = '', [string]$DbHost = 'localhost', [string]$DbPort = '3306',
    [string]$DbUser = 'root', [string]$DbPass = ''
)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/servicios-common.ps1"
$IpLocal = Get-ServiceIp $IpLocal
Assert-FreePorts @(8083)
$common = New-ServiceEnvironment $IpLocal $IpPc1 $DbHost $DbPort $DbUser $DbPass
Start-RegisteredService 'estadistica-service' 8083 $common $IpPc1
