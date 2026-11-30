package com.liga.futbol.encuentro;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.liga.futbol.encuentro.client.EquipoClient;
import com.liga.futbol.encuentro.client.EstadisticaClient;
import com.liga.futbol.encuentro.dto.EncuentroRequestDTO;
import com.liga.futbol.encuentro.dto.EquipoRemoteDTO;
import com.liga.futbol.encuentro.repository.EncuentroRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:encuentros_test;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class EncuentroServiceApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EncuentroRepository encuentroRepository;

    @MockitoBean
    private EquipoClient equipoClient;

    @MockitoBean
    private EstadisticaClient estadisticaClient;

    @BeforeEach
    void limpiar() {
        encuentroRepository.deleteAll();
    }

    @Test
    void registrarEncuentroValidoYNotificarEstadistica() throws Exception {
        when(equipoClient.obtenerEquipo(1L))
                .thenReturn(new EquipoRemoteDTO(1L, "Real Madrid", "Bernabéu", "Madrid", "Ancelotti"));
        when(equipoClient.obtenerEquipo(2L))
                .thenReturn(new EquipoRemoteDTO(2L, "FC Barcelona", "Camp Nou", "Barcelona", "Flick"));

        EncuentroRequestDTO req = new EncuentroRequestDTO(1, 1L, 2L, 3, 1, LocalDate.of(2026, 8, 30), null);

        mockMvc.perform(post("/api/encuentros")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.equipoLocalNombre").value("Real Madrid"))
                .andExpect(jsonPath("$.equipoVisitanteNombre").value("FC Barcelona"))
                .andExpect(jsonPath("$.golesLocal").value(3))
                .andExpect(jsonPath("$.golesVisitante").value(1))
                .andExpect(jsonPath("$.estadisticaNotificada").value(true));

        verify(estadisticaClient).registrarResultado(any());
    }

    @Test
    void rechazarMismoEquipoLocalYVisitante() throws Exception {
        EncuentroRequestDTO req = new EncuentroRequestDTO(1, 1L, 1L, 2, 1, LocalDate.now(), null);

        mockMvc.perform(post("/api/encuentros")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }
}
