package com.example.othello.bridge.dto;

import com.example.othello.bridge.AiConfiguration;
import com.example.othello.domain.PlayerColor;

import java.util.LinkedHashMap;
import java.util.Map;

public record AiInitializeRequest(
        String protocolVersion,
        String type,
        String requestId,
        String gameId,
        String participantId,
        String aiName,
        PlayerColor player,
        Mode mode,
        Map<String, Object> config) {

    public AiInitializeRequest {
        if (!"initialize".equals(type)) {
            throw new IllegalArgumentException("type must be initialize");
        }
        requireText(protocolVersion, "protocolVersion");
        requireText(requestId, "requestId");
        requireText(gameId, "gameId");
        requireText(participantId, "participantId");
        requireText(aiName, "aiName");
        if (player == null || mode == null || config == null) {
            throw new IllegalArgumentException("player, mode, and config are required");
        }
        config = Map.copyOf(config);
    }

    public static AiInitializeRequest create(
            String protocolVersion,
            String requestId,
            String gameId,
            String participantId,
            PlayerColor player,
            Mode mode,
            AiConfiguration configuration) {
        if (mode == Mode.EVALUATION
                && configuration.aiType() == AiConfiguration.AiType.LINEAR_Q_LEARNING
                && Double.compare(configuration.epsilon(), 0.0) != 0) {
            throw new IllegalArgumentException("Linear Q-learning evaluation requires epsilon = 0.0");
        }

        Map<String, Object> config = new LinkedHashMap<>();
        config.put("defaultTimeLimitMs", configuration.defaultTimeLimitMs());
        putIfNotNull(config, "tieBreakRule", configuration.tieBreakRule());
        putIfNotNull(config, "modelId", configuration.modelId());
        putIfNotNull(config, "modelFile",
                configuration.modelFile() == null ? null : configuration.modelFile().toString());
        putIfNotNull(config, "algorithmVersion", configuration.algorithmVersion());
        putIfNotNull(config, "featureVersion", configuration.featureVersion());
        putIfNotNull(config, "epsilon", configuration.epsilon());
        putIfNotNull(config, "randomSeed", configuration.randomSeed());

        return new AiInitializeRequest(
                protocolVersion, "initialize", requestId, gameId, participantId,
                configuration.aiName(), player, mode, config);
    }

    private static void putIfNotNull(Map<String, Object> target, String key, Object value) {
        if (value != null) {
            target.put(key, value);
        }
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }

    public enum Mode { PLAY, EVALUATION }
}
