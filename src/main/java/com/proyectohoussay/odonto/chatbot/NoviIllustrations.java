package com.proyectohoussay.odonto.chatbot;

import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Only fixed educational prompts leave the server. Cache successful images per topic, not per patient. */
final class NoviIllustrations {
    private static final Map<String, String> TOPICS = Map.of(
            "cepillado", "a soft toothbrush next to a toothpaste tube and a two-minute timer",
            "hilo", "a dental floss dispenser with its strand curved into the shape of a C");
    private final Map<String, String> images = new ConcurrentHashMap<>();
    private final Map<String, Instant> retryAfter = new ConcurrentHashMap<>();

    static boolean supports(String topic) {
        return TOPICS.containsKey(topic);
    }

    String get(String topic, GeminiChatClient client) {
        if (client == null || !supports(topic)) return null;
        String cached = images.get(topic);
        if (cached != null) return cached;
        synchronized (retryAfter) {
            Instant now = Instant.now();
            if (now.isBefore(retryAfter.getOrDefault(topic, Instant.EPOCH))) return null;
            retryAfter.put(topic, now.plusSeconds(300));
        }
        try {
            String image = client.generateIllustration("Create a simple high-contrast flat illustration of "
                    + TOPICS.get(topic) + ". White background, navy and teal. No people, text or anatomy.");
            if (image != null) images.put(topic, image);
            return image;
        } catch (IOException | RuntimeException e) {
            LoggerFactory.getLogger(NoviIllustrations.class).warn("Ilustración no disponible: {}", e.getClass().getSimpleName());
            return null;
        }
    }
}
