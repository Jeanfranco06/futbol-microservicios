package com.liga.futbol.equipo.dto;

import jakarta.validation.constraints.NotBlank;

public record EquipoDTO(
        Long id,
        @NotBlank(message = "El nombre del equipo es obligatorio")
        String nombre,
        String estadio,
        String ciudad,
        String directorTecnico
) {
}
