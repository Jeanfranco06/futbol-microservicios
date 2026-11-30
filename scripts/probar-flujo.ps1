param(
    [string]$GatewayUrl = "http://localhost:8080"
)

$ErrorActionPreference = "Stop"

Write-Host "=== Probando flujo completo a través del API Gateway ($GatewayUrl) ===" -ForegroundColor Magenta

function Invoke-WithRetry($Url, $Retries = 15, $DelaySeconds = 2) {
    for ($i = 1; $i -le $Retries; $i++) {
        try {
            return Invoke-RestMethod $Url
        } catch {
            if ($i -eq $Retries) { throw }
            Write-Host "  Esperando descubrimiento en Eureka para $Url (intento $i/$Retries)..." -ForegroundColor Yellow
            Start-Sleep -Seconds $DelaySeconds
        }
    }
}

Write-Host "`n1. Verificando qué PC/IP responde cada microservicio:" -ForegroundColor Cyan
$infoEquipos = Invoke-WithRetry "$GatewayUrl/api/equipos/info"
$infoEncuentros = Invoke-WithRetry "$GatewayUrl/api/encuentros/info"
$infoEstadisticas = Invoke-WithRetry "$GatewayUrl/api/estadisticas/info"
Write-Host ("  - equipo-service      -> IP: {0} | Host: {1} | Puerto: {2}" -f $infoEquipos.instanceIp, $infoEquipos.hostname, $infoEquipos.port)
Write-Host ("  - encuentro-service   -> IP: {0} | Host: {1} | Puerto: {2}" -f $infoEncuentros.instanceIp, $infoEncuentros.hostname, $infoEncuentros.port)
Write-Host ("  - estadistica-service -> IP: {0} | Host: {1} | Puerto: {2}" -f $infoEstadisticas.instanceIp, $infoEstadisticas.hostname, $infoEstadisticas.port)

Write-Host "`n2. Registrando (o reutilizando) equipos (POST /api/equipos):" -ForegroundColor Cyan
$equiposExistentes = Invoke-RestMethod "$GatewayUrl/api/equipos"

function Get-OrCreateEquipo($Nombre, $Estadio, $Ciudad, $Dt) {
    $existente = $equiposExistentes | Where-Object { $_.nombre -ieq $Nombre } | Select-Object -First 1
    if ($existente) {
        return $existente
    }
    $body = @{ nombre = $Nombre; estadio = $Estadio; ciudad = $Ciudad; directorTecnico = $Dt } | ConvertTo-Json
    return Invoke-RestMethod -Method Post "$GatewayUrl/api/equipos" -ContentType "application/json" -Body $body
}

$eq1 = Get-OrCreateEquipo "Real Madrid" "Santiago Bernabeu" "Madrid" "Carlo Ancelotti"
$eq2 = Get-OrCreateEquipo "FC Barcelona" "Camp Nou" "Barcelona" "Hansi Flick"
$eq3 = Get-OrCreateEquipo "Atletico Madrid" "Metropolitano" "Madrid" "Diego Simeone"
Write-Host "  Equipos listos: $($eq1.id)-$($eq1.nombre), $($eq2.id)-$($eq2.nombre), $($eq3.id)-$($eq3.nombre)"

Write-Host "`n3. Registrando resultados de encuentros (POST /api/encuentros -> MS1 llama a MS2 y MS3):" -ForegroundColor Cyan
$p1 = Invoke-RestMethod -Method Post "$GatewayUrl/api/encuentros" -ContentType "application/json" `
    -Body (@{ jornada = 1; equipoLocalId = $eq1.id; equipoVisitanteId = $eq2.id; golesLocal = 3; golesVisitante = 1; fecha = "2026-08-30" } | ConvertTo-Json)
$p2 = Invoke-RestMethod -Method Post "$GatewayUrl/api/encuentros" -ContentType "application/json" `
    -Body (@{ jornada = 1; equipoLocalId = $eq2.id; equipoVisitanteId = $eq3.id; golesLocal = 1; golesVisitante = 1; fecha = "2026-09-06" } | ConvertTo-Json)
Write-Host "  Partido 1: $($p1.equipoLocalNombre) $($p1.golesLocal) - $($p1.golesVisitante) $($p1.equipoVisitanteNombre) (estadisticaNotificada=$($p1.estadisticaNotificada))"
Write-Host "  Partido 2: $($p2.equipoLocalNombre) $($p2.golesLocal) - $($p2.golesVisitante) $($p2.equipoVisitanteNombre) (estadisticaNotificada=$($p2.estadisticaNotificada))"

Write-Host "`n4. Consultando tabla de posiciones (GET /api/estadisticas/tabla-posiciones):" -ForegroundColor Cyan
$tabla = Invoke-RestMethod "$GatewayUrl/api/estadisticas/tabla-posiciones"
$tabla | Format-Table posicion, nombreEquipo, partidosJugados, ganados, empatados, perdidos, golesFavor, golesContra, diferenciaGoles, puntos

Write-Host "`n5. Consultando perfil de equipo (GET /api/equipos/$($eq1.id)/perfil -> MS2 llama a MS3):" -ForegroundColor Cyan
$perfil = Invoke-RestMethod "$GatewayUrl/api/equipos/$($eq1.id)/perfil"
$perfil | ConvertTo-Json -Depth 4
