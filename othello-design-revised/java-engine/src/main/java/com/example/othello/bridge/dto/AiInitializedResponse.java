package com.example.othello.bridge.dto;

public record AiInitializedResponse(
        String protocolVersion,
        String type,
        String requestId,
        String status,
        String participantId,
        String aiName,
        AiInitializeRequest.Mode mode,
        String modelId,
        String algorithmVersion,
        String featureVersion) {
}
