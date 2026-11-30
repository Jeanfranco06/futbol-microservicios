package com.liga.futbol.equipo;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.liga.futbol.equipo.client.EstadisticaClient;
import com.liga.futbol.equipo.dto.EquipoDTO;
import com.liga.futbol.equipo.dto.EstadisticaEquipoDTO;
import com.liga.futbol.equipo.repository.EquipoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:equipos_test;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class EquipoServiceApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EquipoRepository equipoRepository;

    @MockitoBean
    private EstadisticaClient estadisticaClient;

    @BeforeEach
    void limpiar() {
        equipoRepository.deleteAll();
    }

    @Test
    void registrarYListarEquipos() throws Exception {
        EquipoDTO dto = new EquipoDTO(null, "Real Madrid", "Santiago Bernabéu", "Madrid", "Carlo Ancelotti");

        mockMvc.perform(post("/api/equipos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.nombre").value("Real Madrid"));

        mockMvc.perform(get("/api/equipos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void rechazarNombreDuplicado() throws Exception {
        EquipoDTO dto = new EquipoDTO(null, "FC Barcelona", "Camp Nou", "Barcelona", "Hansi Flick");

        mockMvc.perform(post("/api/equipos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/equipos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void obtenerPerfilConEstadisticaRemota() throws Exception {
        EquipoDTO dto = new EquipoDTO(null, "Arsenal", "Emirates", "Londres", "Mikel Arteta");
        String body = mockMvc.perform(post("/api/equipos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long id = objectMapper.readTree(body).get("id").asLong();

        when(estadisticaClient.obtenerEstadisticaPorEquipo(anyLong()))
                .thenReturn(new EstadisticaEquipoDTO(id, "Arsenal", 2, 2, 0, 0, 5, 1, 4, 6));

        mockMvc.perform(get("/api/equipos/" + id + "/perfil"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.equipo.nombre").value("Arsenal"))
                .andExpect(jsonPath("$.estadistica.puntos").value(6));
    }
}
