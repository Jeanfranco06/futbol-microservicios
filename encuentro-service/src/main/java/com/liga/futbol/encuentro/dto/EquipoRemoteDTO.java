package com.liga.futbol.encuentro.dto;

public record EquipoRemoteDTO(
        Long id,
        String nombre,
        String estadio,
        String ciudad,
        String directorTecnico
) {
}
