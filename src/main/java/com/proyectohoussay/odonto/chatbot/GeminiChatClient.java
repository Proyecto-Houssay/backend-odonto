package com.proyectohoussay.odonto.chatbot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Locale;

/**
 * Lightweight client for Google Gemini text generation used by the NovaDent chatbot.
 * Mirrors the v1beta generateContent endpoint and x-goog-api-key authentication used
 * across the application's AI services.
 */
@Component
public class GeminiChatClient {

    private static final String DEFAULT_MODEL = "gemini-3-flash-preview";
    private static final String GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/";

    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    public GeminiChatClient(ObjectMapper objectMapper,
                            @Value("${GEMINI_API_KEY:}") String apiKey,
                            @Value("${GEMINI_MODEL:" + DEFAULT_MODEL + "}") String model) {
        this.objectMapper = objectMapper;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null || model.isBlank() ? DEFAULT_MODEL : model.trim();

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(10));
        requestFactory.setReadTimeout(Duration.ofSeconds(45));
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    public boolean isConfigured() {
        return !apiKey.isBlank() && !apiKey.toLowerCase(Locale.ROOT).startsWith("mock-");
    }

    public String getModel() {
        return model;
    }

    public String generateReply(String systemPrompt, String userPrompt) {
        if (!isConfigured()) {
            throw new IllegalStateException("Gemini API key is not configured.");
        }

        ObjectNode requestBody = objectMapper.createObjectNode();

        if (systemPrompt != null && !systemPrompt.isBlank()) {
            ArrayNode systemParts = requestBody.putObject("systemInstruction").putArray("parts");
            systemParts.addObject().put("text", systemPrompt);
        }

        ArrayNode contents = requestBody.putArray("contents");
        ObjectNode userTurn = contents.addObject();
        userTurn.put("role", "user");
        userTurn.putArray("parts").addObject().put("text", userPrompt == null ? "" : userPrompt);

        ObjectNode generationConfig = requestBody.putObject("generationConfig");
        generationConfig.put("temperature", 0.4);

        String endpoint = GEMINI_BASE_URL + model + ":generateContent";
        String responseBody = restClient.post()
                .uri(URI.create(endpoint))
                .header("x-goog-api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(String.class);

        try {
            return extractText(responseBody);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to parse Gemini response payload.", e);
        }
    }

    String extractText(String responseBody) throws IOException {
        JsonNode payload = objectMapper.readTree(responseBody == null || responseBody.isBlank() ? "{}" : responseBody);
        JsonNode responseParts = payload.path("candidates").path(0).path("content").path("parts");
        StringBuilder answer = new StringBuilder();
        if (responseParts.isArray()) {
            for (JsonNode part : responseParts) {
                if (part.hasNonNull("text")) {
                    if (!answer.isEmpty()) {
                        answer.append('\n');
                    }
                    answer.append(part.get("text").asText());
                }
            }
        }
        return answer.toString().trim();
    }
}
