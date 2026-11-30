param(
    [string]$DbHost = "localhost",
    [string]$DbPort = "3306",
    [string]$DbUser = "root",
    [string]$DbPass = ""
)

$ErrorActionPreference = "Stop"
$RootDir = Split-Path -Parent $PSScriptRoot
$LogsDir = Join-Path $RootDir "logs"
New-Item -ItemType Directory -Force -Path $LogsDir | Out-Null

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

function Wait-Url($Url, $Name, $MaxSeconds = 60) {
    Write-Host "Esperando a $Name ($Url)..." -ForegroundColor Yellow
    for ($i = 0; $i -lt $MaxSeconds; $i++) {
        try {
            $resp = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 2
            if ($resp.StatusCode -eq 200) {
                Write-Host "  [OK] $Name listo." -ForegroundColor Green
                return
            }
        } catch {}
        Start-Sleep -Seconds 2
    }
    throw "Tiempo agotado esperando a $Name en $Url"
}

function Start-ServiceJar($ModuleName, $EnvVars) {
    $Jar = Get-ChildItem -Path (Join-Path $RootDir "$ModuleName\target") -Filter "*.jar" |
           Where-Object { $_.Name -notlike "*.original" } | Select-Object -First 1
    if (-not $Jar) {
        throw "No se encontró el JAR de $ModuleName. Ejecuta primero: mvn clean package -DskipTests"
    }
    $OutLog = Join-Path $LogsDir "$ModuleName.out.log"
    $ErrLog = Join-Path $LogsDir "$ModuleName.err.log"

    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = "java"
    $psi.Arguments = "-jar `"$($Jar.FullName)`""
    $psi.WorkingDirectory = $RootDir
    $psi.UseShellExecute = $false
    $psi.RedirectStandardOutput = $true
    $psi.RedirectStandardError = $true
    foreach ($k in $EnvVars.Keys) {
        $psi.EnvironmentVariables[$k] = [string]$EnvVars[$k]
    }
    $envCmd = ($EnvVars.GetEnumerator() | ForEach-Object { "`$env:$($_.Key)='$($_.Value)'" }) -join "; "
    $cmd = "$envCmd; java -jar `"$($Jar.FullName)`""
    Start-Process powershell -ArgumentList "-NoProfile", "-Command", $cmd `
        -RedirectStandardOutput $OutLog -RedirectStandardError $ErrLog -WindowStyle Hidden
    Write-Host "Iniciado $ModuleName (logs en logs\$ModuleName.out.log)" -ForegroundColor Cyan
}

$CommonEnv = @{
    "SERVICE_HOST"      = "127.0.0.1"
    "CONFIG_SERVER_URL" = "http://localhost:8888"
    "EUREKA_SERVER_URL" = "http://localhost:8761/eureka/"
    "DB_HOST"           = $DbHost
    "DB_PORT"           = $DbPort
    "DB_USER"           = $DbUser
    "DB_PASS"           = $DbPass
}

Write-Host "=== Iniciando Sistema Completo en Modo Local (1 PC) ===" -ForegroundColor Magenta

Write-Host "Verificando conexión a MySQL en ${DbHost}:${DbPort}..." -ForegroundColor Yellow
$mysqlOk = Test-NetConnection -ComputerName $DbHost -Port ([int]$DbPort) -InformationLevel Quiet -WarningAction SilentlyContinue
if (-not $mysqlOk) {
    throw "MySQL no está escuchando en ${DbHost}:${DbPort}. Inicia MySQL (XAMPP o servicio Windows 'mysql') y vuelve a intentarlo."
}
Write-Host "  [OK] MySQL activo en ${DbHost}:${DbPort}." -ForegroundColor Green

Start-ServiceJar "config-server" @{ "CONFIG_REPO_URI" = $ConfigRepoUri }
Wait-Url "http://localhost:8888/actuator/health" "config-server"

Start-ServiceJar "eureka-server" $CommonEnv
Wait-Url "http://localhost:8761/actuator/health" "eureka-server"

Start-ServiceJar "equipo-service" $CommonEnv
Start-ServiceJar "encuentro-service" $CommonEnv
Start-ServiceJar "estadistica-service" $CommonEnv

Wait-Url "http://localhost:8082/actuator/health" "equipo-service"
Wait-Url "http://localhost:8081/actuator/health" "encuentro-service"
Wait-Url "http://localhost:8083/actuator/health" "estadistica-service"

Start-ServiceJar "api-gateway" $CommonEnv
Wait-Url "http://localhost:8080/actuator/health" "api-gateway"

Write-Host ""
Write-Host "Todos los servicios están arriba:" -ForegroundColor Green
Write-Host "  - Config Server : http://localhost:8888"
Write-Host "  - Eureka Server : http://localhost:8761"
Write-Host "  - API Gateway   : http://localhost:8080"
Write-Host "  - Encuentros    : http://localhost:8081"
Write-Host "  - Equipos       : http://localhost:8082"
Write-Host "  - Estadísticas  : http://localhost:8083"
