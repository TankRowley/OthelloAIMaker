package com.example.othello.bridge.dto;

public record AiErrorResponse(
        String protocolVersion,
        String type,
        String requestId,
        String errorCode,
        String message,
        boolean recoverable) {
}
