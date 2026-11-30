param(
    [string]$GatewayUrl = 'http://localhost:8080',
    [string]$EurekaUrl = 'http://localhost:8761',
    [ValidateSet(1,2)][int]$InstanciasEsperadas = 2,
    [ValidateRange(2,200)][int]$Solicitudes = 20,
    [ValidateRange(1,180)][int]$EsperaSegundos = 90
)
$ErrorActionPreference = 'Stop'
$deadline = [DateTime]::UtcNow.AddSeconds($EsperaSegundos)
do {
    try {
        $app = Invoke-RestMethod "$EurekaUrl/eureka/apps/EQUIPO-SERVICE" -Headers @{ Accept = 'application/json' } -TimeoutSec 3
        $instances = @($app.application.instance | Where-Object status -eq 'UP')
        if ($instances.Count -eq $InstanciasEsperadas) {
            $expected = @($instances | ForEach-Object { '{0}:{1}' -f $_.ipAddr,$_.port.'$' })
            $responses = @()
            for ($i = 0; $i -lt $Solicitudes; $i++) {
                $info = Invoke-RestMethod "$GatewayUrl/api/equipos/info" -TimeoutSec 5
                $key = '{0}:{1}' -f $info.instanceIp,$info.port
                if ($key -notin $expected) { throw "Instancia inesperada: $key" }
                $responses += $key
            }
            $counts = @($responses | Group-Object)
            if ($counts.Count -ne $InstanciasEsperadas) { throw 'El Gateway aun no ve todas las instancias.' }
            if ($InstanciasEsperadas -eq 2) {
                for ($i = 1; $i -lt $responses.Count; $i++) {
                    if ($responses[$i] -eq $responses[$i-1]) { throw 'No se observa alternancia Round Robin. Ejecuta sin otros clientes concurrentes.' }
                }
            }
            $counts | Select-Object @{n='Instancia';e={$_.Name}},Count | Format-Table
            Write-Host "[OK] $Solicitudes solicitudes correctas; $InstanciasEsperadas instancia(s)." -ForegroundColor Green
            return
        }
        $lastFailure = "Eureka muestra $($instances.Count) instancias UP; se esperaban $InstanciasEsperadas."
    } catch { $lastFailure = $_.Exception.Message }
    Start-Sleep -Seconds 2
} while ([DateTime]::UtcNow -lt $deadline)
throw "No se valido el balanceo: $lastFailure"
