package com.liga.futbol.estadistica.controller;

import com.liga.futbol.estadistica.config.PuntajeProperties;
import com.liga.futbol.estadistica.dto.PosicionDTO;
import com.liga.futbol.estadistica.dto.ResultadoNotificacionDTO;
import com.liga.futbol.estadistica.service.EstadisticaService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.InetAddress;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/estadisticas")
public class EstadisticaController {

    private final EstadisticaService estadisticaService;
    private final PuntajeProperties puntajeProperties;

    @Value("${spring.application.name:estadistica-service}")
    private String appName;

    @Value("${server.port:8083}")
    private String serverPort;

    @Value("${eureka.instance.ip-address:127.0.0.1}")
    private String instanceIp;

    public EstadisticaController(EstadisticaService estadisticaService, PuntajeProperties puntajeProperties) {
        this.estadisticaService = estadisticaService;
        this.puntajeProperties = puntajeProperties;
    }

    @GetMapping("/tabla-posiciones")
    public ResponseEntity<List<PosicionDTO>> tablaPosiciones() {
        return ResponseEntity.ok(estadisticaService.obtenerTablaPosiciones());
    }

    @GetMapping("/equipo/{equipoId}")
    public ResponseEntity<PosicionDTO> obtenerPorEquipo(@PathVariable Long equipoId) {
        return ResponseEntity.ok(estadisticaService.obtenerPorEquipo(equipoId));
    }

    @PostMapping("/registrar-resultado")
    public ResponseEntity<Map<String, String>> registrarResultado(@RequestBody ResultadoNotificacionDTO dto) {
        estadisticaService.registrarResultado(dto);
        return ResponseEntity.ok(Map.of("estado", "Tabla de posiciones actualizada"));
    }

    @PostMapping("/recalcular")
    public ResponseEntity<List<PosicionDTO>> recalcular() {
        return ResponseEntity.ok(estadisticaService.recalcularTabla());
    }

    @GetMapping("/configuracion")
    public ResponseEntity<Map<String, Object>> configuracion() {
        return ResponseEntity.ok(Map.of(
                "puntosVictoria", puntajeProperties.getVictoria(),
                "puntosEmpate", puntajeProperties.getEmpate(),
                "puntosDerrota", puntajeProperties.getDerrota(),
                "mensaje", puntajeProperties.getMensaje()
        ));
    }

    @GetMapping("/info")
    public ResponseEntity<Map<String, String>> info() {
        String hostname = "desconocido";
        try {
            hostname = InetAddress.getLocalHost().getHostName();
        } catch (Exception ignored) {
        }
        return ResponseEntity.ok(Map.of(
                "service", appName,
                "port", serverPort,
                "instanceIp", instanceIp,
                "hostname", hostname
        ));
    }
}
