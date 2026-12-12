package com.proyectohoussay.odonto.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class SmtpAccountEmailService implements AccountEmailService {
    private static final Logger logger = LoggerFactory.getLogger(SmtpAccountEmailService.class);

    private final JavaMailSender mailSender;
    private final boolean mailEnabled;
    private final String smtpHost;
    private final String senderAddress;
    private final boolean credentialsPresent;

    public SmtpAccountEmailService(
            JavaMailSender mailSender,
            @Value("${app.mail.enabled:false}") boolean mailEnabled,
            @Value("${spring.mail.host:}") String smtpHost,
            @Value("${app.mail.from:}") String senderAddress,
            @Value("${spring.mail.username:}") String smtpUsername,
            @Value("${spring.mail.password:}") String smtpPassword) {
        this.mailSender = mailSender;
        this.mailEnabled = mailEnabled;
        this.smtpHost = smtpHost;
        this.senderAddress = senderAddress;
        this.credentialsPresent = !smtpUsername.isBlank() && !smtpPassword.isBlank();
    }

    @Override
    public boolean isConfigured() {
        return mailEnabled && !smtpHost.isBlank() && !senderAddress.isBlank() && credentialsPresent;
    }

    @Override
    public boolean sendRegistrationConfirmation(String recipient, String displayName) {
        return send(recipient, "Bienvenido/a a NovaDent · Tu cuenta fue creada",
                "Hola " + displayName + ",\n\n"
                        + "Tu cuenta en NovaDent · Consultorio Odontológico fue creada correctamente. "
                        + "Ya podés ingresar con tu usuario y contraseña para gestionar tus turnos y consultas.\n\n"
                        + "Si tenés alguna consulta o no solicitaste esta cuenta, escribinos a " + senderAddress + ".\n\n"
                        + "Equipo de NovaDent");
    }

    @Override
    public boolean sendPasswordReset(String recipient, String displayName, String resetUrl) {
        return send(recipient, "NovaDent · Restablecer contraseña",
                "Hola " + displayName + ",\n\n"
                        + "Recibimos una solicitud para restablecer la contraseña de tu cuenta en NovaDent. "
                        + "Abrí este enlace dentro de los próximos 30 minutos y elegí una nueva contraseña:\n\n"
                        + resetUrl + "\n\n"
                        + "Si no solicitaste este cambio, ignorá este mensaje o escribinos a " + senderAddress + ".\n\n"
                        + "Equipo de NovaDent");
    }

    private boolean send(String recipient, String subject, String body) {
        if (!isConfigured()) {
            return false;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(senderAddress);
            message.setReplyTo(senderAddress);
            message.setTo(recipient);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
            return true;
        } catch (MailException exception) {
            logger.warn("Account email delivery failed; SMTP configuration or availability should be checked.");
            return false;
        }
    }
}
