package com.liga.futbol.estadistica.client;

import com.liga.futbol.estadistica.dto.EncuentroRemoteDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@FeignClient(name = "encuentro-service")
public interface EncuentroClient {

    @GetMapping("/api/encuentros")
    List<EncuentroRemoteDTO> listarEncuentros();
}
