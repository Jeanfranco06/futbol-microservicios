# Balanceo de carga: guia de implementacion y demostracion

Spring Cloud LoadBalancer se ejecuta dentro del Gateway y de los clientes Feign.
No hace falta un proyecto nuevo de Spring Initializr ni un servidor separado.
Eureka aporta las instancias disponibles y Round Robin reparte las peticiones.
Se desactiva la cache adicional de LoadBalancer y sus reintentos de escrituras.

## 1. Preparacion

En la PC que compila: JDK 17 o superior, Maven en PATH y Git. En las tres PCs:
Java, Git, MySQL iniciado y el proyecto completo con sus JAR compilados.
Ejecutar desde la raiz del proyecto:

```powershell
java -version
mvn -version
git --version
mvn clean package
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\test-scripts.ps1
```

Si `mvn` no aparece, agregar el directorio `bin` de Maven al PATH y abrir una
terminal nueva. No hace falta volver a descargar el proyecto. Compilar una vez
y copiar el proyecto con todos los `target/*.jar` a las otras laptops.
Las pruebas Java usan H2 y servicios HTTP simulados; no necesitan MySQL.

## 2. Distribucion en tres laptops

Ejemplo de IPs; reemplazarlas por las direcciones reales de la misma LAN.

| PC | IP de ejemplo | Procesos y puertos | MySQL |
|---|---|---|---|
| 1 | 192.168.1.10 | Config 8888, Eureka 8761, Gateway 8080, equipos A 8082 | Equipos |
| 2 | 192.168.1.20 | Encuentros 8081, equipos B 8182 | Encuentros |
| 3 | 192.168.1.30 | Estadisticas 8083 | Estadisticas |

**Equipos A y B usan `futbol_equipos_db` de PC 1.** No crear una base independiente
de equipos para la replica. Los otros servicios usan MySQL local y sus propias
bases. Los scripts fijan los tres nombres `futbol_equipos_db`,
`futbol_encuentros_db` y `futbol_estadisticas_db`.

### MySQL de equipos (PC 1)

Ejecutar como administrador de MySQL, sustituyendo IP y contrasena de ejemplo:

```sql
CREATE DATABASE IF NOT EXISTS futbol_equipos_db;
CREATE USER 'futbol_equipos'@'localhost' IDENTIFIED BY 'CAMBIAR_CLAVE_EQUIPOS';
CREATE USER 'futbol_equipos'@'192.168.1.20' IDENTIFIED BY 'CAMBIAR_CLAVE_EQUIPOS';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
  ON futbol_equipos_db.* TO 'futbol_equipos'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
  ON futbol_equipos_db.* TO 'futbol_equipos'@'192.168.1.20';
```

Si las cuentas ya existen, usar `ALTER USER` para cambiar sus claves y ejecutar
los `GRANT`. Son permisos sobre una sola base; no incluyen `WITH GRANT OPTION`.
Los permisos DDL permiten el `ddl-auto: update` ya utilizado por el proyecto.
Configurar MySQL de PC 1 para escuchar en su interfaz LAN, no solamente en
127.0.0.1. Aplicar cambios de MySQL antes de iniciar los microservicios.

### Firewall y conectividad

PowerShell como administrador, en cada PC (red Windows privada o de dominio):

```powershell
# PC 1: 3306 solo accesible remotamente desde PC 2
.\scripts\abrir-firewall.ps1 -Rol PC1 -IpPc2 192.168.1.20
# PC 2
.\scripts\abrir-firewall.ps1 -Rol PC2
# PC 3
.\scripts\abrir-firewall.ps1 -Rol PC3
```

`-WhatIf` muestra las reglas sin aplicarlas. Las reglas de aplicacion usan
`LocalSubnet`; no cambian el perfil de red. Si existe la antigua regla amplia
`Futbol-Microservicios-LAN`, retirarla manualmente para que no siga dando acceso
a todos los puertos. Otras reglas de MySQL tambien pueden permitir mas acceso.

Desde PC 2 comprobar `Test-NetConnection 192.168.1.10 -Port 3306` y desde PC 3
comprobar los puertos 8888 y 8761. El Wi-Fi debe permitir comunicacion entre
clientes; compartir Wi-Fi por si solo no garantiza que no haya aislamiento.

### Arranque en orden

```powershell
# PC 1
.\scripts\iniciar-pc1-infra.ps1 -IpLocal 192.168.1.10 -DbUser futbol_equipos -DbPass 'CAMBIAR_CLAVE_EQUIPOS'

# PC 2: DbUser/DbPass son de MySQL LOCAL de encuentros;
# EquiposDbUser/EquiposDbPass son de MySQL de PC 1.
.\scripts\iniciar-pc2-encuentros.ps1 -IpPc1 192.168.1.10 -IpLocal 192.168.1.20 -DbUser root -DbPass 'CLAVE_LOCAL_PC2' -EquiposDbUser futbol_equipos -EquiposDbPass 'CAMBIAR_CLAVE_EQUIPOS'

# PC 3
.\scripts\iniciar-pc3-estadisticas.ps1 -IpPc1 192.168.1.10 -IpLocal 192.168.1.30 -DbUser root -DbPass 'CLAVE_LOCAL_PC3'
```

Usar las claves reales sin guardarlas en Git. `DbPort` y `EquiposDbPort` permiten
cambiar los puertos MySQL. `-IpLocal` evita seleccionar interfaces de VPN o Docker.
PC 1 debe alojar MySQL de equipos para esta topologia.

El primer arranque inicializa un repositorio Git dentro de `config-repo`.
Cada arranque de PC 1 confirma los cambios YAML locales en `main` antes de iniciar
Config Server. No hace push ni crea commits en el repositorio principal.
Reiniciar los procesos tras cambiar configuraciones para esta demostracion.
Los scripts comprueban salud `UP` y la instancia exacta registrada en Eureka.
Los logs quedan separados por modulo y puerto en `logs/`.

## 3. Demostracion ante el profesor

1. Abrir `http://192.168.1.10:8761`. Deben aparecer **dos instancias UP de
   EQUIPO-SERVICE**, en IP/puertos distintos, ademas de los otros servicios.
2. Ejecutar desde cualquier PC:

   ```powershell
   .\scripts\probar-balanceo.ps1 -GatewayUrl http://192.168.1.10:8080 -EurekaUrl http://192.168.1.10:8761
   ```

   Hace 20 GET a `/api/equipos/info`, valida las instancias contra Eureka y
   muestra el conteo. Sin otras peticiones concurrentes se espera 10/10 y
   alternancia. No ejecutar simultaneamente el flujo de encuentros: sus llamadas
   a equipos podrian intercalarse en el reparto del Gateway.
3. Verificar los datos compartidos con una escritura y lecturas directas:

   ```powershell
   $nombre = 'Demo balanceo ' + [guid]::NewGuid().ToString('N')
   $body = @{ nombre=$nombre; estadio='Demo'; ciudad='Demo'; directorTecnico='Demo' } | ConvertTo-Json
   $equipo = Invoke-RestMethod -Method Post http://192.168.1.10:8080/api/equipos -ContentType application/json -Body $body
   $a = Invoke-RestMethod "http://192.168.1.10:8082/api/equipos/$($equipo.id)"
   $b = Invoke-RestMethod "http://192.168.1.20:8182/api/equipos/$($equipo.id)"
   if ($a.id -ne $b.id -or $a.nombre -ne $b.nombre) { throw 'Las instancias no comparten los mismos datos.' }
   # Limpiar el equipo de demostracion: no tiene encuentros asociados.
   Invoke-RestMethod -Method Delete "http://192.168.1.10:8080/api/equipos/$($equipo.id)"
   ```

4. Simular la caida de equipos B ejecutando **en PC 2**:

   ```powershell
   .\scripts\detener-servicios.ps1 -Port 8182
   ```

   Desde cualquier PC volver a comprobar:

   ```powershell
   .\scripts\probar-balanceo.ps1 -GatewayUrl http://192.168.1.10:8080 -EurekaUrl http://192.168.1.10:8761 -InstanciasEsperadas 1
   ```

   Puede haber errores mientras Eureka y el Gateway detectan la baja. El script
   espera hasta 90 segundos y exige una tanda completa correcta con una instancia.
   La caida de un proceso no implica recuperacion inmediata de cada solicitud.
5. Recuperar la replica **en PC 2**:

   ```powershell
   .\scripts\iniciar-replica-equipos.ps1 -IpPc1 192.168.1.10 -IpLocal 192.168.1.20 -DbUser futbol_equipos -DbPass 'CAMBIAR_CLAVE_EQUIPOS'
   ```

   Repetir la prueba con `-InstanciasEsperadas 2` y ejecutar
   `.\scripts\probar-flujo.ps1 -GatewayUrl http://192.168.1.10:8080` para comprobar
   el flujo de encuentros y estadisticas. Este ultimo script crea partidos cada
   vez que se ejecuta; usar una base de demostracion y no comparar totales fijos
   entre ejecuciones.

`detener-servicios.ps1` sin `-Port` detiene solo los procesos registrados de este
proyecto en la PC actual. Valida PID, fecha de inicio y comando Java; no mata
cualquier programa que escuche en los puertos. Los procesos iniciados manualmente
antes de este cambio deben cerrarse manualmente. Admite `-WhatIf`.

## 4. Respaldo: una PC y puerto 8081 del laboratorio

Con MySQL local iniciado:

```powershell
.\scripts\iniciar-todo-local.ps1 -DbUser root -DbPass 'CLAVE_LOCAL'
.\scripts\probar-balanceo.ps1
.\scripts\probar-flujo.ps1
```

Se inician siete procesos, incluidos equipos A en 8082 y B en 8182. Para probar
la caida y recuperacion usar los mismos scripts, con sus valores predeterminados
locales y la clave de MySQL local al reiniciar la replica.

En el laboratorio, si 8081 esta ocupado por Reporting Services:

```powershell
# Inspeccion sin detener el servicio
.\scripts\liberar-puerto-8081.bat -WhatIf
# Ejecutar manualmente como administrador
.\scripts\liberar-puerto-8081.bat
# Al terminar: cerrar primero encuentros y restaurar Reporting Services
.\scripts\detener-servicios.ps1
.\scripts\liberar-puerto-8081.bat -Restaurar
```

El .bat invoca PowerShell para detener solamente `SQLServerReportingServices`,
sin `-Force` y sin cambiar su tipo de inicio. No detiene el motor SQL Server.
Si 8081 ya esta libre no hace cambios. Si el servicio no existe o no esta activo,
no mata otro proceso. Guarda un registro para permitir restaurarlo al terminar.
No borrar `logs/reporting-services.json` antes de restaurar. Si el PID es 4
(HTTP.sys), `netsh http show servicestate` ayuda a identificar el consumidor.

Si no se dispone de permisos administrativos o no conviene detener el servicio,
usar `-EncuentroPort 8181` en el inicio local o de PC 2. En LAN usar tambien
`abrir-firewall.ps1 -Rol PC2 -EncuentroPort 8181`. El Gateway sigue descubriendo
encuentros por nombre; no requiere modificar su ruta.

## 5. Validacion y limites

La prueba `LoadBalancerIntegrationTests` levanta el Gateway real y dos servidores
HTTP locales: verifica 20 respuestas alternadas, reparto 10/10, continuidad tras
retirar una instancia del registro y 503 cuando no queda ninguna. Simula el
registro de descubrimiento; la propagacion real de Eureka se comprueba con los
scripts en las laptops. `test-scripts.ps1` comprueba los scripts con operaciones
de procesos y servicios simuladas, sin detener Reporting Services ni abrir reglas.

La disponibilidad demostrada corresponde a **equipo-service**: Gateway, Eureka,
Config Server y el MySQL de equipos siguen siendo puntos unicos en esta practica.
La consistencia de estadisticas, idempotencia de resultados y autenticacion no
se modifican en esta entrega.
