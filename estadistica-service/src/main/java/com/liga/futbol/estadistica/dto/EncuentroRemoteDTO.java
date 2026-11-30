package com.liga.futbol.estadistica.dto;

import java.time.LocalDate;

public record EncuentroRemoteDTO(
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
        String estado
) {
}
