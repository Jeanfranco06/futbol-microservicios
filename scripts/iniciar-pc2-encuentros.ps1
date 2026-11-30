param(
    [Parameter(Mandatory = $true)][string]$IpPc1,
    [string]$IpLocal = '', [string]$DbHost = 'localhost', [string]$DbPort = '3306',
    [string]$DbUser = 'root', [string]$DbPass = '',
    [Parameter(Mandatory = $true)][string]$EquiposDbUser,
    [Parameter(Mandatory = $true)][string]$EquiposDbPass,
    [string]$EquiposDbPort = '3306',
    [ValidateRange(1,65535)][int]$EncuentroPort = 8081,
    [ValidateRange(1,65535)][int]$EquipoReplicaPort = 8182
)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/servicios-common.ps1"
$IpLocal = Get-ServiceIp $IpLocal
if ($EncuentroPort -eq $EquipoReplicaPort) { throw 'Los dos servicios deben usar puertos distintos.' }
Assert-FreePorts @($EncuentroPort,$EquipoReplicaPort)
$common = New-ServiceEnvironment $IpLocal $IpPc1 $DbHost $DbPort $DbUser $DbPass
Start-RegisteredService 'encuentro-service' $EncuentroPort $common $IpPc1
# La replica siempre conecta al MySQL de equipos en PC 1.
$replica = New-ServiceEnvironment $IpLocal $IpPc1 $IpPc1 $EquiposDbPort $EquiposDbUser $EquiposDbPass
Start-RegisteredService 'equipo-service' $EquipoReplicaPort $replica $IpPc1
Write-Host "PC 2 lista: encuentros $EncuentroPort y replica de equipos $EquipoReplicaPort." -ForegroundColor Green
