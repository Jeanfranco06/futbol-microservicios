package com.liga.futbol.encuentro.controller;

import com.liga.futbol.encuentro.config.EncuentroProperties;
import com.liga.futbol.encuentro.dto.EncuentroRequestDTO;
import com.liga.futbol.encuentro.dto.EncuentroResponseDTO;
import com.liga.futbol.encuentro.service.EncuentroService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.InetAddress;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/encuentros")
public class EncuentroController {

    private final EncuentroService encuentroService;
    private final EncuentroProperties properties;

    @Value("${spring.application.name:encuentro-service}")
    private String appName;

    @Value("${server.port:8081}")
    private String serverPort;

    @Value("${eureka.instance.ip-address:127.0.0.1}")
    private String instanceIp;

    public EncuentroController(EncuentroService encuentroService, EncuentroProperties properties) {
        this.encuentroService = encuentroService;
        this.properties = properties;
    }

    @PostMapping
    public ResponseEntity<EncuentroResponseDTO> registrar(@Valid @RequestBody EncuentroRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(encuentroService.registrarEncuentro(dto));
    }

    @GetMapping
    public ResponseEntity<List<EncuentroResponseDTO>> listar(
            @RequestParam(required = false) Long equipoId,
            @RequestParam(required = false) Integer jornada) {
        return ResponseEntity.ok(encuentroService.listar(equipoId, jornada));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EncuentroResponseDTO> obtenerPorId(@PathVariable Long id) {
        return ResponseEntity.ok(encuentroService.obtenerPorId(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<EncuentroResponseDTO> actualizar(@PathVariable Long id,
                                                           @Valid @RequestBody EncuentroRequestDTO dto) {
        return ResponseEntity.ok(encuentroService.actualizarEncuentro(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        encuentroService.eliminarEncuentro(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/configuracion")
    public ResponseEntity<Map<String, Object>> configuracion() {
        return ResponseEntity.ok(Map.of(
                "golesMaximosPermitidos", properties.getGolesMaximosPermitidos(),
                "mensaje", properties.getMensaje()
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
