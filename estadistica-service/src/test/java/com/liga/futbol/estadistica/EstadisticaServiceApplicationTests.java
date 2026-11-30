package com.liga.futbol.estadistica;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.liga.futbol.estadistica.client.EncuentroClient;
import com.liga.futbol.estadistica.client.EquipoClient;
import com.liga.futbol.estadistica.dto.ResultadoNotificacionDTO;
import com.liga.futbol.estadistica.repository.EstadisticaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:estadisticas_test;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class EstadisticaServiceApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EstadisticaRepository estadisticaRepository;

    @MockitoBean
    private EquipoClient equipoClient;

    @MockitoBean
    private EncuentroClient encuentroClient;

    @BeforeEach
    void limpiar() {
        estadisticaRepository.deleteAll();
    }

    @Test
    void registrarResultadoYCalcularTablaPosiciones() throws Exception {
        ResultadoNotificacionDTO r1 = new ResultadoNotificacionDTO(1L, 1L, "Real Madrid", 2L, "FC Barcelona", 3, 1);
        ResultadoNotificacionDTO r2 = new ResultadoNotificacionDTO(2L, 2L, "FC Barcelona", 3L, "Atlético", 1, 1);

        mockMvc.perform(post("/api/estadisticas/registrar-resultado")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(r1)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/estadisticas/registrar-resultado")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(r2)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/estadisticas/tabla-posiciones"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombreEquipo").value("Real Madrid"))
                .andExpect(jsonPath("$[0].puntos").value(3))
                .andExpect(jsonPath("$[0].diferenciaGoles").value(2))
                .andExpect(jsonPath("$[1].nombreEquipo").value("Atlético"))
                .andExpect(jsonPath("$[1].puntos").value(1))
                .andExpect(jsonPath("$[2].nombreEquipo").value("FC Barcelona"))
                .andExpect(jsonPath("$[2].puntos").value(1));
    }
}
