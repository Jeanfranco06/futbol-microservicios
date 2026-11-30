# Pruebas autocontenidas; las operaciones administrativas se simulan.
$ErrorActionPreference = 'Stop'
$testRoot = Join-Path ([IO.Path]::GetTempPath()) ('futbol-tests-' + [guid]::NewGuid().ToString('N'))
$testScripts = Join-Path $testRoot 'scripts'
New-Item -ItemType Directory -Path $testScripts -Force | Out-Null
Copy-Item -Path "$PSScriptRoot/*.ps1" -Destination $testScripts
$checks = 0
$global:FutbolTestState = @{}
function Assert-Test([bool]$Condition, [string]$Name) {
    if (-not $Condition) { throw "FALLO: $Name" }
    $script:checks++
    Write-Host "[OK] $Name"
}
function Assert-Fails([scriptblock]$Action, [string]$Name) {
    $failed = $false
    try { & $Action } catch { $failed = $true }
    Assert-Test $failed $Name
}

try {
    foreach ($file in Get-ChildItem $PSScriptRoot -Filter '*.ps1') {
        $tokens = $null; $errors = $null
        [System.Management.Automation.Language.Parser]::ParseFile($file.FullName, [ref]$tokens, [ref]$errors) | Out-Null
        Assert-Test ($errors.Count -eq 0) "Sintaxis $($file.Name)"
    }
    . "$testScripts/servicios-common.ps1"
    $global:FutbolTestState.occupied = $false
    function Get-NetTCPConnection {
        [CmdletBinding()]param($LocalPort,$State)
        if ($global:FutbolTestState.occupied) { [pscustomobject]@{ OwningProcess = 1234 } }
    }
    Assert-FreePorts @(8081,8182)
    $global:FutbolTestState.occupied = $true
    Assert-Fails { Assert-FreePorts @(8081) } 'Rechaza puerto ocupado antes de arrancar'
    $global:FutbolTestState.occupied = $false

    $global:FutbolTestState.launches = @()
    $global:FutbolTestState.started = Get-Date
    function Start-Process {
        [CmdletBinding()]param($FilePath,$ArgumentList,$WorkingDirectory,$WindowStyle,[switch]$PassThru,$RedirectStandardOutput,$RedirectStandardError)
        $global:FutbolTestState.launches += [pscustomobject]@{
            executable = $FilePath; arguments = $ArgumentList; password = $env:DB_PASS
            stdout = $RedirectStandardOutput; hostIp = $env:DB_HOST
        }
        [pscustomobject]@{ Id = 1234; StartTime = $global:FutbolTestState.started }
    }
    New-Item -ItemType Directory -Force -Path "$testRoot/equipo-service/target" | Out-Null
    Set-Content -Path "$testRoot/equipo-service/target/equipo-service-1.0.0.jar" -Value 'dummy'
    $originalPassword = [Environment]::GetEnvironmentVariable('DB_PASS', 'Process')
    $password = 'clave con espacios y comilla '' y $() & ;'
    $environment = New-ServiceEnvironment '127.0.0.1' '127.0.0.1' '192.168.1.10' '3306' 'equipos' $password
    Start-ServiceJar 'equipo-service' 8182 $environment
    Assert-Test ($global:FutbolTestState.launches[0].password -ceq $password) 'Contrasena heredada literalmente, sin interpolar comandos'
    Assert-Test ($env:DB_PASS -ceq $originalPassword) 'Restaura el entorno del proceso padre'
    Assert-Test ($global:FutbolTestState.launches[0].arguments[-1] -eq '--server.port=8182') 'Puerto de replica tiene prioridad explicita'
    Assert-Test ($global:FutbolTestState.launches[0].stdout -like '*equipo-service-8182.out.log') 'Logs separados por instancia'
    Assert-Test ($global:FutbolTestState.launches[0].hostIp -eq '192.168.1.10') 'Replica usa MySQL compartido'

    function Start-Process { [CmdletBinding()]param($FilePath,$ArgumentList,$WorkingDirectory,$WindowStyle,[switch]$PassThru,$RedirectStandardOutput,$RedirectStandardError); throw 'Fallo de arranque simulado' }
    Assert-Fails { Start-ServiceJar 'equipo-service' 8182 $environment } 'Propaga fallo al iniciar Java'
    Assert-Test ($env:DB_PASS -ceq $originalPassword) 'Restaura entorno tambien si Java no puede iniciarse'

    $global:FutbolTestState.kills = 0
    $global:FutbolTestState.commandLine = 'java -jar "{0}" --server.port=8182' -f "$testRoot\equipo-service\target\equipo-service-1.0.0.jar"
    function Get-Process { [CmdletBinding()]param($Id); [pscustomobject]@{ StartTime = $global:FutbolTestState.started; ProcessName = 'java' } }
    function Get-CimInstance { [CmdletBinding()]param($ClassName,$Filter); [pscustomobject]@{ CommandLine = $global:FutbolTestState.commandLine } }
    function Stop-Process { [CmdletBinding()]param($Id); $global:FutbolTestState.kills++ }
    & "$testScripts/detener-servicios.ps1" -Port 8081
    Assert-Test ($global:FutbolTestState.kills -eq 0) 'Detencion respeta el puerto solicitado'
    & "$testScripts/detener-servicios.ps1" -Port 8182 -WhatIf
    Assert-Test ($global:FutbolTestState.kills -eq 0) 'WhatIf no detiene procesos'
    $global:FutbolTestState.commandLine = 'java -jar "otro-proyecto.jar" --server.port=8182'
    & "$testScripts/detener-servicios.ps1" -Port 8182
    Assert-Test ($global:FutbolTestState.kills -eq 0) 'No mata otro proyecto aunque coincida el PID'
    $realStart = $global:FutbolTestState.started
    $global:FutbolTestState.started = $realStart.AddSeconds(1)
    $global:FutbolTestState.commandLine = 'java -jar "{0}" --server.port=8182' -f "$testRoot\equipo-service\target\equipo-service-1.0.0.jar"
    & "$testScripts/detener-servicios.ps1" -Port 8182
    Assert-Test ($global:FutbolTestState.kills -eq 0) 'No detiene un PID reutilizado con otra fecha de inicio'
    $global:FutbolTestState.started = $realStart
    $global:FutbolTestState.commandLine = 'java -jar "{0}" --server.port=8182' -f "$testRoot\equipo-service\target\equipo-service-1.0.0.jar"
    & "$testScripts/detener-servicios.ps1" -Port 8182
    Assert-Test ($global:FutbolTestState.kills -eq 1) 'Detiene solamente el Java registrado'

    $global:FutbolTestState.serviceStatus = 'Running'; $global:FutbolTestState.stops = 0; $global:FutbolTestState.starts = 0
    function Get-Service {
        [CmdletBinding()]param($Name)
        if ($global:FutbolTestState.serviceStatus -eq 'Missing') { return }
        $service = [pscustomobject]@{ Status = $global:FutbolTestState.serviceStatus }
        $service | Add-Member -MemberType ScriptMethod -Name WaitForStatus -Value { param($Status,$Timeout) }
        return $service
    }
    function Stop-Service { [CmdletBinding()]param($Name); $global:FutbolTestState.stops++; $global:FutbolTestState.occupied = $false; $global:FutbolTestState.serviceStatus = 'Stopped' }
    function Start-Service { [CmdletBinding()]param($Name); $global:FutbolTestState.starts++; $global:FutbolTestState.serviceStatus = 'Running' }
    function New-Object {
        [CmdletBinding()]param($TypeName,[Parameter(ValueFromRemainingArguments = $true)]$Arguments)
        $principal = [pscustomobject]@{}
        $principal | Add-Member -MemberType ScriptMethod -Name IsInRole -Value { param($Role); return $true }
        return $principal
    }
    & "$testScripts/puerto-laboratorio.ps1"
    Assert-Test ($global:FutbolTestState.stops -eq 0) '8081 libre no detiene Reporting Services'
    $global:FutbolTestState.occupied = $true
    & "$testScripts/puerto-laboratorio.ps1" -WhatIf
    Assert-Test ($global:FutbolTestState.stops -eq 0) 'Simulacion del laboratorio no detiene servicios'
    $global:FutbolTestState.serviceStatus = 'Missing'
    Assert-Fails { & "$testScripts/puerto-laboratorio.ps1" } 'Servicio ausente no mata al propietario del puerto'
    $global:FutbolTestState.serviceStatus = 'Stopped'
    Assert-Fails { & "$testScripts/puerto-laboratorio.ps1" } 'Servicio inactivo no mata otro proceso'
    $global:FutbolTestState.serviceStatus = 'Running'
    & "$testScripts/puerto-laboratorio.ps1"
    Assert-Test ($global:FutbolTestState.stops -eq 1 -and (Test-Path "$testRoot/logs/reporting-services.json")) 'Detencion simulada conserva registro de restauracion'
    & "$testScripts/puerto-laboratorio.ps1" -Restaurar
    Assert-Test ($global:FutbolTestState.starts -eq 1 -and -not (Test-Path "$testRoot/logs/reporting-services.json")) 'Restauracion simulada limpia el registro'
    & "$testScripts/puerto-laboratorio.ps1" -Restaurar
    Assert-Test ($global:FutbolTestState.starts -eq 1) 'Restauracion sin registro no inicia servicios'

    $global:FutbolTestState.rules = @()
    function Get-NetFirewallRule { [CmdletBinding()]param($DisplayName) }
    # Evita que Windows PowerShell autoimporte NetSecurity al resolver el pipeline.
    function Remove-NetFirewallRule { [CmdletBinding()]param([Parameter(ValueFromPipeline = $true)]$InputObject) }
    function New-NetFirewallRule {
        [CmdletBinding()]param($DisplayName,$Direction,$Protocol,$LocalPort,$RemoteAddress,$Action,$Profile)
        $global:FutbolTestState.rules += [pscustomobject]@{ ports = @($LocalPort); remote = $RemoteAddress }
    }
    & "$testScripts/abrir-firewall.ps1" -Rol PC1 -IpPc2 '192.168.1.20' -WhatIf
    Assert-Test ($global:FutbolTestState.rules.Count -eq 0) 'Firewall WhatIf no crea reglas'
    & "$testScripts/abrir-firewall.ps1" -Rol PC1 -IpPc2 '192.168.1.20'
    Assert-Test ($global:FutbolTestState.rules.Count -eq 2 -and $global:FutbolTestState.rules[1].remote -eq '192.168.1.20') 'MySQL remoto limitado a PC 2'
    & "$testScripts/abrir-firewall.ps1" -Rol PC2 -EncuentroPort 8181
    Assert-Test (8182 -in $global:FutbolTestState.rules[2].ports -and 8181 -in $global:FutbolTestState.rules[2].ports -and 3306 -notin $global:FutbolTestState.rules[2].ports) 'PC 2 abre replica y puerto alternativo, sin exponer MySQL'

    $global:FutbolTestState.counter = 0
    $global:FutbolTestState.single = $false
    function Invoke-RestMethod {
        [CmdletBinding()]param($Uri,$Headers,$TimeoutSec)
        if ($Uri -like '*/eureka/apps/*') {
            $instances = @([pscustomobject]@{ status='UP'; ipAddr='127.0.0.1'; port=@{'$'=8082} })
            if (-not $global:FutbolTestState.single) { $instances += [pscustomobject]@{ status='UP'; ipAddr='127.0.0.1'; port=@{'$'=8182} } }
            return [pscustomobject]@{ application=[pscustomobject]@{ instance=$instances } }
        }
        $global:FutbolTestState.counter++
        $portNumber = 8082
        if (-not $global:FutbolTestState.single -and $global:FutbolTestState.counter % 2 -eq 0) { $portNumber = 8182 }
        return [pscustomobject]@{ instanceIp='127.0.0.1'; port=$portNumber }
    }
    & "$testScripts/probar-balanceo.ps1"
    Assert-Test ($global:FutbolTestState.counter -eq 20) 'Prueba de balanceo exige 20 respuestas de dos instancias'
    $global:FutbolTestState.single = $true
    $global:FutbolTestState.counter = 0
    & "$testScripts/probar-balanceo.ps1" -InstanciasEsperadas 1
    Assert-Test ($global:FutbolTestState.counter -eq 20) 'Prueba de caida acepta solo la instancia restante'
    Write-Host "$checks comprobaciones correctas; sin cambios en servicios ni firewall del equipo." -ForegroundColor Green
} finally {
    Remove-Variable -Name FutbolTestState -Scope Global -ErrorAction SilentlyContinue
    # Solo elimina el directorio temporal creado por esta ejecucion.
    $resolvedTestRoot = [IO.Path]::GetFullPath($testRoot)
    $tempRoot = [IO.Path]::GetFullPath([IO.Path]::GetTempPath()).TrimEnd('\') + '\'
    if ($resolvedTestRoot.StartsWith($tempRoot, [StringComparison]::OrdinalIgnoreCase) -and
        (Split-Path -Leaf $resolvedTestRoot) -like 'futbol-tests-*') {
        Remove-Item -LiteralPath $resolvedTestRoot -Recurse -Force
    }
}
