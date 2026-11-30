param(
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

$ConfigRepoDir = Join-Path $RootDir "config-repo"
if (-not (Test-Path (Join-Path $ConfigRepoDir ".git"))) {
    Write-Host "Inicializando repositorio Git local para config-repo..." -ForegroundColor Yellow
    git -C "$ConfigRepoDir" init -b main | Out-Null
    git -C "$ConfigRepoDir" config user.name "Futbol Team"
    git -C "$ConfigRepoDir" config user.email "team@futbol.local"
    git -C "$ConfigRepoDir" add . | Out-Null
    git -C "$ConfigRepoDir" commit -m "chore: inicializar config-repo para config-server" | Out-Null
}
$ConfigRepoUri = "file:///" + ($RootDir -replace "\\", "/") + "/config-repo"

function Wait-Url($Url, $Name) {
    Write-Host "Esperando a $Name ($Url)..." -ForegroundColor Yellow
    for ($i = 0; $i -lt 60; $i++) {
        try {
            $resp = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 2
            if ($resp.StatusCode -eq 200) {
                Write-Host "  [OK] $Name listo." -ForegroundColor Green
                return
            }
        } catch {}
        Start-Sleep -Seconds 2
    }
    throw "Tiempo agotado esperando a $Name"
}

function Start-ServiceJar($ModuleName, $EnvVars) {
    $Jar = Get-ChildItem -Path (Join-Path $RootDir "$ModuleName\target") -Filter "*.jar" |
           Where-Object { $_.Name -notlike "*.original" } | Select-Object -First 1
    if (-not $Jar) { throw "Falta JAR de $ModuleName. Ejecuta: mvn clean package -DskipTests" }
    $OutLog = Join-Path $LogsDir "$ModuleName.out.log"
    $ErrLog = Join-Path $LogsDir "$ModuleName.err.log"
    $envCmd = ($EnvVars.GetEnumerator() | ForEach-Object { "`$env:$($_.Key)='$($_.Value)'" }) -join "; "
    Start-Process powershell -ArgumentList "-NoProfile", "-Command", "$envCmd; java -jar `"$($Jar.FullName)`"" `
        -RedirectStandardOutput $OutLog -RedirectStandardError $ErrLog -WindowStyle Hidden
    Write-Host "Iniciado $ModuleName en $IpLocal" -ForegroundColor Cyan
}

$EnvPc1 = @{
    "SERVICE_HOST"      = $IpLocal
    "CONFIG_SERVER_URL" = "http://${IpLocal}:8888"
    "EUREKA_SERVER_URL" = "http://${IpLocal}:8761/eureka/"
    "DB_HOST"           = $DbHost
    "DB_PORT"           = $DbPort
    "DB_USER"           = $DbUser
    "DB_PASS"           = $DbPass
}

Write-Host "=== PC 1 (IP: $IpLocal) - Infraestructura + equipo-service ===" -ForegroundColor Magenta

Start-ServiceJar "config-server" @{ "CONFIG_REPO_URI" = $ConfigRepoUri }
Wait-Url "http://${IpLocal}:8888/actuator/health" "config-server"

Start-ServiceJar "eureka-server" $EnvPc1
Wait-Url "http://${IpLocal}:8761/actuator/health" "eureka-server"

Start-ServiceJar "equipo-service" $EnvPc1
Wait-Url "http://${IpLocal}:8082/actuator/health" "equipo-service"

Start-ServiceJar "api-gateway" $EnvPc1
Wait-Url "http://${IpLocal}:8080/actuator/health" "api-gateway"

Write-Host ""
Write-Host "PC 1 lista. Usa esta IP en PC 2 y PC 3: $IpLocal" -ForegroundColor Green
Write-Host "  - Eureka Dashboard : http://${IpLocal}:8761"
Write-Host "  - API Gateway      : http://${IpLocal}:8080"
