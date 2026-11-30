$Puertos = @(8888, 8761, 8080, 8081, 8082, 8083)

foreach ($puerto in $Puertos) {
    $conns = Get-NetTCPConnection -LocalPort $puerto -State Listen -ErrorAction SilentlyContinue
    foreach ($c in $conns) {
        $proc = Get-Process -Id $c.OwningProcess -ErrorAction SilentlyContinue
        if ($proc) {
            Write-Host "Deteniendo $($proc.ProcessName) (PID $($proc.Id)) en puerto $puerto..." -ForegroundColor Yellow
            Stop-Process -Id $proc.Id -Force -ErrorAction SilentlyContinue
        }
    }
}

Write-Host "Todos los servicios en puertos 8888, 8761, 8080-8083 han sido detenidos." -ForegroundColor Green
