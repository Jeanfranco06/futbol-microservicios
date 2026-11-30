param(
    [Parameter(Mandatory = $true)]
    [string]$IpPc1,
    [string]$IpLocal = "",
    [string]$DbHost = "localhost",
    [string]$DbPort = "3306",
    [string]$DbUser = "root",
    [string]$DbPass = ""
)

$ErrorActionPreference = "Stop"
$RootDir = Split-Path -Parent $PSScriptRoot
$LogsDir = Join-Path $RootDir "logs"
New-Item -ItemType Directory -Force -Path $LogsDir | Out-Null

if (-not $IpLocal) {
    $IpLocal = (Get-NetIPAddress -AddressFamily IPv4 |
        Where-Object { $_.IPAddress -notlike "127.*" -and $_.IPAddress -notlike "169.254.*" -and $_.PrefixOrigin -ne "WellKnown" } |
        Select-Object -First 1 -ExpandProperty IPAddress)
}
if (-not $IpLocal) { throw "No se pudo detectar la IP LAN. Pásala manualmente con -IpLocal 192.168.x.x" }

$Jar = Get-ChildItem -Path (Join-Path $RootDir "estadistica-service\target") -Filter "*.jar" |
       Where-Object { $_.Name -notlike "*.original" } | Select-Object -First 1
if (-not $Jar) { throw "Falta JAR de estadistica-service. Ejecuta: mvn clean package -DskipTests" }

$EnvVars = @{
    "SERVICE_HOST"      = $IpLocal
    "CONFIG_SERVER_URL" = "http://${IpPc1}:8888"
    "EUREKA_SERVER_URL" = "http://${IpPc1}:8761/eureka/"
    "DB_HOST"           = $DbHost
    "DB_PORT"           = $DbPort
    "DB_USER"           = $DbUser
    "DB_PASS"           = $DbPass
}

Write-Host "=== PC 3 (IP: $IpLocal) - estadistica-service -> PC 1 ($IpPc1) ===" -ForegroundColor Magenta
$envCmd = ($EnvVars.GetEnumerator() | ForEach-Object { "`$env:$($_.Key)='$($_.Value)'" }) -join "; "
Start-Process powershell -ArgumentList "-NoProfile", "-Command", "$envCmd; java -jar `"$($Jar.FullName)`"" `
    -RedirectStandardOutput (Join-Path $LogsDir "estadistica-service.out.log") `
    -RedirectStandardError (Join-Path $LogsDir "estadistica-service.err.log") `
    -WindowStyle Hidden

Write-Host "Esperando a estadistica-service en http://${IpLocal}:8083/actuator/health ..." -ForegroundColor Yellow
for ($i = 0; $i -lt 60; $i++) {
    try {
        $resp = Invoke-WebRequest -Uri "http://${IpLocal}:8083/actuator/health" -UseBasicParsing -TimeoutSec 2
        if ($resp.StatusCode -eq 200) {
            Write-Host "  [OK] estadistica-service arriba en $IpLocal:8083 y registrado en Eureka ($IpPc1:8761)" -ForegroundColor Green
            exit 0
        }
    } catch {}
    Start-Sleep -Seconds 2
}
throw "Tiempo agotado esperando a estadistica-service"
