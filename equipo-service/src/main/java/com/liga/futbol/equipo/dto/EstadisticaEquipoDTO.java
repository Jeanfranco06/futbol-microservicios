package com.liga.futbol.equipo.dto;

public record EstadisticaEquipoDTO(
        Long equipoId,
        String nombreEquipo,
        int partidosJugados,
        int ganados,
        int empatados,
        int perdidos,
        int golesFavor,
        int golesContra,
        int diferenciaGoles,
        int puntos
) {
}
