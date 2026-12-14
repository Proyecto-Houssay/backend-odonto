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

    @Value("${NOVI_IMAGE_MODEL:}")
    private String imageModel;

    public GeminiChatClient(ObjectMapper objectMapper,
                            @Value("${GEMINI_API_KEY:}") String apiKey,
                            @Value("${GEMINI_MODEL:" + DEFAULT_MODEL + "}") String model) {
        this.objectMapper = objectMapper;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null || model.isBlank() ? DEFAULT_MODEL : model.trim();

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(8));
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
        generationConfig.put("maxOutputTokens", 1024);

        String responseBody = post(model, requestBody);
        try {
            return extractText(responseBody);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to parse Gemini response payload.", e);
        }
    }

    String generateIllustration(String prompt) throws IOException {
        if (!isConfigured() || imageModel == null || !imageModel.matches("[a-z0-9.-]+")) return null;
        ObjectNode body = objectMapper.createObjectNode();
        body.putArray("contents").addObject().putArray("parts").addObject().put("text", prompt);
        body.putObject("generationConfig").putArray("responseModalities").add("IMAGE");
        JsonNode response = objectMapper.readTree(post(imageModel, body));
        for (JsonNode part : response.path("candidates").path(0).path("content").path("parts")) {
            JsonNode data = part.path("inlineData");
            String mime = data.path("mimeType").asText();
            String encoded = data.path("data").asText();
            if (("image/png".equals(mime) || "image/jpeg".equals(mime)) && !encoded.isBlank()
                    && encoded.length() <= 4_000_000 && encoded.matches("[A-Za-z0-9+/=]+")) {
                return "data:" + mime + ";base64," + encoded;
            }
        }
        return null;
    }

    private String post(String modelName, ObjectNode requestBody) {
        return restClient.post()
                .uri(URI.create(GEMINI_BASE_URL + modelName + ":generateContent"))
                .header("x-goog-api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .body(String.class);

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
