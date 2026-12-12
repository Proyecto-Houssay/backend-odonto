package com.proyectohoussay.odonto.service;

import com.proyectohoussay.odonto.model.MensajeUsuario;
import com.proyectohoussay.odonto.model.Turno;
import com.proyectohoussay.odonto.repository.MensajeUsuarioRepository;
import com.proyectohoussay.odonto.repository.TurnoRepository;
import com.proyectohoussay.odonto.repository.UsuarioRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;

@Service
public class TurnoRecordatorioService {

    private static final Set<String> ESTADOS_ACTIVOS = Set.of("PENDIENTE", "PROGRAMADO", "EN_ESPERA", "CONFIRMADO");
    private static final DateTimeFormatter FECHA_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final TurnoRepository turnoRepository;
    private final UsuarioRepository usuarioRepository;
    private final MensajeUsuarioRepository mensajeUsuarioRepository;

    public TurnoRecordatorioService(
            TurnoRepository turnoRepository,
            UsuarioRepository usuarioRepository,
            MensajeUsuarioRepository mensajeUsuarioRepository) {
        this.turnoRepository = turnoRepository;
        this.usuarioRepository = usuarioRepository;
        this.mensajeUsuarioRepository = mensajeUsuarioRepository;
    }

    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void enviarRecordatoriosProximos() {
        procesarRecordatorios(LocalDateTime.now());
    }

    @Transactional
    public int procesarRecordatorios(LocalDateTime ahora) {
        int enviados = 0;
        List<Turno> turnos = turnoRepository.findAll();

        for (Turno turno : turnos) {
            if (turno.getFecha() == null || turno.getHora() == null || turno.getPaciente() == null) {
                continue;
            }
            String estado = turno.getEstado() == null ? "" : turno.getEstado().trim().toUpperCase();
            if (!ESTADOS_ACTIVOS.contains(estado)) {
                continue;
            }

            LocalDateTime fechaTurno = LocalDateTime.of(turno.getFecha(), turno.getHora());
            long minutosRestantes = Duration.between(ahora, fechaTurno).toMinutes();
            if (minutosRestantes <= 0) {
                continue;
            }

            Long pacienteId = turno.getPaciente().getId();
            if (pacienteId == null) {
                continue;
            }

            if (!turno.isRecordatorio24hEnviado() && minutosRestantes <= 24 * 60 && minutosRestantes > 5 * 60) {
                if (notificarPaciente(pacienteId,
                        "Recordatorio de turno (24 hs)",
                        "Hola, te recordamos que tenés un turno el " + turno.getFecha().format(FECHA_FMT)
                                + " a las " + turno.getHora().format(HORA_FMT)
                                + ". Podés revisarlo desde la sección Mis turnos.")) {
                    turno.setRecordatorio24hEnviado(true);
                    turnoRepository.save(turno);
                    enviados++;
                }
            }

            if (!turno.isRecordatorio5hEnviado() && minutosRestantes <= 5 * 60) {
                if (notificarPaciente(pacienteId,
                        "Confirmá tu turno (faltan 5 hs)",
                        "Tu turno es hoy a las " + turno.getHora().format(HORA_FMT)
                                + ". Por favor ingresá a Mis turnos para confirmar si asistís o cancelar el turno si no podés ir.")) {
                    turno.setRecordatorio5hEnviado(true);
                    turnoRepository.save(turno);
                    enviados++;
                }
            }
        }
        return enviados;
    }

    private boolean notificarPaciente(Long pacienteId, String asunto, String contenido) {
        return usuarioRepository.findByPacienteId(pacienteId)
                .map(usuario -> {
                    mensajeUsuarioRepository.save(new MensajeUsuario(
                            usuario.getId(),
                            null,
                            "NovaDent · Turnos",
                            asunto,
                            contenido
                    ));
                    return true;
                })
                .orElse(false);
    }
}
