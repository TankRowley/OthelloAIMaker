package com.example.othello.evaluation;

import com.example.othello.bridge.AiConfiguration;
import com.example.othello.domain.Board;
import com.example.othello.domain.PlayerColor;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EvaluationRunnerInGameFailureTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void timeoutDetailsAndPerGameSeedReachTheFormalLogs() throws Exception {
        EvaluationConfig config = new EvaluationConfig(
                "eval-timeout",
                "timeout test",
                EvaluationConfig.EvaluationPurpose.FINAL_TEST,
                List.of(participant("random-a", 1), participant("random-b", 2)),
                2,
                "test-openings-v1",
                true,
                5000,
                "1.1",
                new EvaluationConfig.TimeControl(100, 0, 100, 2000, 1000),
                new EvaluationConfig.Bootstrap(false, null, 0, 0, 0),
                new EvaluationConfig.Environment("3.14.0", "abcdef1", "sha256:test"),
                List.of(new EvaluationConfig.Opening(
                        "opening-1", Board.initial(), PlayerColor.BLACK, 0, 101,
                        List.of(), EvaluationConfig.EvaluationPurpose.FINAL_TEST)),
                temporaryDirectory.resolve("experiments"));

        EvaluationRunner.Summary summary = new EvaluationRunner().run(config);

        assertEquals(2, summary.completedCount());
        assertTrue(summary.results().stream().allMatch(result ->
                result.endReason() == com.example.othello.engine.GameResult.EndReason.TIMEOUT));
        String errors = Files.readString(config.outputDirectory().resolve("error-logs.jsonl"));
        assertTrue(errors.contains("JAVA_WAIT_TIMEOUT"));
        assertTrue(errors.contains("stderr-before-timeout"));
        assertTrue(errors.contains("requestId"));
        assertTrue(errors.contains("BLACK"));
    }

    private EvaluationConfig.Participant participant(String id, long configuredSeed) {
        return new EvaluationConfig.Participant(
                id,
                id,
                new AiConfiguration(
                        AiConfiguration.AiType.RANDOM,
                        100, null, null, null, null, null, null, configuredSeed),
                fakeAiCommand(),
                null);
    }

    private List<String> fakeAiCommand() {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classPath = System.getProperty(
                "surefire.test.class.path", System.getProperty("java.class.path"));
        return List.of(java, "-cp", classPath, TimeoutAiProcess.class.getName());
    }

    /** 評価ランナーとは別プロセスで、初期化シードを検証してから着手応答を停止します。 */
    public static final class TimeoutAiProcess {
        private TimeoutAiProcess() {
        }

        public static void main(String[] args) throws Exception {
            ObjectMapper mapper = new ObjectMapper();
            BufferedReader input = new BufferedReader(
                    new InputStreamReader(System.in, StandardCharsets.UTF_8));
            String line;
            while ((line = input.readLine()) != null) {
                JsonNode request = mapper.readTree(line);
                String requestId = request.path("requestId").asText();
                switch (request.path("type").asText()) {
                    case "initialize" -> initialize(request, requestId);
                    case "select_move" -> {
                        System.err.println("stderr-before-timeout");
                        System.err.flush();
                        Thread.sleep(5_000);
                    }
                    case "game_over" -> respond("game_over_ack", requestId);
                    case "shutdown" -> {
                        respond("shutdown_ack", requestId);
                        return;
                    }
                    default -> throw new IllegalArgumentException("Unexpected request");
                }
            }
        }

        private static void initialize(JsonNode request, String requestId) {
            String gameId = request.path("gameId").asText();
            long expectedSeed = 5000 + Integer.parseInt(gameId.substring(gameId.length() - 4));
            long actualSeed = request.path("config").path("randomSeed").asLong(Long.MIN_VALUE);
            if (actualSeed != expectedSeed) {
                System.out.printf(
                        "{\"protocolVersion\":\"1.1\",\"type\":\"error\",\"requestId\":\"%s\",\"errorCode\":\"INVALID_REQUEST\",\"message\":\"seed mismatch\",\"recoverable\":false}%n",
                        requestId);
            } else {
                System.out.printf(
                        "{\"protocolVersion\":\"1.1\",\"type\":\"initialized\",\"requestId\":\"%s\",\"status\":\"OK\",\"participantId\":\"%s\",\"aiName\":\"RandomAI\",\"mode\":\"EVALUATION\",\"modelId\":null,\"algorithmVersion\":null,\"featureVersion\":null}%n",
                        requestId,
                        request.path("participantId").asText());
            }
            System.out.flush();
        }

        private static void respond(String type, String requestId) {
            System.out.printf(
                    "{\"protocolVersion\":\"1.1\",\"type\":\"%s\",\"requestId\":\"%s\",\"status\":\"OK\"}%n",
                    type,
                    requestId);
            System.out.flush();
        }
    }
}
