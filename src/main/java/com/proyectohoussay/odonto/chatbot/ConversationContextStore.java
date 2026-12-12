package com.proyectohoussay.odonto.chatbot;

import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bounded, process-local conversation context. It is never used as an authorization source.
 */
@Component
public class ConversationContextStore {

    private static final int DEFAULT_MAX_TURNS = 8;
    private static final int DEFAULT_MAX_SESSIONS = 256;
    private static final int DEFAULT_MAX_TEXT_LENGTH = 1200;

    private final int maxTurns;
    private final int maxSessions;
    private final int maxTextLength;
    private final Map<ConversationKey, Deque<Message>> sessions =
            new LinkedHashMap<>(16, 0.75f, true);

    public ConversationContextStore() {
        this(DEFAULT_MAX_TURNS, DEFAULT_MAX_SESSIONS, DEFAULT_MAX_TEXT_LENGTH);
    }

    ConversationContextStore(int maxTurns, int maxSessions, int maxTextLength) {
        if (maxTurns < 1 || maxSessions < 1 || maxTextLength < 1) {
            throw new IllegalArgumentException("Conversation context limits must be positive.");
        }
        this.maxTurns = maxTurns;
        this.maxSessions = maxSessions;
        this.maxTextLength = maxTextLength;
    }

    public synchronized void append(Long userId, String role, String sessionId,
                                    String userMessage, String assistantMessage) {
        if (userId == null || sessionId == null || sessionId.isBlank()) {
            return;
        }
        ConversationKey key = new ConversationKey(userId, normalize(role), sessionId.trim());
        Deque<Message> history = sessions.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        history.addLast(new Message(limit(userMessage), limit(assistantMessage)));
        while (history.size() > maxTurns) {
            history.removeFirst();
        }
        while (sessions.size() > maxSessions) {
            sessions.keySet().stream().findFirst().ifPresent(sessions::remove);
        }
    }

    public synchronized List<Message> historyFor(Long userId, String role, String sessionId) {
        if (userId == null || sessionId == null || sessionId.isBlank()) {
            return List.of();
        }
        Deque<Message> history = sessions.get(new ConversationKey(userId, normalize(role), sessionId.trim()));
        return history == null ? List.of() : List.copyOf(history);
    }

    synchronized int size() {
        return sessions.size();
    }

    private String limit(String text) {
        if (text == null) {
            return "";
        }
        String trimmed = text.trim();
        return trimmed.length() <= maxTextLength ? trimmed : trimmed.substring(0, maxTextLength);
    }

    private static String normalize(String role) {
        return role == null || role.isBlank() ? "UNKNOWN" : role.trim().toUpperCase();
    }

    public record Message(String userMessage, String assistantMessage) {
    }

    private record ConversationKey(Long userId, String role, String sessionId) {
    }
}
