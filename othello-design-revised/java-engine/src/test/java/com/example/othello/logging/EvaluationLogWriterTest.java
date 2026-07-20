package com.example.othello.logging;

import com.example.othello.bridge.AiConfiguration;
import com.example.othello.domain.Board;
import com.example.othello.domain.PlayerColor;
import com.example.othello.engine.GameResult;
import com.example.othello.evaluation.EvaluationConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EvaluationLogWriterTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void createsAllRequiredArtifactsAndRefusesExistingExperimentId() throws IOException {
        EvaluationConfig config = config();
        EvaluationLogWriter writer = new EvaluationLogWriter(config.outputDirectory());
        OffsetDateTime now = OffsetDateTime.parse("2026-07-13T12:00:00+09:00");
        Map<String, String> hashes = new LinkedHashMap<>();
        hashes.put("a", null);
        hashes.put("b", null);

        writer.initialize(config, hashes, now);
        writer.appendGameResult(new EvaluationLogWriter.GameResultRow(
                "game-1", "eval-1", 1, "pair-1", "opening-1", now, now,
                "a", "b", null, null,
                new GameResult(
                        GameResult.Winner.DRAW, GameResult.ResultType.BOARD_RESULT, null,
                        32, 32, 0, GameResult.EndReason.NORMAL, 60, 62),
                10, 101, "1.1"));
        writer.writeStatus(new EvaluationLogWriter.ExperimentStatus(
                "eval-1", "EVALUATION", EvaluationLogWriter.Status.COMPLETED,
                2, 2, now, now, now, null, null));

        Path directory = config.outputDirectory();
        assertTrue(Files.exists(directory.resolve("metadata.json")));
        assertTrue(Files.exists(directory.resolve("status.json")));
        assertTrue(Files.exists(directory.resolve("game-results.csv")));
        assertTrue(Files.exists(directory.resolve("game-events.jsonl")));
        assertTrue(Files.exists(directory.resolve("error-logs.jsonl")));
        assertEquals(2, Files.readAllLines(directory.resolve("game-results.csv")).size());
        assertTrue(Files.readString(directory.resolve("status.json")).contains("COMPLETED"));
        String metadata = Files.readString(directory.resolve("metadata.json"));
        assertTrue(metadata.contains("3.14.0"));
        assertTrue(metadata.contains("abcdef1"));

        assertThrows(EvaluationLogWriter.LogWriteException.class,
                () -> new EvaluationLogWriter(directory).initialize(config, hashes, now));
    }

    private EvaluationConfig config() {
        return new EvaluationConfig(
                "eval-1", "test", EvaluationConfig.EvaluationPurpose.FINAL_TEST,
                List.of(participant("a", 1), participant("b", 2)),
                2, "openings", true, 100, "1.1",
                new EvaluationConfig.TimeControl(1000, 100, 1100, 3000, 1000),
                new EvaluationConfig.Bootstrap(true, "OPENING_PAIR", 100, 0.95, 9000),
                new EvaluationConfig.Environment("3.14.0", "abcdef1", "sha256:test"),
                List.of(new EvaluationConfig.Opening(
                        "opening-1", Board.initial(), PlayerColor.BLACK, 0, 10,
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
