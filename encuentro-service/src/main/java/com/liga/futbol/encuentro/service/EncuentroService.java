package com.liga.futbol.encuentro.service;

import com.liga.futbol.encuentro.client.EquipoClient;
import com.liga.futbol.encuentro.client.EstadisticaClient;
import com.liga.futbol.encuentro.config.EncuentroProperties;
import com.liga.futbol.encuentro.dto.EncuentroRequestDTO;
import com.liga.futbol.encuentro.dto.EncuentroResponseDTO;
import com.liga.futbol.encuentro.dto.EquipoRemoteDTO;
import com.liga.futbol.encuentro.dto.ResultadoNotificacionDTO;
import com.liga.futbol.encuentro.entity.Encuentro;
import com.liga.futbol.encuentro.repository.EncuentroRepository;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class EncuentroService {

    private static final Logger log = LoggerFactory.getLogger(EncuentroService.class);

    private final EncuentroRepository encuentroRepository;
    private final EquipoClient equipoClient;
    private final EstadisticaClient estadisticaClient;
    private final EncuentroProperties properties;

    public EncuentroService(EncuentroRepository encuentroRepository,
                            EquipoClient equipoClient,
                            EstadisticaClient estadisticaClient,
                            EncuentroProperties properties) {
        this.encuentroRepository = encuentroRepository;
        this.equipoClient = equipoClient;
        this.estadisticaClient = estadisticaClient;
        this.properties = properties;
    }

    @Transactional
    public EncuentroResponseDTO registrarEncuentro(EncuentroRequestDTO dto) {
        validarDatos(dto);

        EquipoRemoteDTO local = obtenerEquipoRemoto(dto.equipoLocalId(), "local");
        EquipoRemoteDTO visitante = obtenerEquipoRemoto(dto.equipoVisitanteId(), "visitante");

        Encuentro encuentro = new Encuentro();
        encuentro.setJornada(dto.jornada() != null ? dto.jornada() : 1);
        encuentro.setEquipoLocalId(local.id());
        encuentro.setEquipoLocalNombre(local.nombre());
        encuentro.setEquipoVisitanteId(visitante.id());
        encuentro.setEquipoVisitanteNombre(visitante.nombre());
        encuentro.setGolesLocal(dto.golesLocal());
        encuentro.setGolesVisitante(dto.golesVisitante());
        encuentro.setFecha(dto.fecha() != null ? dto.fecha() : LocalDate.now());
        encuentro.setEstadio(dto.estadio() != null && !dto.estadio().isBlank() ? dto.estadio() : local.estadio());
        encuentro.setEstado("FINALIZADO");

        Encuentro guardado = encuentroRepository.save(encuentro);

        boolean notificado = false;
        try {
            estadisticaClient.registrarResultado(new ResultadoNotificacionDTO(
                    guardado.getId(),
                    guardado.getEquipoLocalId(),
                    guardado.getEquipoLocalNombre(),
                    guardado.getEquipoVisitanteId(),
                    guardado.getEquipoVisitanteNombre(),
                    guardado.getGolesLocal(),
                    guardado.getGolesVisitante()
            ));
            notificado = true;
        } catch (Exception ex) {
            log.warn("Encuentro {} guardado, pero no se pudo notificar a estadistica-service: {}",
                    guardado.getId(), ex.getMessage());
        }

        return toDTO(guardado, notificado);
    }

    @Transactional(readOnly = true)
    public List<EncuentroResponseDTO> listar(Long equipoId, Integer jornada) {
        List<Encuentro> encuentros;
        if (equipoId != null) {
            encuentros = encuentroRepository.findByEquipoLocalIdOrEquipoVisitanteId(equipoId, equipoId);
        } else if (jornada != null) {
            encuentros = encuentroRepository.findByJornada(jornada);
        } else {
            encuentros = encuentroRepository.findAll();
        }
        return encuentros.stream().map(e -> toDTO(e, true)).toList();
    }

    @Transactional(readOnly = true)
    public EncuentroResponseDTO obtenerPorId(Long id) {
        Encuentro encuentro = encuentroRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Encuentro no encontrado con ID: " + id));
        return toDTO(encuentro, true);
    }

    @Transactional
    public EncuentroResponseDTO actualizarEncuentro(Long id, EncuentroRequestDTO dto) {
        validarDatos(dto);
        Encuentro encuentro = encuentroRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Encuentro no encontrado con ID: " + id));

        EquipoRemoteDTO local = obtenerEquipoRemoto(dto.equipoLocalId(), "local");
        EquipoRemoteDTO visitante = obtenerEquipoRemoto(dto.equipoVisitanteId(), "visitante");

        encuentro.setJornada(dto.jornada() != null ? dto.jornada() : encuentro.getJornada());
        encuentro.setEquipoLocalId(local.id());
        encuentro.setEquipoLocalNombre(local.nombre());
        encuentro.setEquipoVisitanteId(visitante.id());
        encuentro.setEquipoVisitanteNombre(visitante.nombre());
        encuentro.setGolesLocal(dto.golesLocal());
        encuentro.setGolesVisitante(dto.golesVisitante());
        if (dto.fecha() != null) {
            encuentro.setFecha(dto.fecha());
        }
        if (dto.estadio() != null && !dto.estadio().isBlank()) {
            encuentro.setEstadio(dto.estadio());
        }

        Encuentro guardado = encuentroRepository.save(encuentro);

        boolean recalculado = false;
        try {
            estadisticaClient.recalcularTabla();
            recalculado = true;
        } catch (Exception ex) {
            log.warn("No se pudo recalcular tabla tras actualizar encuentro {}: {}", id, ex.getMessage());
        }

        return toDTO(guardado, recalculado);
    }

    @Transactional
    public void eliminarEncuentro(Long id) {
        if (!encuentroRepository.existsById(id)) {
            throw new IllegalArgumentException("Encuentro no encontrado con ID: " + id);
        }
        encuentroRepository.deleteById(id);
        try {
            estadisticaClient.recalcularTabla();
        } catch (Exception ex) {
            log.warn("No se pudo recalcular tabla tras eliminar encuentro {}: {}", id, ex.getMessage());
        }
    }

    private void validarDatos(EncuentroRequestDTO dto) {
        if (dto.equipoLocalId().equals(dto.equipoVisitanteId())) {
            throw new IllegalArgumentException("Un equipo no puede enfrentarse consigo mismo");
        }
        if (dto.golesLocal() < 0 || dto.golesVisitante() < 0) {
            throw new IllegalArgumentException("Los goles no pueden ser negativos");
        }
        int maxGoles = properties.getGolesMaximosPermitidos();
        if (dto.golesLocal() > maxGoles || dto.golesVisitante() > maxGoles) {
            throw new IllegalArgumentException("Los goles superan el máximo permitido configurado (" + maxGoles + ")");
        }
    }

    private EquipoRemoteDTO obtenerEquipoRemoto(Long equipoId, String rol) {
        try {
            EquipoRemoteDTO equipo = equipoClient.obtenerEquipo(equipoId);
            if (equipo == null || equipo.id() == null) {
                throw new IllegalArgumentException("No existe el equipo " + rol + " con ID: " + equipoId);
            }
            return equipo;
        } catch (FeignException.NotFound ex) {
            throw new IllegalArgumentException("No existe el equipo " + rol + " con ID: " + equipoId);
        } catch (FeignException ex) {
            throw new IllegalStateException("Error comunicándose con equipo-service: " + ex.getMessage(), ex);
        }
    }

    private EncuentroResponseDTO toDTO(Encuentro e, boolean notificado) {
        return new EncuentroResponseDTO(
                e.getId(),
                e.getJornada(),
                e.getEquipoLocalId(),
                e.getEquipoLocalNombre(),
                e.getEquipoVisitanteId(),
                e.getEquipoVisitanteNombre(),
                e.getGolesLocal(),
                e.getGolesVisitante(),
                e.getFecha(),
                e.getEstadio(),
                e.getEstado(),
                notificado
        );
    }
}
