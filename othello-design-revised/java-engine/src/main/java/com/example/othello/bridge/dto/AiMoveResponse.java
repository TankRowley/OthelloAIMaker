package com.example.othello.bridge.dto;

public record AiMoveResponse(
        String protocolVersion,
        String type,
        String requestId,
        String move,
        Double qValue,
        SelectionMode selectionMode,
        Double epsilon,
        String modelId,
        String algorithmVersion,
        String featureVersion,
        Long aiThinkingTimeMs) {

    public enum SelectionMode { GREEDY, RANDOM }
}
