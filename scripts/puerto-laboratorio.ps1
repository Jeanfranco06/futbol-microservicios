[CmdletBinding(SupportsShouldProcess = $true)]
param([switch]$Restaurar)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/servicios-common.ps1"
$serviceName = 'SQLServerReportingServices'
$stateFile = Join-Path $ProjectLogs 'reporting-services.json'

function Assert-LabAdministrator {
    $identity = [Security.Principal.WindowsIdentity]::GetCurrent()
    $principal = New-Object Security.Principal.WindowsPrincipal($identity)
    if (-not $principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
        throw 'Ejecuta el .bat como administrador. No se modifico el servicio.'
    }
}

if ($Restaurar) {
    if (-not (Test-Path -LiteralPath $stateFile)) { Write-Host 'No hay una detencion registrada para restaurar.'; return }
    if ($PSCmdlet.ShouldProcess($serviceName, 'Restaurar servicio detenido por este script')) {
        Assert-LabAdministrator
        Start-Service -Name $serviceName -ErrorAction Stop
        (Get-Service -Name $serviceName).WaitForStatus('Running', [TimeSpan]::FromSeconds(30))
        Remove-Item -LiteralPath $stateFile
        Write-Host 'Reporting Services restaurado.'
    }
    return
}
$connections = @(Get-NetTCPConnection -LocalPort 8081 -State Listen -ErrorAction SilentlyContinue)
if ($connections.Count -eq 0) { Write-Host 'Puerto 8081 libre; no se detuvo ningun servicio.'; return }
Write-Host "Puerto 8081 ocupado. PID(s): $(($connections.OwningProcess | Select-Object -Unique) -join ', ')."
$service = Get-Service -Name $serviceName -ErrorAction SilentlyContinue
if (-not $service -or $service.Status -ne 'Running') {
    throw 'Reporting Services no esta activo. Revisa el propietario de 8081 o usa -EncuentroPort 8181; no se detuvo otro proceso.'
}
if ($PSCmdlet.ShouldProcess($serviceName, 'Detener temporalmente para liberar 8081')) {
    Assert-LabAdministrator
    New-Item -ItemType Directory -Force -Path $ProjectLogs | Out-Null
    # Guardar antes de detener permite restaurar incluso si se interrumpe el script.
    @{ service = $serviceName; wasRunning = $true; recordedUtc = [DateTime]::UtcNow.ToString('o') } |
        ConvertTo-Json | Set-Content -LiteralPath $stateFile -Encoding UTF8
    Stop-Service -Name $serviceName -ErrorAction Stop
    (Get-Service -Name $serviceName).WaitForStatus('Stopped', [TimeSpan]::FromSeconds(30))
    $deadline = [DateTime]::UtcNow.AddSeconds(15)
    while (Get-NetTCPConnection -LocalPort 8081 -State Listen -ErrorAction SilentlyContinue) {
        if ([DateTime]::UtcNow -ge $deadline) { throw '8081 sigue ocupado. Revisa netsh http show servicestate si el PID es 4. Restaura con -Restaurar o usa otro puerto.' }
        Start-Sleep -Seconds 1
    }
    Write-Host 'Puerto 8081 libre. Al terminar: liberar-puerto-8081.bat -Restaurar'
}
