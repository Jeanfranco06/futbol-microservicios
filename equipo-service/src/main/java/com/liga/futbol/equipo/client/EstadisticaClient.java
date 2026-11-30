package com.liga.futbol.equipo.client;

import com.liga.futbol.equipo.dto.EstadisticaEquipoDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "estadistica-service")
public interface EstadisticaClient {

    @GetMapping("/api/estadisticas/equipo/{equipoId}")
    EstadisticaEquipoDTO obtenerEstadisticaPorEquipo(@PathVariable("equipoId") Long equipoId);
}
