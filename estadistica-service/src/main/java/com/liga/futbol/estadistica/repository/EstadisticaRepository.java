package com.liga.futbol.estadistica.repository;

import com.liga.futbol.estadistica.entity.EstadisticaEquipo;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EstadisticaRepository extends JpaRepository<EstadisticaEquipo, Long> {
}
