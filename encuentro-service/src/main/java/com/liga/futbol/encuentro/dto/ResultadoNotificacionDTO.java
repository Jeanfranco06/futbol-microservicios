package com.liga.futbol.encuentro.dto;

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
