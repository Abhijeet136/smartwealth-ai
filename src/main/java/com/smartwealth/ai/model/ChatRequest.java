package com.smartwealth.ai.model;

public record ChatRequest(String message, String sessionId) {
    // Utility constructor to default sessionId if omitted
    public ChatRequest {
        if (sessionId == null || sessionId.trim().isEmpty()) {
            sessionId = "default-session";
        }
    }
}
