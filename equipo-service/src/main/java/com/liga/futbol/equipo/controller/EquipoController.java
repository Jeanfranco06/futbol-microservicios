package com.liga.futbol.equipo.controller;

import com.liga.futbol.equipo.dto.EquipoDTO;
import com.liga.futbol.equipo.dto.EquipoPerfilDTO;
import com.liga.futbol.equipo.service.EquipoService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.InetAddress;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/equipos")
public class EquipoController {

    private final EquipoService equipoService;

    @Value("${spring.application.name:equipo-service}")
    private String appName;

    @Value("${server.port:8082}")
    private String serverPort;

    @Value("${eureka.instance.ip-address:127.0.0.1}")
    private String instanceIp;

    public EquipoController(EquipoService equipoService) {
        this.equipoService = equipoService;
    }

    @PostMapping
    public ResponseEntity<EquipoDTO> registrar(@Valid @RequestBody EquipoDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(equipoService.registrar(dto));
    }

    @GetMapping
    public ResponseEntity<List<EquipoDTO>> listar() {
        return ResponseEntity.ok(equipoService.listar());
    }

    @GetMapping("/{id}")
    public ResponseEntity<EquipoDTO> obtenerPorId(@PathVariable Long id) {
        return ResponseEntity.ok(equipoService.obtenerPorId(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<EquipoDTO> actualizar(@PathVariable Long id, @Valid @RequestBody EquipoDTO dto) {
        return ResponseEntity.ok(equipoService.actualizar(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        equipoService.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/perfil")
    public ResponseEntity<EquipoPerfilDTO> obtenerPerfil(@PathVariable Long id) {
        return ResponseEntity.ok(equipoService.obtenerPerfil(id));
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
