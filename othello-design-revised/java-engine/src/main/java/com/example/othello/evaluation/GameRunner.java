package com.example.othello.evaluation;

import com.example.othello.domain.Board;
import com.example.othello.domain.Move;
import com.example.othello.domain.PlayerColor;
import com.example.othello.domain.Position;
import com.example.othello.domain.TurnContext;
import com.example.othello.engine.GameEngine;
import com.example.othello.engine.GameResult;
import com.example.othello.engine.RuleEngine;
import com.example.othello.logging.GameEvent;
import com.example.othello.player.MoveSelection;
import com.example.othello.player.Player;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Playerの種類に依存せず、Javaの正式判定だけで1局を最後まで進行します。 */
public final class GameRunner {
    private final Clock clock;

    public GameRunner() {
        this(Clock.systemDefaultZone());
    }

    public GameRunner(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public Outcome run(
            String gameId,
            String experimentId,
            String openingPairId,
            Board openingBoard,
            PlayerColor nextPlayer,
            int initialMoveCount,
            Player blackPlayer,
            Player whitePlayer,
            long timeLimitMs) {
        if (blackPlayer.getParticipantId().equals(whitePlayer.getParticipantId())) {
            throw new IllegalArgumentException("Participant IDs must be unique");
        }
        Map<PlayerColor, Player> players = Map.of(
                PlayerColor.BLACK, blackPlayer,
                PlayerColor.WHITE, whitePlayer);
        GameEngine engine = new GameEngine(
                openingBoard, nextPlayer, new RuleEngine(), initialMoveCount);
        List<GameEvent> events = new ArrayList<>();
        OffsetDateTime startedAt = now();
        long startedNanos = System.nanoTime();

        while (!engine.isGameOver()) {
            PlayerColor color = engine.currentPlayer();
            Player participant = players.get(color);
            Board before = engine.board();
            List<Position> legalMoves = engine.legalMoves();

            if (legalMoves.isEmpty()) {
                engine.pass();
                events.add(GameEvent.pass(
                        gameId, experimentId, openingPairId,
                        engine.eventIndex() - 1, engine.moveNumber(), color, participant, before, now()));
                continue;
            }

            TurnContext context = engine.turnContext(gameId, timeLimitMs);
            MoveSelection selection;
            try {
                selection = participant.selectMove(context);
            } catch (RuntimeException exception) {
                GameResult result = engine.abnormalResult(
                        GameResult.ResultType.ABORTED,
                        GameResult.EndReason.JAVA_INTERNAL_ERROR,
                        null);
                GameFailure failure = GameFailure.javaInternal(
                        engine.eventIndex(), participant, exception, timeLimitMs);
                return outcome(result, events, failure, startedAt, startedNanos);
            }

            if (selection.status() != MoveSelection.Status.SUCCESS) {
                GameResult.EndReason reason = mapFailure(selection);
                GameResult result = engine.abnormalResult(
                        GameResult.ResultType.FORFEIT, reason, color);
                GameFailure failure = GameFailure.fromSelection(
                        engine.eventIndex(), color, participant, selection, timeLimitMs);
                return outcome(result, events, failure, startedAt, startedNanos);
            }
            if (!legalMoves.contains(selection.position())) {
                GameResult result = engine.abnormalResult(
                        GameResult.ResultType.FORFEIT,
                        GameResult.EndReason.ILLEGAL_MOVE,
                        color);
                GameFailure failure = GameFailure.illegalMove(
                        engine.eventIndex(), color, participant, selection, timeLimitMs);
                return outcome(result, events, failure, startedAt, startedNanos);
            }

            Move applied = engine.applyMove(selection.position());
            events.add(GameEvent.move(
                    gameId, experimentId, openingPairId,
                    engine.eventIndex() - 1, engine.moveNumber(), color, participant,
                    before, engine.board(), legalMoves, applied, selection, timeLimitMs, now()));
        }

        return outcome(engine.result(), events, null, startedAt, startedNanos);
    }

    private GameResult.EndReason mapFailure(MoveSelection selection) {
        if ("ILLEGAL_MOVE".equals(selection.errorCode())) {
            return GameResult.EndReason.ILLEGAL_MOVE;
        }
        return switch (selection.status()) {
            case TIMEOUT -> GameResult.EndReason.TIMEOUT;
            case PROCESS_ERROR -> GameResult.EndReason.PROCESS_ERROR;
            case PROTOCOL_ERROR -> GameResult.EndReason.COMMUNICATION_ERROR;
            case AI_INTERNAL_ERROR -> GameResult.EndReason.AI_INTERNAL_ERROR;
            case SUCCESS -> throw new IllegalArgumentException("SUCCESS is not a failure");
        };
    }

    private Outcome outcome(
            GameResult result,
            List<GameEvent> events,
            GameFailure failure,
            OffsetDateTime startedAt,
            long startedNanos) {
        long totalTimeMs = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(
                System.nanoTime() - startedNanos);
        return new Outcome(result, List.copyOf(events), failure, startedAt, now(), totalTimeMs);
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock.withZone(ZoneId.systemDefault()));
    }

    public record Outcome(
            GameResult result,
            List<GameEvent> events,
            GameFailure failure,
            OffsetDateTime startedAt,
            OffsetDateTime endedAt,
            long totalTimeMs) {
    }

    /** 対局中の異常を error-logs.jsonl へ欠落なく渡すための値です。 */
    public record GameFailure(
            int attemptedEventIndex,
            String requestId,
            PlayerColor faultPlayer,
            String participantId,
            String aiName,
            String modelId,
            String errorType,
            String errorCode,
            String message,
            String rawLine,
            Integer processExitCode,
            List<String> stderrTail,
            Long javaObservedTimeMs,
            Long timeLimitMs) {

        private static GameFailure fromSelection(
                int eventIndex,
                PlayerColor color,
                Player participant,
                MoveSelection selection,
                long timeLimitMs) {
            String aiName = participant.getDisplayName();
            String modelId = null;
            if (participant instanceof com.example.othello.player.PythonAiPlayer pythonPlayer) {
                aiName = pythonPlayer.configuration().aiName();
                modelId = pythonPlayer.configuration().modelId();
            }
            return new GameFailure(
                    eventIndex,
                    selection.requestId(),
                    color,
                    participant.getParticipantId(),
                    aiName,
                    modelId,
                    selection.status().name(),
                    selection.errorCode(),
                    selection.message(),
                    selection.rawLine(),
                    selection.processExitCode(),
                    selection.stderrTail(),
                    selection.javaObservedTimeMs(),
                    timeLimitMs);
        }

        private static GameFailure javaInternal(
                int eventIndex,
                Player participant,
                RuntimeException exception,
                long timeLimitMs) {
            return new GameFailure(
                    eventIndex,
                    null,
                    null,
                    participant.getParticipantId(),
                    participant.getDisplayName(),
                    null,
                    "JAVA_ERROR",
                    "JAVA_INTERNAL_ERROR",
                    exception.getMessage(),
                    null,
                    null,
                    List.of(),
                    null,
                    timeLimitMs);
        }

        private static GameFailure illegalMove(
                int eventIndex,
                PlayerColor color,
                Player participant,
                MoveSelection selection,
                long timeLimitMs) {
            String aiName = participant.getDisplayName();
            String modelId = null;
            if (participant instanceof com.example.othello.player.PythonAiPlayer pythonPlayer) {
                aiName = pythonPlayer.configuration().aiName();
                modelId = pythonPlayer.configuration().modelId();
            }
            return new GameFailure(
                    eventIndex,
                    selection.requestId(),
                    color,
                    participant.getParticipantId(),
                    aiName,
                    modelId,
                    "PROTOCOL_ERROR",
                    "ILLEGAL_MOVE",
                    "Player returned a move outside the legal moves",
                    selection.rawLine(),
                    selection.processExitCode(),
                    selection.stderrTail(),
                    selection.javaObservedTimeMs(),
                    timeLimitMs);
        }
    }
}
