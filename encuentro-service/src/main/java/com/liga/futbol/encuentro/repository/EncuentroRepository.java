package com.liga.futbol.encuentro.repository;

import com.liga.futbol.encuentro.entity.Encuentro;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EncuentroRepository extends JpaRepository<Encuentro, Long> {
    List<Encuentro> findByEquipoLocalIdOrEquipoVisitanteId(Long equipoLocalId, Long equipoVisitanteId);
    List<Encuentro> findByJornada(Integer jornada);
}
