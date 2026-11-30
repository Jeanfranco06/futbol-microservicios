# Fútbol Microservicios — Sistema Distribuido (Config Server + Eureka + API Gateway + MySQL)

Sistema distribuido basado en arquitectura de microservicios para registrar resultados de encuentros de fútbol y calcular la tabla de posiciones, preparado para ejecutarse tanto en **1 PC (local)** como distribuido en **3 PCs en red local (LAN)**.

---

## Arquitectura

```text
Clientes (Postman / PowerShell / Navegador)
                    │
                    ▼
         ┌─────────────────────┐
         │    api-gateway      │ :8080 (Spring Cloud Gateway)
         └──────────┬──────────┘
                    │ (descubrimiento vía Eureka)
         ┌──────────┴──────────┐
         ▼                     ▼
┌───────────────────┐   ┌───────────────────────┐
│ encuentro-service │──▶│  estadistica-service  │ :8083 (MS 3)
│    :8081 (MS 1)   │   │  Tabla de posiciones  │
└─────────┬─────────┘   └──────────▲────────────┘
          │                        │
          ▼                        │
┌───────────────────┐              │
│  equipo-service   │──────────────┘
│    :8082 (MS 2)   │
└─────────┬─────────┘
          │
          ▼
    MySQL (3 bases de datos: futbol_equipos_db, futbol_encuentros_db, futbol_estadisticas_db)

Infraestructura:
- config-server (:8888) ← Git config-repo/
- eureka-server (:8761) ← Registro y descubrimiento de todos los servicios
```

---

## Balanceo de carga y ejecucion

La implementacion incluye **dos instancias de equipo-service** (8082 y 8182),
Spring Cloud LoadBalancer en Gateway y clientes Feign, descubrimiento con Eureka,
una base compartida de equipos y scripts para tres laptops o una PC local.

La [guia de balanceo](docs/BALANCEO.md) contiene los comandos completos de
preparacion, MySQL, firewall, arranque, caida/recuperacion y laboratorio.

### Compilar y verificar

```powershell
mvn clean package
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\test-scripts.ps1
```

### Inicio local

```powershell
.\scripts\iniciar-todo-local.ps1 -DbUser root -DbPass 'CLAVE_LOCAL'
.\scripts\probar-balanceo.ps1
.\scripts\probar-flujo.ps1
.\scripts\detener-servicios.ps1
```

Si Reporting Services ocupa 8081, usar manualmente
`.\scripts\liberar-puerto-8081.bat` como administrador y restaurarlo al terminar
con `-Restaurar`. Como alternativa usar `-EncuentroPort 8181` al iniciar.

### Tres laptops

- PC 1: Config Server, Eureka, Gateway, equipos A y MySQL de equipos.
- PC 2: encuentros con MySQL local y equipos B conectado al MySQL de PC 1.
- PC 3: estadisticas con MySQL local.

Los scripts de firewall ahora requieren `-Rol PC1`, `PC2` o `PC3`.
El arranque de PC 2 requiere `-EquiposDbUser` y `-EquiposDbPass` para la base
compartida. Consultar la guia antes de iniciar en LAN.
