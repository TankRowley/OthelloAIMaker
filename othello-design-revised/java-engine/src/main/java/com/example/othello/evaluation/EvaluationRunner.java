package com.example.othello.evaluation;

import com.example.othello.bridge.PythonAiClient;
import com.example.othello.bridge.PythonAiClient.AiClientException;
import com.example.othello.bridge.dto.AiGameOverRequest;
import com.example.othello.bridge.dto.AiInitializeRequest;
import com.example.othello.domain.PlayerColor;
import com.example.othello.engine.GameEngine;
import com.example.othello.engine.GameResult;
import com.example.othello.engine.RuleEngine;
import com.example.othello.logging.EvaluationLogWriter;
import com.example.othello.logging.EvaluationLogWriter.ExperimentStatus;
import com.example.othello.logging.EvaluationLogWriter.GameResultRow;
import com.example.othello.logging.EvaluationLogWriter.Status;
import com.example.othello.player.PythonAiPlayer;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 開幕局面ごとの黒白交換、プロセス寿命、正式ログ、状態遷移を一括管理します。 */
public final class EvaluationRunner {
    private final Clock clock;
    private final GameRunner gameRunner;
    private final ModelHasher modelHasher;

    public EvaluationRunner() {
        this(Clock.systemDefaultZone(), new GameRunner(), new ModelHasher());
    }

    public EvaluationRunner(Clock clock, GameRunner gameRunner, ModelHasher modelHasher) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.gameRunner = Objects.requireNonNull(gameRunner, "gameRunner");
        this.modelHasher = Objects.requireNonNull(modelHasher, "modelHasher");
    }

    public Summary run(EvaluationConfig config) {
        Objects.requireNonNull(config, "config");
        EvaluationLogWriter logWriter = new EvaluationLogWriter(config.outputDirectory());
        OffsetDateTime startedAt = now();
        Map<String, String> hashesBefore;
        int completedCount = 0;
        boolean logsInitialized = false;
        List<GameResult> results = new ArrayList<>();

        try {
            logWriter.initialize(config, emptyModelHashes(config), startedAt);
            logsInitialized = true;
            hashesBefore = modelHashes(config);
            logWriter.writeMetadata(config, hashesBefore, startedAt);
            for (int pairIndex = 0; pairIndex < config.gameCount() / 2; pairIndex++) {
                EvaluationConfig.Opening opening = config.openings().get(pairIndex);
                String pairId = "pair-%03d".formatted(pairIndex + 1);

                for (int colorOrder = 0; colorOrder < 2; colorOrder++) {
                    int gameIndex = pairIndex * 2 + colorOrder + 1;
                    String gameId = "game-%04d".formatted(gameIndex);
                    EvaluationConfig.Participant black = config.participants().get(colorOrder);
                    EvaluationConfig.Participant white = config.participants().get(1 - colorOrder);
                    long gameSeed = config.baseRandomSeed() + gameIndex;

                    PlayedGame played = playGame(
                            config, opening, pairId, gameId, gameSeed, black, white, logWriter);
                    played.outcome().events().forEach(logWriter::appendEvent);
                    if (played.outcome().failure() != null) {
                        logWriter.appendError(errorRecord(
                                config.experimentId(), gameId, pairId,
                                played.outcome().failure(), now()));
                    }
                    logWriter.appendGameResult(new GameResultRow(
                            gameId,
                            config.experimentId(),
                            gameIndex,
                            pairId,
                            opening.openingId(),
                            played.outcome().startedAt(),
                            played.outcome().endedAt(),
                            black.participantId(),
                            white.participantId(),
                            black.configuration().modelId(),
                            white.configuration().modelId(),
                            played.outcome().result(),
                            played.outcome().totalTimeMs(),
                            gameSeed,
                            config.protocolVersion()));

                    results.add(played.outcome().result());
                    completedCount++;
                    OffsetDateTime updatedAt = now();
                    logWriter.writeStatus(new ExperimentStatus(
                            config.experimentId(), "EVALUATION", Status.IN_PROGRESS,
                            config.gameCount(), completedCount, startedAt, updatedAt,
                            null, null, null));
                }
            }

            Map<String, String> hashesAfter = modelHashes(config);
            if (!hashesBefore.equals(hashesAfter)) {
                throw new ModelVersionException("A model file changed during evaluation");
            }

            OffsetDateTime endedAt = now();
            logWriter.writeStatus(new ExperimentStatus(
                    config.experimentId(), "EVALUATION", Status.COMPLETED,
                    config.gameCount(), completedCount, startedAt, endedAt,
                    endedAt, null, null));
            return new Summary(config.experimentId(), completedCount, List.copyOf(results), Status.COMPLETED);
        } catch (RuntimeException exception) {
            OffsetDateTime failedAt = now();
            String code = failureCode(exception);
            try {
                if (logsInitialized) {
                    logWriter.appendError(errorRecord(
                            config.experimentId(), null, null, exception, failedAt));
                }
                logWriter.writeStatus(new ExperimentStatus(
                        config.experimentId(), "EVALUATION", Status.FAILED,
                        config.gameCount(), completedCount, startedAt, failedAt,
                        failedAt, code, exception.getMessage()));
            } catch (RuntimeException statusFailure) {
                exception.addSuppressed(statusFailure);
            }
            throw new EvaluationException("Evaluation failed: " + code, exception);
        }
    }

    private PlayedGame playGame(
            EvaluationConfig config,
            EvaluationConfig.Opening opening,
            String pairId,
            String gameId,
            long gameSeed,
            EvaluationConfig.Participant blackConfig,
            EvaluationConfig.Participant whiteConfig,
            EvaluationLogWriter logWriter) {
        OffsetDateTime startedAt = now();
        long startedNanos = System.nanoTime();
        PythonAiPlayer black = null;
        PythonAiPlayer white = null;
        boolean initialized = false;
        try {
            black = createPlayer(config, blackConfig, gameSeed);
            white = createPlayer(config, whiteConfig, gameSeed);
            black.initialize(
                    gameId, PlayerColor.BLACK, AiInitializeRequest.Mode.EVALUATION,
                    Duration.ofMillis(config.timeControl().initializeTimeoutMs()));
            white.initialize(
                    gameId, PlayerColor.WHITE, AiInitializeRequest.Mode.EVALUATION,
                    Duration.ofMillis(config.timeControl().initializeTimeoutMs()));
            initialized = true;

            GameRunner.Outcome outcome = gameRunner.run(
                    gameId,
                    config.experimentId(),
                    pairId,
                    opening.board(),
                    opening.nextPlayer(),
                    opening.initialMoveCount(),
                    black,
                    white,
                    config.timeControl().perMoveTimeLimitMs());
            notifyGameOver(config, gameId, outcome.result(), black, white, logWriter, pairId);
            return new PlayedGame(outcome);
        } catch (RuntimeException exception) {
            GameResult.EndReason reason = initialized
                    ? GameResult.EndReason.JAVA_INTERNAL_ERROR
                    : initializationReason(exception);
            GameEngine engine = new GameEngine(
                    opening.board(), opening.nextPlayer(), new RuleEngine(), opening.initialMoveCount());
            GameResult result = engine.abnormalResult(
                    GameResult.ResultType.ABORTED, reason, null);
            OffsetDateTime endedAt = now();
            long totalTimeMs = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(
                    System.nanoTime() - startedNanos);
            RuntimeException loggedException = initialized
                    ? new JavaGameException(exception)
                    : exception;
            logWriter.appendError(errorRecord(
                    config.experimentId(), gameId, pairId, loggedException, startedAt, black, white));
            return new PlayedGame(new GameRunner.Outcome(
                    result, List.of(), null, startedAt, endedAt, totalTimeMs));
        } finally {
            shutdown(config, black, logWriter, gameId, pairId);
            shutdown(config, white, logWriter, gameId, pairId);
        }
    }

    private PythonAiPlayer createPlayer(
            EvaluationConfig config,
            EvaluationConfig.Participant participant,
            long gameSeed) {
        PythonAiClient client = PythonAiClient.start(
                participant.processCommand(), config.protocolVersion());
        return new PythonAiPlayer(
                participant.participantId(),
                participant.displayName(),
                config.protocolVersion(),
                participant.configuration().forGame(gameSeed),
                client,
                config.timeControl().javaGraceTimeMs());
    }

    private void notifyGameOver(
            EvaluationConfig config,
            String gameId,
            GameResult result,
            PythonAiPlayer black,
            PythonAiPlayer white,
            EvaluationLogWriter logWriter,
            String pairId) {
        for (PythonAiPlayer player : List.of(black, white)) {
            if (!player.client().isAlive()) {
                continue;
            }
            try {
                String requestId = player.client().nextRequestId();
                player.client().gameOver(
                        AiGameOverRequest.create(config.protocolVersion(), requestId, gameId, result),
                        Duration.ofMillis(config.timeControl().shutdownTimeoutMs()));
            } catch (RuntimeException exception) {
                logWriter.appendError(errorRecord(
                        config.experimentId(), gameId, pairId, exception, now(), player));
            }
        }
    }

    private void shutdown(
            EvaluationConfig config,
            PythonAiPlayer player,
            EvaluationLogWriter logWriter,
            String gameId,
            String pairId) {
        if (player == null) {
            return;
        }
        try {
            if (player.client().isAlive()) {
                player.client().shutdown(Duration.ofMillis(config.timeControl().shutdownTimeoutMs()));
            }
        } catch (RuntimeException exception) {
            logWriter.appendError(errorRecord(
                    config.experimentId(), gameId, pairId, exception, now(), player));
        } finally {
            player.close();
        }
    }

    private GameResult.EndReason initializationReason(RuntimeException exception) {
        if (exception instanceof AiClientException aiException) {
            return switch (aiException.errorCode()) {
                case "MODEL_FILE_NOT_FOUND", "MODEL_LOAD_ERROR", "INVALID_MODEL" ->
                        GameResult.EndReason.MODEL_LOAD_ERROR;
                case "MODEL_ID_MISMATCH", "MODEL_VERSION_MISMATCH" ->
                        GameResult.EndReason.MODEL_VERSION_ERROR;
                default -> GameResult.EndReason.INITIALIZATION_ERROR;
            };
        }
        return GameResult.EndReason.INITIALIZATION_ERROR;
    }

    private Map<String, Object> errorRecord(
            String experimentId,
            String gameId,
            String pairId,
            RuntimeException exception,
            OffsetDateTime createdAt,
            PythonAiPlayer... players) {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("errorId", "error-" + java.util.UUID.randomUUID());
        error.put("gameId", gameId);
        error.put("experimentId", experimentId);
        error.put("openingPairId", pairId);
        error.put("attemptedEventIndex", null);
        error.put("requestId", null);
        error.put("faultPlayer", null);
        PythonAiPlayer identifiedPlayer = players.length == 1 ? players[0] : null;
        error.put("participantId", identifiedPlayer == null ? null : identifiedPlayer.getParticipantId());
        error.put("aiName", identifiedPlayer == null ? null : identifiedPlayer.configuration().aiName());
        error.put("modelId", identifiedPlayer == null ? null : identifiedPlayer.configuration().modelId());
        error.put("errorType", exception instanceof AiClientException
                ? "AI_PROCESS_ERROR"
                : exception instanceof ModelHasher.ModelHashException || exception instanceof ModelVersionException
                        ? "MODEL_ERROR"
                        : "JAVA_ERROR");
        error.put("errorCode", exception instanceof AiClientException ai
                ? ai.errorCode()
                : exception instanceof ModelHasher.ModelHashException
                        ? "MODEL_LOAD_ERROR"
                        : exception instanceof ModelVersionException
                                ? "MODEL_VERSION_ERROR"
                                : exception instanceof JavaGameException
                                        ? "JAVA_INTERNAL_ERROR"
                                : "INITIALIZATION_ERROR");
        error.put("message", exception.getMessage());
        error.put("rawLine", exception instanceof AiClientException ai ? ai.rawLine() : null);
        error.put("processExitCode", exception instanceof AiClientException ai ? ai.processExitCode() : null);
        List<String> stderrLines = java.util.Arrays.stream(players)
                .filter(Objects::nonNull)
                .flatMap(player -> player.client().stderrTail().stream())
                .toList();
        error.put("stderrTail", stderrLines.isEmpty() ? null : String.join("\n", stderrLines));
        error.put("javaObservedTimeMs", exception instanceof AiClientException ai
                ? ai.javaObservedTimeMs() : null);
        error.put("timeLimitMs", null);
        error.put("recoverable", false);
        error.put("createdAt", createdAt);
        return error;
    }

    private Map<String, Object> errorRecord(
            String experimentId,
            String gameId,
            String pairId,
            GameRunner.GameFailure failure,
            OffsetDateTime createdAt) {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("errorId", "error-" + java.util.UUID.randomUUID());
        error.put("gameId", gameId);
        error.put("experimentId", experimentId);
        error.put("openingPairId", pairId);
        error.put("attemptedEventIndex", failure.attemptedEventIndex());
        error.put("requestId", failure.requestId());
        error.put("faultPlayer", failure.faultPlayer());
        error.put("participantId", failure.participantId());
        error.put("aiName", failure.aiName());
        error.put("modelId", failure.modelId());
        error.put("errorType", failure.errorType());
        error.put("errorCode", failure.errorCode());
        error.put("message", failure.message());
        error.put("rawLine", failure.rawLine());
        error.put("processExitCode", failure.processExitCode());
        error.put("stderrTail", failure.stderrTail().isEmpty()
                ? null
                : String.join("\n", failure.stderrTail()));
        error.put("javaObservedTimeMs", failure.javaObservedTimeMs());
        error.put("timeLimitMs", failure.timeLimitMs());
        error.put("recoverable", false);
        error.put("createdAt", createdAt);
        return error;
    }

    private Map<String, String> modelHashes(EvaluationConfig config) {
        Map<String, String> hashes = new LinkedHashMap<>();
        for (EvaluationConfig.Participant participant : config.participants()) {
            hashes.put(
                    participant.participantId(),
                    modelHasher.sha256(participant.configuration().modelFile()));
        }
        return hashes;
    }

    private Map<String, String> emptyModelHashes(EvaluationConfig config) {
        Map<String, String> hashes = new LinkedHashMap<>();
        for (EvaluationConfig.Participant participant : config.participants()) {
            hashes.put(participant.participantId(), null);
        }
        return hashes;
    }

    private String failureCode(RuntimeException exception) {
        if (exception instanceof EvaluationLogWriter.LogWriteException) {
            return "LOG_WRITE_ERROR";
        }
        if (exception instanceof ModelHasher.ModelHashException) {
            return "MODEL_LOAD_ERROR";
        }
        if (exception instanceof ModelVersionException) {
            return "MODEL_VERSION_ERROR";
        }
        return "JAVA_INTERNAL_ERROR";
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }

    private record PlayedGame(GameRunner.Outcome outcome) {
    }

    private static final class ModelVersionException extends RuntimeException {
        private ModelVersionException(String message) {
            super(message);
        }
    }

    private static final class JavaGameException extends RuntimeException {
        private JavaGameException(Throwable cause) {
            super(cause.getMessage(), cause);
        }
    }

    public record Summary(
            String experimentId,
            int completedCount,
            List<GameResult> results,
            Status status) {
    }

    public static final class EvaluationException extends RuntimeException {
        public EvaluationException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
