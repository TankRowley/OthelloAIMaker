package com.example.othello.bridge;

import com.example.othello.bridge.dto.AiMoveRequest;
import com.example.othello.bridge.dto.AiMoveResponse;
import com.example.othello.domain.Board;
import com.example.othello.domain.PlayerColor;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PythonAiClientTest {
    @Test
    void exchangesOneUtf8JsonObjectPerLine() {
        try (PythonAiClient client = PythonAiClient.start(command("normal"), "1.1")) {
            AiMoveRequest request = request(client.nextRequestId());
            PythonAiClient.ObservedResponse<AiMoveResponse> observed = client.selectMove(
                    request, Duration.ofSeconds(2));

            assertEquals("D3", observed.response().move());
            assertEquals(request.requestId(), observed.response().requestId());
        }
    }

    @Test
    void javaWaitLimitIsTheOfficialTimeoutAndKillsTheProcess() {
        try (PythonAiClient client = PythonAiClient.start(command("timeout"), "1.1")) {
            PythonAiClient.AiClientException exception = assertThrows(
                    PythonAiClient.AiClientException.class,
                    () -> client.selectMove(request(client.nextRequestId()), Duration.ofMillis(100)));

            assertEquals(PythonAiClient.FailureKind.TIMEOUT, exception.kind());
            assertEquals("JAVA_WAIT_TIMEOUT", exception.errorCode());
            assertFalse(client.isAlive());
        }
    }

    private AiMoveRequest request(String requestId) {
        return new AiMoveRequest(
                "1.1", "select_move", requestId, "game-1", 0, PlayerColor.BLACK,
                Board.initial().toRows(), List.of("D3", "C4", "F5", "E6"), 1000);
    }

    private List<String> command(String mode) {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classPath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        return List.of(java, "-cp", classPath, FakeAiProcess.class.getName(), mode);
    }

    /** テスト対象とは別プロセスで動く、最小のJSON Lines応答プログラムです。 */
    public static final class FakeAiProcess {
        private FakeAiProcess() {
        }

        public static void main(String[] args) throws Exception {
            BufferedReader input = new BufferedReader(
                    new InputStreamReader(System.in, StandardCharsets.UTF_8));
            String line = input.readLine();
            if ("timeout".equals(args[0])) {
                Thread.sleep(5_000);
                return;
            }

            ObjectMapper mapper = new ObjectMapper();
            JsonNode request = mapper.readTree(line);
            String requestId = request.path("requestId").asText();
            System.out.println("""
                    {"protocolVersion":"1.1","type":"move_result","requestId":"%s","move":"D3","qValue":null,"selectionMode":"RANDOM","epsilon":null,"modelId":null,"algorithmVersion":null,"featureVersion":null,"aiThinkingTimeMs":1}
                    """.formatted(requestId).strip());
            System.out.flush();
        }
    }
}
