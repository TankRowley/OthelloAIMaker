package com.example.othello.bridge.dto;

public record AiGameOverAckResponse(
        String protocolVersion, String type, String requestId, String status) {
}
