package com.liga.futbol.encuentro.dto;

import java.time.LocalDate;

public record EncuentroResponseDTO(
        Long id,
        Integer jornada,
        Long equipoLocalId,
        String equipoLocalNombre,
        Long equipoVisitanteId,
        String equipoVisitanteNombre,
        Integer golesLocal,
        Integer golesVisitante,
        LocalDate fecha,
        String estadio,
        String estado,
        boolean estadisticaNotificada
) {
}
