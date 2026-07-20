package com.example.othello.bridge.dto;

public record AiShutdownRequest(String protocolVersion, String type, String requestId) {
    public static AiShutdownRequest create(String protocolVersion, String requestId) {
        return new AiShutdownRequest(protocolVersion, "shutdown", requestId);
    }
}
