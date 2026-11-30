package com.liga.futbol.estadistica.dto;

public record PosicionDTO(
        int posicion,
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
