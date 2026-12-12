package com.proyectohoussay.odonto.patient;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ObraSocialService {

    private final ObraSocialRepository repository;

    public ObraSocialService(ObraSocialRepository repository) {
        this.repository = repository;
    }

    public List<ObraSocialCatalogoDto> listarActivas() {
        return repository.findByActivoTrueOrderByNombreAsc().stream()
                .map(obraSocial -> new ObraSocialCatalogoDto(
                        obraSocial.getId(),
                        obraSocial.getNombre(),
                        obraSocial.getSigla(),
                        obraSocial.getCodigo()))
                .toList();
    }
}
