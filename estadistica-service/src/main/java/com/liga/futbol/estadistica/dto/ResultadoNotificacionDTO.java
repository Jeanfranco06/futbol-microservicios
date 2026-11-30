package com.liga.futbol.estadistica.dto;

public record ResultadoNotificacionDTO(
        Long encuentroId,
        Long equipoLocalId,
        String equipoLocalNombre,
        Long equipoVisitanteId,
        String equipoVisitanteNombre,
        Integer golesLocal,
        Integer golesVisitante
) {
}
