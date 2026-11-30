# Ejecutar como Administrador en cada PC que participe en la prueba en red local
$Puertos = @(8888, 8761, 8080, 8081, 8082, 8083, 3306)
$NombreRegla = "Futbol-Microservicios-LAN"

Get-NetFirewallRule -DisplayName $NombreRegla -ErrorAction SilentlyContinue | Remove-NetFirewallRule

New-NetFirewallRule `
    -DisplayName $NombreRegla `
    -Direction Inbound `
    -Protocol TCP `
    -LocalPort $Puertos `
    -Action Allow `
    -Profile Private,Domain

Write-Host "Regla de Firewall '$NombreRegla' creada para puertos: $($Puertos -join ', ')" -ForegroundColor Green
