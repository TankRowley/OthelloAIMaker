package com.example.othello.evaluation;

import com.example.othello.bridge.AiConfiguration;
import com.example.othello.domain.Board;
import com.example.othello.domain.PlayerColor;
import com.example.othello.domain.Position;
import com.example.othello.engine.GameEngine;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** 正式評価に必要な値を型付きで保持し、実行前に矛盾を拒否します。 */
public record EvaluationConfig(
        String experimentId,
        String experimentName,
        EvaluationPurpose evaluationPurpose,
        List<Participant> participants,
        int gameCount,
        String openingSetId,
        boolean swapColors,
        long baseRandomSeed,
        String protocolVersion,
        TimeControl timeControl,
        Bootstrap bootstrap,
        Environment environment,
        List<Opening> openings,
        Path experimentsDirectory) {

    public EvaluationConfig {
        requireText(experimentId, "experimentId");
        requireText(experimentName, "experimentName");
        Objects.requireNonNull(evaluationPurpose, "evaluationPurpose");
        Objects.requireNonNull(participants, "participants");
        Objects.requireNonNull(timeControl, "timeControl");
        Objects.requireNonNull(bootstrap, "bootstrap");
        Objects.requireNonNull(environment, "environment");
        Objects.requireNonNull(openings, "openings");
        Objects.requireNonNull(experimentsDirectory, "experimentsDirectory");
        requireText(openingSetId, "openingSetId");
        requireText(protocolVersion, "protocolVersion");
        if (participants.size() != 2) {
            throw new IllegalArgumentException("Exactly two participants are required");
        }
        if (new HashSet<>(participants.stream().map(Participant::participantId).toList()).size() != 2) {
            throw new IllegalArgumentException("participantId values must be unique");
        }
        if (gameCount <= 0 || gameCount % 2 != 0) {
            throw new IllegalArgumentException("gameCount must be a positive even number");
        }
        if (!swapColors) {
            throw new IllegalArgumentException("Formal evaluation requires color swapping");
        }
        if (openings.size() < gameCount / 2) {
            throw new IllegalArgumentException("One opening is required for each two-game pair");
        }
        for (Participant participant : participants) {
            if (evaluationPurpose != null
                    && participant.configuration().aiType() == AiConfiguration.AiType.LINEAR_Q_LEARNING
                    && Double.compare(participant.configuration().epsilon(), 0.0) != 0) {
                throw new IllegalArgumentException("Formal Q-learning evaluation requires epsilon = 0.0");
            }
        }
        for (Opening opening : openings.subList(0, gameCount / 2)) {
            if (opening.setPurpose() != evaluationPurpose) {
                throw new IllegalArgumentException("Validation and final-test openings cannot be mixed");
            }
            validateOpeningReplay(opening);
        }
        participants = List.copyOf(participants);
        openings = List.copyOf(openings);
    }

    public Path outputDirectory() {
        return experimentsDirectory.resolve(experimentId);
    }

    public record Participant(
            String participantId,
            String displayName,
            AiConfiguration configuration,
            List<String> processCommand,
            String trainingRunId) {
        public Participant {
            requireText(participantId, "participantId");
            requireText(displayName, "displayName");
            Objects.requireNonNull(configuration, "configuration");
            if (processCommand == null || processCommand.isEmpty()) {
                throw new IllegalArgumentException("processCommand is required");
            }
            processCommand = List.copyOf(processCommand);
        }
    }

    public record Opening(
            String openingId,
            Board board,
            PlayerColor nextPlayer,
            int initialMoveCount,
            long generationSeed,
            List<String> moveSequence,
            EvaluationPurpose setPurpose) {
        public Opening {
            requireText(openingId, "openingId");
            Objects.requireNonNull(board, "board");
            Objects.requireNonNull(nextPlayer, "nextPlayer");
            Objects.requireNonNull(moveSequence, "moveSequence");
            Objects.requireNonNull(setPurpose, "setPurpose");
            if (initialMoveCount < 0 || initialMoveCount != moveSequence.size()) {
                throw new IllegalArgumentException("initialMoveCount must match moveSequence size");
            }
            board = board.copy();
            moveSequence = List.copyOf(moveSequence);
        }
    }

    public record TimeControl(
            long perMoveTimeLimitMs,
            long javaGraceTimeMs,
            long javaWaitLimitMs,
            long initializeTimeoutMs,
            long shutdownTimeoutMs) {
        public TimeControl {
            if (perMoveTimeLimitMs <= 0 || javaGraceTimeMs < 0
                    || javaWaitLimitMs != perMoveTimeLimitMs + javaGraceTimeMs
                    || initializeTimeoutMs <= 0 || shutdownTimeoutMs <= 0) {
                throw new IllegalArgumentException("Invalid time control");
            }
        }
    }

    public record Bootstrap(
            boolean enabled,
            String resampleUnit,
            int iterations,
            double confidenceLevel,
            long randomSeed) {
        public Bootstrap {
            if (enabled && (!"OPENING_PAIR".equals(resampleUnit)
                    || iterations <= 0 || confidenceLevel <= 0 || confidenceLevel >= 1)) {
                throw new IllegalArgumentException("Invalid opening-pair bootstrap settings");
            }
        }
    }

    /** Javaから自動取得できない評価環境情報は、設定作成側が明示します。 */
    public record Environment(
            String pythonVersion,
            String gitCommit,
            String requirementsHash) {
        public Environment {
            requireText(pythonVersion, "pythonVersion");
            requireText(gitCommit, "gitCommit");
        }
    }

    public enum EvaluationPurpose { VALIDATION, FINAL_TEST }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }

    private static void validateOpeningReplay(Opening opening) {
        GameEngine replay = new GameEngine();
        for (String coordinate : opening.moveSequence()) {
            while (!replay.isGameOver() && replay.legalMoves().isEmpty()) {
                replay.pass();
            }
            if (replay.isGameOver()) {
                throw new IllegalArgumentException(
                        "Opening move sequence continues after game over: " + opening.openingId());
            }
            replay.applyMove(Position.parse(coordinate));
        }
        if (!replay.board().equals(opening.board()) || replay.currentPlayer() != opening.nextPlayer()) {
            throw new IllegalArgumentException(
                    "Opening board or next player does not match its move sequence: " + opening.openingId());
        }
    }
}
