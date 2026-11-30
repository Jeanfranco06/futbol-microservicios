$ProjectRoot = Split-Path -Parent $PSScriptRoot
$ProjectLogs = Join-Path $ProjectRoot 'logs'

function Get-ServiceIp([string]$IpLocal) {
    if ($IpLocal) { return $IpLocal }
    $addresses = @(Get-NetIPAddress -AddressFamily IPv4 | Where-Object {
        $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' -and $_.PrefixOrigin -ne 'WellKnown'
    } | Select-Object -ExpandProperty IPAddress -Unique)
    if ($addresses.Count -ne 1) { throw 'Indica la IP LAN con -IpLocal; no hay una unica interfaz candidata.' }
    return $addresses[0]
}

function Assert-FreePorts([int[]]$Ports) {
    foreach ($portNumber in $Ports) {
        if (Get-NetTCPConnection -LocalPort $portNumber -State Listen -ErrorAction SilentlyContinue) {
            throw "Puerto $portNumber ocupado. Revisa el proceso; para 8081 en el laboratorio usa liberar-puerto-8081.bat."
        }
    }
}

function Get-ConfigRepoUri {
    $repo = Join-Path $ProjectRoot 'config-repo'
    if (-not (Test-Path -LiteralPath (Join-Path $repo '.git'))) {
        & git -C $repo init -b main | Out-Host
        if ($LASTEXITCODE -ne 0) { throw 'No se pudo inicializar config-repo.' }
        & git -C $repo config user.name 'Futbol Team'
        & git -C $repo config user.email 'team@futbol.local'
    }
    if ((& git -C $repo branch --show-current) -ne 'main') { throw 'Selecciona la rama main en config-repo antes de iniciar.' }
    & git -C $repo add -- '*.yml'
    if ($LASTEXITCODE -ne 0) { throw 'No se pudieron preparar las configuraciones.' }
    & git -C $repo diff --cached --quiet
    if ($LASTEXITCODE -eq 1) {
        & git -C $repo -c user.name='Futbol Team' -c user.email='team@futbol.local' commit -m 'chore: sincronizar configuracion local' | Out-Host
        if ($LASTEXITCODE -ne 0) { throw 'No se pudo confirmar config-repo.' }
    } elseif ($LASTEXITCODE -ne 0) { throw 'No se pudo consultar config-repo.' }
    & git -C $repo show-ref --verify --quiet refs/heads/main
    if ($LASTEXITCODE -ne 0) { throw 'config-repo necesita una rama main con las configuraciones.' }
    return ([System.Uri]($repo + [System.IO.Path]::DirectorySeparatorChar)).AbsoluteUri
}

function New-ServiceEnvironment([string]$IpLocal, [string]$IpPc1, [string]$DbHost, [string]$DbPort, [string]$DbUser, [string]$DbPass) {
    return @{
        SERVICE_HOST = $IpLocal
        CONFIG_SERVER_URL = "http://${IpPc1}:8888"
        EUREKA_SERVER_URL = "http://${IpPc1}:8761/eureka/"
        DB_HOST = $DbHost; DB_PORT = $DbPort; DB_USER = $DbUser; DB_PASS = $DbPass
        DB_NAME_EQUIPOS = 'futbol_equipos_db'
        DB_NAME_ENCUENTROS = 'futbol_encuentros_db'
        DB_NAME_ESTADISTICAS = 'futbol_estadisticas_db'
    }
}

function Start-ServiceJar([string]$ModuleName, [int]$Port, [hashtable]$EnvVars) {
    Assert-FreePorts @($Port)
    $jar = Join-Path $ProjectRoot "$ModuleName\target\$ModuleName-1.0.0.jar"
    if (-not (Test-Path -LiteralPath $jar)) { throw "Falta $jar. Ejecuta mvn clean package." }
    New-Item -ItemType Directory -Force -Path $ProjectLogs | Out-Null
    $savedEnvironment = @{}
    try {
        # Heredar variables sin construir comandos PowerShell con las contrasenas.
        foreach ($key in $EnvVars.Keys) {
            $savedEnvironment[$key] = [Environment]::GetEnvironmentVariable($key, 'Process')
            [Environment]::SetEnvironmentVariable($key, [string]$EnvVars[$key], 'Process')
        }
        $proc = Start-Process -FilePath 'java' -ArgumentList @('-jar', "`"$jar`"", "--server.port=$Port") `
            -WorkingDirectory $ProjectRoot -WindowStyle Hidden -PassThru `
            -RedirectStandardOutput (Join-Path $ProjectLogs "$ModuleName-$Port.out.log") `
            -RedirectStandardError (Join-Path $ProjectLogs "$ModuleName-$Port.err.log")
        @{ processId = $proc.Id; startedUtc = $proc.StartTime.ToUniversalTime().ToString('o'); jar = $jar; port = $Port; module = $ModuleName } |
            ConvertTo-Json | Set-Content -LiteralPath (Join-Path $ProjectLogs "$ModuleName-$Port.process.json") -Encoding UTF8
    } finally {
        foreach ($key in $savedEnvironment.Keys) {
            if ($null -eq $savedEnvironment[$key]) { Remove-Item -LiteralPath "Env:$key" -ErrorAction SilentlyContinue }
            else { [Environment]::SetEnvironmentVariable($key, $savedEnvironment[$key], 'Process') }
        }
    }
    Write-Host "Iniciado $ModuleName en $Port (PID $($proc.Id)). Logs: logs/$ModuleName-$Port.*.log" -ForegroundColor Cyan
}

function Wait-ServiceHealth([string]$IpLocal, [int]$Port, [int]$MaxSeconds = 120) {
    $deadline = [DateTime]::UtcNow.AddSeconds($MaxSeconds)
    do {
        try {
            $health = Invoke-RestMethod "http://${IpLocal}:$Port/actuator/health" -TimeoutSec 3
            if ($health.status -eq 'UP') { return }
        } catch { }
        Start-Sleep -Seconds 2
    } while ([DateTime]::UtcNow -lt $deadline)
    throw "El servicio en ${IpLocal}:$Port no esta UP. Revisa logs/."
}

function Wait-ServiceRegistration([string]$IpPc1, [string]$ModuleName, [string]$IpLocal, [int]$Port, [int]$MaxSeconds = 90) {
    $deadline = [DateTime]::UtcNow.AddSeconds($MaxSeconds)
    do {
        try {
            $app = Invoke-RestMethod "http://${IpPc1}:8761/eureka/apps/$($ModuleName.ToUpperInvariant())" -Headers @{ Accept = 'application/json' } -TimeoutSec 3
            $found = @($app.application.instance | Where-Object { $_.status -eq 'UP' -and $_.ipAddr -eq $IpLocal -and [int]$_.port.'$' -eq $Port })
            if ($found.Count -gt 0) { Write-Host "[OK] $ModuleName ${IpLocal}:$Port registrado en Eureka." -ForegroundColor Green; return }
        } catch { }
        Start-Sleep -Seconds 2
    } while ([DateTime]::UtcNow -lt $deadline)
    throw "$ModuleName ${IpLocal}:$Port no aparece UP en Eureka."
}

function Start-RegisteredService([string]$ModuleName, [int]$Port, [hashtable]$EnvVars, [string]$IpPc1) {
    Start-ServiceJar $ModuleName $Port $EnvVars
    Wait-ServiceHealth $EnvVars.SERVICE_HOST $Port
    Wait-ServiceRegistration $IpPc1 $ModuleName $EnvVars.SERVICE_HOST $Port
}
