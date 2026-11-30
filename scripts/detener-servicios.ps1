[CmdletBinding(SupportsShouldProcess = $true)]
param([ValidateRange(1,65535)][int]$Port)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/servicios-common.ps1"
$records = @(Get-ChildItem -LiteralPath $ProjectLogs -Filter '*.process.json' -ErrorAction SilentlyContinue)
foreach ($record in $records) {
    $data = Get-Content -LiteralPath $record.FullName -Raw | ConvertFrom-Json
    if ($Port -and $data.port -ne $Port) { continue }
    $proc = Get-Process -Id $data.processId -ErrorAction SilentlyContinue
    if (-not $proc) {
        if ($PSCmdlet.ShouldProcess($record.Name, 'Eliminar registro de proceso terminado')) { Remove-Item -LiteralPath $record.FullName }
        continue
    }
    $command = (Get-CimInstance Win32_Process -Filter "ProcessId = $($data.processId)").CommandLine
    $sameStart = $proc.StartTime.ToUniversalTime().Ticks -eq ([datetime]$data.startedUtc).ToUniversalTime().Ticks
    if (-not $sameStart -or $proc.ProcessName -ne 'java' -or -not $command -or
        $command -notmatch [regex]::Escape("`"$($data.jar)`"") -or
        $command -notmatch "--server\.port=$($data.port)(\s|$)") {
        Write-Warning "No se detiene PID $($data.processId): no coincide con el proceso registrado."
        continue
    }
    if ($PSCmdlet.ShouldProcess("$($data.module) puerto $($data.port), PID $($data.processId)", 'Detener proceso del proyecto')) {
        Stop-Process -Id $data.processId -ErrorAction Stop
        Remove-Item -LiteralPath $record.FullName
    }
}
