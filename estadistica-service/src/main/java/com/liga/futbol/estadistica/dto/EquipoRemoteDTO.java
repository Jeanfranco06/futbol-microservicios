package com.liga.futbol.estadistica.dto;

public record EquipoRemoteDTO(
        Long id,
        String nombre,
        String estadio,
        String ciudad,
        String directorTecnico
) {
}
