package com.liga.futbol.equipo.service;

import com.liga.futbol.equipo.client.EstadisticaClient;
import com.liga.futbol.equipo.dto.EquipoDTO;
import com.liga.futbol.equipo.dto.EquipoPerfilDTO;
import com.liga.futbol.equipo.dto.EstadisticaEquipoDTO;
import com.liga.futbol.equipo.entity.Equipo;
import com.liga.futbol.equipo.repository.EquipoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class EquipoService {

    private static final Logger log = LoggerFactory.getLogger(EquipoService.class);

    private final EquipoRepository equipoRepository;
    private final EstadisticaClient estadisticaClient;

    public EquipoService(EquipoRepository equipoRepository, EstadisticaClient estadisticaClient) {
        this.equipoRepository = equipoRepository;
        this.estadisticaClient = estadisticaClient;
    }

    @Transactional
    public EquipoDTO registrar(EquipoDTO dto) {
        String nombreLimpio = dto.nombre().trim();
        if (equipoRepository.existsByNombreIgnoreCase(nombreLimpio)) {
            throw new IllegalArgumentException("Ya existe un equipo registrado con el nombre: " + nombreLimpio);
        }
        Equipo equipo = new Equipo(nombreLimpio, dto.estadio(), dto.ciudad(), dto.directorTecnico());
        return toDTO(equipoRepository.save(equipo));
    }

    @Transactional(readOnly = true)
    public List<EquipoDTO> listar() {
        return equipoRepository.findAll().stream().map(this::toDTO).toList();
    }

    @Transactional(readOnly = true)
    public EquipoDTO obtenerPorId(Long id) {
        Equipo equipo = equipoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Equipo no encontrado con ID: " + id));
        return toDTO(equipo);
    }

    @Transactional
    public EquipoDTO actualizar(Long id, EquipoDTO dto) {
        Equipo equipo = equipoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Equipo no encontrado con ID: " + id));
        String nombreLimpio = dto.nombre().trim();
        equipoRepository.findByNombreIgnoreCase(nombreLimpio)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new IllegalArgumentException("Ya existe otro equipo con el nombre: " + nombreLimpio);
                });
        equipo.setNombre(nombreLimpio);
        equipo.setEstadio(dto.estadio());
        equipo.setCiudad(dto.ciudad());
        equipo.setDirectorTecnico(dto.directorTecnico());
        return toDTO(equipoRepository.save(equipo));
    }

    @Transactional
    public void eliminar(Long id) {
        if (!equipoRepository.existsById(id)) {
            throw new IllegalArgumentException("Equipo no encontrado con ID: " + id);
        }
        equipoRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public EquipoPerfilDTO obtenerPerfil(Long id) {
        EquipoDTO equipo = obtenerPorId(id);
        try {
            EstadisticaEquipoDTO estadistica = estadisticaClient.obtenerEstadisticaPorEquipo(id);
            return new EquipoPerfilDTO(equipo, estadistica, "estadistica-service (vía Eureka)");
        } catch (Exception ex) {
            log.warn("No se pudo obtener estadística remota para equipo {}: {}", id, ex.getMessage());
            EstadisticaEquipoDTO vacia = new EstadisticaEquipoDTO(id, equipo.nombre(), 0, 0, 0, 0, 0, 0, 0, 0);
            return new EquipoPerfilDTO(equipo, vacia, "fallback-local (estadistica-service no disponible)");
        }
    }

    private EquipoDTO toDTO(Equipo e) {
        return new EquipoDTO(e.getId(), e.getNombre(), e.getEstadio(), e.getCiudad(), e.getDirectorTecnico());
    }
}
