package com.proyectohoussay.odonto.chatbot;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ConversationContextStoreTest {

    @Test
    void contextoAislaUsuarioYSesionYLimitaLaCantidadDeTurnos() {
        ConversationContextStore store = new ConversationContextStore(2, 10, 1000);

        store.append(10L, "PACIENTE", "sesion-a", "uno", "respuesta uno");
        store.append(10L, "PACIENTE", "sesion-a", "dos", "respuesta dos");
        store.append(10L, "PACIENTE", "sesion-a", "tres", "respuesta tres");

        assertThat(store.historyFor(10L, "PACIENTE", "sesion-a"))
                .extracting(ConversationContextStore.Message::userMessage)
                .containsExactly("dos", "tres");
        assertThat(store.historyFor(11L, "PACIENTE", "sesion-a")).isEmpty();
        assertThat(store.historyFor(10L, "PACIENTE", "sesion-b")).isEmpty();
    }

    @Test
    void noCreaContextoParaSesionAusente() {
        ConversationContextStore store = new ConversationContextStore(2, 10, 1000);

        store.append(10L, "PACIENTE", null, "uno", "respuesta");

        assertThat(store.size()).isZero();
    }
}
