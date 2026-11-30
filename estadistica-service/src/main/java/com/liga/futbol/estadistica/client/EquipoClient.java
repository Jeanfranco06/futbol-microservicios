package com.liga.futbol.estadistica.client;

import com.liga.futbol.estadistica.dto.EquipoRemoteDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@FeignClient(name = "equipo-service")
public interface EquipoClient {

    @GetMapping("/api/equipos")
    List<EquipoRemoteDTO> listarEquipos();
}
