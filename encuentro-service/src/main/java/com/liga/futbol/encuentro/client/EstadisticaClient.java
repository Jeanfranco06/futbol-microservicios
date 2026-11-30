package com.liga.futbol.encuentro.client;

import com.liga.futbol.encuentro.dto.ResultadoNotificacionDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "estadistica-service")
public interface EstadisticaClient {

    @PostMapping("/api/estadisticas/registrar-resultado")
    void registrarResultado(@RequestBody ResultadoNotificacionDTO resultado);

    @PostMapping("/api/estadisticas/recalcular")
    void recalcularTabla();
}
