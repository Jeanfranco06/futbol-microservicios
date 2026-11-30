package com.liga.futbol.equipo.dto;

public record EquipoPerfilDTO(
        EquipoDTO equipo,
        EstadisticaEquipoDTO estadistica,
        String origenEstadistica
) {
}
