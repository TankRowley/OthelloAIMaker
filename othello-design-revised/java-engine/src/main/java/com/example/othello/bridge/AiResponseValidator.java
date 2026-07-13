package com.example.othello.bridge;

import com.example.othello.bridge.dto.AiInitializedResponse;
import com.example.othello.bridge.dto.AiInitializeRequest;
import com.example.othello.bridge.dto.AiMoveRequest;
import com.example.othello.bridge.dto.AiMoveResponse;

import java.util.Objects;

/** Python応答を盤面へ反映する前に、通信仕様の不変条件をまとめて検証します。 */
public final class AiResponseValidator {
    private AiResponseValidator() {
    }

    public static void validateInitialized(
            String protocolVersion,
            String requestId,
            String participantId,
            AiInitializeRequest.Mode mode,
            AiConfiguration configuration,
            AiInitializedResponse response) {
        common(protocolVersion, requestId, "initialized", response.protocolVersion(),
                response.requestId(), response.type());
        require("OK".equals(response.status()), "Initialization status must be OK");
        require(participantId.equals(response.participantId()), "participantId mismatch");
        require(configuration.aiName().equals(response.aiName()), "aiName mismatch");
        require(mode == response.mode(), "mode mismatch");
        validateModelIdentity(configuration, response.modelId(), response.algorithmVersion(),
                response.featureVersion());
    }

    public static void validateMove(
            AiMoveRequest request,
            AiConfiguration configuration,
            AiMoveResponse response) {
        common(request.protocolVersion(), request.requestId(), "move_result",
                response.protocolVersion(), response.requestId(), response.type());
        require(response.move() != null && request.legalMoves().contains(response.move()),
                "AI returned a move outside the supplied legal moves");
        require(response.selectionMode() != null, "selectionMode is required");
        require(response.aiThinkingTimeMs() != null && response.aiThinkingTimeMs() >= 0,
                "aiThinkingTimeMs must be a non-negative integer");
        require(response.qValue() == null || Double.isFinite(response.qValue()),
                "qValue must be finite or null");
        require(response.epsilon() == null
                        || (Double.isFinite(response.epsilon())
                        && response.epsilon() >= 0.0 && response.epsilon() <= 1.0),
                "epsilon must be finite and between 0 and 1, or null");
        validateModelIdentity(configuration, response.modelId(), response.algorithmVersion(),
                response.featureVersion());
        if (configuration.aiType() == AiConfiguration.AiType.LINEAR_Q_LEARNING) {
            require(response.qValue() != null, "LinearQLearningAI requires qValue");
            require(response.epsilon() != null
                            && Double.compare(configuration.epsilon(), response.epsilon()) == 0,
                    "epsilon mismatch");
        } else {
            require(response.qValue() == null && response.epsilon() == null,
                    "RandomAI and GreedyAI must return null qValue and epsilon");
        }
        if (configuration.aiType() == AiConfiguration.AiType.RANDOM) {
            require(response.selectionMode() == AiMoveResponse.SelectionMode.RANDOM,
                    "RandomAI must use RANDOM selectionMode");
        } else if (configuration.aiType() == AiConfiguration.AiType.GREEDY) {
            require(response.selectionMode() == AiMoveResponse.SelectionMode.GREEDY,
                    "GreedyAI must use GREEDY selectionMode");
        }
    }

    private static void validateModelIdentity(
            AiConfiguration configuration,
            String modelId,
            String algorithmVersion,
            String featureVersion) {
        if (configuration.aiType() == AiConfiguration.AiType.LINEAR_Q_LEARNING) {
            require(Objects.equals(configuration.modelId(), modelId), "modelId mismatch");
            require(Objects.equals(configuration.algorithmVersion(), algorithmVersion),
                    "algorithmVersion mismatch");
            require(Objects.equals(configuration.featureVersion(), featureVersion),
                    "featureVersion mismatch");
        } else {
            require(modelId == null && algorithmVersion == null && featureVersion == null,
                    "Non-model AI must return null model fields");
        }
    }

    private static void common(
            String expectedVersion,
            String expectedRequestId,
            String expectedType,
            String actualVersion,
            String actualRequestId,
            String actualType) {
        require(expectedVersion.equals(actualVersion), "protocolVersion mismatch");
        require(expectedRequestId.equals(actualRequestId), "requestId mismatch");
        require(expectedType.equals(actualType), "message type mismatch");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new ProtocolException(message);
        }
    }

    public static final class ProtocolException extends RuntimeException {
        public ProtocolException(String message) {
            super(message);
        }
    }
}
