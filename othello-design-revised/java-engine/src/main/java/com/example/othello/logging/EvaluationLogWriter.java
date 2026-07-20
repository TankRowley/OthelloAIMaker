package com.example.othello.logging;

import com.example.othello.engine.GameResult;
import com.example.othello.evaluation.EvaluationConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jdk8.Jdk8Module;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** 正式評価の5成果物を、上書きせず仕様どおり保存します。 */
public final class EvaluationLogWriter {
    private static final String GAME_RESULT_HEADER = String.join(",",
            "gameId", "experimentId", "gameIndex", "openingPairId", "openingId",
            "startedAt", "endedAt", "blackParticipantId", "whiteParticipantId",
            "blackModelId", "whiteModelId", "winner", "resultType", "faultPlayer",
            "blackCount", "whiteCount", "discDifference", "totalMoves", "totalEvents",
            "totalTimeMs", "endReason", "gameSeed", "protocolVersion");

    private final Path directory;
    private final Path metadataFile;
    private final Path statusFile;
    private final Path resultsFile;
    private final Path eventsFile;
    private final Path errorsFile;
    private final ObjectMapper objectMapper;

    public EvaluationLogWriter(Path directory) {
        this.directory = Objects.requireNonNull(directory, "directory");
        this.metadataFile = directory.resolve("metadata.json");
        this.statusFile = directory.resolve("status.json");
        this.resultsFile = directory.resolve("game-results.csv");
        this.eventsFile = directory.resolve("game-events.jsonl");
        this.errorsFile = directory.resolve("error-logs.jsonl");
        this.objectMapper = new ObjectMapper()
                .registerModule(new Jdk8Module())
                .registerModule(new JavaTimeModule());
    }

    public void initialize(EvaluationConfig config, Map<String, String> modelHashes, OffsetDateTime now) {
        try {
            if (Files.exists(directory)) {
                throw new LogWriteException("Experiment directory already exists: " + directory, null);
            }
            Files.createDirectories(directory);
            writeMetadata(config, modelHashes, now);
            writeStatus(new ExperimentStatus(
                    config.experimentId(), "EVALUATION", Status.IN_PROGRESS,
                    config.gameCount(), 0, now, now, null, null, null));
            Files.writeString(
                    resultsFile, GAME_RESULT_HEADER + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE_NEW);
            Files.createFile(eventsFile);
            Files.createFile(errorsFile);
        } catch (IOException exception) {
            throw new LogWriteException("Could not initialize evaluation logs", exception);
        }
    }

    /** モデルハッシュ確定後に、同じ実験のメタデータを正式値へ更新します。 */
    public void writeMetadata(
            EvaluationConfig config,
            Map<String, String> modelHashes,
            OffsetDateTime createdAt) {
        try {
            writeJson(metadataFile, metadata(config, modelHashes, createdAt));
        } catch (IOException exception) {
            throw new LogWriteException("Could not write metadata.json", exception);
        }
    }

    public synchronized void appendGameResult(GameResultRow row) {
        String[] values = {
                row.gameId(), row.experimentId(), Integer.toString(row.gameIndex()),
                row.openingPairId(), row.openingId(), row.startedAt().toString(), row.endedAt().toString(),
                row.blackParticipantId(), row.whiteParticipantId(), row.blackModelId(), row.whiteModelId(),
                row.result().winner().name(), row.result().resultType().name(),
                row.result().faultPlayer() == null ? null : row.result().faultPlayer().name(),
                Integer.toString(row.result().blackCount()), Integer.toString(row.result().whiteCount()),
                Integer.toString(row.result().discDifference()), Integer.toString(row.result().totalMoves()),
                Integer.toString(row.result().totalEvents()), Long.toString(row.totalTimeMs()),
                row.result().endReason().name(), Long.toString(row.gameSeed()), row.protocolVersion()
        };
        String line = java.util.Arrays.stream(values).map(EvaluationLogWriter::csv).collect(
                java.util.stream.Collectors.joining(","));
        appendLine(resultsFile, line);
    }

    public synchronized void appendEvent(GameEvent event) {
        appendJsonLine(eventsFile, event);
    }

    public synchronized void appendError(Map<String, Object> error) {
        appendJsonLine(errorsFile, error);
    }

    public void writeStatus(ExperimentStatus status) {
        try {
            Path temporary = statusFile.resolveSibling("status.json.tmp");
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(temporary.toFile(), status);
            try {
                Files.move(temporary, statusFile,
                        StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, statusFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            throw new LogWriteException("Could not write status.json", exception);
        }
    }

    private Map<String, Object> metadata(
            EvaluationConfig config, Map<String, String> modelHashes, OffsetDateTime now) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("experimentId", config.experimentId());
        metadata.put("experimentName", config.experimentName());
        metadata.put("evaluationPurpose", config.evaluationPurpose());
        metadata.put("createdAt", now);
        metadata.put("gameCount", config.gameCount());
        metadata.put("openingPairCount", config.gameCount() / 2);
        metadata.put("swapColors", config.swapColors());
        metadata.put("openingSetId", config.openingSetId());
        metadata.put("openingSelectionRule", "ROUND_ROBIN_ONCE_PER_COLOR");
        metadata.put("baseRandomSeed", config.baseRandomSeed());
        metadata.put("protocolVersion", config.protocolVersion());
        metadata.put("participants", config.participants().stream().map(participant -> {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("participantId", participant.participantId());
            value.put("aiName", participant.configuration().aiName());
            value.put("modelId", participant.configuration().modelId());
            value.put("modelHash", modelHashes.get(participant.participantId()));
            value.put("trainingRunId", participant.trainingRunId());
            value.put("algorithmVersion", participant.configuration().algorithmVersion());
            value.put("featureVersion", participant.configuration().featureVersion());
            value.put("epsilon", participant.configuration().epsilon());
            return value;
        }).toList());
        metadata.put("bootstrap", config.bootstrap());
        metadata.put("timeControl", config.timeControl());
        Map<String, Object> environment = new LinkedHashMap<>();
        environment.put("javaVersion", System.getProperty("java.version"));
        environment.put("pythonVersion", config.environment().pythonVersion());
        environment.put("os", System.getProperty("os.name"));
        environment.put("gitCommit", config.environment().gitCommit());
        environment.put("requirementsHash", config.environment().requirementsHash());
        metadata.put("environment", environment);
        return metadata;
    }

    private void writeJson(Path file, Object value) throws IOException {
        objectMapper.writerWithDefaultPrettyPrinter().writeValue(file.toFile(), value);
    }

    private void appendJsonLine(Path file, Object value) {
        try {
            appendLine(file, objectMapper.writeValueAsString(value));
        } catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
            throw new LogWriteException("Could not serialize JSONL record", exception);
        }
    }

    private void appendLine(Path file, String line) {
        try {
            Files.writeString(
                    file, line + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.APPEND);
        } catch (IOException exception) {
            throw new LogWriteException("Could not append to " + file.getFileName(), exception);
        }
    }

    private static String csv(String value) {
        if (value == null) {
            return "";
        }
        if (value.indexOf(',') >= 0 || value.indexOf('"') >= 0 || value.indexOf('\n') >= 0) {
            return '"' + value.replace("\"", "\"\"") + '"';
        }
        return value;
    }

    public enum Status { IN_PROGRESS, COMPLETED, FAILED }

    public record ExperimentStatus(
            String targetId,
            String targetType,
            Status status,
            int expectedCount,
            int completedCount,
            OffsetDateTime startedAt,
            OffsetDateTime updatedAt,
            OffsetDateTime endedAt,
            String failureCode,
            String failureMessage) {
    }

    public record GameResultRow(
            String gameId,
            String experimentId,
            int gameIndex,
            String openingPairId,
            String openingId,
            OffsetDateTime startedAt,
            OffsetDateTime endedAt,
            String blackParticipantId,
            String whiteParticipantId,
            String blackModelId,
            String whiteModelId,
            GameResult result,
            long totalTimeMs,
            long gameSeed,
            String protocolVersion) {
    }

    public static final class LogWriteException extends RuntimeException {
        public LogWriteException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
