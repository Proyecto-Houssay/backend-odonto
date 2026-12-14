package com.proyectohoussay.odonto.chatbot;

import com.proyectohoussay.odonto.chatbot.dto.ChatResponse;

import java.util.List;
import java.util.regex.Pattern;

/** Local education and safety routing for recognized topics, independent of any provider. */
final class NoviGuidance {
    private static final Pattern RED_FLAGS = Pattern.compile(
            "(cuesta|dificultad|dificil|no (puedo|puede|logro)|problemas para).{0,32}(respirar|tragar|hablar|pasar saliva)"
                    + "|falta (el )?aire|me ahogo|se (me )?cierra la garganta"
                    + "|(ojo|cuello|garganta).{0,30}(hinch|inflam)|(hinch|inflam).{0,30}(ojo|cuello|garganta)"
                    + "|(sangr|hemorragia).{0,30}(no (para|cede|se detiene|se corta)|abundante|mucho)"
                    + "|no (para|deja) de sangrar|sangrando sin parar");
    private static final String EMERGENCY = "**Busca atención de emergencias ahora.** Llama al servicio de emergencias de tu zona o pide que te acompañen a una guardia hospitalaria. No conduzcas ni esperes un turno o una respuesta por chat.";
    private static final String WARNING = "\n\nSi tienes dificultad para respirar o tragar, hinchazón cerca del ojo o en el cuello, o sangrado abundante que no se detiene, acude a emergencias de inmediato.";
    private static final List<String> CARE = List.of("/mis-turnos", "/mis-reportes", "/mi-odontograma");

    private NoviGuidance() {}

    // Recommendations: NHS Toothache / Emergency dental appointments and ADA MouthHealthy brushing & flossing.
    static ChatResponse answer(String normalized, String intent, boolean patient) {
        String q = normalized.replaceAll("[^a-z0-9]+", " ").trim();
        if (RED_FLAGS.matcher(q).find()) return ChatResponse.simple(EMERGENCY, "emergencias");
        if (has(q, "golpe", "traumatismo", "se me salio un diente", "se me cayo un diente", "diente roto", "rompio un diente", "fractur")) {
            return care("**Busca una guardia odontológica ahora** si hubo un golpe, se rompió o se salió un diente. No esperes una respuesta por el portal.", patient);
        }
        if (has(q, "hinch", "inflam", "fiebre", "absceso", "supura", "pus en", "insoportable", "dolor intenso", "no puedo abrir la boca")) {
            return care("**Solicita atención odontológica urgente hoy.** Si no consigues turno, busca una guardia. Al llamar, explica desde cuándo ocurre y si empeora.", patient);
        }
        if (has(q, "sangr", "hemorragia")) {
            return care("Si sangras después de una extracción, busca atención odontológica urgente. Si notas sangre al cepillarte, pide una revisión de las encías. Evita frotar con fuerza.", patient);
        }
        if (has(q, "dosis", "ibuprof", "paracetamol", "aspirina", "antibiot", "amoxicil", "pastilla", "medicamento", "que tomar", "que puedo tomar", "recetame")) {
            return care("No puedo indicar medicamentos ni dosis. Consulta con un odontólogo o farmacéutico antes de tomar algo y menciona alergias y otros tratamientos. Si hay dolor fuerte, busca atención odontológica hoy.", patient);
        }
        if (has(q, "duele", "duelen", "dolor", "molestia", "punzada", "late la", "sensible", "sensibilidad", "ardor")) {
            return care("**Solicita una revisión odontológica.** Mientras esperas:\n\n1. Elige alimentos blandos y mastica del lado que no te duele.\n2. Evita comidas muy frías, calientes o dulces.\n3. Si el dolor es intenso, tienes fiebre o se hincha la cara, busca una guardia hoy.", patient);
        }
        if (patient && !has(q, "cepill", "hilo dental", "seda dental", "protesis", "brackets", "ortodoncia", "encia", "limpieza dental")) {
            ChatResponse portal = portal(q);
            if (portal != null) return portal;
        }
        if ("turno".equals(intent) || "precio".equals(intent) || "obras_sociales".equals(intent)) return null;
        // NHS: Braces, Dentures and Gum disease. Preserve clinic pricing/coverage requests above.
        if (has(q, "brackets", "ortodoncia", "frenillos")) {
            return ChatResponse.conAcciones("La **ortodoncia** ayuda a alinear los dientes. Si usas brackets:\n\n1. Cepilla con pasta con flúor por la mañana, por la noche y después de comer.\n2. Limpia debajo del alambre con un cepillo interdental a diario.\n3. Evita alimentos duros o pegajosos. Si un bracket se rompe, consulta al ortodoncista.", "ortodoncia", patient ? List.of("/mis-turnos") : List.of());
        }
        if (has(q, "protesis", "dentadura postiza")) {
            return ChatResponse.conAcciones("**Prótesis removible**\n\n1. Retírala y límpiala sobre una toalla para evitar golpes.\n2. Cepíllala por la mañana y por la noche con jabón suave, sin pasta dental. Enjuágala después de comer.\n3. Sigue las instrucciones de tu odontólogo para guardarla. Si se mueve o lastima, pide un ajuste.", "protesis", patient ? List.of("/mis-turnos") : List.of());
        }
        if (has(" " + q, " encia", "gingivitis") && !has(q, "cepill", "hilo dental")) {
            return ChatResponse.conAcciones("**Cuidado de las encías**\n\nCepilla con suavidad la unión entre el diente y la encía dos veces al día. Limpia entre los dientes a diario. Si las encías cambian de color o sangran, solicita una revisión odontológica.", "encias", patient ? List.of("/mis-turnos") : List.of());
        }
        if (has(q, "limpieza dental", "limpieza profesional", "profilaxis")) {
            return ChatResponse.conAcciones("Una **limpieza dental profesional** permite retirar el sarro que el cepillo no elimina. Para prevenir la acumulación de placa, cepilla dos veces al día con pasta con flúor y limpia entre los dientes a diario. Consulta qué frecuencia de controles es adecuada para ti.", "prevencion", patient ? List.of("/mis-turnos") : List.of());
        }
        if (has(q, "hilo dental", "seda dental", "usar el hilo", "pasar el hilo", "entre los dientes")) {
            return ChatResponse.simple("**Hilo dental, una vez al día**\n\n1. Pasa el hilo suavemente entre dos dientes, sin golpear la encía.\n2. Rodéalo en forma de **C** contra un diente.\n3. Deslízalo de arriba abajo y repite en el otro lado con hilo limpio.", "hilo");
        }
        if (has(q, "cepill", "lavar los dientes", "lavarme los dientes", "higiene", "cuidar mis dientes", "limpiar mis dientes", "prevenir caries")) {
            return ChatResponse.simple("**Cepillado: dos minutos, dos veces al día**\n\n1. Usa un cepillo suave y pasta con flúor.\n2. Inclina el cepillo **45° hacia la encía** y haz movimientos cortos y suaves.\n3. Recorre la parte de fuera, la de dentro y las superficies con las que masticas.", "cepillado");
        }
        if (has(q, "caries", "placa", "sarro")) {
            return ChatResponse.conAcciones("La **placa** es una capa pegajosa de bacterias. Puede favorecer la aparición de caries. Si se endurece forma sarro, que debe retirar un profesional.\n\nCepilla los dientes dos veces al día con pasta con flúor y limpia entre ellos cada día. Si notas una mancha o un hueco, solicita una revisión.", "prevencion", patient ? List.of("/mis-turnos") : List.of());
        }
        if (has(q, "sacar una muela", "sacarme", "arrancar", "extraer", "extraje", "me sacaron", "despues de una extraccion")) {
            return care("No intentes extraer un diente en casa. Consulta a un odontólogo para una evaluación. Si ya hubo una extracción, sigue las indicaciones del profesional que la realizó.", patient);
        }
        if (has(" " + q, "muela", "herida", "llaga", "infeccion", "lengua", "boca", "diagnostic", "sintoma", "que tengo", "mi salud")) {
            return care("No puedo determinar la causa por chat. Solicita una evaluación con un odontólogo. Para preparar la consulta, anota dónde lo notas, cuándo empezó y si ha cambiado.", patient);
        }
        return null;
    }

    private static ChatResponse care(String text, boolean patient) {
        return ChatResponse.conAcciones(text + WARNING, "odontograma", patient ? CARE : List.of());
    }

    private static ChatResponse portal(String q) {
        if (has(q, "como ", "donde ", "ayuda", "paso a paso", "no se ", "no entiendo", "no encuentro", "imagen", "guia", "explica")) {
            if (has(q, "turno", "cita")) {
                if (has(q, "cancel", "cambiar", "reprogram")) {
                    return ChatResponse.conAcciones("Abre **Mis turnos** y localiza la cita por fecha y profesional. Si no ves una opción para cambiarla, consulta con recepción. Esta pregunta no modifica tu reserva.", "portal", List.of("/mis-turnos"));
                }
                return ChatResponse.conAcciones("1. Abre **Mis turnos** y elige **Solicitar nuevo turno**.\n2. Selecciona el profesional, la fecha y una hora disponible.\n3. Revisa los datos y pulsa **Confirmar turno**. Comprueba el estado en Mis turnos.", "guia_turno", List.of("/mis-turnos"));
            }
            if (has(q, "reporte", "reportar", "observacion", "enviar foto")) {
                return ChatResponse.conAcciones("1. Abre **Mis reportes** y elige **Nuevo reporte**.\n2. Completa los datos de la pieza y describe lo que notas.\n3. Pulsa **Enviar reporte** y consulta la respuesta en Mis reportes. No uses este canal para emergencias.", "guia_reporte", List.of("/mis-reportes"));
            }
            if (has(q, "odontograma", "seguimiento")) {
                return ChatResponse.conAcciones("En **Mi odontograma** puedes consultar los registros de cada diente. Abre **Mi seguimiento** para revisar su evolución y las respuestas del equipo.", "portal", List.of("/mi-odontograma", "/mi-seguimiento"));
            }
            if (has(q, "mis datos", "ficha", "perfil", "mensaje", "cuenta", "contrasena")) {
                return ChatResponse.conAcciones("Abre **Mis datos** para revisar tu ficha. Para ver tu perfil o el buzón, entra en **Mi Cuenta y Mensajes**. No compartas tu contraseña en el chat.", "portal", List.of("/mis-datos", "/mi-cuenta"));
            }
            if (has(q, "plataforma", "portal", "novadent", "aplicacion", "app", "no entiendo", "imagen")) {
                return ChatResponse.conAcciones("Elige **Mis turnos** para reservar, **Mis reportes** para enviar una observación o **Mi Cuenta y Mensajes** para abrir el buzón. También puedes pedirme una imagen del cepillado, del hilo dental o de los pasos para reservar y enviar reportes.", "portal", List.of("/mis-turnos", "/mis-reportes", "/mi-cuenta"));
            }
        }
        return null;
    }

    private static boolean has(String q, String... terms) {
        for (String term : terms) if (q.contains(term)) return true;
        return false;
    }
}
