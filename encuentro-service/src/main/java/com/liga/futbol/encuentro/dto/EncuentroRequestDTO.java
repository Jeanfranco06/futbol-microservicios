package com.liga.futbol.encuentro.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record EncuentroRequestDTO(
        Integer jornada,
        @NotNull(message = "El equipo local es obligatorio")
        Long equipoLocalId,
        @NotNull(message = "El equipo visitante es obligatorio")
        Long equipoVisitanteId,
        @NotNull(message = "Los goles del equipo local son obligatorios")
        @Min(value = 0, message = "Los goles del equipo local no pueden ser negativos")
        Integer golesLocal,
        @NotNull(message = "Los goles del equipo visitante son obligatorios")
        @Min(value = 0, message = "Los goles del equipo visitante no pueden ser negativos")
        Integer golesVisitante,
        LocalDate fecha,
        String estadio
) {
}
