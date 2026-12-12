package com.proyectohoussay.odonto.patient;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/obras-sociales")
@CrossOrigin(origins = "*")
@SecurityRequirement(name = "bearerAuth")
public class ObraSocialController {

    private final ObraSocialService service;

    public ObraSocialController(ObraSocialService service) {
        this.service = service;
    }

    @GetMapping
    public List<ObraSocialCatalogoDto> listarActivas() {
        return service.listarActivas();
    }
}
