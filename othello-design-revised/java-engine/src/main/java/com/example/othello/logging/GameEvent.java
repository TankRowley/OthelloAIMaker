package com.example.othello.logging;

import com.example.othello.domain.Board;
import com.example.othello.domain.Move;
import com.example.othello.domain.PlayerColor;
import com.example.othello.domain.Position;
import com.example.othello.player.MoveSelection;
import com.example.othello.player.Player;
import com.example.othello.player.PythonAiPlayer;

import java.time.OffsetDateTime;
import java.util.List;

/** game-events.jsonl の1行に対応する正式イベントです。 */
public record GameEvent(
        String gameId,
        String experimentId,
        String openingPairId,
        int eventIndex,
        int moveNumber,
        EventType eventType,
        String requestId,
        PlayerColor player,
        String participantId,
        String aiName,
        String modelId,
        String algorithmVersion,
        String featureVersion,
        String move,
        List<String> boardBefore,
        List<String> boardAfter,
        List<String> legalMoves,
        List<String> flippedPositions,
        Double qValue,
        String selectionMode,
        Double epsilon,
        Long aiThinkingTimeMs,
        Long javaObservedTimeMs,
        Long timeLimitMs,
        OffsetDateTime createdAt) {

    public static GameEvent move(
            String gameId,
            String experimentId,
            String openingPairId,
            int eventIndex,
            int moveNumber,
            PlayerColor color,
            Player participant,
            Board before,
            Board after,
            List<Position> legalMoves,
            Move applied,
            MoveSelection selection,
            long timeLimitMs,
            OffsetDateTime createdAt) {
        AiMetadata metadata = metadata(participant);
        return new GameEvent(
                gameId, experimentId, openingPairId, eventIndex, moveNumber, EventType.MOVE,
                selection.requestId(), color, participant.getParticipantId(), metadata.aiName(),
                metadata.modelId(), metadata.algorithmVersion(), metadata.featureVersion(),
                applied.position().coordinate(), before.toRows(), after.toRows(),
                legalMoves.stream().map(Position::coordinate).toList(),
                applied.flippedPositions().stream().map(Position::coordinate).toList(),
                selection.qValue(), selection.selectionMode(), selection.epsilon(),
                selection.aiThinkingTimeMs(), selection.javaObservedTimeMs(), timeLimitMs, createdAt);
    }

    public static GameEvent pass(
            String gameId,
            String experimentId,
            String openingPairId,
            int eventIndex,
            int moveNumber,
            PlayerColor color,
            Player participant,
            Board board,
            OffsetDateTime createdAt) {
        AiMetadata metadata = metadata(participant);
        return new GameEvent(
                gameId, experimentId, openingPairId, eventIndex, moveNumber, EventType.PASS,
                null, color, participant.getParticipantId(), metadata.aiName(),
                metadata.modelId(), metadata.algorithmVersion(), metadata.featureVersion(),
                null, board.toRows(), board.toRows(), List.of(), List.of(),
                null, null, null, null, null, null, createdAt);
    }

    private static AiMetadata metadata(Player player) {
        if (player instanceof PythonAiPlayer pythonPlayer) {
            return new AiMetadata(
                    pythonPlayer.configuration().aiName(),
                    pythonPlayer.configuration().modelId(),
                    pythonPlayer.configuration().algorithmVersion(),
                    pythonPlayer.configuration().featureVersion());
        }
        return new AiMetadata(player.getDisplayName(), null, null, null);
    }

    public enum EventType { MOVE, PASS }

    private record AiMetadata(
            String aiName, String modelId, String algorithmVersion, String featureVersion) {
    }
}
