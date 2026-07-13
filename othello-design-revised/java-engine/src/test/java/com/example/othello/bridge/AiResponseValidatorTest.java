package com.example.othello.bridge;

import com.example.othello.bridge.dto.AiMoveRequest;
import com.example.othello.bridge.dto.AiMoveResponse;
import com.example.othello.domain.Board;
import com.example.othello.domain.PlayerColor;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AiResponseValidatorTest {
    private final AiMoveRequest request = new AiMoveRequest(
            "1.1", "select_move", "req-1", "game-1", 0, PlayerColor.BLACK,
            Board.initial().toRows(), List.of("D3", "C4", "F5", "E6"), 1000);

    @Test
    void acceptsAConsistentLinearQResponse() {
        AiConfiguration config = linearConfig();
        AiMoveResponse response = response("D3", 0.2, 0.0, "model-1", 4L);

        assertDoesNotThrow(() -> AiResponseValidator.validateMove(request, config, response));
    }

    @Test
    void rejectsIllegalMovesVersionMismatchesAndNonFiniteNumbers() {
        AiConfiguration config = linearConfig();
        assertThrows(AiResponseValidator.ProtocolException.class,
                () -> AiResponseValidator.validateMove(
                        request, config, response("A1", 0.2, 0.0, "model-1", 4L)));
        assertThrows(AiResponseValidator.ProtocolException.class,
                () -> AiResponseValidator.validateMove(
                        request, config, response("D3", 0.2, 0.0, "other", 4L)));
        assertThrows(AiResponseValidator.ProtocolException.class,
                () -> AiResponseValidator.validateMove(
                        request, config, response("D3", Double.NaN, 0.0, "model-1", 4L)));
        assertThrows(AiResponseValidator.ProtocolException.class,
                () -> AiResponseValidator.validateMove(
                        request, config, response("D3", 0.2, 0.0, "model-1", -1L)));
        assertThrows(AiResponseValidator.ProtocolException.class,
                () -> AiResponseValidator.validateMove(
                        request, config, response("D3", null, null, "model-1", 4L)));
    }

    @Test
    void gameSeedReplacesTheConfiguredSeedForRandomizedAis() {
        AiConfiguration random = new AiConfiguration(
                AiConfiguration.AiType.RANDOM,
                1000, null, null, null, null, null, null, 1L);
        AiConfiguration greedy = new AiConfiguration(
                AiConfiguration.AiType.GREEDY,
                1000, "COORDINATE_ORDER", null, null, null, null, null, null);

        assertEquals(5001L, random.forGame(5001L).randomSeed());
        assertEquals(5001L, linearConfig().forGame(5001L).randomSeed());
        assertSame(greedy, greedy.forGame(5001L));
    }

    private AiConfiguration linearConfig() {
        return new AiConfiguration(
                AiConfiguration.AiType.LINEAR_Q_LEARNING,
                1000,
                "COORDINATE_ORDER",
                "model-1",
                Path.of("model.json"),
                "ql-linear-v2",
                "q-feature-v2",
                0.0,
                42L);
    }

    private AiMoveResponse response(
            String move, Double qValue, Double epsilon, String modelId, Long thinkingTime) {
        return new AiMoveResponse(
                "1.1", "move_result", "req-1", move, qValue,
                AiMoveResponse.SelectionMode.GREEDY, epsilon, modelId,
                "ql-linear-v2", "q-feature-v2", thinkingTime);
    }
}
