package com.example.othello.evaluation;

import com.example.othello.bridge.AiConfiguration;
import com.example.othello.domain.Board;
import com.example.othello.domain.PlayerColor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EvaluationConfigTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void acceptsTwoParticipantsAndOneOpeningPerColorPair() {
        assertDoesNotThrow(() -> config("a", "b", Board.initial()));
    }

    @Test
    void rejectsDuplicateParticipantsAndUnreplayableOpenings() {
        assertThrows(IllegalArgumentException.class, () -> config("same", "same", Board.initial()));
        assertThrows(IllegalArgumentException.class, () -> config("a", "b", Board.empty()));
    }

    private EvaluationConfig config(String firstId, String secondId, Board openingBoard) {
        return new EvaluationConfig(
                "eval-1", "test", EvaluationConfig.EvaluationPurpose.FINAL_TEST,
                List.of(participant(firstId, 1), participant(secondId, 2)),
                2, "openings", true, 100, "1.1",
                new EvaluationConfig.TimeControl(1000, 100, 1100, 3000, 1000),
                new EvaluationConfig.Bootstrap(true, "OPENING_PAIR", 100, 0.95, 9000),
                new EvaluationConfig.Environment("3.14.0", "abcdef1", "sha256:test"),
                List.of(new EvaluationConfig.Opening(
                        "opening-1", openingBoard, PlayerColor.BLACK, 0, 10,
                        List.of(), EvaluationConfig.EvaluationPurpose.FINAL_TEST)),
                temporaryDirectory);
    }

    private EvaluationConfig.Participant participant(String id, long seed) {
        return new EvaluationConfig.Participant(
                id, id,
                new AiConfiguration(
                        AiConfiguration.AiType.RANDOM, 1000, null,
                        null, null, null, null, null, seed),
                List.of("python", "ai_runner.py"), null);
    }
}
