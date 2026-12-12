package com.proyectohoussay.odonto.patient;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ObraSocialController.class)
@AutoConfigureMockMvc(addFilters = false)
class ObraSocialControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ObraSocialService service;

    @Test
    void listarActivas_exponeUnaRespuestaSimpleYEstable() throws Exception {
        when(service.listarActivas()).thenReturn(List.of(
                new ObraSocialCatalogoDto(7L, "OSDE", "OSDE", "OSDE")));

        mockMvc.perform(get("/api/obras-sociales"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].nombre").value("OSDE"))
                .andExpect(jsonPath("$[0].sigla").value("OSDE"))
                .andExpect(jsonPath("$[0].codigo").value("OSDE"));
    }
}
