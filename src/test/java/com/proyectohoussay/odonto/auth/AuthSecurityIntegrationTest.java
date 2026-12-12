package com.proyectohoussay.odonto.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyectohoussay.odonto.chatbot.ChatbotService;
import com.proyectohoussay.odonto.chatbot.dto.ChatRequest;
import com.proyectohoussay.odonto.chatbot.dto.ChatResponse;
import com.proyectohoussay.odonto.chatbot.rag.KnowledgeAdminService;
import com.proyectohoussay.odonto.model.Usuario;
import com.proyectohoussay.odonto.patient.ObraSocial;
import com.proyectohoussay.odonto.patient.ObraSocialRepository;
import com.proyectohoussay.odonto.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

@SpringBootTest
@AutoConfigureMockMvc
class AuthSecurityIntegrationTest {

    private static final String PASSWORD = "test-password-123";
    private static final String JWT_SECRET_BASE64 = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ObraSocialRepository obraSocialRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ChatbotService chatbotService;

    @MockitoBean
    private KnowledgeAdminService knowledgeAdminService;

    @BeforeEach
    void setUp() {
        usuarioRepository.deleteAll();
        saveUser("admin", "admin@example.com", "ADMINISTRADOR", true);
        saveUser("dentist", "dentist@example.com", "ODONTOLOGO", true);
        saveUser("reception", "reception@example.com", "RECEPCIONISTA", true);
        saveUser("patient", "patient@example.com", "PACIENTE", true);
        saveUser("disabled", "disabled@example.com", "RECEPCIONISTA", false);
    }

    @Test
    void loginReturnsSignedShortLivedJwtWithUserIdAndNormalizedRole() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("dentist", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.role").value("ODONTOLOGO"))
                .andReturn();

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        String token = response.get("token").asText();
        assertThat(token.split("\\.")).hasSize(3);
        JsonNode claims = objectMapper.readTree(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
        assertThat(claims.get("sub").asText()).isEqualTo("dentist");
        assertThat(claims.get("userId").asLong()).isPositive();
        assertThat(claims.get("role").asText()).isEqualTo("ODONTOLOGO");

        mockMvc.perform(get("/api/turnos")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void invalidCredentialsAndInactiveUsersAreRejectedWithoutToken() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("dentist", "wrong-password")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.token").doesNotExist());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("disabled", PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void healthAndLoginArePublicButOtherEndpointsRequireBearerToken() throws Exception {
        mockMvc.perform(get("/api/health")).andExpect(status().isOk());
        mockMvc.perform(get("/api/usuarios")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registrationAndPasswordResetArePublicButAuthenticatedPasswordChangeRemainsProtected() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"public-user\",\"nombre\":\"Public\",\"apellido\":\"User\",\"email\":\"public-user@example.com\",\"password\":\"test-password-123\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/password-reset/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"missing@example.com\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/password-reset/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"not-a-valid-token\",\"newPassword\":\"new-password-123\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"new-password-123\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void openApiDocumentationIsPublicWhileBusinessEndpointsRemainProtected() throws Exception {
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));

        mockMvc.perform(get("/api/usuarios")).andExpect(status().isUnauthorized());
    }

    @Test
    void expiredSignedJwtIsRejected() throws Exception {
        String token = signedToken("1", "ADMINISTRADOR", Instant.now().minusSeconds(1800), Instant.now().minusSeconds(900));

        mockMvc.perform(get("/api/usuarios")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void receptionistCanUseClinicalOperationsAndReadDirectoryButNotAdminOrClinicalRecords() throws Exception {
        String token = loginAndGetToken("reception");

        mockMvc.perform(get("/api/turnos").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/odontologos").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/especialidades").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/usuarios").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reports").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/historias-clinicas").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/diagnosticos").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/tratamientos").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/usuarios")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void administratorCanManageUsersAndDentistCannotAccessAdministration() throws Exception {
        String administratorToken = loginAndGetToken("admin");
        mockMvc.perform(get("/api/usuarios").header("Authorization", bearer(administratorToken)))
                .andExpect(status().isOk());

        String dentistToken = loginAndGetToken("dentist");
        mockMvc.perform(get("/api/turnos").header("Authorization", bearer(dentistToken)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/usuarios").header("Authorization", bearer(dentistToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reports").header("Authorization", bearer(dentistToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/historias-clinicas").header("Authorization", bearer(dentistToken)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/diagnosticos").header("Authorization", bearer(dentistToken)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/tratamientos").header("Authorization", bearer(dentistToken)))
                .andExpect(status().isOk());
    }

    @Test
    void onlyAdministratorCanAccessReportEndpoints() throws Exception {
        String resumen = "/api/reports";
        String inventario = "/api/reports/inventario";
        String atenciones = "/api/reports/atenciones?desde=2026-04-01&hasta=2026-04-30";
        String anual = "/api/reports/anual?anio=2026";

        mockMvc.perform(get(resumen)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(inventario)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(atenciones)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(anual)).andExpect(status().isUnauthorized());

        String administratorToken = loginAndGetToken("admin");
        mockMvc.perform(get(resumen).header("Authorization", bearer(administratorToken)))
                .andExpect(status().isOk());
        mockMvc.perform(get(inventario).header("Authorization", bearer(administratorToken)))
                .andExpect(status().isOk());
        mockMvc.perform(get(atenciones).header("Authorization", bearer(administratorToken)))
                .andExpect(status().isOk());
        mockMvc.perform(get(anual).header("Authorization", bearer(administratorToken)))
                .andExpect(status().isOk());

        String dentistToken = loginAndGetToken("dentist");
        String receptionistToken = loginAndGetToken("reception");
        String patientToken = loginAndGetToken("patient");
        for (String uri : new String[]{resumen, inventario, atenciones, anual}) {
            mockMvc.perform(get(uri).header("Authorization", bearer(dentistToken)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get(uri).header("Authorization", bearer(receptionistToken)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get(uri).header("Authorization", bearer(patientToken)))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void financialMovementEndpointIsAvailableOnlyToAdministrators() throws Exception {
        String movementRequest = """
                {"tipo":"EGRESO","fecha":"%s","importe":2500.00,"concepto":"Materiales"}
                """.formatted(java.time.LocalDate.now());

        mockMvc.perform(post("/api/finanzas/movimientos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movementRequest))
                .andExpect(status().isUnauthorized());

        String receptionistToken = loginAndGetToken("reception");
        mockMvc.perform(post("/api/finanzas/movimientos")
                        .header("Authorization", bearer(receptionistToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(movementRequest))
                .andExpect(status().isForbidden());

        String administratorToken = loginAndGetToken("admin");
        mockMvc.perform(post("/api/finanzas/movimientos")
                        .header("Authorization", bearer(administratorToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void chatbotAllowsPatientsAndStaffButRejectsAnonymousAndNonAdminKnowledgeChanges() throws Exception {
        when(chatbotService.procesarMensaje(any(ChatRequest.class)))
                .thenReturn(ChatResponse.simple("Respuesta respaldada por fuentes.", "consulta_general"));
        String chatRequest = "{\"mensaje\":\"¿Qué horarios tienen?\"}";
        String knowledgeRequest = "{\"source\":\"faq\",\"version\":\"1\",\"content\":\"## Horarios\\nAtención de lunes a viernes.\"}";

        mockMvc.perform(post("/api/chatbot/ask")
                        .contentType(MediaType.APPLICATION_JSON).content(chatRequest))
                .andExpect(status().isUnauthorized());

        String patientToken = loginAndGetToken("patient");
        mockMvc.perform(post("/api/chatbot/ask")
                        .header("Authorization", bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON).content(chatRequest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.respuesta").value("Respuesta respaldada por fuentes."));
        mockMvc.perform(post("/api/chatbot/knowledge")
                        .header("Authorization", bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON).content(knowledgeRequest))
                .andExpect(status().isForbidden());

        String receptionToken = loginAndGetToken("reception");
        mockMvc.perform(post("/api/chatbot/ask")
                        .header("Authorization", bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON).content(chatRequest))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/chatbot/knowledge")
                        .header("Authorization", bearer(receptionToken))
                        .contentType(MediaType.APPLICATION_JSON).content(knowledgeRequest))
                .andExpect(status().isForbidden());

        String dentistToken = loginAndGetToken("dentist");
        mockMvc.perform(post("/api/chatbot/ask")
                        .header("Authorization", bearer(dentistToken))
                        .contentType(MediaType.APPLICATION_JSON).content(chatRequest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.respuesta").value("Respuesta respaldada por fuentes."));
        mockMvc.perform(post("/api/chatbot/knowledge")
                        .header("Authorization", bearer(dentistToken))
                        .contentType(MediaType.APPLICATION_JSON).content(knowledgeRequest))
                .andExpect(status().isForbidden());

        String receptionistToken = loginAndGetToken("reception");
        mockMvc.perform(post("/api/chatbot/ask")
                        .header("Authorization", bearer(receptionistToken))
                        .contentType(MediaType.APPLICATION_JSON).content(chatRequest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.respuesta").value("Respuesta respaldada por fuentes."));
        mockMvc.perform(post("/api/chatbot/knowledge")
                        .header("Authorization", bearer(receptionistToken))
                        .contentType(MediaType.APPLICATION_JSON).content(knowledgeRequest))
                .andExpect(status().isForbidden());

        String administratorToken = loginAndGetToken("admin");
        mockMvc.perform(post("/api/chatbot/ask")
                        .header("Authorization", bearer(administratorToken))
                        .contentType(MediaType.APPLICATION_JSON).content(chatRequest))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/chatbot/knowledge")
                        .header("Authorization", bearer(administratorToken))
                        .contentType(MediaType.APPLICATION_JSON).content(knowledgeRequest))
                .andExpect(status().isNoContent());
        verify(knowledgeAdminService).ingest(any());
    }

    @Test
    void activeObraSocialCatalogRequiresAuthenticationAndIsAvailableToAllRoles() throws Exception {
        obraSocialRepository.deleteAll();
        obraSocialRepository.save(new ObraSocial("OSDE", "OSDE", "OSDE", true));
        obraSocialRepository.save(new ObraSocial("Inactiva", "INA", "INA", false));

        mockMvc.perform(get("/api/obras-sociales"))
                .andExpect(status().isUnauthorized());

        for (String username : new String[]{"admin", "dentist", "reception", "patient"}) {
            mockMvc.perform(get("/api/obras-sociales")
                            .header("Authorization", bearer(loginAndGetToken(username))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].nombre").value("OSDE"))
                    .andExpect(jsonPath("$[1]").doesNotExist());
        }
    }

    @Test
    void authenticatedUserCanChangeOnlyOwnPasswordWithoutReturningSecrets() throws Exception {
        String token = loginAndGetToken("dentist");
        String newPassword = "new-secure-password-123";

        mockMvc.perform(post("/api/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"" + newPassword + "\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"wrong-password\",\"newPassword\":\"" + newPassword + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(newPassword))));

        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"" + newPassword + "\"}"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("dentist", PASSWORD)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("dentist", newPassword)))
                .andExpect(status().isOk());
    }

    @Test
    void drAnnieAiDiagnosisEndpointsAreAccessibleToPatientsAndStaffWhenAuthenticated() throws Exception {
        mockMvc.perform(get("/api/ia/diagnostico-imagen/catalogo"))
                .andExpect(status().isUnauthorized());

        String patientToken = loginAndGetToken("patient");
        mockMvc.perform(get("/api/ia/diagnostico-imagen/catalogo")
                        .header("Authorization", bearer(patientToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoServicio").value("OPERATIVO"));

        mockMvc.perform(post("/api/ia/diagnostico-imagen/analizar")
                        .header("Authorization", bearer(patientToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipoImagen\":\"RADIOGRAFIA_PANORAMICA\",\"guardarEnHistoria\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoImagen").value("RADIOGRAFIA_PANORAMICA"));
    }

    private void saveUser(String username, String email, String role, boolean active) {
        Usuario user = new Usuario(username, username, "Test", email,
                passwordEncoder.encode(PASSWORD), role, active);
        usuarioRepository.save(user);
    }

    private String loginAndGetToken(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(username, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private String loginJson(String username, String password) {
        return """
                {"usernameOrEmail":"%s","password":"%s"}
                """.formatted(username, password);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String signedToken(String subject, String role, Instant issuedAt, Instant expiresAt) throws Exception {
        String header = Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding().encodeToString(("""
                {"sub":"%s","userId":1,"role":"%s","iat":%d,"exp":%d}
                """).formatted(subject, role, issuedAt.getEpochSecond(), expiresAt.getEpochSecond())
                .getBytes(StandardCharsets.UTF_8));
        String content = header + "." + payload;
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(Base64.getDecoder().decode(JWT_SECRET_BASE64), "HmacSHA256"));
        String signature = Base64.getUrlEncoder().withoutPadding().encodeToString(
                mac.doFinal(content.getBytes(StandardCharsets.US_ASCII)));
        return content + "." + signature;
    }
}
