package com.example.othello.bridge.dto;

public record AiShutdownAckResponse(
        String protocolVersion, String type, String requestId, String status) {
}
