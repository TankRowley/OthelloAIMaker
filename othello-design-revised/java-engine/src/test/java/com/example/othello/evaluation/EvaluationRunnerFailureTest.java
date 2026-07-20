package com.example.othello.evaluation;

import com.example.othello.bridge.AiConfiguration;
import com.example.othello.domain.Board;
import com.example.othello.domain.PlayerColor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EvaluationRunnerFailureTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void missingModelStillLeavesFailedStatusAndErrorLog() throws IOException {
        Path missingModel = temporaryDirectory.resolve("models/missing/model.json");
        EvaluationConfig config = new EvaluationConfig(
                "eval-missing-model",
                "missing model",
                EvaluationConfig.EvaluationPurpose.FINAL_TEST,
                List.of(qParticipant(missingModel), greedyParticipant()),
                2,
                "test-openings-v1",
                true,
                5000,
                "1.1",
                new EvaluationConfig.TimeControl(1000, 100, 1100, 3000, 1000),
                new EvaluationConfig.Bootstrap(true, "OPENING_PAIR", 100, 0.95, 9000),
                new EvaluationConfig.Environment("3.14.0", "abcdef1", "sha256:test"),
                List.of(new EvaluationConfig.Opening(
                        "opening-1", Board.initial(), PlayerColor.BLACK, 0, 101,
                        List.of(), EvaluationConfig.EvaluationPurpose.FINAL_TEST)),
                temporaryDirectory.resolve("experiments"));

        assertThrows(EvaluationRunner.EvaluationException.class,
                () -> new EvaluationRunner().run(config));

        Path output = config.outputDirectory();
        assertTrue(Files.readString(output.resolve("status.json")).contains("MODEL_LOAD_ERROR"));
        assertTrue(Files.readString(output.resolve("error-logs.jsonl")).contains("MODEL_LOAD_ERROR"));
        assertTrue(Files.exists(output.resolve("metadata.json")));
    }

    private EvaluationConfig.Participant qParticipant(Path modelFile) {
        return new EvaluationConfig.Participant(
                "q-model", "Q model",
                new AiConfiguration(
                        AiConfiguration.AiType.LINEAR_Q_LEARNING,
                        1000, "COORDINATE_ORDER", "q-model", modelFile,
                        "ql-linear-v2", "q-feature-v2", 0.0, 1L),
                List.of("unused-python-command"), "train-1");
    }

    private EvaluationConfig.Participant greedyParticipant() {
        return new EvaluationConfig.Participant(
                "greedy", "Greedy",
                new AiConfiguration(
                        AiConfiguration.AiType.GREEDY,
                        1000, "COORDINATE_ORDER", null, null,
                        null, null, null, null),
                List.of("unused-python-command"), null);
    }
}
