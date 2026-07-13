package com.example.othello.bridge.dto;

import com.example.othello.domain.PlayerColor;
import com.example.othello.domain.Position;
import com.example.othello.domain.TurnContext;

import java.util.List;

public record AiMoveRequest(
        String protocolVersion,
        String type,
        String requestId,
        String gameId,
        int eventIndex,
        PlayerColor player,
        List<String> board,
        List<String> legalMoves,
        long timeLimitMs) {

    public AiMoveRequest {
        if (!"select_move".equals(type)) {
            throw new IllegalArgumentException("type must be select_move");
        }
        if (protocolVersion == null || protocolVersion.isBlank()
                || requestId == null || requestId.isBlank()
                || gameId == null || gameId.isBlank()) {
            throw new IllegalArgumentException("Protocol version, request ID, and game ID are required");
        }
        if (eventIndex < 0 || player == null || board == null || board.size() != 8
                || legalMoves == null || legalMoves.isEmpty() || timeLimitMs <= 0) {
            throw new IllegalArgumentException("Invalid select_move request");
        }
        board = List.copyOf(board);
        legalMoves = List.copyOf(legalMoves);
    }

    public static AiMoveRequest from(String protocolVersion, String requestId, TurnContext context) {
        return new AiMoveRequest(
                protocolVersion,
                "select_move",
                requestId,
                context.gameId(),
                context.eventIndex(),
                context.currentPlayer(),
                context.board().toRows(),
                context.legalMoves().stream().map(Position::coordinate).toList(),
                context.timeLimitMs());
    }
}
