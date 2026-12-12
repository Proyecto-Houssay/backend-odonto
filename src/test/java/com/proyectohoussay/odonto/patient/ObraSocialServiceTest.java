package com.proyectohoussay.odonto.patient;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ObraSocialServiceTest {

    private final ObraSocialRepository repository = mock(ObraSocialRepository.class);
    private final ObraSocialService service = new ObraSocialService(repository);

    @Test
    void listarActivas_retornaElCatalogoOrdenadoDesdeElRepositorio() {
        ObraSocial osde = new ObraSocial("OSDE", "OSDE", "OSDE", true);
        osde.setId(2L);
        ObraSocial accord = new ObraSocial("Accord Salud", "ACCORD", "ACCORD", true);
        accord.setId(1L);
        when(repository.findByActivoTrueOrderByNombreAsc()).thenReturn(List.of(accord, osde));

        List<ObraSocialCatalogoDto> result = service.listarActivas();

        assertThat(result).extracting(ObraSocialCatalogoDto::nombre)
                .containsExactly("Accord Salud", "OSDE");
        assertThat(result.get(0).id()).isEqualTo(1L);
        assertThat(result.get(0).sigla()).isEqualTo("ACCORD");
        assertThat(result.get(0).codigo()).isEqualTo("ACCORD");
    }
}
