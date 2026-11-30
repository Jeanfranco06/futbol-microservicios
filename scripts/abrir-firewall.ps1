[CmdletBinding(SupportsShouldProcess = $true)]
param(
    [Parameter(Mandatory = $true)][ValidateSet('PC1','PC2','PC3')][string]$Rol,
    [string]$IpPc2 = '',
    [ValidateRange(1,65535)][int]$EncuentroPort = 8081,
    [ValidateRange(1,65535)][int]$EquipoReplicaPort = 8182,
    [ValidateRange(1,65535)][int]$MySqlPort = 3306
)
$ErrorActionPreference = 'Stop'
if ($Rol -eq 'PC1' -and -not $IpPc2) { throw 'Para PC1 indica -IpPc2, unica IP con acceso remoto a MySQL de equipos.' }
$ports = switch ($Rol) { PC1 { @(8888,8761,8080,8082) } PC2 { @($EncuentroPort,$EquipoReplicaPort) } PC3 { @(8083) } }
$name = "Futbol-Microservicios-$Rol"
if ($PSCmdlet.ShouldProcess($name, "Abrir TCP $($ports -join ',') para la subred local")) {
    Get-NetFirewallRule -DisplayName $name -ErrorAction SilentlyContinue | Remove-NetFirewallRule
    New-NetFirewallRule -DisplayName $name -Direction Inbound -Protocol TCP -LocalPort $ports -RemoteAddress LocalSubnet -Action Allow -Profile Private,Domain | Out-Null
}
if ($Rol -eq 'PC1' -and $PSCmdlet.ShouldProcess("MySQL desde $IpPc2", "Abrir TCP $MySqlPort")) {
    $dbName = "$name-MySQL-Equipos"
    Get-NetFirewallRule -DisplayName $dbName -ErrorAction SilentlyContinue | Remove-NetFirewallRule
    New-NetFirewallRule -DisplayName $dbName -Direction Inbound -Protocol TCP -LocalPort $MySqlPort -RemoteAddress $IpPc2 -Action Allow -Profile Private,Domain | Out-Null
}
