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

## Compilación y Pruebas

```powershell
mvn clean package
```

Para compilar omitiendo pruebas:

```powershell
mvn clean package -DskipTests
```

---

## Ejecución en 1 PC (Modo Local)

1. Asegúrate de tener **MySQL** iniciado en `localhost:3306`.
2. Compila los JARs con `mvn clean package -DskipTests`.
3. Ejecuta:
   ```powershell
   .\scripts\iniciar-todo-local.ps1 -DbUser root -DbPass ""
   ```
4. Prueba el flujo completo vía API Gateway:
   ```powershell
   .\scripts\probar-flujo.ps1
   ```
5. Abre Eureka en `http://localhost:8761` para ver los servicios registrados.
6. Para detener todo:
   ```powershell
   .\scripts\detener-servicios.ps1
   ```

---

## Ejecución Distribuida en 3 PCs (Red Local / LAN)

### Requisitos previos en las 3 PCs
1. Conectar las **3 PCs a la misma red** (mismo Wi-Fi, red cableada o hotspot de celular).
2. Copiar el proyecto ya compilado (`mvn clean package -DskipTests`) a las 3 PCs (Java 17+ requerido).
3. En cada PC, abrir PowerShell **como Administrador** y ejecutar:
   ```powershell
   .\scripts\abrir-firewall.ps1
   ```
4. **Base de datos MySQL (2 opciones):**
   * **Opción A (Recomendada — 1 MySQL local en cada PC):** Cada PC tiene su propio MySQL local (`DB_HOST=localhost`). Cada microservicio crea automáticamente su propia base de datos (`futbol_equipos_db` en PC 1, `futbol_encuentros_db` en PC 2, `futbol_estadisticas_db` en PC 3). No requiere configurar accesos remotos de MySQL.
   * **Opción B (1 MySQL central en PC 1):** Crear un usuario remoto en el MySQL de PC 1:
     ```sql
     CREATE USER 'futbol'@'%' IDENTIFIED BY 'futbol123';
     GRANT ALL PRIVILEGES ON *.* TO 'futbol'@'%' WITH GRANT OPTION;
     FLUSH PRIVILEGES;
     ```
     Y pasar `-DbHost <IP_PC1> -DbUser futbol -DbPass futbol123` a los scripts de PC 2 y PC 3.

### Orden de encendido en las 3 PCs

* **PC 1 (Infraestructura + `equipo-service`):**
  ```powershell
  .\scripts\iniciar-pc1-infra.ps1 -DbUser root -DbPass ""
  ```
  El script detecta e imprime la IP LAN de PC 1 (por ejemplo `192.168.1.10`).

* **PC 2 (`encuentro-service`):**
  ```powershell
  .\scripts\iniciar-pc2-encuentros.ps1 -IpPc1 192.168.1.10 -DbUser root -DbPass ""
  ```

* **PC 3 (`estadistica-service`):**
  ```powershell
  .\scripts\iniciar-pc3-estadisticas.ps1 -IpPc1 192.168.1.10 -DbUser root -DbPass ""
  ```

### Verificación en vivo ante el docente
1. Abrir el Dashboard de Eureka desde cualquier PC: `http://192.168.1.10:8761`
   * Se verán registrados `API-GATEWAY`, `EQUIPO-SERVICE`, `ENCUENTRO-SERVICE` y `ESTADISTICA-SERVICE` con las **3 IPs distintas** de las 3 PCs.
2. Ejecutar la prueba de punta a punta pasando por el API Gateway:
   ```powershell
   .\scripts\probar-flujo.ps1 -GatewayUrl http://192.168.1.10:8080
   ```
   * El paso 1 muestra la IP y hostname real de cada PC respondiendo cada microservicio.
   * El paso 3 registra un encuentro en **PC 2**, que llama a **PC 1** (`equipo-service`) y a **PC 3** (`estadistica-service`) automáticamente vía Eureka.
