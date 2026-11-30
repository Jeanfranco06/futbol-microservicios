package com.liga.futbol.encuentro.client;

import com.liga.futbol.encuentro.dto.EquipoRemoteDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "equipo-service")
public interface EquipoClient {

    @GetMapping("/api/equipos/{id}")
    EquipoRemoteDTO obtenerEquipo(@PathVariable("id") Long id);
}
