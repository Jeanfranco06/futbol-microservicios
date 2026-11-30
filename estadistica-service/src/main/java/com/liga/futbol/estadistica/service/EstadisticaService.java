package com.liga.futbol.estadistica.service;

import com.liga.futbol.estadistica.client.EncuentroClient;
import com.liga.futbol.estadistica.client.EquipoClient;
import com.liga.futbol.estadistica.config.PuntajeProperties;
import com.liga.futbol.estadistica.dto.EncuentroRemoteDTO;
import com.liga.futbol.estadistica.dto.EquipoRemoteDTO;
import com.liga.futbol.estadistica.dto.PosicionDTO;
import com.liga.futbol.estadistica.dto.ResultadoNotificacionDTO;
import com.liga.futbol.estadistica.entity.EstadisticaEquipo;
import com.liga.futbol.estadistica.repository.EstadisticaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class EstadisticaService {

    private final EstadisticaRepository estadisticaRepository;
    private final EquipoClient equipoClient;
    private final EncuentroClient encuentroClient;
    private final PuntajeProperties puntajeProperties;

    public EstadisticaService(EstadisticaRepository estadisticaRepository,
                              EquipoClient equipoClient,
                              EncuentroClient encuentroClient,
                              PuntajeProperties puntajeProperties) {
        this.estadisticaRepository = estadisticaRepository;
        this.equipoClient = equipoClient;
        this.encuentroClient = encuentroClient;
        this.puntajeProperties = puntajeProperties;
    }

    @Transactional
    public void registrarResultado(ResultadoNotificacionDTO dto) {
        int ptsV = puntajeProperties.getVictoria();
        int ptsE = puntajeProperties.getEmpate();
        int ptsD = puntajeProperties.getDerrota();

        EstadisticaEquipo local = estadisticaRepository.findById(dto.equipoLocalId())
                .orElseGet(() -> new EstadisticaEquipo(dto.equipoLocalId(), dto.equipoLocalNombre()));
        local.setNombreEquipo(dto.equipoLocalNombre());
        local.aplicarResultado(dto.golesLocal(), dto.golesVisitante(), ptsV, ptsE, ptsD);

        EstadisticaEquipo visitante = estadisticaRepository.findById(dto.equipoVisitanteId())
                .orElseGet(() -> new EstadisticaEquipo(dto.equipoVisitanteId(), dto.equipoVisitanteNombre()));
        visitante.setNombreEquipo(dto.equipoVisitanteNombre());
        visitante.aplicarResultado(dto.golesVisitante(), dto.golesLocal(), ptsV, ptsE, ptsD);

        estadisticaRepository.saveAll(List.of(local, visitante));
    }

    @Transactional
    public List<PosicionDTO> recalcularTabla() {
        int ptsV = puntajeProperties.getVictoria();
        int ptsE = puntajeProperties.getEmpate();
        int ptsD = puntajeProperties.getDerrota();

        Map<Long, EstadisticaEquipo> mapa = new LinkedHashMap<>();

        List<EquipoRemoteDTO> equipos = equipoClient.listarEquipos();
        if (equipos != null) {
            for (EquipoRemoteDTO eq : equipos) {
                mapa.put(eq.id(), new EstadisticaEquipo(eq.id(), eq.nombre()));
            }
        }

        List<EncuentroRemoteDTO> encuentros = encuentroClient.listarEncuentros();
        if (encuentros != null) {
            for (EncuentroRemoteDTO enc : encuentros) {
                EstadisticaEquipo local = mapa.computeIfAbsent(
                        enc.equipoLocalId(),
                        id -> new EstadisticaEquipo(id, enc.equipoLocalNombre())
                );
                local.aplicarResultado(enc.golesLocal(), enc.golesVisitante(), ptsV, ptsE, ptsD);

                EstadisticaEquipo visitante = mapa.computeIfAbsent(
                        enc.equipoVisitanteId(),
                        id -> new EstadisticaEquipo(id, enc.equipoVisitanteNombre())
                );
                visitante.aplicarResultado(enc.golesVisitante(), enc.golesLocal(), ptsV, ptsE, ptsD);
            }
        }

        estadisticaRepository.deleteAll();
        estadisticaRepository.saveAll(mapa.values());

        return construirTablaOrdenada(new ArrayList<>(mapa.values()));
    }

    @Transactional(readOnly = true)
    public List<PosicionDTO> obtenerTablaPosiciones() {
        return construirTablaOrdenada(estadisticaRepository.findAll());
    }

    @Transactional(readOnly = true)
    public PosicionDTO obtenerPorEquipo(Long equipoId) {
        return obtenerTablaPosiciones().stream()
                .filter(p -> p.equipoId().equals(equipoId))
                .findFirst()
                .orElse(new PosicionDTO(0, equipoId, "Sin partidos registrados", 0, 0, 0, 0, 0, 0, 0, 0));
    }

    private List<PosicionDTO> construirTablaOrdenada(List<EstadisticaEquipo> lista) {
        lista.sort(Comparator
                .comparingInt(EstadisticaEquipo::getPuntos).reversed()
                .thenComparing(Comparator.comparingInt(EstadisticaEquipo::getDiferenciaGoles).reversed())
                .thenComparing(Comparator.comparingInt(EstadisticaEquipo::getGolesFavor).reversed())
                .thenComparing(EstadisticaEquipo::getNombreEquipo, String.CASE_INSENSITIVE_ORDER));

        List<PosicionDTO> resultado = new ArrayList<>();
        int pos = 1;
        for (EstadisticaEquipo e : lista) {
            resultado.add(new PosicionDTO(
                    pos++,
                    e.getEquipoId(),
                    e.getNombreEquipo(),
                    e.getPartidosJugados(),
                    e.getGanados(),
                    e.getEmpatados(),
                    e.getPerdidos(),
                    e.getGolesFavor(),
                    e.getGolesContra(),
                    e.getDiferenciaGoles(),
                    e.getPuntos()
            ));
        }
        return resultado;
    }
}
