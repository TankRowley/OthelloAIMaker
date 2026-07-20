package com.example.othello.bridge;

import com.example.othello.bridge.dto.AiErrorResponse;
import com.example.othello.bridge.dto.AiGameOverAckResponse;
import com.example.othello.bridge.dto.AiGameOverRequest;
import com.example.othello.bridge.dto.AiInitializeRequest;
import com.example.othello.bridge.dto.AiInitializedResponse;
import com.example.othello.bridge.dto.AiMoveRequest;
import com.example.othello.bridge.dto.AiMoveResponse;
import com.example.othello.bridge.dto.AiShutdownAckResponse;
import com.example.othello.bridge.dto.AiShutdownRequest;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jdk8.Jdk8Module;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Python AIプロセスと1行1JSONで同期通信するクライアントです。
 * インスタンスは仕様どおり1対局・1AIプロセスで使用します。
 */
public final class PythonAiClient implements AutoCloseable {
    private static final int STDERR_TAIL_LIMIT = 100;

    private final String protocolVersion;
    private final Process process;
    private final BufferedWriter writer;
    private final BufferedReader reader;
    private final ObjectMapper objectMapper;
    private final ExecutorService ioExecutor;
    private final Deque<String> stderrTail = new ArrayDeque<>();
    private final AtomicLong requestSequence = new AtomicLong();
    private volatile boolean closed;

    private PythonAiClient(String protocolVersion, Process process) {
        this.protocolVersion = Objects.requireNonNull(protocolVersion, "protocolVersion");
        this.process = Objects.requireNonNull(process, "process");
        this.writer = new BufferedWriter(
                new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
        this.reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
        this.objectMapper = new ObjectMapper().registerModule(new Jdk8Module());
        this.ioExecutor = Executors.newVirtualThreadPerTaskExecutor();
        ioExecutor.submit(this::collectStandardError);
    }

    public static PythonAiClient start(List<String> command, String protocolVersion) {
        Objects.requireNonNull(command, "command");
        if (command.isEmpty() || command.stream().anyMatch(value -> value == null || value.isBlank())) {
            throw new IllegalArgumentException("Process command must contain non-blank arguments");
        }
        try {
            Process process = new ProcessBuilder(new ArrayList<>(command)).start();
            return new PythonAiClient(protocolVersion, process);
        } catch (IOException exception) {
            throw new AiClientException(
                    FailureKind.PROCESS_ERROR,
                    "PROCESS_START_ERROR",
                    "Could not start Python AI process",
                    0,
                    null,
                    null,
                    exception);
        }
    }

    public String nextRequestId() {
        return "req-%06d".formatted(requestSequence.incrementAndGet());
    }

    public ObservedResponse<AiInitializedResponse> initialize(
            AiInitializeRequest request, Duration timeout) {
        return exchange(request, request.requestId(), "initialized", AiInitializedResponse.class, timeout);
    }

    public ObservedResponse<AiMoveResponse> selectMove(AiMoveRequest request, Duration timeout) {
        return exchange(request, request.requestId(), "move_result", AiMoveResponse.class, timeout);
    }

    public ObservedResponse<AiGameOverAckResponse> gameOver(
            AiGameOverRequest request, Duration timeout) {
        ObservedResponse<AiGameOverAckResponse> observed = exchange(
                request, request.requestId(), "game_over_ack", AiGameOverAckResponse.class, timeout);
        requireOk(observed.response().status(), "game_over_ack", observed.javaObservedTimeMs());
        return observed;
    }

    public ObservedResponse<AiShutdownAckResponse> shutdown(Duration timeout) {
        AiShutdownRequest request = AiShutdownRequest.create(protocolVersion, nextRequestId());
        ObservedResponse<AiShutdownAckResponse> response = exchange(
                request, request.requestId(), "shutdown_ack", AiShutdownAckResponse.class, timeout);
        requireOk(response.response().status(), "shutdown_ack", response.javaObservedTimeMs());
        closeStreams();
        try {
            if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
        }
        closed = true;
        ioExecutor.shutdownNow();
        return response;
    }

    private synchronized <T> ObservedResponse<T> exchange(
            Object request,
            String requestId,
            String expectedType,
            Class<T> responseType,
            Duration timeout) {
        ensureOpen();
        if (timeout == null || timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("timeout must be positive");
        }

        long startedAt = System.nanoTime();
        try {
            writer.write(objectMapper.writeValueAsString(request));
            writer.newLine();
            writer.flush();
        } catch (IOException exception) {
            throw failure(FailureKind.PROCESS_ERROR, "WRITE_ERROR",
                    "Could not send request to Python AI", startedAt, null, exception);
        }

        Future<String> readTask = ioExecutor.submit(reader::readLine);
        String line;
        try {
            line = readTask.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException exception) {
            long observedMs = elapsedMilliseconds(startedAt);
            readTask.cancel(true);
            terminateForcibly();
            throw new AiClientException(
                    FailureKind.TIMEOUT,
                    "JAVA_WAIT_TIMEOUT",
                    "Python AI response exceeded the Java wait limit",
                    observedMs,
                    null,
                    process.isAlive() ? null : process.exitValue(),
                    exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw failure(FailureKind.PROCESS_ERROR, "INTERRUPTED",
                    "Interrupted while waiting for Python AI", startedAt, null, exception);
        } catch (ExecutionException exception) {
            throw failure(FailureKind.PROCESS_ERROR, "READ_ERROR",
                    "Could not read Python AI response", startedAt, null, exception.getCause());
        }

        long observedMs = elapsedMilliseconds(startedAt);
        if (line == null) {
            Integer exitCode = process.isAlive() ? null : process.exitValue();
            throw new AiClientException(
                    FailureKind.PROCESS_ERROR,
                    "PROCESS_EXITED",
                    "Python AI process ended before returning a response",
                    observedMs,
                    null,
                    exitCode,
                    null);
        }

        try {
            JsonNode root = objectMapper.readTree(line);
            String actualType = text(root, "type");
            if (!protocolVersion.equals(text(root, "protocolVersion"))) {
                throw new AiClientException(
                        FailureKind.PROTOCOL_ERROR,
                        "UNSUPPORTED_VERSION",
                        "Response protocolVersion does not match " + protocolVersion,
                        observedMs, line, null, null);
            }
            if ("error".equals(actualType)) {
                AiErrorResponse error = objectMapper.treeToValue(root, AiErrorResponse.class);
                FailureKind kind = "AI_INTERNAL_ERROR".equals(error.errorCode())
                        || "TIME_LIMIT_EXCEEDED".equals(error.errorCode())
                        ? FailureKind.AI_INTERNAL_ERROR
                        : FailureKind.PROTOCOL_ERROR;
                throw new AiClientException(
                        kind, error.errorCode(), error.message(), observedMs, line, null, null);
            }
            if (!expectedType.equals(actualType)) {
                throw new AiClientException(
                        FailureKind.PROTOCOL_ERROR,
                        "UNEXPECTED_MESSAGE_TYPE",
                        "Expected " + expectedType + " but received " + actualType,
                        observedMs, line, null, null);
            }
            if (!requestId.equals(text(root, "requestId"))) {
                throw new AiClientException(
                        FailureKind.PROTOCOL_ERROR,
                        "REQUEST_ID_MISMATCH",
                        "Response requestId does not match the request",
                        observedMs, line, null, null);
            }
            return new ObservedResponse<>(objectMapper.treeToValue(root, responseType), observedMs, line);
        } catch (JsonProcessingException exception) {
            throw new AiClientException(
                    FailureKind.PROTOCOL_ERROR,
                    "INVALID_JSON",
                    "Python AI returned invalid JSON",
                    observedMs, line, null, exception);
        }
    }

    public List<String> stderrTail() {
        synchronized (stderrTail) {
            return List.copyOf(stderrTail);
        }
    }

    public boolean isAlive() {
        return process.isAlive();
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        closeStreams();
        if (process.isAlive()) {
            process.destroy();
            try {
                if (!process.waitFor(250, TimeUnit.MILLISECONDS)) {
                    process.destroyForcibly();
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                process.destroyForcibly();
            }
        }
        ioExecutor.shutdownNow();
    }

    private void collectStandardError() {
        try (BufferedReader errorReader = new BufferedReader(
                new InputStreamReader(process.getErrorStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = errorReader.readLine()) != null) {
                synchronized (stderrTail) {
                    if (stderrTail.size() == STDERR_TAIL_LIMIT) {
                        stderrTail.removeFirst();
                    }
                    stderrTail.addLast(line);
                }
            }
        } catch (IOException ignored) {
            // プロセス終了時にストリームが閉じるのは正常なため、ここでは対局結果へ変換しません。
        }
    }

    private String text(JsonNode root, String fieldName) {
        JsonNode value = root.get(fieldName);
        return value == null || !value.isTextual() ? null : value.textValue();
    }

    private AiClientException failure(
            FailureKind kind,
            String code,
            String message,
            long startedAt,
            String rawLine,
            Throwable cause) {
        Integer exitCode = process.isAlive() ? null : process.exitValue();
        return new AiClientException(
                kind, code, message, elapsedMilliseconds(startedAt), rawLine, exitCode, cause);
    }

    private long elapsedMilliseconds(long startedAt) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
    }

    private void closeStreams() {
        try {
            writer.close();
        } catch (IOException ignored) {
        }
        try {
            reader.close();
        } catch (IOException ignored) {
        }
    }

    private void terminateForcibly() {
        process.destroyForcibly();
        try {
            process.waitFor(500, TimeUnit.MILLISECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("Python AI client is already closed");
        }
    }

    private void requireOk(String status, String responseType, long observedTimeMs) {
        if (!"OK".equals(status)) {
            throw new AiClientException(
                    FailureKind.PROTOCOL_ERROR,
                    "INVALID_ACK_STATUS",
                    responseType + " status must be OK",
                    observedTimeMs,
                    null,
                    null,
                    null);
        }
    }

    public record ObservedResponse<T>(T response, long javaObservedTimeMs, String rawLine) {
    }

    public enum FailureKind { TIMEOUT, PROCESS_ERROR, PROTOCOL_ERROR, AI_INTERNAL_ERROR }

    public static final class AiClientException extends RuntimeException {
        private final FailureKind kind;
        private final String errorCode;
        private final long javaObservedTimeMs;
        private final String rawLine;
        private final Integer processExitCode;

        public AiClientException(
                FailureKind kind,
                String errorCode,
                String message,
                long javaObservedTimeMs,
                String rawLine,
                Integer processExitCode,
                Throwable cause) {
            super(message, cause);
            this.kind = kind;
            this.errorCode = errorCode;
            this.javaObservedTimeMs = javaObservedTimeMs;
            this.rawLine = rawLine;
            this.processExitCode = processExitCode;
        }

        public FailureKind kind() { return kind; }
        public String errorCode() { return errorCode; }
        public long javaObservedTimeMs() { return javaObservedTimeMs; }
        public String rawLine() { return rawLine; }
        public Integer processExitCode() { return processExitCode; }
    }
}
